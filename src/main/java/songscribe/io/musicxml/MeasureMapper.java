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

import org.audiveris.proxymusic.Attributes;
import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.Barline;
import org.audiveris.proxymusic.Direction;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.Print;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.audiveris.proxymusic.ScorePartwise;
import org.jspecify.annotations.Nullable;
import org.xml.sax.SAXException;

import songscribe.dom.ElementInLine;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.LineDraft;
import songscribe.dom.PendingMarks;
import songscribe.dom.Song;
import songscribe.io.DamagedDocumentException;
import songscribe.io.DocumentValidation;
import songscribe.io.ReaderChanges;

/**
 * Maps the first {@code <part>} of an unmarshalled {@code <score-partwise>} onto the
 * {@link Song}'s {@link Line}s: the line split, the running key, the barlines and the notes. Each
 * {@code <note>} itself is mapped by {@link NoteMapper}; the marks a {@code <direction>} states are
 * bound by {@link DirectionMarks}, and the spans are paired by {@link SpanPairing}.
 *
 * <p><b>Where a {@code <key>} lands</b> is decided by the measure it sits in: the measure that
 * opened the current line establishes that line's own {@link Line#setKey key}, and any other
 * measure appends a {@link KeyChangeElement}. A line the file gave no {@code <key>} inherits.
 *
 * <p><b>Two children of {@code <key>} are deliberately not read.</b> {@code <cancel>} is derived
 * by {@code songscribe.dom.Key#accidentalsFrom}, so a document renders under this program's
 * cancellation policy; {@code <mode>} is never read because no SongScribe key has a mode.
 *
 * <p>A {@link Line} is committed to the song only once its elements are complete, so
 * {@code Line.addElement} appends in document order instead of inserting before a valid
 * terminal barline that lands mid-line.
 */
final class MeasureMapper {

    /**
     * One child of one measure, with what the walk must know of it before it is walked.
     */
    private static final class ChildSite {

        private final int measureIndex;
        private final Object child;

        private boolean mergedIntoLaterBarline = false;

        /** The index of the backward half this forward-left repeat merges with, when there is one. */
        @Nullable
        private Integer mergedBackwardHalfIndex = null;

        private ChildSite(int measureIndex, Object child) {
            this.measureIndex = measureIndex;
            this.child = child;
        }
    }

    /**
     * The line the walk appends to. A {@code <key>} in the measure that started it establishes
     * the line's own key; a {@code <key>} in any other measure is a mid-line change. No running key
     * is carried: a line the file gave no {@code <key>} establishes none, so it inherits, which is
     * what {@code KeyInheritance.settleAfterParsing} settles once the walk is over.
     */
    private record OpenLine(LineDraft draft, int startMeasureIndex) {}

    private final Song song;

    // The features the document declares; decides which per-note attributes the walk honors.
    private final Set<SupportedFeature> features;

    private final ReaderChanges changes = new ReaderChanges();

    @Nullable
    private OpenLine openLine = null;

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
        var dropped = new DroppedMarks(song);
        var pairing = new SpanPairing(dropped);
        var part = ProxyMusicAccess.firstPart(score);

        if (part != null) {
            var children = mapper.walk(flatten(part));
            var directions = new DirectionMarks(song, mapper.changes, dropped);

            // The passes run in the order of the Messages panel: the change report keeps the
            // order its entries were recorded in.
            pairing.pairEndings(children);
            directions.bindAnnotations(children);
            directions.bindMetronomes(children);
            pairing.pairHairpins(children);
            pairing.pairNoteSpans(notesOf(children));
        }

        mapper.changes.reportTo(song);

