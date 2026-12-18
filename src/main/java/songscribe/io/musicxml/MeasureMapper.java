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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.audiveris.proxymusic.AboveBelow;
import org.audiveris.proxymusic.Attributes;
import org.audiveris.proxymusic.Barline;
import org.audiveris.proxymusic.BeamValue;
import org.audiveris.proxymusic.Direction;
import org.audiveris.proxymusic.FormattedTextId;
import org.audiveris.proxymusic.Metronome;
import org.audiveris.proxymusic.MetronomeNote;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.Print;
import org.audiveris.proxymusic.ScorePartwise;
import org.audiveris.proxymusic.StartStop;
import org.audiveris.proxymusic.StartStopDiscontinue;
import org.audiveris.proxymusic.Wedge;
import org.audiveris.proxymusic.WedgeType;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import songscribe.dom.Annotation;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeLines;
import songscribe.dom.ElementInLine;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.LineDraft;
import songscribe.dom.MarkDamage;
import songscribe.dom.MarkEnds;
import songscribe.dom.NotatableValue;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
import songscribe.dom.PendingBeam;
import songscribe.dom.PendingEnding;
import songscribe.dom.PendingHairpin;
import songscribe.dom.PendingMarks;
import songscribe.dom.PendingTie;
import songscribe.dom.PendingTrill;
import songscribe.dom.PendingTuplet;
import songscribe.dom.RecordedChange;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.TupletGrade;
import songscribe.dom.TupletNormalTime;
import songscribe.dom.UserOffset;
import songscribe.io.DocumentValidation;
import songscribe.io.MetronomePrint;
import songscribe.io.ReadAnnotation;
import songscribe.io.ReaderChanges;

/**
 * Maps the first {@code <part>} of an unmarshalled {@code <score-partwise>} onto the
 * {@link Song}'s {@link Line}s: the line split, the running key, the barlines
 * and voltas, the measure-level {@code <direction>}s (hairpins, tempo marks, metric
 * modulations, annotations) and the per-note range spans. Each {@code <note>} itself is
 * mapped by {@link NoteMapper}.
 *
 * <p><b>Where a {@code <key>} lands</b> is decided by the measure it sits in: the measure that
 * opened the current line establishes that line's own {@link Line#setKey key}, and any other
 * measure appends a {@link KeyChangeElement}. A line the file gave no {@code <key>} inherits.
 *
 * <p><b>Two children of {@code <key>} are deliberately not read.</b> {@code <cancel>} is derived
 * by {@code songscribe.dom.Key#accidentalsFrom}, so a document renders under this program's
 * cancellation policy; {@code <mode>} is never read because no SongScribe key has a mode.
 *
 * <p>Three rules are order-sensitive and live in the passes that own them: a hairpin's stop
 * resolves before its start, except when one note both opens and closes one; the first tempo
 * mark of the first measure is the song's own; and a tie may cross a line boundary, while a
 * hairpin and a volta may not.
 *
 * <p><b>Damaged marks.</b> This writer pairs every span mark it emits, so a mark that does not
 * pair is damage. The pass that meets a damaged mark drops it, keeps the notes it sat on, reports
 * it through {@link Song#report} and reads on, so a file damaged in one span still opens and the
 * user sees what was dropped.
 *
 * <p>A {@link Line} is committed to the song only once its elements are complete, so
 * {@code Line.addElement} appends in document order instead of inserting before a valid
 * terminal barline that lands mid-line.
 */
final class MeasureMapper {

    private static final Logger LOG = LoggerFactory.getLogger(MeasureMapper.class);

    // A SongScribe metric modulation always relates exactly two note values
    // (duration equals beat), so the writer emits exactly two <metronome-note>s.
    private static final int METRIC_MODULATION_NOTE_COUNT = 2;

    private record NoteSite(Note pmNote, ElementInLine placed) {

        StaffElement element() {
            return placed.element();
        }

        Line line() {
            return placed.line();
        }
    }

    /**
     * One child of one measure, together with what the structural walk built from it.
     */
    private static final class ChildSite {

        private final int measureIndex;
        private final Object child;

        /** The line current when this child was walked; null before the first line. */
        @Nullable
        private Line line = null;

        /** The last element this child appended, or null when it appended none. */
        @Nullable
        private ElementInLine lastElement = null;

        @Nullable
        private ElementInLine endingHost = null;

        @Nullable
        private StaffElement annotationHost = null;

        /** Non-null exactly when this child is a mapped {@code <note>}. */
        @Nullable
        private NoteSite noteSite = null;

        private boolean mergedIntoLaterBarline = false;

        /** The backward half this forward-left repeat merges with, when there is one. */
        @Nullable
        private ChildSite mergedBackwardHalf = null;

        private ChildSite(int measureIndex, Object child) {
            this.measureIndex = measureIndex;
            this.child = child;
        }
    }

    private record DirectionContent(
        @Nullable AboveBelow placement,
        @Nullable FormattedTextId words,
        @Nullable Metronome metronome
    ) {}

    private record WedgeStart(Hairpin.Kind kind, UserOffset offset) {}

    private sealed interface OpenMark permits OpenHairpin, OpenSlide, OpenBeam, OpenTuplet, OpenTrill {

        NoteSite opener();
    }

    private record OpenHairpin(NoteSite opener, WedgeStart start) implements OpenMark {}

    private record OpenSlide(NoteSite opener) implements OpenMark {}

    private record OpenBeam(NoteSite opener) implements OpenMark {}

