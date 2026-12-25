/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.layout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Lyric;
import songscribe.dom.StaffElement;

/**
 * Places the syllables of a line, and the hyphens and extenders that connect them.
 * <ul>
 *   <li>A syllable that continues its word ({@link songscribe.dom.SyllableEnd#continuesWord}) opens a
 *       hyphen to the next syllable.</li>
 *   <li>A word that enters the line ({@link EnteringMark#HYPHEN}) draws a hyphen from the notehead of
 *       the first note that can bear a syllable to the next syllable, when that note holds the word's
 *       carrier. When it holds a syllable, one hyphen cell ({@link LyricWidths#hyphenCellWidthSs})
 *       stands in front of that syllable.</li>
 *   <li>A syllable that ends in {@link songscribe.dom.SyllableEnd#MELISMA} opens an extender at the
 *       syllable's end.</li>
 *   <li>A {@link Lyric.Carrier.Kind#MELISMA_END} carrier, on a note or a rest, ends the extender at the
 *       later of two places: {@value LyricWidths#MIN_MELISMA_LENGTH_SS} after its start, or the right
 *       edge of the notehead or rest. This is the minimum-length rule of LilyPond's
 *       {@code LyricExtender}.</li>
 *   <li>A syllable that follows an open extender ends it, and an extender keeps one word space
 *       ({@link LyricWidths#spaceWidthSs}) clear of the syllable after it.</li>
 *   <li>An extender runs through every other element: a {@link Lyric.Carrier.Kind#MELISMA} carrier, a
 *       note with no lyric, a rest, a barline, a breath mark and a key change.</li>
 *   <li>Only a syllable has a lyric box. A carrier has none.</li>
 *   <li>A missing lyric ({@link ElementColumn#isLyricMissing}) has a "?" where a syllable of its
 *       width would stand. It opens no connector, and a connector runs past it to the next
 *       syllable. Only a hyphen with no syllable after it on the line ends at the note, as
 *       {@link #build(List, LyricWidths, LineEdges)} states.</li>
 *   <li>The host of a paired grace note has no lyric box, because the syllable is the grace note's. A
 *       {@link Lyric.Carrier.Kind#MELISMA_END} on it ends the extender as on any note, but the extender
 *       that its own grace note opened is not drawn when the syllable already spans the pair, although
 *       the melisma stays in the song. Any other connector passes through the host.</li>
 * </ul>
 * <p>
 * An extender that runs off the line ends at {@link LineCrossingLimits#exitXSs}. The caller threads
 * {@link Result#markIntoNextLine()} into the next line's {@link LineEdges#enteringMark}, so that line
 * emits a matching leading extender from {@link LineCrossingLimits#entryXSs}, or the hyphen of a word
 * that continues onto it.
 */
public final class LyricLayoutBuilder {

    private final List<ElementColumn> columns;
    private final LyricWidths widths;
    private final LineEdges edges;
    private final Map<StaffElement, LyricBoxLayout> boxes;
    private final Map<StaffElement, LyricBoxLayout> placeholders;
    private final List<LyricConnectorLayout> connectors;
    private @Nullable Extender extender;
    private @Nullable OpenWord openWord;

    private LyricLayoutBuilder(List<ElementColumn> columns, LyricWidths widths, LineEdges edges) {
        this.columns = columns;
        this.widths = widths;
        this.edges = edges;
        boxes = new HashMap<>(columns.size());
        placeholders = new HashMap<>(columns.size());
        connectors = new ArrayList<>(columns.size());
        extender = edges.enteringMark() == EnteringMark.EXTENDER
            ? new OpenExtender(edges.limits().entryXSs(), new LyricConnectorLayout.OnEarlierLine())
            : null;
        openWord = edges.enteringMark() == EnteringMark.HYPHEN ? new EnteringWord() : null;
    }

    /**
     * @param boxes                   the syllable boxes, by the element that carries each
     * @param placeholders            for every column whose lyric is missing, a box of
     *                                {@link LyricFontMetrics#PLACEHOLDER_TEXT} where a syllable of
     *                                its width would stand
     * @param connectors              the hyphens and extenders
     * @param markIntoNextLine        the next line's {@link LineEdges#enteringMark}:
     *                                {@link EnteringMark#EXTENDER} when a melisma runs off the
     *                                line, {@link EnteringMark#HYPHEN} when a word does, and
     *                                {@link EnteringMark#NONE} otherwise. A word runs off the line
     *                                when no note after its last syllable on the line is empty,
     *                                and when it enters a line with no note that can bear a
     *                                syllable. A word left open before an empty note waits for its
     *                                next syllable on this line, so it does not run off
     */
    public record Result(
        Map<StaffElement, LyricBoxLayout> boxes,
        Map<StaffElement, LyricBoxLayout> placeholders,
        List<LyricConnectorLayout> connectors,
        EnteringMark markIntoNextLine
    ) {

        public Result {
            boxes = Map.copyOf(boxes);
            placeholders = Map.copyOf(placeholders);
            connectors = List.copyOf(connectors);
        }
    }

