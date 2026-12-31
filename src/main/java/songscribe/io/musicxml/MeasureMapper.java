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
 * {@link Song}'s {@link Line}s: the line split, the running key, the barlines and the notes.
 *
 * <p><b>Where a {@code <key>} lands</b> is decided by the measure it sits in: the measure that
 * opened the current line establishes that line's own {@link Line#setKey key}, and any other
 * measure appends a {@link KeyChangeElement}. A line the file gave no {@code <key>} inherits.
 *
 * <p><b>A backward repeat directly followed by a forward repeat</b> is read as one
 * {@link ElementType#REPEAT_LEFT_RIGHT combined repeat sign}. A note or a barline of bar style
 * {@code none} between them keeps them two signs. So does a line break, because a combined sign
 * cannot straddle a line.
 *
 * <p><b>Two children of {@code <key>} are deliberately not read.</b> {@code <cancel>} is derived
 * by {@code songscribe.dom.Key#signatureRunFrom}, so a document renders under this program's
 * cancellation policy; {@code <mode>} is never read because no SongScribe key has a mode.
 */
final class MeasureMapper {

    private static final int FIRST_MEASURE_INDEX = 0;

    /**
     * One child of one measure.
     */
    private record ChildSite(int measureIndex, Object child) {}

    /**
     * The line the walk appends to, and the measure whose {@code <print>} started it.
     */
    private record OpenLine(LineDraft draft, int startMeasureIndex) {}

    private final Song song;
    private final Set<SupportedFeature> features;

    private final ReaderChanges changes = new ReaderChanges();

    @Nullable
    private OpenLine openLine = null;

    /**
     * The combined repeat sign appended at a backward half, until its forward half is walked.
     */
    @Nullable
    private ElementInLine mergedRepeat = null;

    private MeasureMapper(Song song, Set<SupportedFeature> features) {
        this.song = song;
        this.features = features;
    }

    /**
     * @return every tuplet, ending, hairpin, beam, trill and tie the file pairs, unjudged, each on
     *     a line of {@code song}
     */
    static PendingMarks map(ScorePartwise score, Song song, Set<SupportedFeature> features)
        throws DamagedDocumentException {
        var mapper = new MeasureMapper(song, features);
        var dropped = new DroppedMarks(song);
        var pairing = new SpanPairing(dropped);
        var children = mapper.walk(flatten(ProxyMusicAccess.firstPart(score)));
        var directions = new DirectionMarks(song, mapper.changes, dropped);

        // The passes run in the order of the Messages panel: the change report keeps the
        // order its entries were recorded in.
        pairing.pairEndings(children);
        directions.bindAnnotations(children);
        directions.bindMetronomes(children);
        pairing.pairHairpins(children);
        pairing.pairNoteSpans(notesOf(children));

        mapper.changes.reportTo(song);

        return pairing.pendingMarks(features.contains(SupportedFeature.END_LINE)
            ? PendingMarks.LineStartMarks.STATED
            : PendingMarks.LineStartMarks.NOT_STATED);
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

    private static List<NoteSite> notesOf(List<WalkedChild> children) {
        var notes = new ArrayList<NoteSite>();

        for (var child : children) {
            if (child instanceof WalkedChild.NoteChild noteChild) {
                notes.add(noteChild.note());
            }
        }

        return notes;
    }

    private List<WalkedChild> walk(List<ChildSite> sites) throws DamagedDocumentException {
        var walked = new ArrayList<WalkedChild>();

        for (var index = 0; index < sites.size(); index++) {
            var site = sites.get(index);
            var measureIndex = site.measureIndex();

            switch (site.child()) {
                case Print print -> {
                    if (ProxyMusicAccess.startsNewSystem(print)) {
                        startNewLine(measureIndex);
                    }
                }
                case Attributes attributes -> mapAttributes(attributes, measureIndex);
                case Barline barline -> walked.add(walkBarline(sites, index, barline));
                case Note pmNote -> walked.add(walkNote(pmNote));
                case Direction direction -> walked.add(walkDirection(measureIndex, direction));
                default -> {
                }
            }
        }

        commitCurrentLine();

        return walked;
    }

    private WalkedChild walkDirection(int measureIndex, Direction direction) {
        var line = openLine;
        var content = DirectionContent.of(direction);

        return line == null
            ? new WalkedChild.LeadingDirection(content)
            : new WalkedChild.DirectionChild(content, line.draft().line(), measureIndex == FIRST_MEASURE_INDEX);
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

    private void mapAttributes(Attributes attributes, int measureIndex) throws DamagedDocumentException {
        for (var key : attributes.getKey()) {
            applyKey(ProxyMusicAccess.key(key), key.getRelativeX(), measureIndex);
        }
    }

    /**
     * @param relativeX {@code null} when the document does not state it
     */
    private void applyKey(Key key, @Nullable BigDecimal relativeX, int measureIndex) throws DamagedDocumentException {
        var open = requireOpenLine("<key>");
        var line = open.draft().line();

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
    private static void requireKeyChangePosition(Line line) throws DamagedDocumentException {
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

    /**
     * @param index the backward half's index in {@code sites}
     */
    private static boolean forwardHalfFollows(List<ChildSite> sites, int index) throws DamagedDocumentException {
        for (var scan = index + 1; scan < sites.size(); scan++) {
            var child = sites.get(scan).child();

            if (child instanceof Barline barline) {
                return barlineElementType(barline) == ElementType.REPEAT_LEFT
                    && barline.getLocation() == RightLeftMiddle.LEFT;
            }

            if (child instanceof Note) {
                return false;
            }

            if (child instanceof Print print && ProxyMusicAccess.startsNewSystem(print)) {
                return false;
            }
        }

        return false;
    }

    private WalkedChild.BarlineChild walkBarline(List<ChildSite> sites, int index, Barline barline)
        throws DamagedDocumentException {
        var draft = requireOpenLine("<barline>").draft();
        var role = barlineRole(sites, index, barline, draft);

        return new WalkedChild.BarlineChild(barline, draft.line(), role);
    }

    private WalkedChild.BarlineRole barlineRole(List<ChildSite> sites, int index, Barline barline, LineDraft draft)
        throws DamagedDocumentException {
        var merged = mergedRepeat;

        if (merged != null) {
            // forwardHalfFollows accepted the first barline after the backward half, so this
            // barline is the forward half.
            mergedRepeat = null;
            return new WalkedChild.BarlineRole.ForwardHalf(merged);
        }

        var elementType = barlineElementType(barline);

        if (elementType == null) {
            // An invisible barline can still host the volta marker of a note, which binds to the
            // note and not to the barline.
            return new WalkedChild.BarlineRole.Invisible();
        }

        var opensMergedRepeat = elementType == ElementType.REPEAT_RIGHT && forwardHalfFollows(sites, index);
        var element = draft.append((opensMergedRepeat ? ElementType.REPEAT_LEFT_RIGHT : elementType).newInstance());

        if (opensMergedRepeat) {
            mergedRepeat = element;
        }

        return new WalkedChild.BarlineRole.Own(element);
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

    private OpenLine requireOpenLine(String construct) throws DamagedDocumentException {
        var line = openLine;

        if (line == null) {
            throw DocumentValidation.corrupt(
                "{} encountered before any line was started", construct);
        }

        return line;
    }

    private WalkedChild.NoteChild walkNote(Note pmNote) throws DamagedDocumentException {
        var draft = requireOpenLine("<note>").draft();
        var mapped = NoteMapper.map(pmNote, draft, features);
        var placed = mapped.placed();

        if (mapped.facts().contains(NoteMapper.NoteFact.USED_RETIRED_ACCIDENTAL)) {
            changes.accidentalConverted();
        }

        if (mapped.facts().contains(NoteMapper.NoteFact.DROPPED_LYRIC)) {
            changes.lyricDropped(placed.line());
        }

        var breathMarkXOffsetSs = mapped.breathMarkXOffsetSs();

        if (breathMarkXOffsetSs != null) {
            var breathMark = ElementType.BREATH_MARK.newInstance();
            ElementWrite.writeDetached(breathMark, new ElementWrite.SetUserXOffset(breathMarkXOffsetSs));
            draft.append(breathMark);
        }

        return new WalkedChild.NoteChild(new NoteSite(placed, mapped.spans()));
    }
}
