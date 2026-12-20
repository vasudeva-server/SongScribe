/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.io.musicxml;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.xml.bind.JAXBElement;
import org.audiveris.proxymusic.Articulations;
import org.audiveris.proxymusic.BeamValue;
import org.audiveris.proxymusic.BreathMark;
import org.audiveris.proxymusic.Dynamics;
import org.audiveris.proxymusic.EmptyPlacement;
import org.audiveris.proxymusic.Fermata;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.Ornaments;
import org.audiveris.proxymusic.Slide;
import org.audiveris.proxymusic.StartStop;
import org.audiveris.proxymusic.StartStopContinue;
import org.audiveris.proxymusic.Syllabic;
import org.audiveris.proxymusic.TextElementData;
import org.audiveris.proxymusic.Tied;
import org.audiveris.proxymusic.TiedType;
import org.audiveris.proxymusic.TimeModification;
import org.audiveris.proxymusic.Tuplet;
import org.audiveris.proxymusic.WavyLine;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import songscribe.dom.Accidental;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Attachment;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.ElementInLine;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.FermataAttachment;
import songscribe.dom.LineDraft;
import songscribe.dom.Lyric;
import songscribe.dom.MarkDamage;
import songscribe.dom.NotatableValue;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.dom.Script;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.dom.Stem;
import songscribe.dom.TupletGrade;
import songscribe.dom.TupletNormalTime;
import songscribe.dom.UserOffset;
import songscribe.engraving.PitchOutOfRangeException;
import songscribe.io.DamagedDocumentException;
import songscribe.io.LyricNumbers;
import songscribe.io.StoredLyric;
import songscribe.io.TagName;

/**
 * Maps one unmarshalled {@code <note>} onto a {@link StaffElement} appended to a
 * {@link LineDraft}, together with its per-note attachments and lyrics.
 *
 * <p>Three children are deliberately not read: {@code <duration>} (recomputed from
 * {@code <type>} and its dots), {@code <alter>} (the written pitch comes from
 * {@code <step>}/{@code <octave>}), and the sounding {@code <tie>} ({@code <tied>} is the source
 * of truth for spans).
 *
 * <p>A {@code <breath-mark>} articulation is handed back to {@link MeasureMapper}, which appends
 * it as a separate {@code BREATH_MARK} element after this note.
 */
final class NoteMapper {

    private static final Logger LOG = LoggerFactory.getLogger(NoteMapper.class);

    private NoteMapper() {}

    /**
     * A fact about a mapped note that its own element cannot carry.
     */
    enum NoteFact {
        USED_RETIRED_ACCIDENTAL, DROPPED_LYRIC
    }

    /**
     * What one note states of one kind of span. A note that starts one and stops one bounds a span
     * of one note.
     *
     * @param start what the note's start states; {@code null} when the note starts none
     */
    record SpanMarker<S>(@Nullable S start, boolean stops) {}

    /**
     * The start of a beam, which states nothing but its note.
     */
    enum BeamStart {
        BEGIN
    }

    /**
     * @param time {@code null} when the note has no {@code <time-modification>}
     */
    record TupletStart(UserOffset offset, @Nullable TupletTime time) {}

    /**
     * The result of mapping one {@code <note>}: the appended element plus facts about the note
     * that its own element cannot carry.
     *
     * @param breathMarkXOffsetSs how far the user moved the breath mark after the note;
     *     {@code null} when the note has none
     */
    record MappedNote(
        ElementInLine placed,
        Set<NoteFact> facts,
        @Nullable Ss breathMarkXOffsetSs
    ) {}

    /**
     * What a note's {@code <time-modification>} says about the tuplet it belongs to.
     */
    sealed interface TupletTime permits TupletRatio, UnreadableTupletTime {}

    /**
     * @param statedNormalTime {@code null} when the file states no {@code <normal-type>}. The
     *     ratio is then unknown, not damaged: the tuplet load pass derives it from the beat in
     *     effect.
     */
    record TupletRatio(TupletGrade grade, @Nullable TupletNormalTime statedNormalTime) implements TupletTime {}

    record UnreadableTupletTime(MarkDamage damage) implements TupletTime {}