    private record OpenTuplet(NoteSite opener, NoteMapper.TupletMarker marker) implements OpenMark {}

    private record OpenTrill(NoteSite opener, UserOffset offset) implements OpenMark {}

    private sealed interface OpenEnding {

        UserOffset offset();

        /**
         * @return the line a damage report names, {@code null} before the first line
         */
        @Nullable
        Line line();
    }

    /**
     * @param line the line the start was met on, {@code null} before the first line
     */
    private record AwaitingNote(UserOffset offset, @Nullable Line line) implements OpenEnding {}

    private record Anchored(ElementInLine anchor, UserOffset offset) implements OpenEnding {

        @Override
        public Line line() {
            return anchor.line();
        }
    }

    /**
     * A mark that awaits the element it binds to.
     *
     * @param line the line the mark was met on, {@code null} before the first line
     */
    private record Unbound<T>(T mark, @Nullable Line line) {}

    private record MovedMark<T>(T mark, UserOffset offset) {}

    private final Song song;

    @Nullable
    private LineDraft currentDraft = null;

    // The measure index at which the current line started, or null before any line has. A <key>
    // in that measure establishes the line's own key; a <key> in any other measure is a mid-line
    // change. No running key is carried: a line the file gave no <key> establishes none, so it
    // inherits, which is what KeyInheritance.settleAfterParsing settles once the walk is over.
    @Nullable
    private Integer lineStartMeasureIndex = null;

    private final ReaderChanges changes = new ReaderChanges();

    // Every tuplet bracket the walk has closed, with no stated ratio when the file states
    // none; carried to the load stages in the PendingMarks — a mapper cannot build a Tuplet,
    // since the beat a stated-less ratio derives from may still change in a later measure while
    // the walk is mid-part.
    private final List<PendingTuplet> pendingTuplets = new ArrayList<>();

    // Every ending the walk paired a number="1" start with a number="2" stop; carried to the load
    // stages in the PendingMarks — a mapper does not build an Ending, since whether the range is
    // well formed is a load stage's question, not the walk's.
    private final List<PendingEnding> pendingEndings = new ArrayList<>();

    // Every hairpin the walk paired a wedge start with a stop; carried to the load stages in the
    // PendingMarks — a mapper does not build a Hairpin, since whether the range is well formed,
    // and whether it merges with another, is a load stage's question, not the walk's.
    private final List<PendingHairpin> pendingHairpins = new ArrayList<>();

    private final List<PendingBeam> pendingBeams = new ArrayList<>();

    private final List<PendingTrill> pendingTrills = new ArrayList<>();

    private final List<PendingTie> pendingTies = new ArrayList<>();

    // The features the document declares; decides which per-note attributes the walk honors.
    private final Set<SupportedFeature> features;

    private MeasureMapper(Song song, Set<SupportedFeature> features) {
        this.song = song;
        this.features = features;
    }

    /**
     * A damaged span mark does not refuse the document: it is dropped and reported through
     * {@link Song#report}. Nor does a {@code <lyric>} whose number names no script: each line
     * that lost one is reported once.
     *
     * @return every tuplet, ending, hairpin, beam, trill and tie the file pairs, unjudged, each on
     *     a line of {@code song}
     */
    static PendingMarks map(ScorePartwise score, Song song, Set<SupportedFeature> features)
        throws SAXException {
        var mapper = new MeasureMapper(song, features);
        var part = ProxyMusicAccess.firstPart(score);

        if (part != null) {
            mapper.mapPart(part);
        }

        mapper.changes.reportTo(song);

        return new PendingMarks(
            mapper.pendingTuplets,
            mapper.pendingEndings,
            mapper.pendingHairpins,
            mapper.pendingBeams,
            mapper.pendingTrills,
            mapper.pendingTies);
    }

    private void mapPart(ScorePartwise.Part part) throws SAXException {
        var sites = flatten(part);
        pairMergedRepeats(sites);
        walk(sites);

        var notes = new ArrayList<NoteSite>();

        for (var site : sites) {
            var noteSite = site.noteSite;

            if (noteSite != null) {
                notes.add(noteSite);
            }
        }

        resolveEndings(sites);
        resolveAnnotations(sites);
        resolveMetronomes(sites);
        resolveHairpins(sites);
        resolveSlides(notes);
        resolveTies(notes);
        resolveBeams(notes);
        resolveTuplets(notes);
        resolveTrills(notes);
    }

    private static List<ChildSite> flatten(ScorePartwise.Part part) {
        var sites = new ArrayList<ChildSite>();
        var measures = part.getMeasure();

        for (var measureIndex = 0; measureIndex < measures.size(); measureIndex++) {
            for (var child : measures.get(measureIndex).getNoteOrBackupOrForward()) {
                sites.add(new ChildSite(measureIndex, child));
            }
        }

        return sites;
    }

    private void walk(List<ChildSite> sites) throws SAXException {
        for (var site : sites) {
            var child = site.child;

            if (child instanceof Print print) {
                if (ProxyMusicAccess.startsNewSystem(print)) {
                    startNewLine(site.measureIndex);
                }
            } else if (child instanceof Attributes attributes) {
                mapAttributes(attributes, site.measureIndex);
            } else if (child instanceof Barline barline) {
                walkBarline(site, barline);
            } else if (child instanceof Note pmNote) {
                walkNote(site, pmNote);
            }

            var draft = currentDraft;

            if (draft != null) {
                site.line = draft.line();
            }
        }

        commitCurrentLine();
    }