    /**
     * The connector that enters a line through its left edge.
     */
    public enum EnteringMark {
        NONE,
        /** The previous line ended with an active extender that continues on this line. */
        EXTENDER,
        /**
         * A word continues from before the line onto the line's first note that can bear a
         * syllable. When that note holds the word's carrier, the hyphen runs from its notehead to the next
         * syllable; when it holds the word's next syllable, one hyphen cell
         * ({@link LyricWidths#hyphenCellWidthSs}) stands in front of that syllable, whatever the room
         * between the syllable and the staff header.
         */
        HYPHEN
    }

    /**
     * Where the line's lyrics meet the lines on either side.
     *
     * @param enteringMark the connector that enters the line through its left edge
     */
    public record LineEdges(EnteringMark enteringMark, LineCrossingLimits limits) {}

    /**
     * Builds lyric boxes and connectors for a single line.
     * <p>
     * Only the script that {@code columns} were built for is laid out. A song's other scripts are
     * the same lyrics in other languages, held in the document but never shown alongside the one
     * the user picked, so they produce no boxes, no connectors and no second row to make space for.
     * <p>
     * A hyphen that reaches no syllable on the line ends in one of two ways. When an empty note
     * after it on the line waits for the word's next syllable, it is a
     * {@link LyricConnectorLayout.Kind#DANGLING_HYPHEN} that ends at the left edge of that note.
     * Otherwise the word continues onto the next line, and the hyphen is a
     * {@link LyricConnectorLayout.Kind#HYPHEN} that ends at {@link LineCrossingLimits#exitXSs}, word
     * carriers on the line included.
     *
     * @param columns per-element columns in line order (X positions already finalized)
     * @return the boxes and connectors for that script, and the mark that enters the next line
     */
    public static Result build(
        List<ElementColumn> columns,
        LyricWidths widths,
        LineEdges edges) {

        return new LyricLayoutBuilder(columns, widths, edges).build();
    }

    private Result build() {
        for (var columnIndex = 0; columnIndex < columns.size(); columnIndex++) {
            placeColumn(columnIndex);
        }

        var markIntoNextLine = endLine();

        return new Result(boxes, placeholders, connectors, markIntoNextLine);
    }

    private void placeColumn(int columnIndex) {
        var column = columns.get(columnIndex);
        var slot = column.lyricSlot();

        if (LyricPlace.endingAt(columns, columnIndex).isPair()) {
            if (slot instanceof ElementColumn.CarriedLyric carried) {
                passCarrier(carried, column);
            }

            return;
        }

        var hyphenEntersHere = takeEnteringHyphen(columnIndex);
        var place = LyricPlace.startingAt(columns, columnIndex);

        switch (slot) {
            case ElementColumn.MeasuredSyllable measured ->
                placeSyllable(columnIndex, measured, place, hyphenEntersHere);
            case ElementColumn.MissingLyric missing -> placeholders.put(
                column.getElement(),
                new LyricBoxLayout(place.textLeftXSs(), missing.widthSs(), LyricFontMetrics.PLACEHOLDER_TEXT));
            case ElementColumn.CarriedLyric carried -> passCarrier(carried, column);
            case ElementColumn.NoLyric _ -> {}
        }
    }

    private void placeSyllable(
        int columnIndex,
        ElementColumn.MeasuredSyllable measured,
        LyricPlace place,
        boolean hyphenEntersHere
    ) {
        var syllable = measured.syllable();
        var widthSs = measured.widthSs();
        var boxXSs = place.textLeftXSs();
        var box = new LyricBoxLayout(boxXSs, widthSs, syllable.text().value());
        boxes.put(columns.get(columnIndex).getElement(), box);

        if (hyphenEntersHere) {
            var cellStartXSs = boxXSs - widths.hyphenCellWidthSs();
            openWord = PendingHyphen.entering(cellStartXSs, columnIndex);
        }

        if (openWord instanceof PendingHyphen hyphen) {
            connectors.add(hyphen.endingAt(boxXSs, LyricConnectorLayout.Kind.HYPHEN));
        }

        closeExtenderAtSyllable(boxXSs);

        var syllableEndXSs = boxXSs + widthSs;
        openWord = syllable.end().continuesWord() ? PendingHyphen.after(syllableEndXSs, columnIndex) : null;

        if (place.opensExtender()) {
            extender = new OpenExtender(syllableEndXSs, new LyricConnectorLayout.OnThisLine(columnIndex));
        }
    }

    /**
     * @return whether the hyphen of a word that enters the line reaches the word's first note on the
     *     line at this column
     */
    private boolean takeEnteringHyphen(int columnIndex) {
        if (!(openWord instanceof EnteringWord) || !columnCanBearSyllable(columnIndex)) {
            return false;
        }

        var column = columns.get(columnIndex);
        openWord = column.lyricSlot() instanceof ElementColumn.CarriedLyric
            ? PendingHyphen.entering(column.getNoteheadLeftEdgeXSs(), columnIndex)
            : null;

        return true;
    }

