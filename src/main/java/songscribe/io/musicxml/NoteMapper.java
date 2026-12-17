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
import org.audiveris.proxymusic.Tuplet;
import org.audiveris.proxymusic.WavyLine;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.Dottable;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.ElementInLine;
import songscribe.dom.FermataAttachment;
import songscribe.dom.LineDraft;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.StaffElement;
import songscribe.dom.Stem;
import songscribe.dom.UserOffset;
import songscribe.engraving.PitchOutOfRangeException;
import songscribe.io.DocumentValidation;
import songscribe.io.LegacyAccidentals;
import songscribe.io.LyricNumbers;
import songscribe.io.StoredLyric;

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
     * Which bounds of a span a note carries. A note can carry both.
     */
    enum SpanEnd {
        START, STOP
    }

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
        @Nullable Double breathMarkXOffsetSs
    ) {}

    /**
     * @param offset {@link UserOffset#NONE} when the note starts no tuplet
     */
    record TupletMarker(
        Set<SpanEnd> ends,
        UserOffset offset,
        int actualNotes,
        int normalNotes,
        @Nullable String normalTypeToken,
        Dots normalDots
    ) {}

    /**
     * A note carrying both bounds a single-note trill.
     *
     * @param offset {@link UserOffset#NONE} when the note starts no trill
     */
    record TrillMarker(Set<SpanEnd> ends, UserOffset offset) {}

    /**
     * {@code relative-x} is taken as the user's horizontal offset only when {@code features}
     * declares it. A {@code <lyric>} whose number names no script is dropped, not refused, and
     * the result says so.
     */
    static MappedNote map(Note pmNote, LineDraft line, Set<SupportedFeature> features) throws SAXException {
        var typeToken = ProxyMusicAccess.requireNoteTypeToken(pmNote).trim();
        var isRest = ProxyMusicAccess.isRest(pmNote);
        var elementType = NoteTypeMapping.forTypeToken(typeToken, isRest, ProxyMusicAccess.isGrace(pmNote));

        if (elementType == null) {
            throw new MusicXmlReader.InvalidFormatException("Unrecognised <type> token: '" + typeToken + '\'');
        }

        var element = elementType.newInstance();

        // <step> + <octave> are authoritative for pitch (key-independent); <alter>
        // is ignored on read. Rests carry no pitch.
        var pitch = ProxyMusicAccess.pitch(pmNote);
        var facts = EnumSet.noneOf(NoteFact.class);

        if (element instanceof NoteElement note) {
            if (pitch != null) {
                // A pitch beyond the outermost ledger line is valid MusicXML stating something
                // this program cannot represent, not a bug in the mapper, so it is refused here
                // rather than left to the reader's runtime-exception backstop. Its detail is the
                // only thing that reaches the user, and it names only the staff position, which
                // the document never states, so the pitch as the document spells it leads it.
                try {
                    note.setStaffPosition(PitchSpelling.staffPositionFor(pitch.step(), pitch.octave()));
                } catch (PitchOutOfRangeException e) {
                    throw new MusicXmlReader.InvalidFormatException(
                        "<pitch> " + pitch.step() + pitch.octave() + ": " + e.detail());
                }
            }

            if (applyAccidental(pmNote, note)) {
                facts.add(NoteFact.USED_RETIRED_ACCIDENTAL);
            }

            // A present <stem> is a manual override; its absence means auto direction. A grace
            // note's stem is always up, whatever the document says, so it never carries a
            // forced stem: NoteElement.direction() answers UP for it before consulting the stem.
            if (ProxyMusicAccess.hasStem(pmNote) && !note.getType().isGraceNote()) {
                note.setStem(new Stem.Forced(
                    ProxyMusicAccess.stemIsUp(pmNote) ? Direction.UP : Direction.DOWN));
            } else {
                note.setStem(Stem.AUTO);
            }
        }

        if (element instanceof Dottable dottable) {
            dottable.setDots(dotsOf(pmNote.getDot().size(), MusicXmlTags.DOT));
        }

        // A document that does not declare relative-x wrote its layout position there,
        // so taking it as an offset would displace every note by its own X.
        if (features.contains(SupportedFeature.NOTE_RELATIVE_X)) {
            element.setUserXOffsetSs(MusicXmlUnits.horizontalOffsetSs(pmNote.getRelativeX()));
        }

        // Append before adding attachments so each attachment's parent line is wired.
        var placed = line.append(element);

        var notations = readNotations(pmNote);
        applyNotationAttachments(notations, element);

        if (putLyrics(pmNote, element)) {
            facts.add(NoteFact.DROPPED_LYRIC);
        }

        return new MappedNote(placed, facts, notations.breathMarkXOffsetSs());
    }

    /**
     * The accidental state comes from {@code <accidental>} and never from {@code <alter>}.
     */
    private static boolean applyAccidental(Note pmNote, NoteElement element) {
        var accidentalToken = ProxyMusicAccess.accidentalToken(pmNote);

        if (accidentalToken == null) {
            return false;
        }

        var accidental = AccidentalMapping.forToken(accidentalToken);
        var usedLegacyAccidental = false;

        // A token the live map does not know may still be a retired one.
        if (accidental == null) {
            accidental = LegacyAccidentals.forLegacyToken(accidentalToken);
            usedLegacyAccidental = accidental != null;
        }

        if (accidental != null) {
            element.choose(accidental);
        }

        return usedLegacyAccidental;
    }

    private enum MovableMark {
        ACCENT, STACCATO, FERMATA
    }

    private record ReadDynamic(DynamicType type, UserOffset offset) {}

    /**
     * @param markOffsets         a key for each mark that the note has
     * @param breathMarkXOffsetSs {@code null} when the note has no breath mark
     */
    private record NoteNotations(
        Map<MovableMark, UserOffset> markOffsets,
        @Nullable ReadDynamic dynamic,
        boolean hasFall,
        @Nullable Double breathMarkXOffsetSs
    ) {}

    private static NoteNotations readNotations(Note pmNote) throws SAXException {
        var markOffsets = new EnumMap<MovableMark, UserOffset>(MovableMark.class);
        ReadDynamic dynamic = null;
        var hasFall = false;
        Double breathMarkXOffsetSs = null;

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
                        breathMarkXOffsetSs = MusicXmlUnits.horizontalOffsetSs(breathMark.getRelativeX());
                    }

                    if (elementNames(members).contains(MusicXmlTags.FALLOFF)) {
                        hasFall = true;
                    }
                }
                case Fermata fermata -> markOffsets.put(
                    MovableMark.FERMATA,
                    MusicXmlUnits.readOffset(fermata.getRelativeX(), fermata.getRelativeY()));
                case Dynamics dynamics -> {
                    // The child element's name is the dynamic symbol itself
                    // (e.g. <f/>, <mf/>); an unrecognised one is ignored.
                    for (var name : elementNames(dynamics.getPOrPpOrPpp())) {
                        var symbol = DynamicType.fromSymbol(name);

                        if (symbol != null) {
                            dynamic = new ReadDynamic(
                                symbol,
                                MusicXmlUnits.readOffset(dynamics.getRelativeX(), dynamics.getRelativeY()));
                        }
                    }
                }
                default -> {
                    // Span-borne children, slurs, technicals and the rest.
                }
            }
        }

        return new NoteNotations(markOffsets, dynamic, hasFall, breathMarkXOffsetSs);
    }

    /**
     * @return {@code null} when {@code members} holds no articulation of that name
     */
    private static @Nullable UserOffset articulationOffset(List<JAXBElement<?>> members, String name)
            throws SAXException {
        var placement = ProxyMusicAccess.firstJaxbValue(members, name, EmptyPlacement.class);

        return placement == null
            ? null
            : MusicXmlUnits.readOffset(placement.getRelativeX(), placement.getRelativeY());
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

    private static void applyNotationAttachments(NoteNotations notations, StaffElement element)
            throws SAXException {
        var markOffsets = notations.markOffsets();

        // Only a note takes articulations and a fall; a rest's <notations> can carry the
        // fermata and the dynamic below.
        if (element instanceof NoteElement note) {
            putArticulation(note, ArticulationType.ACCENT, markOffsets.get(MovableMark.ACCENT));
            putArticulation(note, ArticulationType.STACCATO, markOffsets.get(MovableMark.STACCATO));

            if (notations.hasFall()) {
                note.setSlide(songscribe.dom.Slide.FALL);
            }
        }

        var fermataOffset = markOffsets.get(MovableMark.FERMATA);

        if (fermataOffset != null) {
            DocumentValidation.attachUnique(LOG, element, new FermataAttachment(), fermataOffset);
        }

        var dynamic = notations.dynamic();

        if (dynamic != null) {
            DocumentValidation.attachUnique(
                LOG, element, new DynamicAttachment(dynamic.type()), dynamic.offset());
        }
    }

    /**
     * @param offset {@code null} when the document gives the note no articulation of that type
     */
    private static void putArticulation(
            NoteElement note, ArticulationType type, @Nullable UserOffset offset) {
        if (offset == null) {
            return;
        }

        var articulation = new Articulation(type);
        articulation.setUserOffset(offset);
        note.putArticulation(articulation);
    }

    /** {@code null} when the note carries none. */
    static @Nullable StartStop slideType(Note pmNote) {
        for (var child : notationChildren(pmNote)) {
            if (child instanceof Slide slide) {
                return slide.getType();
            }
        }

        return null;
    }

    /**
     * {@code null} when the note carries none. Secondary levels and hooks are write-forward, so
     * only the primary beam drives span collapse.
     */
    static @Nullable BeamValue primaryBeamType(Note pmNote) {
        BeamValue beamType = null;

        for (var beam : pmNote.getBeam()) {
            if (beam.getNumber() == 1) {
                beamType = beam.getValue();
            }
        }

        return beamType;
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

    static TupletMarker tupletMarker(Note pmNote) throws SAXException {
        var ends = EnumSet.noneOf(SpanEnd.class);
        var offset = UserOffset.NONE;

        for (var child : notationChildren(pmNote)) {
            if (child instanceof Tuplet tuplet) {
                var type = tuplet.getType();

                if (type == StartStop.START) {
                    ends.add(SpanEnd.START);
                    offset = MusicXmlUnits.readOffset(tuplet.getRelativeX(), tuplet.getRelativeY());
                } else if (type == StartStop.STOP) {
                    ends.add(SpanEnd.STOP);
                }
            }
        }

        var timeModification = pmNote.getTimeModification();

        if (timeModification == null) {
            return new TupletMarker(ends, offset, 0, 0, null, Dots.NONE);
        }

        return new TupletMarker(
            ends,
            offset,
            ProxyMusicAccess.integer(timeModification.getActualNotes(), 0),
            ProxyMusicAccess.integer(timeModification.getNormalNotes(), 0),
            timeModification.getNormalType(),
            dotsOf(timeModification.getNormalDot().size(), MusicXmlTags.NORMAL_DOT)
        );
    }

    /**
     * Valid MusicXML may state any number of dots; the model holds at most two.
     */
    private static Dots dotsOf(int count, String element) throws SAXException {
        try {
            return Dots.of(count);
        } catch (IllegalArgumentException e) {
            throw new MusicXmlReader.InvalidFormatException(
                "<" + element + "> count " + count + " exceeds the two dots SongScribe can represent");
        }
    }

    /**
     * {@code <trill-mark>} is decorative; the wavy-line pair is what bounds the span.
     */
    static TrillMarker trillMarker(Note pmNote) throws SAXException {
        var ends = EnumSet.noneOf(SpanEnd.class);
        var offset = UserOffset.NONE;

        for (var child : notationChildren(pmNote)) {
            if (!(child instanceof Ornaments ornaments)) {
                continue;
            }

            for (var wavyLine : ornamentWavyLines(ornaments)) {
                var type = wavyLine.getType();

                if (type == StartStopContinue.START) {
                    ends.add(SpanEnd.START);
                    offset = MusicXmlUnits.readOffset(wavyLine.getRelativeX(), wavyLine.getRelativeY());
                } else if (type == StartStopContinue.STOP) {
                    ends.add(SpanEnd.STOP);
                }
            }
        }

        return new TrillMarker(ends, offset);
    }

    /**
     * A blank text-bearing syllable is dropped, not the document. A {@code <lyric>} whose number
     * names no script is dropped, whatever it holds, and reported.
     */
    private static boolean putLyrics(Note pmNote, StaffElement element) throws SAXException {
        var droppedLyric = false;

        for (var pmLyric : pmNote.getLyric()) {
            var script = LyricNumbers.toScript(ProxyMusicAccess.lyricNumber(pmLyric));

            if (script == null) {
                droppedLyric = true;
                continue;
            }

            var lyric = mapLyric(pmLyric, script);

            if (lyric != null) {
                element.putLyric(script, lyric);
            }
        }

        return droppedLyric;
    }

    private static @Nullable Lyric mapLyric(org.audiveris.proxymusic.Lyric pmLyric, Script script)
        throws SAXException {
        var syllabicToken = "";
        var text = "";

        // <syllabic> and <text> share one heterogeneous choice list; <extend> is a
        // typed property beside it (XJC collapsed the schema's two occurrences of
        // <extend> into one).
        for (var child : pmLyric.getElisionAndSyllabicAndText()) {
            if (child instanceof Syllabic syllabic) {
                syllabicToken = syllabic.value();
            } else if (child instanceof TextElementData textElement) {
                // Not trimmed: the text is emitted inline with no surrounding
                // whitespace, and a trailing compound marker must survive intact.
                var value = textElement.getValue();
                text = value == null ? "" : value;
            }
        }

        var pmExtend = pmLyric.getExtend();
        var extend = pmExtend == null
            ? StoredLyric.Extend.NONE
            : SyllabicMapping.forExtendType(pmExtend.getType());
        var finalSyllabicToken = syllabicToken;
        var lyric = StoredLyric.toLyric(extend, text, () -> SyllabicMapping.forToken(finalSyllabicToken));

        if (lyric == null) {
            LOG.warn("Dropping blank lyric syllable for script {}", script);
        }

        return lyric;
    }
}