    /**
     * The new line establishes no key of its own: keying it to a carried-forward value would
     * stop a later edit to an earlier line's key from reaching it.
     */
    private void startNewLine(int measureIndex) {
        commitCurrentLine();

        currentDraft = new LineDraft(song);
        lineStartMeasureIndex = measureIndex;
    }

    private void commitCurrentLine() {
        if (currentDraft != null) {
            currentDraft.place();
        }
    }

    private void mapAttributes(Attributes attributes, int measureIndex) throws SAXException {
        for (var key : attributes.getKey()) {
            var fifths = ProxyMusicAccess.keyFifths(key);

            if (fifths != null) {
                applyFifths(fifths, key.getRelativeX(), measureIndex);
            }
        }

        // <cancel> is deliberately not read. Which accidentals a key change cancels is derived
        // from the change itself by songscribe.dom.Key.accidentalsFrom, so a document is rendered under
        // this program's cancellation policy rather than under whichever one wrote the file.
        // <mode> is likewise not read: no SongScribe key has a mode, and only files this program
        // wrote get past the provenance gate, so an incoming <mode> is always the "major" this
        // writer emitted.
    }

    /**
     * A {@code <key>} in any measure other than the one that opened the line is a mid-line
     * change, so only the notes <em>after</em> it are re-spelled. A {@code <key>} before any
     * line has started is ignored.
     *
     * @param relativeX {@code null} when the document does not state it
     */
    private void applyFifths(int fifths, @Nullable BigDecimal relativeX, int measureIndex) throws SAXException {
        var draft = currentDraft;

        if (draft == null) {
            return;
        }

        var line = draft.line();

        // Converted, not clamped: clamping would load a document as a song silently in the wrong
        // key, and the count reaches Key.altersPitchClass, which is indexed per note during pitch
        // resolution. Key owns the range; this turns its refusal into a corrupt-document error.
        Key key;

        try {
            key = Key.ofFifths(fifths);
        } catch (IllegalArgumentException e) {
            throw DocumentValidation.corrupt(
                LOG, "Corrupt document: <fifths> out of range: {}, maximum magnitude {}",
                fifths, Key.MAX_ACCIDENTAL_COUNT);
        }

        var startMeasureIndex = lineStartMeasureIndex;

        if (startMeasureIndex != null && startMeasureIndex == measureIndex) {
            line.setKey(key);
            return;
        }

        requireKeyChangePosition(line);
        var keyChange = new KeyChangeElement(key);
        ElementWrite.writeDetached(keyChange, new ElementWrite.SetUserXOffset(MusicXmlUnits.horizontalOffset(relativeX)));
        draft.append(keyChange);
    }

    /**
     * A mid-measure {@code <key>} with no barline before it describes a model this program cannot
     * build, and nothing downstream re-checks the invariant it would violate.
     */
    private static void requireKeyChangePosition(Line line) throws SAXException {
        var elementCount = line.elementCount();

        if (elementCount == 0) {
            throw DocumentValidation.corrupt(
                LOG, "Corrupt document: mid-measure <key> is not preceded by a barline; the line is empty");
        }

        var previousType = line.getElement(elementCount - 1).getType();

        if (!previousType.isBar()) {
            throw DocumentValidation.corrupt(
                LOG,
                "Corrupt document: mid-measure <key> is not preceded by a barline; preceded by {}",
                previousType);
        }
    }

    private static void pairMergedRepeats(List<ChildSite> sites) {
        for (var index = 0; index < sites.size(); index++) {
            var site = sites.get(index);

            if (!(site.child instanceof Barline barline)
                || barlineElementType(barline) != ElementType.REPEAT_RIGHT) {
                continue;
            }

            var partner = repeatLeftPartner(sites, index);

            if (partner != null) {
                site.mergedIntoLaterBarline = true;
                partner.mergedBackwardHalf = site;
            }
        }
    }

    @Nullable
    private static ChildSite repeatLeftPartner(List<ChildSite> sites, int index) {
        for (var scan = index + 1; scan < sites.size(); scan++) {
            var site = sites.get(scan);
            var child = site.child;

            if (child instanceof Barline barline) {
                var isForwardLeft = barlineElementType(barline) == ElementType.REPEAT_LEFT
                    && BarlineStyleMapping.LOCATION_LEFT.equals(ProxyMusicAccess.barlineLocationToken(barline));
                return isForwardLeft ? site : null;
            }

            if (child instanceof Note) {
                return null;
            }

            if (child instanceof Print print && ProxyMusicAccess.startsNewSystem(print)) {
                return null;
            }
        }

        return null;
    }

    private void walkBarline(ChildSite site, Barline barline) throws SAXException {
        if (site.mergedIntoLaterBarline) {
            // The merged element is created at the forward half's position; this half's
            // <ending> marker and the annotation before it are bound to it there.
            return;
        }

        var elementType = barlineElementType(barline);

        if (elementType == null) {
            // Invisible barline (bar-style none or absent), or an unknown style/repeat
            // combination: no element. An invisible LEFT barline can still host a
            // note-anchored volta marker, which carries no stored value.
            return;
        }

        var backwardHalf = site.mergedBackwardHalf;
        var placed = appendToCurrentLine(backwardHalf == null ? elementType : ElementType.REPEAT_LEFT_RIGHT);
        site.lastElement = placed;
        site.endingHost = placed;

        if (backwardHalf == null) {
            site.annotationHost = placed.element();
        } else {
            // Both halves' <ending> markers attach to the merged element, and the
            // ending pass reads them in document order — the backward half's first.
            // The annotation slot belongs to the backward half alone, so a direction
            // sitting between the two halves binds past the merged element instead.
            backwardHalf.endingHost = placed;
            backwardHalf.annotationHost = placed.element();
        }
    }