    /**
     * {@code relative-x} is taken as the user's horizontal offset only when {@code features}
     * declares it. A {@code <lyric>} whose number names no script is dropped, not refused, and
     * the result says so.
     */
    static MappedNote map(Note pmNote, LineDraft line, Set<SupportedFeature> features) throws SAXException {
        var elementType = elementTypeOf(pmNote);
        var facts = EnumSet.noneOf(NoteFact.class);
        var notations = readNotations(pmNote);
        var writes = new ArrayList<ElementWrite<StaffElement>>();

        // A document that does not declare relative-x wrote its layout position there,
        // so taking it as an offset would displace every note by its own X.
        if (features.contains(SupportedFeature.NOTE_RELATIVE_X)) {
            writes.add(new ElementWrite.SetUserXOffset(MusicXmlUnits.horizontalOffset(pmNote.getRelativeX())));
        }

        addAttachmentWrites(notations, writes);

        if (addLyricWrites(pmNote, writes)) {
            facts.add(NoteFact.DROPPED_LYRIC);
        }

        var element = elementType.newInstance();

        switch (element) {
            case NoteElement note -> {
                var noteWrites = noteWrites(pmNote, note, notations, facts);
                noteWrites.addAll(writes);
                ElementWrite.writeDetached(note, noteWrites);
            }
            case RestElement rest -> {
                var restWrites = new ArrayList<ElementWrite<? super RestElement>>(writes);
                restWrites.add(new ElementWrite.SetDots<>(dotsOf(pmNote)));
                ElementWrite.writeDetached(rest, restWrites);
            }
            case StaffElement other -> ElementWrite.writeDetached(other, writes);
        }

        return new MappedNote(line.append(element), facts, notations.breathMarkXOffsetSs());
    }

    /**
     * A grace note reads as a grace quaver whatever its {@code <type>} names, and like every note it must state
     * one: a note without a {@code <type>} is refused.
     */
    private static ElementType elementTypeOf(Note pmNote) throws DamagedDocumentException {
        var typeToken = ProxyMusicAccess.requireNoteTypeToken(pmNote);

        if (ProxyMusicAccess.isGrace(pmNote)) {
            return ElementType.GRACE_QUAVER;
        }

        var value = NoteTypeMapping.fromMusicXml(typeToken, new TagName(MusicXmlTags.TYPE));

        return ProxyMusicAccess.isRest(pmNote) ? value.rest() : value.note();
    }


    /**
     * Pitch comes from {@code <step>} and {@code <octave>}, which do not depend on the key;
     * {@code <alter>} is ignored on read.
     *
     * @param note the bare note the writes are for, read only for its type
     * @return a list the caller may add to
     */
    private static List<ElementWrite<? super NoteElement>> noteWrites(
        Note pmNote, NoteElement note, NoteNotations notations, Set<NoteFact> facts
    ) throws SAXException {
        var writes = new ArrayList<ElementWrite<? super NoteElement>>();
        var pitch = ProxyMusicAccess.pitch(pmNote);

        // A pitch beyond the outermost ledger line is valid MusicXML stating something
        // this program cannot represent, not a bug in the mapper, so it is refused here
        // rather than left to the reader's runtime-exception backstop. Its detail names
        // only the staff position, which the document never states, so the pitch as the
        // document spells it leads it.
        try {
            writes.add(new ElementWrite.SetStaffPosition(
                PitchSpelling.staffPositionFor(pitch.getStep(), pitch.getOctave())));
        } catch (PitchOutOfRangeException e) {
            throw new DamagedDocumentException(
                "<pitch> " + pitch.getStep().value() + pitch.getOctave() + ": " + e.detail());
        }

        var accidental = readAccidental(pmNote, facts);

        if (accidental != null) {
            writes.add(new ElementWrite.Choose(accidental));
        }

        // A present <stem> is a manual override; its absence means auto direction. A grace
        // note's stem is always up, whatever the document says, so it never carries a
        // forced stem: NoteElement.direction() answers UP for it before consulting the stem.
        if (ProxyMusicAccess.hasStem(pmNote) && !note.getType().isGraceNote()) {
            var direction = ProxyMusicAccess.stemIsUp(pmNote) ? Direction.UP : Direction.DOWN;
            writes.add(new ElementWrite.SetStem(new Stem.Forced(direction)));
        } else {
            writes.add(new ElementWrite.SetStem(Stem.AUTO));
        }

        writes.add(new ElementWrite.SetDots<>(dotsOf(pmNote)));

        var markOffsets = notations.markOffsets();
        addArticulationWrite(writes, ArticulationType.ACCENT, markOffsets.get(MovableMark.ACCENT));
        addArticulationWrite(writes, ArticulationType.STACCATO, markOffsets.get(MovableMark.STACCATO));

        var slide = notations.slide();

        if (slide != null) {
            writes.add(new ElementWrite.SetSlide(slide));
        }

        return writes;
    }

