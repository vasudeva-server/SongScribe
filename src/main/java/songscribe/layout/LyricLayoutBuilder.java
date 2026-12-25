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
 * Places the syllables of a line, and the hyphens and extenders that connect them. A word or a
 * melisma can cross a line break, so the lines of a song are laid out in order, each with the
 * {@link Result#markIntoNextLine} of the line before as its {@link LineEdges#enteringMark}.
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
     * @param boxes            the syllable boxes, by the element that carries each
     * @param placeholders     the boxes of the "?" of each missing lyric, by element
     * @param markIntoNextLine the next line's {@link LineEdges#enteringMark}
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
        /** A melisma continues from the line before. */
        EXTENDER,
        /** A word continues from the line before. */
        HYPHEN
    }

    /**
     * Where the line's lyrics meet the lines on either side.
     *
     * @param enteringMark the connector that enters the line through its left edge
     */
    public record LineEdges(EnteringMark enteringMark, LineCrossingLimits limits) {}

    /**
     * Only the script that {@code columns} were built for is laid out. A song's other scripts are
     * the same lyrics in other languages, held in the document but never shown alongside the one
     * the user picked, so they produce no boxes, no connectors and no second row to make space for.
     * <p>
     * <b>Boxes.</b> Only a syllable has a box; a carrier has none. A syllable is centered under its
     * notehead, and the syllable of a paired grace note is placed as
     * {@link LyricPlace.GraceSyllable#leftOffsetSs} states. The host of the pair has no box, because
     * the syllable is the grace note's. A missing lyric ({@link ElementColumn#isLyricMissing}) has a
     * box of {@link LyricFontMetrics#PLACEHOLDER_TEXT} where a syllable of its width would stand. It
     * opens no connector, and a connector runs past it to the next syllable.
     * <p>
     * <b>Hyphens.</b> A syllable that continues its word
     * ({@link songscribe.dom.SyllableEnd#continuesWord}) opens a hyphen, which ends at the next
     * syllable on the line. A hyphen that reaches no syllable on the line ends in one of two ways.
     * When a note after it that can bear a syllable holds no lyric, it is a
     * {@link LyricConnectorLayout.Kind#DANGLING_HYPHEN} that ends at the left edge of the first such
     * note. Otherwise the word runs off the line, and the hyphen is a
     * {@link LyricConnectorLayout.Kind#HYPHEN} that ends at {@link LineCrossingLimits#exitXSs}.
     * <p>
     * A word that enters the line draws a hyphen from the notehead of the first note that can bear a
     * syllable to the next syllable, when that note holds the word's carrier. When that note holds a
     * syllable, one hyphen cell ({@link LyricWidths#hyphenCellWidthSs}) stands in front of that
     * syllable, whatever the room between the syllable and the staff header. When that note holds no
     * lyric, no hyphen of that word is drawn on the line, and the word does not run off it. On a line
     * with no note that can bear a syllable, the word runs off the line.
     * <p>
     * <b>Extenders.</b> A syllable that ends in {@link songscribe.dom.SyllableEnd#MELISMA} opens an
     * extender at the syllable's end, and a melisma that enters the line opens one at
     * {@link LineCrossingLimits#entryXSs}. A {@link Lyric.Carrier.Kind#MELISMA_END} carrier, on a
     * note or a rest, ends it at the later of two places:
     * {@value LyricWidths#MIN_MELISMA_LENGTH_SS} after its start, or the right edge of the notehead
     * or rest. The next syllable also ends it, and it stops one word space
     * ({@link LyricWidths#spaceWidthSs}) short of that syllable. It runs through every column that
     * holds neither. An extender that nothing ends runs off the line, and ends at
     * {@link LineCrossingLimits#exitXSs}. The extender of a melisma that enters the line is always
     * drawn: when it would be shorter than {@value LyricWidths#MIN_MELISMA_LENGTH_SS}, it starts left
     * of {@link LineCrossingLimits#entryXSs}, in the staff header, so that it has that length.
     * <p>
     * A paired grace note whose syllable is at least as wide as the pair draws no extender to its
     * host, although the melisma stays in the song. Any other connector passes through a host.
     *
     * @param columns the line's columns in line order, at their spaced X positions
     * @return the mark into the next line is {@link EnteringMark#EXTENDER} when a melisma runs off
     *         the line, otherwise {@link EnteringMark#HYPHEN} when a word does, and otherwise
     *         {@link EnteringMark#NONE}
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

        var place = LyricPlace.startingAt(columns, columnIndex);

        switch (slot) {
            case ElementColumn.MeasuredSyllable measured -> placeSyllable(columnIndex, measured, place);
            case ElementColumn.MissingLyric missing -> {
                placeholders.put(
                    column.getElement(),
                    new LyricBoxLayout(place.textLeftXSs(), missing.widthSs(), LyricFontMetrics.PLACEHOLDER_TEXT));
                passEmptyNote(columnIndex);
            }
            case ElementColumn.CarriedLyric carried -> {
                openEnteringHyphenAtCarrier(columnIndex);
                passCarrier(carried, column);
            }
            case ElementColumn.NoLyric _ -> passEmptyNote(columnIndex);
        }
    }

    private void placeSyllable(int columnIndex, ElementColumn.MeasuredSyllable measured, LyricPlace place) {
        var syllable = measured.syllable();
        var widthSs = measured.widthSs();
        var boxXSs = place.textLeftXSs();
        var box = new LyricBoxLayout(boxXSs, widthSs, syllable.text().value());
        boxes.put(columns.get(columnIndex).getElement(), box);

        var hyphenIntoSyllable = switch (openWord) {
            case EnteringWord _ -> PendingHyphen.entering(boxXSs - widths.hyphenCellWidthSs(), columnIndex);
            case PendingHyphen pending -> pending;
            case null -> null;
        };

        if (hyphenIntoSyllable != null) {
            connectors.add(hyphenIntoSyllable.endingAt(boxXSs, LyricConnectorLayout.Kind.HYPHEN));
        }

        closeExtenderAtSyllable(boxXSs);

        var syllableEndXSs = boxXSs + widthSs;
        openWord = syllable.end().continuesWord() ? PendingHyphen.after(syllableEndXSs, columnIndex) : null;

        if (place.opensExtender()) {
            extender = new OpenExtender(syllableEndXSs, new LyricConnectorLayout.OnThisLine(columnIndex));
        }
    }

    private void openEnteringHyphenAtCarrier(int columnIndex) {
        if (enteringWordReachesFirstNote(columnIndex)) {
            openWord = PendingHyphen.entering(columns.get(columnIndex).getNoteheadLeftEdgeXSs(), columnIndex);
        }
    }

    private void passEmptyNote(int columnIndex) {
        if (enteringWordReachesFirstNote(columnIndex)) {
            openWord = null;
        }
    }

    private boolean enteringWordReachesFirstNote(int columnIndex) {
        return openWord instanceof EnteringWord && columnCanBearSyllable(columnIndex);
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

        // Always the lyric space width: a melisma is sung on a single (non-hyphenated) syllable,
        // so the gap before the following word is a word space, never a hyphen cell.
        var limitXSs = boxLeftXSs - widths.spaceWidthSs();
        var endXSs = switch (extender) {
            case OpenExtender _ -> limitXSs;
            case EndedExtender ended -> Math.min(ended.endXSs(), limitXSs);
        };

        addExtender(extender, endXSs);
        extender = null;
    }

    private void addExtender(Extender closed, double endXSs) {
        var startXSs = closed.startXSs();

        // A syllable near the staff header can leave the melisma that entered the line no room at
        // all, and it must still be seen, so it takes its minimum length from the header.
        if (closed.anchor() instanceof LyricConnectorLayout.OnEarlierLine) {
            startXSs = Math.min(startXSs, endXSs - LyricWidths.MIN_MELISMA_LENGTH_SS);
        }

        connectors.add(LyricConnectorLayout.between(
            startXSs,
            endXSs,
            LyricConnectorLayout.Kind.EXTENDER,
            closed.anchor()));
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