    /**
     * Returns {@code null} for a barline that contributes none: an invisible barline or a
     * style/repeat combination this reader does not know. A missing {@code <bar-style>} is
     * treated like {@code none}.
     */
    @Nullable
    private static ElementType barlineElementType(Barline barline) {
        var barStyle = ProxyMusicAccess.barStyleToken(barline);

        if (barStyle == null || BarlineStyleMapping.BAR_STYLE_NONE.equals(barStyle)) {
            return null;
        }

        return BarlineStyleMapping.forBarStyle(barStyle, ProxyMusicAccess.repeatDirectionToken(barline));
    }

    private ElementInLine appendToCurrentLine(ElementType elementType) throws SAXException {
        return requireCurrentDraft("barline element").append(elementType.newInstance());
    }

    private LineDraft requireCurrentDraft(String construct) throws SAXException {
        var line = currentDraft;

        if (line == null) {
            throw DocumentValidation.corrupt(
                LOG, "Corrupt document: {} encountered before any line was started", construct);
        }

        return line;
    }

    private void walkNote(ChildSite site, Note pmNote) throws SAXException {
        var draft = requireCurrentDraft("<note>");
        var mapped = NoteMapper.map(pmNote, draft, features);
        var placed = mapped.placed();

        if (mapped.facts().contains(NoteMapper.NoteFact.USED_RETIRED_ACCIDENTAL)) {
            changes.accidentalConverted();
        }

        if (mapped.facts().contains(NoteMapper.NoteFact.DROPPED_LYRIC)) {
            changes.lyricDropped(placed.line());
        }

        site.noteSite = new NoteSite(pmNote, placed);
        site.annotationHost = placed.element();
        site.lastElement = placed;

        var breathMarkXOffsetSs = mapped.breathMarkXOffsetSs();

        if (breathMarkXOffsetSs != null) {
            var breathMark = ElementType.BREATH_MARK.newInstance();
            ElementWrite.writeDetached(breathMark, new ElementWrite.SetUserXOffset(breathMarkXOffsetSs));
            site.lastElement = draft.append(breathMark);
        }
    }

    /**
     * An ending is an intra-line span built on its {@code number="2"} stop. A start that no stop
     * pairs with is a damaged mark, as is a stop that no start pairs with, a pair on two lines,
     * and a pair with no note between its start and its stop.
     */
    private void resolveEndings(List<ChildSite> sites) throws SAXException {
        OpenEnding open = null;
        ElementInLine lastElement = null;

        for (var site : sites) {
            var noteSite = site.noteSite;

            if (noteSite != null && open instanceof AwaitingNote awaiting) {
                open = new Anchored(noteSite.placed(), awaiting.offset());
            }

            if (site.child instanceof Barline barline) {
                var marker = ProxyMusicAccess.endingMarker(barline);

                if (marker != null) {
                    var host = site.endingHost;
                    var type = marker.type();
                    var isStop = type == StartStopDiscontinue.STOP
                        || type == StartStopDiscontinue.DISCONTINUE;

                    if (MusicXmlTags.NUMBER_1.equals(marker.number())
                        && type == StartStopDiscontinue.START) {
                        dropOpenEnding(open);
                        // A note-anchored start (a null host) defers to the next note, which the
                        // invisible barline carrying it always precedes — including across a
                        // line break.
                        var offset = MusicXmlUnits.readOffset(marker.relativeX(), marker.relativeY());
                        open = host != null
                            ? new Anchored(host, offset)
                            : new AwaitingNote(offset, site.line);
                    } else if (MusicXmlTags.NUMBER_2.equals(marker.number()) && isStop) {
                        if (open == null) {
                            dropDamaged(ChangeHeading.ENDINGS_REMOVED, MarkDamage.NO_START, on(site.line));
                        } else {
                            closeEnding(open, host != null ? host : lastElement);
                        }

                        open = null;
                    }

                    // A number="1" stop (the volta-1 split close) and a number="2" start
                    // (the volta-2 open) carry no state: the split is recomputed live
                    // from the element types between anchor and end.
                }
            }

            if (site.lastElement != null) {
                lastElement = site.lastElement;
            }
        }

        dropOpenEnding(open);
    }

    /**
     * @param end {@code null} when no element precedes the stop
     */
    private void closeEnding(OpenEnding open, @Nullable ElementInLine end) {
        if (!(open instanceof Anchored anchored) || end == null) {
            dropDamaged(ChangeHeading.ENDINGS_REMOVED, MarkDamage.UNBOUND, on(open.line()));
            return;
        }

        var ends = endsOnOneLine(ChangeHeading.ENDINGS_REMOVED, anchored.anchor(), end);

        if (ends != null) {
            pendingEndings.add(new PendingEnding(ends, open.offset()));
        }
    }

    /**
     * @param open {@code null} when none is open
     */
    private void dropOpenEnding(@Nullable OpenEnding open) {
        if (open != null) {
            dropDamaged(ChangeHeading.ENDINGS_REMOVED, MarkDamage.NO_END, on(open.line()));
        }
    }