    /**
     * The accidental state comes from {@code <accidental>} and never from {@code <alter>}.
     *
     * @return {@code null} when the note states no accidental
     */
    private static @Nullable Accidental readAccidental(Note pmNote, Set<NoteFact> facts)
        throws DamagedDocumentException {
        var accidentalValue = ProxyMusicAccess.accidentalValue(pmNote);

        if (accidentalValue == null) {
            return null;
        }

        if (AccidentalMapping.isRetired(accidentalValue)) {
            facts.add(NoteFact.USED_RETIRED_ACCIDENTAL);
        }

        return AccidentalMapping.fromMusicXml(accidentalValue);
    }

    private enum MovableMark {
        ACCENT, STACCATO, FERMATA
    }

    private record ReadDynamic(DynamicType type, UserOffset offset) {}

    /**
     * @param markOffsets         a key for each mark that the note has
     * @param slide               {@code null} when the note has no fall and starts no glissando
     * @param breathMarkXOffsetSs {@code null} when the note has no breath mark
     */
    private record NoteNotations(
        Map<MovableMark, UserOffset> markOffsets,
        @Nullable ReadDynamic dynamic,
        songscribe.dom.@Nullable Slide slide,
        @Nullable Ss breathMarkXOffsetSs
    ) {}

    /**
     * A glissando is read from its start alone: the note it ends on is the next one, which the
     * glissando load pass judges.
     */
    private static NoteNotations readNotations(Note pmNote) throws SAXException {
        var markOffsets = new EnumMap<MovableMark, UserOffset>(MovableMark.class);
        ReadDynamic dynamic = null;
        songscribe.dom.Slide slide = null;
        Ss breathMarkXOffsetSs = null;

        for (var child : notationChildren(pmNote)) {
            switch (child) {
                case Articulations articulations -> {
                    // Other articulations are not modelled.
                    var members = articulations.getAccentOrStrongAccentOrStaccato();
                    var accentOffset = articulationOffset(members, MusicXmlTags.ACCENT);
                    var staccatoOffset = articulationOffset(members, MusicXmlTags.STACCATO);
                    var breathMark = ProxyMusicAccess.firstJaxbValue(
                        members, MusicXmlTags.BREATH_MARK, BreathMark.class);

                    if (accentOffset != null) {
                        markOffsets.put(MovableMark.ACCENT, accentOffset);
                    }

                    if (staccatoOffset != null) {
                        markOffsets.put(MovableMark.STACCATO, staccatoOffset);
                    }

                    if (breathMark != null) {
                        breathMarkXOffsetSs = MusicXmlUnits.horizontalOffset(breathMark.getRelativeX());
                    }

                    if (elementNames(members).contains(MusicXmlTags.FALLOFF)) {
                        slide = songscribe.dom.Slide.FALL;
                    }
                }
                case Slide pmSlide -> {
                    if (pmSlide.getType() == StartStop.START) {
                        slide = songscribe.dom.Slide.GLISSANDO;
                    }
                }
                case Fermata fermata -> markOffsets.put(
                    MovableMark.FERMATA,
                    MusicXmlUnits.readOffset(new RelativeTenths(fermata.getRelativeX(), fermata.getRelativeY())));
                case Dynamics dynamics -> {
                    // The child element's name is the dynamic symbol itself
                    // (e.g. <f/>, <mf/>); an unrecognised one is ignored.
                    for (var name : elementNames(dynamics.getPOrPpOrPpp())) {
                        var symbol = DynamicType.fromSymbol(name);

                        if (symbol != null) {
                            dynamic = new ReadDynamic(
                                symbol,
                                MusicXmlUnits.readOffset(new RelativeTenths(dynamics.getRelativeX(), dynamics.getRelativeY())));
                        }
                    }
                }
                default -> {
                    // Span-borne children, slurs, technicals and the rest.
                }
            }
        }

        return new NoteNotations(markOffsets, dynamic, slide, breathMarkXOffsetSs);
    }

    /**
     * @return {@code null} when {@code members} holds no articulation of that name
     */
    private static @Nullable UserOffset articulationOffset(List<JAXBElement<?>> members, String name)
            throws SAXException {
        var placement = ProxyMusicAccess.firstJaxbValue(members, name, EmptyPlacement.class);

        return placement == null
            ? null
            : MusicXmlUnits.readOffset(new RelativeTenths(placement.getRelativeX(), placement.getRelativeY()));
    }

    private static List<Object> notationChildren(Note pmNote) {
        var notations = pmNote.getNotations();

        if (notations.isEmpty()) {
            return List.of();
        }

        if (notations.size() == 1) {
            return notations.getFirst().getTiedOrSlurOrTuplet();
        }

        var children = new ArrayList<>();

        for (var each : notations) {
            children.addAll(each.getTiedOrSlurOrTuplet());
        }

        return children;
    }