        return pairing.pendingMarks();
    }

    private static List<ChildSite> flatten(ScorePartwise.Part part) throws DamagedDocumentException {
        var sites = new ArrayList<ChildSite>();
        var measures = part.getMeasure();

        for (var measureIndex = 0; measureIndex < measures.size(); measureIndex++) {
            for (var child : measures.get(measureIndex).getNoteOrBackupOrForward()) {
                sites.add(new ChildSite(measureIndex, child));
            }
        }

        pairMergedRepeats(sites);

        return sites;
    }

    private static List<NoteSite> notesOf(List<WalkedChild> children) {
        var notes = new ArrayList<NoteSite>();

        for (var child : children) {
            if (child instanceof WalkedChild.NoteChild noteChild) {
                notes.add(noteChild.note());
            }
        }

        return notes;
    }

    private List<WalkedChild> walk(List<ChildSite> sites) throws SAXException {
        var walked = new ArrayList<WalkedChild>(sites.size());

        for (var site : sites) {
            var measureIndex = site.measureIndex;

            WalkedChild child = switch (site.child) {
                case Print print -> {
                    if (ProxyMusicAccess.startsNewSystem(print)) {
                        startNewLine(measureIndex);
                    }

                    yield new WalkedChild.OtherChild(measureIndex, currentLine());
                }
                case Attributes attributes -> {
                    mapAttributes(attributes, measureIndex);
                    yield new WalkedChild.OtherChild(measureIndex, currentLine());
                }
                case Barline barline -> walkBarline(site, barline, walked);
                case Note pmNote -> walkNote(measureIndex, pmNote);
                case Direction direction -> new WalkedChild.DirectionChild(measureIndex, direction, currentLine());
                default -> new WalkedChild.OtherChild(measureIndex, currentLine());
            };

            walked.add(child);
        }

        commitCurrentLine();

        return walked;
    }

    /**
     * @return {@code null} before the first line
     */
    private @Nullable Line currentLine() {
        var line = openLine;

        return line == null ? null : line.draft().line();
    }

    /**
     * The new line establishes no key of its own: keying it to a carried-forward value would
     * stop a later edit to an earlier line's key from reaching it.
     */
    private void startNewLine(int measureIndex) {
        commitCurrentLine();

        openLine = new OpenLine(new LineDraft(song), measureIndex);
    }

    private void commitCurrentLine() {
        var line = openLine;

        if (line != null) {
            line.draft().place();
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
        var open = openLine;

        if (open == null) {
            return;
        }

        var line = open.draft().line();

        // Converted, not clamped: clamping would load a document as a song silently in the wrong
        // key, and the count reaches Key.altersPitchClass, which is indexed per note during pitch
        // resolution. Key owns the range; this turns its refusal into a corrupt-document error.
        Key key;

        try {
            key = Key.ofFifths(fifths);
        } catch (IllegalArgumentException e) {
            throw DocumentValidation.corrupt(
                "<fifths> out of range: {}, maximum magnitude {}",
                fifths, Key.MAX_ACCIDENTAL_COUNT);
        }

        if (open.startMeasureIndex() == measureIndex) {
            line.setKey(key);
            return;
        }

        requireKeyChangePosition(line);
        var keyChange = new KeyChangeElement(key);
        ElementWrite.writeDetached(keyChange, new ElementWrite.SetUserXOffset(MusicXmlUnits.horizontalOffset(relativeX)));
        open.draft().append(keyChange);
    }

    /**
     * A mid-measure {@code <key>} with no barline before it describes a model this program cannot
     * build, and nothing downstream re-checks the invariant it would violate.
     */
    private static void requireKeyChangePosition(Line line) throws SAXException {
        var elementCount = line.elementCount();

        if (elementCount == 0) {
            throw DocumentValidation.corrupt(
                "mid-measure <key> is not preceded by a barline; the line is empty");
        }

        var previousType = line.getElement(elementCount - 1).getType();

        if (!previousType.isBar()) {
            throw DocumentValidation.corrupt(
                "mid-measure <key> is not preceded by a barline; preceded by {}",
                previousType);
        }
    }

    private static void pairMergedRepeats(List<ChildSite> sites) throws DamagedDocumentException {
        for (var index = 0; index < sites.size(); index++) {
            var site = sites.get(index);

            if (!(site.child instanceof Barline barline)
                || barlineElementType(barline) != ElementType.REPEAT_RIGHT) {
                continue;
            }

            var partner = repeatLeftPartner(sites, index);

            if (partner != null) {
                site.mergedIntoLaterBarline = true;
                partner.mergedBackwardHalfIndex = index;
            }
        }
    }

    @Nullable
    private static ChildSite repeatLeftPartner(List<ChildSite> sites, int index) throws DamagedDocumentException {
        for (var scan = index + 1; scan < sites.size(); scan++) {
            var site = sites.get(scan);
            var child = site.child;

            if (child instanceof Barline barline) {
                var isForwardLeft = barlineElementType(barline) == ElementType.REPEAT_LEFT
                    && barline.getLocation() == RightLeftMiddle.LEFT;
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

    /**
     * @param walked the children walked before this one; the backward half this barline merges
     *     with, if any, is replaced there
     */
    private WalkedChild.BarlineChild walkBarline(ChildSite site, Barline barline, List<WalkedChild> walked)
        throws SAXException {
        var invisible = new WalkedChild.BarlineChild(
            site.measureIndex, barline, currentLine(), new WalkedChild.BarlineRole.Invisible());

        if (site.mergedIntoLaterBarline) {
            // The merged element is created at the forward half's position, which binds this half.
            return invisible;
        }

        var elementType = barlineElementType(barline);

        if (elementType == null) {
            // Invisible barline (bar-style none or absent), or an unknown style/repeat
            // combination: no element. An invisible LEFT barline can still host a
            // note-anchored volta marker, which carries no stored value.
            return invisible;
        }

        var backwardHalfIndex = site.mergedBackwardHalfIndex;

        if (backwardHalfIndex == null) {
            return invisible.withRole(new WalkedChild.BarlineRole.Own(appendToCurrentLine(elementType)));
        }

        var merged = appendToCurrentLine(ElementType.REPEAT_LEFT_RIGHT);

        // pairMergedRepeats pairs a forward half only with an earlier barline, which the walk has
        // already given a BarlineChild.
        if (walked.get(backwardHalfIndex) instanceof WalkedChild.BarlineChild backwardHalf) {
            walked.set(backwardHalfIndex, backwardHalf.withRole(new WalkedChild.BarlineRole.BackwardHalf(merged)));
        }

        return invisible.withRole(new WalkedChild.BarlineRole.ForwardHalf(merged));
    }

    /**
     * Returns {@code null} for an invisible barline, which contributes no element.
     */
    @Nullable
    private static ElementType barlineElementType(Barline barline) throws DamagedDocumentException {
        var barStyle = ProxyMusicAccess.barStyle(barline);

        if (barStyle == BarStyle.NONE) {
            return null;
        }

        return BarlineStyleMapping.fromMusicXml(barStyle, ProxyMusicAccess.repeatDirection(barline));
    }

    private ElementInLine appendToCurrentLine(ElementType elementType) throws SAXException {
        return requireCurrentDraft("barline element").append(elementType.newInstance());
    }

    private LineDraft requireCurrentDraft(String construct) throws SAXException {
        var line = openLine;

        if (line == null) {
            throw DocumentValidation.corrupt(
                "{} encountered before any line was started", construct);
        }

        return line.draft();
    }

    private WalkedChild.NoteChild walkNote(int measureIndex, Note pmNote) throws SAXException {
        var draft = requireCurrentDraft("<note>");
        var mapped = NoteMapper.map(pmNote, draft, features);
        var placed = mapped.placed();

        if (mapped.facts().contains(NoteMapper.NoteFact.USED_RETIRED_ACCIDENTAL)) {
            changes.accidentalConverted();
        }

        if (mapped.facts().contains(NoteMapper.NoteFact.DROPPED_LYRIC)) {
            changes.lyricDropped(placed.line());
        }

        var note = new NoteSite(pmNote, placed);
        var breathMarkXOffsetSs = mapped.breathMarkXOffsetSs();

        if (breathMarkXOffsetSs == null) {
            return new WalkedChild.NoteChild(measureIndex, note, placed);
        }

        var breathMark = ElementType.BREATH_MARK.newInstance();
        ElementWrite.writeDetached(breathMark, new ElementWrite.SetUserXOffset(breathMarkXOffsetSs));

        return new WalkedChild.NoteChild(measureIndex, note, draft.append(breathMark));
    }
}