    /**
     * A second annotation arriving before the element it binds to replaces the first.
     */
    private void resolveAnnotations(List<ChildSite> sites) throws SAXException {
        Unbound<ReadAnnotation> pending = null;

        for (var site : sites) {
            if (site.child instanceof Direction direction) {
                var annotation = annotationOf(direction);

                if (annotation != null) {
                    dropPending(ChangeHeading.ANNOTATIONS_REMOVED, MarkDamage.DUPLICATE, pending);
                    pending = new Unbound<>(annotation, site.line);
                }

                continue;
            }

            var host = site.annotationHost;

            if (host != null && pending != null) {
                pending.mark().attachTo(host);
                pending = null;
            }
        }

        dropPending(ChangeHeading.ANNOTATIONS_REMOVED, MarkDamage.UNBOUND, pending);
    }

    /**
     * A direction is an annotation iff it has a {@code placement} attribute; a words-only
     * direction without one is a tempo description.
     *
     * @return {@code null} when it carries none or no text
     */
    @Nullable
    private static ReadAnnotation annotationOf(Direction direction) throws SAXException {
        var content = readDirection(direction);
        var placement = content.placement();
        var words = content.words();

        if (placement == null || words == null) {
            return null;
        }

        // Only what the document actually carried is applied, so an absent halign takes
        // Annotation's own default rather than a second copy of it here.
        var halign = words.getHalign();
        var alignment = halign == null
            ? Annotation.DEFAULT_ALIGNMENT
            : AnnotationXml.fromXml(halign);

        return ReadAnnotation.fromText(words.getValue(), alignment, AnnotationXml.fromXml(placement),
            MusicXmlUnits.readOffset(words.getRelativeX(), words.getRelativeY()));
    }

    private static DirectionContent readDirection(Direction direction) {
        FormattedTextId words = null;
        Metronome metronome = null;

        for (var directionType : direction.getDirectionType()) {
            var directionMetronome = directionType.getMetronome();

            if (directionMetronome != null) {
                metronome = directionMetronome;
            }

            for (var wordsOrSymbol : directionType.getWordsOrSymbol()) {
                if (words == null && wordsOrSymbol instanceof FormattedTextId formatted) {
                    words = formatted;
                }
            }
        }

        return new DirectionContent(direction.getPlacement(), words, metronome);
    }

    @Nullable
    private static String textOf(@Nullable FormattedTextId words) {
        return words == null ? null : words.getValue();
    }

    /**
     * The first tempo mark of the first measure is the score's own tempo, wherever in the measure
     * it sits: it binds to no note. A second tempo or metric modulation arriving before the note
     * replaces the first.
     */
    private void resolveMetronomes(List<ChildSite> sites) throws SAXException {
        if (sites.isEmpty()) {
            return;
        }

        // "The first" measure is taken from document order, not from the number attribute.
        var firstMeasureIndex = sites.getFirst().measureIndex;
        var songTempoTaken = false;
        Unbound<MovedMark<BuiltTempo>> pendingTempo = null;
        Unbound<MovedMark<BeatChange>> pendingBeatChange = null;

        for (var site : sites) {
            if (site.child instanceof Direction direction) {
                var content = readDirection(direction);
                var metronome = content.metronome();

                if (metronome == null) {
                    continue;
                }

                var metronomeNotes = metronome.getMetronomeNote();

                if (!metronomeNotes.isEmpty()) {
                    var beatChange = buildBeatChange(metronomeNotes);

                    if (beatChange == null) {
                        dropDamaged(ChangeHeading.BEAT_CHANGES_REMOVED, MarkDamage.UNREADABLE, on(site.line));
                        continue;
                    }

                    dropPending(ChangeHeading.BEAT_CHANGES_REMOVED, MarkDamage.DUPLICATE, pendingBeatChange);
                    pendingBeatChange = new Unbound<>(movedMark(beatChange, metronome), site.line);
                    continue;
                }

                // A non-annotation direction's <words> is the tempo mark's description.
                var built = buildTempo(metronome, content.placement() == null ? textOf(content.words()) : null);

                if (!songTempoTaken && site.measureIndex == firstMeasureIndex) {
                    songTempoTaken = true;

                    if (built != null) {
                        song.setTempo(built.tempo());

                        if (built.shownHidden()) {
                            changes.songTempoShown();
                        }
                    }
                } else if (built == null) {
                    dropDamaged(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.UNREADABLE, on(site.line));
                } else {
                    dropPending(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.DUPLICATE, pendingTempo);
                    pendingTempo = new Unbound<>(movedMark(built, metronome), site.line);
                }

                continue;
            }

            var noteSite = site.noteSite;

            if (noteSite == null) {
                continue;
            }

            var element = noteSite.element();

            if (pendingTempo != null) {
                var tempoChange = pendingTempo.mark();
                var builtTempo = tempoChange.mark();
                DocumentValidation.attachUnique(
                    LOG, element, new TempoChangeAttachment(builtTempo.tempo()), tempoChange.offset());

                if (builtTempo.shownHidden()) {
                    changes.hiddenTempoShown(noteSite.line());
                }

                pendingTempo = null;
            }

            if (pendingBeatChange != null) {
                var beatChange = pendingBeatChange.mark();
                DocumentValidation.attachUnique(
                    LOG, element, new BeatChangeAttachment(beatChange.mark()), beatChange.offset());
                pendingBeatChange = null;
            }
        }

        dropPending(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.UNBOUND, pendingTempo);
        dropPending(ChangeHeading.BEAT_CHANGES_REMOVED, MarkDamage.UNBOUND, pendingBeatChange);
    }