    private static List<String> elementNames(List<JAXBElement<?>> elements) {
        var names = new ArrayList<String>(elements.size());

        for (var element : elements) {
            var name = ProxyMusicAccess.elementName(element);

            if (name != null) {
                names.add(name);
            }
        }

        return names;
    }

    private static List<WavyLine> ornamentWavyLines(Ornaments ornaments) {
        return ProxyMusicAccess.jaxbValues(
            ornaments.getTrillMarkOrTurnOrDelayedTurn(),
            MusicXmlTags.WAVY_LINE,
            WavyLine.class
        );
    }

    /**
     * The fermata and the dynamic, which a rest's {@code <notations>} can carry as well as a
     * note's. Each is of its own kind and the element is new, so neither replaces an attachment.
     */
    private static void addAttachmentWrites(NoteNotations notations, List<ElementWrite<StaffElement>> writes) {
        var fermataOffset = notations.markOffsets().get(MovableMark.FERMATA);

        if (fermataOffset != null) {
            writes.add(putAt(new FermataAttachment(), fermataOffset));
        }

        var dynamic = notations.dynamic();

        if (dynamic != null) {
            writes.add(putAt(new DynamicAttachment(dynamic.type()), dynamic.offset()));
        }
    }

    private static ElementWrite<StaffElement> putAt(Attachment attachment, UserOffset offset) {
        attachment.setUserOffset(offset);
        return new ElementWrite.PutAttachment(attachment);
    }

    /**
     * @param offset {@code null} when the document gives the note no articulation of that type
     */
    private static void addArticulationWrite(
        List<ElementWrite<? super NoteElement>> writes, ArticulationType type, @Nullable UserOffset offset
    ) {
        if (offset == null) {
            return;
        }

        var articulation = new Articulation(type);
        articulation.setUserOffset(offset);
        writes.add(new ElementWrite.PutArticulation(articulation));
    }

    /**
     * Secondary levels and hooks are write-forward, so only the primary beam drives span collapse.
     */
    static SpanMarker<BeamStart> beamMarker(Note pmNote) {
        BeamValue beamType = null;

        for (var beam : pmNote.getBeam()) {
            if (beam.getNumber() == 1) {
                beamType = beam.getValue();
            }
        }

        return new SpanMarker<>(beamType == BeamValue.BEGIN ? BeamStart.BEGIN : null, beamType == BeamValue.END);
    }

    /**
     * Only the start is read: the end note is derived from the anchor.
     */
    static boolean startsTie(Note pmNote) {
        for (var child : notationChildren(pmNote)) {
            if (child instanceof Tied tied && tied.getType() == TiedType.START) {
                return true;
            }
        }

        return false;
    }

    /**
     * The {@code <time-modification>} of every note is read, so a damaged one refuses the document
     * whether or not its note starts the tuplet.
     */
    static SpanMarker<TupletStart> tupletMarker(Note pmNote) throws SAXException {
        UserOffset startOffset = null;
        var stops = false;

        for (var child : notationChildren(pmNote)) {
            if (child instanceof Tuplet tuplet) {
                var type = tuplet.getType();

                if (type == StartStop.START) {
                    startOffset = MusicXmlUnits.readOffset(new RelativeTenths(tuplet.getRelativeX(), tuplet.getRelativeY()));
                } else if (type == StartStop.STOP) {
                    stops = true;
                }
            }
        }

        var timeModification = pmNote.getTimeModification();
        var time = timeModification == null ? null : tupletTime(timeModification);

        return new SpanMarker<>(startOffset == null ? null : new TupletStart(startOffset, time), stops);
    }

    /**
     * {@code <normal-type>} is the trust discriminator. A file that carries it states a complete
     * {@code <time-modification>}, taken at face value.
     */
    private static TupletTime tupletTime(TimeModification timeModification) throws SAXException {
        var normalTypeToken = timeModification.getNormalType();
        TupletNormalTime statedNormalTime = null;

        if (normalTypeToken != null) {
            var noteValue = NoteTypeMapping.fromMusicXml(normalTypeToken,new TagName(MusicXmlTags.NORMAL_TYPE));
            var normalNotes = ProxyMusicAccess.integer(timeModification.getNormalNotes(), 0);

            // SongScribe writes <normal-notes> beside every <normal-type> that states a ratio, so
            // a stated ratio without a positive count is damaged.
            if (normalNotes <= 0) {
                return new UnreadableTupletTime(MarkDamage.NORMAL_NOTES);
            }

            var normalDots = dotsOf(timeModification.getNormalDot().size(), MusicXmlTags.NORMAL_DOT);
            statedNormalTime = new TupletNormalTime(normalNotes, new NotatableValue(noteValue, normalDots));
        }

        var grade = TupletGrade.from(ProxyMusicAccess.integer(timeModification.getActualNotes(), 0));

        if (grade == null) {
            return new UnreadableTupletTime(MarkDamage.TUPLET_NUMBER);
        }

        return new TupletRatio(grade, statedNormalTime);
    }