    /** @return the mark that enters the next line */
    private EnteringMark endLine() {
        var melismaRunsOffLine = extender instanceof OpenExtender;

        switch (extender) {
            case OpenExtender open -> addExtender(open, edges.limits().exitXSs());
            case EndedExtender ended -> addExtender(ended, ended.endXSs());
            case null -> {}
        }

        var wordRunsOffLine = switch (openWord) {
            // A hyphen that entered a line with no note that can bear a syllable passes on unchanged.
            case EnteringWord _ -> true;
            case PendingHyphen hyphen -> endHyphen(hyphen);
            case null -> false;
        };

        if (melismaRunsOffLine) {
            return EnteringMark.EXTENDER;
        }

        return wordRunsOffLine ? EnteringMark.HYPHEN : EnteringMark.NONE;
    }

    /** @return whether the word of the hyphen runs off the line */
    private boolean endHyphen(PendingHyphen hyphen) {
        var emptySlot = emptySlotAfter(hyphen.columnIndex());

        if (emptySlot != null) {
            connectors.add(hyphen.endingAt(
                emptySlot.getLeftEdgeXSs(), LyricConnectorLayout.Kind.DANGLING_HYPHEN));

            return false;
        }

        connectors.add(hyphen.endingAt(edges.limits().exitXSs(), LyricConnectorLayout.Kind.HYPHEN));

        return true;
    }

    /** An extender ends at a {@link Lyric.Carrier.Kind#MELISMA_END} and runs past any other carrier. */
    private void passCarrier(ElementColumn.CarriedLyric carried, ElementColumn column) {
        if (carried.carrier().kind() != Lyric.Carrier.Kind.MELISMA_END
            || !(extender instanceof OpenExtender open)) {
            return;
        }

        // The notehead's edge and not the column's, so that a stem, a flag or an augmentation
        // dot never shifts where the extender ends.
        var minimumEndXSs = open.startXSs() + LyricWidths.MIN_MELISMA_LENGTH_SS;
        extender = new EndedExtender(
            open.startXSs(),
            Math.max(minimumEndXSs, column.getNoteheadRightEdgeXSs()),
            open.anchor());
    }

    private void closeExtenderAtSyllable(double boxLeftXSs) {
        if (extender == null) {
            return;
        }

        var endXSs = switch (extender) {
            case OpenExtender _ -> boxLeftXSs;
            case EndedExtender ended -> ended.endXSs();
        };

        if (boxLeftXSs > extender.startXSs()) {
            // Always the lyric space width: a melisma is sung on a single (non-hyphenated) syllable,
            // so the gap before the following word is a word space, never a hyphen cell.
            endXSs = Math.min(endXSs, boxLeftXSs - widths.spaceWidthSs());
        }

        addExtender(extender, endXSs);
    }

    private void addExtender(Extender closed, double endXSs) {
        connectors.add(LyricConnectorLayout.between(
            closed.startXSs(),
            endXSs,
            LyricConnectorLayout.Kind.EXTENDER,
            closed.anchor()));
        extender = null;
    }

    private boolean columnCanBearSyllable(int index) {
        var predecessor = index >= 1 ? columns.get(index - 1).getElement() : null;
        return columns.get(index).getElement().canBearSyllable(predecessor);
    }

    /**
     * @return the note that waits for the next syllable of a word left open on this line, or
     *     {@code null} when the word runs off the line
     */
    private @Nullable ElementColumn emptySlotAfter(int columnIndex) {
        for (var i = columnIndex + 1; i < columns.size(); i++) {
            var column = columns.get(i);

            if (column.getLyric() == null && columnCanBearSyllable(i)) {
                return column;
            }
        }

        return null;
    }

    /** The one extender since the last syllable. */
    private sealed interface Extender {
        double startXSs();

        LyricConnectorLayout.AnchorSyllable anchor();
    }

    private record OpenExtender(double startXSs, LyricConnectorLayout.AnchorSyllable anchor) implements Extender {}

    private record EndedExtender(double startXSs, double endXSs, LyricConnectorLayout.AnchorSyllable anchor)
        implements Extender {}

    /** A word that has not reached its next syllable. */
    private sealed interface OpenWord {}

    /** A word that entered the line and has not reached a note that can bear a syllable. */
    private record EnteringWord() implements OpenWord {}

    /** @param columnIndex the column that the hyphen starts from */
    private record PendingHyphen(double startXSs, int columnIndex, LyricConnectorLayout.AnchorSyllable anchor)
        implements OpenWord {

        static PendingHyphen after(double syllableEndXSs, int columnIndex) {
            return new PendingHyphen(
                syllableEndXSs, columnIndex, new LyricConnectorLayout.OnThisLine(columnIndex));
        }

        static PendingHyphen entering(double startXSs, int columnIndex) {
            return new PendingHyphen(startXSs, columnIndex, new LyricConnectorLayout.OnEarlierLine());
        }

        LyricConnectorLayout endingAt(double endXSs, LyricConnectorLayout.Kind kind) {
            return LyricConnectorLayout.between(startXSs, endXSs, kind, anchor);
        }
    }
}