    private static <T> MovedMark<T> movedMark(T mark, Metronome metronome) throws SAXException {
        return new MovedMark<>(
            mark, MusicXmlUnits.readOffset(metronome.getRelativeX(), metronome.getRelativeY()));
    }

    /**
     * A {@code print-object="no"} metronome with no description states a tempo that draws
     * nothing; it is shown rather than dropped, and the result says so. See
     * {@link MetronomePrint#marking}.
     *
     * @param description {@code null} when the direction carries no words, or carries words that
     *                    belong to an annotation rather than to this tempo
     * @return {@code null} when the element states no speed, no beat unit, or a beat unit this
     *         reader does not know
     */
    @Nullable
    private static BuiltTempo buildTempo(Metronome metronome, @Nullable String description) throws SAXException {
        var beatUnit = metronome.getBeatUnit();
        var perMinute = metronome.getPerMinute();
        var perMinuteValue = perMinute == null ? null : perMinute.getValue();

        if (beatUnit == null || perMinuteValue == null) {
            // Not a complete metronome tempo direction — nothing to build.
            return null;
        }

        var beatUnitDotCount = metronome.getBeatUnitDot().size();
        var duration = BeatUnitMapping.beatUnitFor(beatUnit.trim(), beatUnitDotCount);

        if (duration == null) {
            LOG.warn("Ignoring <metronome> with unrecognised beat-unit '{}' (dots={})", beatUnit, beatUnitDotCount);
            return null;
        }

        var visibleTempo = MusicXmlUnits.parseIntOrThrow(MusicXmlTags.PER_MINUTE, perMinuteValue);

        var beatsPerMinute = BeatsPerMinute.from(visibleTempo);

        if (beatsPerMinute == null) {
            throw DocumentValidation.corrupt(LOG, "Corrupt document: invalid <per-minute>: {}", visibleTempo);
        }

        // print-object="no" hides the mark; the default is shown.
        var print = metronome.getPrintObject() == YesNo.NO ? MetronomePrint.HIDDEN : MetronomePrint.SHOWN;
        var printed = print.marking(description == null ? "" : description);

        return new BuiltTempo(new Tempo(duration, beatsPerMinute, printed.marking()), printed.repaired());
    }

    /**
     * @param shownHidden whether the metronome was hidden with no description, and was shown
     */
    private record BuiltTempo(Tempo tempo, boolean shownHidden) {}

    /**
     * Returns {@code null} when the metronome is unsupported: not exactly two
     * {@code <metronome-note>}s, or an unrecognised note.
     */
    @Nullable
    private static BeatChange buildBeatChange(List<MetronomeNote> metronomeNotes) {
        if (metronomeNotes.size() != METRIC_MODULATION_NOTE_COUNT) {
            LOG.warn("Ignoring <metronome> metric modulation with {} note(s); expected {}",
                metronomeNotes.size(), METRIC_MODULATION_NOTE_COUNT);
            return null;
        }

        var durationNote = metronomeNotes.get(0);
        var beatNote = metronomeNotes.get(1);
        var durationToken = durationNote.getMetronomeType();
        var beatToken = beatNote.getMetronomeType();

        if (durationToken == null || beatToken == null) {
            LOG.warn("Ignoring <metronome> metric modulation with a <metronome-note> missing its <metronome-type>");
            return null;
        }

        var durationDotCount = durationNote.getMetronomeDot().size();
        var beatDotCount = beatNote.getMetronomeDot().size();
        var duration = BeatUnitMapping.beatUnitFor(durationToken.trim(), durationDotCount);
        var beat = BeatUnitMapping.beatUnitFor(beatToken.trim(), beatDotCount);

        if (duration == null || beat == null) {
            LOG.warn("Ignoring <metronome> metric modulation with unrecognised note ('{}' dots={} / '{}' dots={})",
                durationToken, durationDotCount, beatToken, beatDotCount);
            return null;
        }

        return new BeatChange(duration, beat);
    }

    /**
     * Every wedge binds to the next note after it, including across a line break. A hairpin is an
     * intra-line span, so a pair on two lines is a damaged mark, as is a start that no stop pairs
     * with, a stop that no start pairs with, and a wedge that no note follows.
     */
    private void resolveHairpins(List<ChildSite> sites) throws SAXException {
        var pendingWedges = new ArrayList<Unbound<Wedge>>();
        OpenHairpin open = null;

        for (var site : sites) {
            if (site.child instanceof Direction direction) {
                for (var directionType : direction.getDirectionType()) {
                    var wedge = directionType.getWedge();

                    if (wedge != null) {
                        pendingWedges.add(new Unbound<>(wedge, site.line));
                    }
                }

                continue;
            }

            var noteSite = site.noteSite;

            if (noteSite == null || pendingWedges.isEmpty()) {
                continue;
            }

            open = applyWedges(open, noteSite, pendingWedges);
            pendingWedges.clear();
        }

        for (var pending : pendingWedges) {
            dropPending(ChangeHeading.HAIRPINS_REMOVED, MarkDamage.UNBOUND, pending);

            if (pending.mark().getType() == WedgeType.STOP) {
                // The stop's own entry already stands for the hairpin it would have closed.
                open = null;
            }
        }

        dropDangling(ChangeHeading.HAIRPINS_REMOVED, open);
    }