    private static Dots dotsOf(Note pmNote) throws SAXException {
        return dotsOf(pmNote.getDot().size(), MusicXmlTags.DOT);
    }

    /**
     * Valid MusicXML may state any number of dots; the model holds at most two.
     */
    private static Dots dotsOf(int count, String element) throws SAXException {
        try {
            return Dots.of(count);
        } catch (IllegalArgumentException e) {
            throw new DamagedDocumentException(
                "<" + element + "> count " + count + " exceeds the two dots SongScribe can represent");
        }
    }

    /**
     * {@code <trill-mark>} is decorative; the wavy-line pair is what bounds the span.
     *
     * @return a marker whose start is the offset of the trill
     */
    static SpanMarker<UserOffset> trillMarker(Note pmNote) throws SAXException {
        UserOffset startOffset = null;
        var stops = false;

        for (var child : notationChildren(pmNote)) {
            if (!(child instanceof Ornaments ornaments)) {
                continue;
            }

            for (var wavyLine : ornamentWavyLines(ornaments)) {
                var type = wavyLine.getType();

                if (type == StartStopContinue.START) {
                    startOffset = MusicXmlUnits.readOffset(new RelativeTenths(wavyLine.getRelativeX(), wavyLine.getRelativeY()));
                } else if (type == StartStopContinue.STOP) {
                    stops = true;
                }
            }
        }

        return new SpanMarker<>(startOffset, stops);
    }

    /**
     * A blank text-bearing syllable is dropped, not the document. A {@code <lyric>} whose number
     * names no script is dropped, whatever it holds, and reported.
     *
     * @return whether a {@code <lyric>} was dropped for naming no script
     */
    private static boolean addLyricWrites(Note pmNote, List<ElementWrite<StaffElement>> writes) throws SAXException {
        var droppedLyric = false;

        for (var pmLyric : pmNote.getLyric()) {
            var script = LyricNumbers.toScript(ProxyMusicAccess.lyricNumber(pmLyric));

            if (script == null) {
                droppedLyric = true;
                continue;
            }

            var lyric = mapLyric(pmLyric, script);

            if (lyric != null) {
                writes.add(new ElementWrite.PutLyric(script, lyric));
            }
        }

        return droppedLyric;
    }

    private static @Nullable Lyric mapLyric(org.audiveris.proxymusic.Lyric pmLyric, Script script)
        throws SAXException {
        Syllabic pmSyllabic = null;
        var text = "";

        // <syllabic> and <text> share one heterogeneous choice list; <extend> is a
        // typed property beside it (XJC collapsed the schema's two occurrences of
        // <extend> into one).
        for (var child : pmLyric.getElisionAndSyllabicAndText()) {
            if (child instanceof Syllabic syllabic) {
                pmSyllabic = syllabic;
            } else if (child instanceof TextElementData textElement) {
                // Not trimmed: the text is emitted inline with no surrounding
                // whitespace, and a trailing compound marker must survive intact.
                var value = textElement.getValue();
                text = value == null ? "" : value;
            }
        }

        var extend = readExtend(pmLyric);
        var finalSyllabic = pmSyllabic;

        // The writer writes <syllabic> for every syllable, so a syllable without one is a damaged
        // file.
        var lyric = StoredLyric.toLyric(extend, text, () -> {
            if (finalSyllabic == null) {
                throw new DamagedDocumentException("<lyric> with no <syllabic>");
            }

            return SyllabicMapping.fromMusicXml(finalSyllabic);
        });

        if (lyric == null) {
            LOG.warn("Dropping blank lyric syllable for script {}", script);
        }

        return lyric;
    }

    /**
     * The writer writes a {@code type} on every {@code <extend>}, so one without it is a damaged
     * file.
     */
    private static StoredLyric.Extend readExtend(org.audiveris.proxymusic.Lyric pmLyric)
        throws DamagedDocumentException {
        var pmExtend = pmLyric.getExtend();

        if (pmExtend == null) {
            return StoredLyric.Extend.NONE;
        }

        var type = pmExtend.getType();

        if (type == null) {
            throw new DamagedDocumentException("<extend> with no type");
        }

        return SyllabicMapping.forExtendType(type);
    }
}