    /**
     * When no hairpin is open, a note's start is applied before its stop, so a note carrying both
     * bounds a single-note hairpin. Otherwise the stop is applied first, so back-to-back
     * hairpins can share a note.
     */
    @Nullable
    private OpenHairpin applyWedges(@Nullable OpenHairpin open, NoteSite noteSite, List<Unbound<Wedge>> wedges)
        throws SAXException {
        OpenHairpin started = null;
        var hasStop = false;

        for (var pending : wedges) {
            var wedge = pending.mark();
            var type = wedge.getType();

            if (type == WedgeType.STOP) {
                hasStop = true;
                continue;
            }

            var kind = type == null ? null : WedgeTypeMapping.wedgeKind(type);

            if (kind == null) {
                continue;
            }

            dropDangling(ChangeHeading.HAIRPINS_REMOVED, started);
            started = new OpenHairpin(noteSite, new WedgeStart(
                kind, MusicXmlUnits.readOffset(wedge.getRelativeX(), wedge.getRelativeY())));
        }

        if (started == null) {
            return closeHairpin(open, noteSite, hasStop);
        }

        if (open == null) {
            return closeHairpin(started, noteSite, hasStop);
        }

        dropDangling(ChangeHeading.HAIRPINS_REMOVED, closeHairpin(open, noteSite, hasStop));
        return started;
    }

    @Nullable
    private OpenHairpin closeHairpin(@Nullable OpenHairpin open, NoteSite noteSite, boolean hasStop) {
        if (!hasStop) {
            return open;
        }

        if (open == null) {
            dropOrphanStop(ChangeHeading.HAIRPINS_REMOVED, noteSite);
        } else {
            buildHairpin(open, noteSite);
        }

        return null;
    }

    /**
     * Builds no {@link Hairpin}: the span load pass judges each record once the song is complete.
     */
    private void buildHairpin(OpenHairpin open, NoteSite end) {
        var ends = endsOnOneLine(ChangeHeading.HAIRPINS_REMOVED, open.opener().placed(), end.placed());

        if (ends != null) {
            var start = open.start();

            pendingHairpins.add(new PendingHairpin(start.kind(), ends, start.offset()));
        }
    }

    // The per-note range-span passes each run over the part's whole note list in document order
    // rather than line by line, which is what lets a tie or a glissando cross a line boundary,
    // and what lets a beam, tuplet or trill pair split across one be seen as one damaged mark.

    private void resolveSlides(List<NoteSite> notes) {
        OpenSlide open = null;

        for (var note : notes) {
            var slideType = NoteMapper.slideType(note.pmNote());

            if (slideType == StartStop.STOP) {
                if (open == null) {
                    dropOrphanStop(ChangeHeading.GLISSANDOS_REMOVED, note);
                    continue;
                }

                var glissando = markedNote(open.opener());

                if (glissando == null || markedNote(note) == null) {
                    dropDamaged(
                        ChangeHeading.GLISSANDOS_REMOVED, MarkDamage.WRONG_ELEMENT,
                        through(open.opener().placed(), note.placed()));
                } else {
                    open.opener().line().write(glissando, new ElementWrite.SetSlide(Slide.GLISSANDO));
                }

                open = null;
            } else if (slideType == StartStop.START) {
                dropDangling(ChangeHeading.GLISSANDOS_REMOVED, open);
                open = new OpenSlide(note);
            }
        }

        dropDangling(ChangeHeading.GLISSANDOS_REMOVED, open);
    }

    private void resolveBeams(List<NoteSite> notes) {
        OpenBeam open = null;

        for (var note : notes) {
            var beamType = NoteMapper.primaryBeamType(note.pmNote());

            if (beamType == BeamValue.BEGIN) {
                dropDangling(ChangeHeading.BEAMS_REMOVED, open);
                open = new OpenBeam(note);
            } else if (beamType == BeamValue.END) {
                if (open == null) {
                    dropOrphanStop(ChangeHeading.BEAMS_REMOVED, note);
                } else {
                    closeBeam(open, note);
                    open = null;
                }
            }
            // BeamValue.CONTINUE keeps the run open — no action.
        }

        dropDangling(ChangeHeading.BEAMS_REMOVED, open);
    }

    private void closeBeam(OpenBeam open, NoteSite end) {
        var ends = endsOnOneLine(ChangeHeading.BEAMS_REMOVED, open.opener().placed(), end.placed());

        if (ends != null) {
            pendingBeams.add(new PendingBeam(ends));
        }
    }

    /**
     * The end is derived, not read from the file.
     */
    private void resolveTies(List<NoteSite> notes) {
        for (var note : notes) {
            if (NoteMapper.startsTie(note.pmNote())) {
                pendingTies.add(new PendingTie(note.placed()));
            }
        }
    }

    /**
     * The reader judges only the pairing and the ratio's form; the tuplet load pass judges the
     * rest once the song is complete.
     *
     * <p>The ratio cannot be read when {@code <actual-notes>} names no {@link TupletGrade}, or
     * when a {@code <normal-type>} comes without a positive {@code <normal-notes>}.
     *
     * <p>{@code <normal-type>} is the trust discriminator. A file that carries it states a
     * complete {@code <time-modification>}, taken at face value. Without it the ratio is unknown,
     * not damaged: the pending tuplet carries none and the tuplet load pass derives it from the
     * beat in effect.
     */
    private void resolveTuplets(List<NoteSite> notes) throws SAXException {
        OpenTuplet open = null;

        for (var note : notes) {
            var marker = NoteMapper.tupletMarker(note.pmNote());

            if (marker.ends().contains(NoteMapper.SpanEnd.START)) {
                dropDangling(ChangeHeading.TUPLETS_REMOVED, open);
                open = new OpenTuplet(note, marker);
            }

            if (!marker.ends().contains(NoteMapper.SpanEnd.STOP)) {
                continue;
            }

            if (open == null) {
                dropOrphanStop(ChangeHeading.TUPLETS_REMOVED, note);
                continue;
            }

            buildTuplet(open, note);
            open = null;
        }

        dropDangling(ChangeHeading.TUPLETS_REMOVED, open);
    }

    private void buildTuplet(OpenTuplet open, NoteSite end) {
        var first = open.opener().placed();
        var last = end.placed();
        var ends = endsOnOneLine(ChangeHeading.TUPLETS_REMOVED, first, last);

        if (ends == null) {
            return;
        }

        var marker = open.marker();
        var noteValue = statedNoteValue(marker);
        TupletNormalTime statedRatio = null;

        if (noteValue != null) {
            var normalNotes = marker.normalNotes();

            // SongScribe writes <normal-notes> beside every <normal-type> that states a ratio, so
            // a stated ratio without a positive count is damaged.
            if (normalNotes <= 0) {
                dropDamaged(ChangeHeading.TUPLETS_REMOVED, MarkDamage.NORMAL_NOTES, through(first, last));
                return;
            }

            statedRatio = new TupletNormalTime(normalNotes, new NotatableValue(noteValue, marker.normalDots()));
        }

        var grade = TupletGrade.from(marker.actualNotes());

        if (grade == null) {
            dropDamaged(ChangeHeading.TUPLETS_REMOVED, MarkDamage.TUPLET_NUMBER, through(first, last));
            return;
        }

        pendingTuplets.add(new PendingTuplet(ends, grade, statedRatio, marker.offset()));
    }

    /**
     * Returns {@code null} when the file states no {@code <normal-type>} or names a token this
     * reader does not know; neither is damage.
     */
    @Nullable
    private static NoteValue statedNoteValue(NoteMapper.TupletMarker marker) {
        var token = marker.normalTypeToken();

        return token == null ? null : NoteTypeMapping.noteValueForTypeToken(token.trim());
    }

    /**
     * Start is processed before stop so a note carrying both builds the single-note trill.
     */
    private void resolveTrills(List<NoteSite> notes) throws SAXException {
        OpenTrill open = null;

        for (var note : notes) {
            var marker = NoteMapper.trillMarker(note.pmNote());

            if (marker.ends().contains(NoteMapper.SpanEnd.START)) {
                dropDangling(ChangeHeading.TRILLS_REMOVED, open);
                open = new OpenTrill(note, marker.offset());
            }

            if (!marker.ends().contains(NoteMapper.SpanEnd.STOP)) {
                continue;
            }

            if (open == null) {
                dropOrphanStop(ChangeHeading.TRILLS_REMOVED, note);
                continue;
            }

            closeTrill(open, note);
            open = null;
        }

        dropDangling(ChangeHeading.TRILLS_REMOVED, open);
    }

    private void closeTrill(OpenTrill open, NoteSite end) {
        var ends = endsOnOneLine(ChangeHeading.TRILLS_REMOVED, open.opener().placed(), end.placed());

        if (ends != null) {
            pendingTrills.add(new PendingTrill(ends, open.offset()));
        }
    }

    /**
     * @return {@code null} when the two are in different lines, which it has then reported as damage
     *     under {@code heading}
     */
    private @Nullable MarkEnds endsOnOneLine(ChangeHeading heading, ElementInLine opener, ElementInLine end) {
        var ends = MarkEnds.of(opener, end);

        if (ends == null) {
            dropDamaged(heading, MarkDamage.LINE_BREAK, through(opener, end));
        }

        return ends;
    }

    /**
     * @param pending {@code null} when no mark awaits its element
     */
    private void dropPending(ChangeHeading heading, MarkDamage damage, @Nullable Unbound<?> pending) {
        if (pending != null) {
            dropDamaged(heading, damage, on(pending.line()));
        }
    }

    /**
     * @param open {@code null} when nothing is open
     */
    private void dropDangling(ChangeHeading heading, @Nullable OpenMark open) {
        if (open != null) {
            dropDamaged(heading, MarkDamage.NO_END, on(open.opener().line()));
        }
    }

    private void dropOrphanStop(ChangeHeading heading, NoteSite stop) {
        dropDamaged(heading, MarkDamage.NO_START, on(stop.line()));
    }

    /**
     * @param where {@code null} when the file puts the mark before its first line
     */
    private void dropDamaged(ChangeHeading heading, MarkDamage damage, @Nullable ChangeLines where) {
        drop(RecordedChange.damagedMark(heading, damage, where));
    }

    private void drop(RecordedChange entry) {
        LOG.warn("Dropping a damaged mark: {}", entry);
        song.report(entry);
    }

    private static ChangeLines through(ElementInLine opener, ElementInLine end) {
        return new ChangeLines(opener.line(), end.line());
    }

    /**
     * @return {@code null} when {@code line} is {@code null}
     */
    private static @Nullable ChangeLines on(@Nullable Line line) {
        return line == null ? null : ChangeLines.on(line);
    }

    /**
     * @return {@code null} when the element is not a {@link NoteElement}, as for a rest
     */
    private static @Nullable NoteElement markedNote(NoteSite note) {
        return note.element() instanceof NoteElement noteElement ? noteElement : null;
    }
}
