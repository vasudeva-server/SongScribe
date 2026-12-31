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

import songscribe.dom.LinePlace;
import songscribe.dom.Lyric;
import songscribe.dom.StaffElement;
import songscribe.engraving.LyricMetrics;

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
    private final Map<StaffElement, Double> lineStartMarkCentersXSs;
    /** {@code null} when neither a melisma nor a word is open. */
    private @Nullable OpenMark openMark;

    private LyricLayoutBuilder(List<ElementColumn> columns, LyricWidths widths, LineEdges edges) {
        this.columns = columns;
        this.widths = widths;
        this.edges = edges;
        boxes = new HashMap<>(columns.size());
        placeholders = new HashMap<>(columns.size());
        connectors = new ArrayList<>(columns.size());
        lineStartMarkCentersXSs = new HashMap<>(columns.size());
        openMark = switch (edges.enteringMark()) {
            case EXTENDER -> new OpenExtender(edges.limits().entryXSs(), new LyricConnectorLayout.OnEarlierLine());
            case HYPHEN -> new EnteringWord();
            case NONE -> null;
        };
    }

    /**
     * @param boxes            the syllable boxes, by the element that carries each
     * @param placeholders     the boxes of the "?" of each missing lyric, by element
     * @param markIntoNextLine the next line's {@link LineEdges#enteringMark}
     * @param lineStartMarkCentersXSs the {@link LineStartMarkLayout#centerXSs} of each element that
     *                         starts a line of the lyric text, by element
     */
    public record Result(
        Map<StaffElement, LyricBoxLayout> boxes,
        Map<StaffElement, LyricBoxLayout> placeholders,
        List<LyricConnectorLayout> connectors,
        EnteringMark markIntoNextLine,
        Map<StaffElement, Double> lineStartMarkCentersXSs
    ) {

        public Result {
            boxes = Map.copyOf(boxes);
            placeholders = Map.copyOf(placeholders);
            connectors = List.copyOf(connectors);
            lineStartMarkCentersXSs = Map.copyOf(lineStartMarkCentersXSs);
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
     * Only the script that {@code columns} were built for is laid out.
     * <p>
     * <b>Boxes.</b> Only a syllable has a box; a carrier has none. A syllable is centered under its
     * notehead, and the syllable of a paired grace note is placed as
     * {@link LyricPlace.GraceSyllable#leftOffsetSs} states. The host of the pair has no box, because
     * the syllable is the grace note's. A missing lyric ({@link ElementColumn#isLyricMissing}) has a
     * box of {@link LyricFontMetrics#PLACEHOLDER_TEXT} where a syllable of its width would stand. It
     * opens no connector, and a connector runs past it to the next syllable.
     * <p>
     * <b>Hyphens.</b> A syllable that continues its word
     * ({@link songscribe.dom.SyllableEnd#continuesWord}) opens a hyphen at the syllable's end, which
     * ends at the next syllable on the line. A hyphen that reaches no syllable on the line, or none in
     * front of a rest at which a line of the lyrics starts, ends in one of two ways. When a note after it that can bear a syllable holds no lyric, it is a
     * {@link LyricConnectorLayout.Kind#DANGLING_HYPHEN} that ends at the left edge of the first such
     * note. When a line of the lyrics starts at a rest in front of that note, the hyphen ends
     * {@link LyricWidths#wordGapSs} left of the rest instead, so that it does not meet the mark under the
     * rest, but it is never shorter there than {@link LyricWidths#hyphenWidthSs}. Otherwise the word runs
     * off the line, and the hyphen is a {@link LyricConnectorLayout.Kind#HYPHEN} that ends at
     * {@link LineCrossingLimits#exitXSs}.
     * <p>
     * A word that enters the line draws a hyphen from the notehead of the first note that can bear a
     * syllable to the next syllable, when that note holds the word's carrier. When that note holds a
     * syllable, one hyphen cell ({@link LyricWidths#hyphenCellWidthSs}) stands in front of that
     * syllable, whatever the room between the syllable and the staff header. When that note holds no
     * lyric, no hyphen of that word is drawn on the line, and the word does not run off it. On a line
     * with no note that can bear a syllable, the hyphen runs from {@link LineCrossingLimits#entryXSs}
     * to {@link LineCrossingLimits#exitXSs}, and the word runs off the line.
     * <p>
     * <b>Extenders.</b> A syllable that ends in {@link songscribe.dom.SyllableEnd#MELISMA} opens an
     * extender at the syllable's end, and a melisma that enters the line opens one at
     * {@link LineCrossingLimits#entryXSs}. A {@link Lyric.Carrier.Kind#MELISMA_END} carrier, on a
     * note or a rest, ends it at the later of two places:
     * {@value LyricMetrics#MIN_MELISMA_LENGTH_SS} after its start, or the right edge of the notehead
     * or rest. The next syllable also ends it, and it stops one word space
     * ({@link LyricWidths#spaceWidthSs}) short of that syllable. It runs through every column that
     * holds neither. An extender that nothing ends runs off the line, and ends at
     * {@link LineCrossingLimits#exitXSs}. The extender of a melisma that enters the line is always
     * drawn: when it would be shorter than {@value LyricMetrics#MIN_MELISMA_LENGTH_SS}, it starts left
     * of {@link LineCrossingLimits#entryXSs}, in the staff header, so that it has that length. A melisma
     * that starts on the line has no extender on it when its end would be at or left of its start,
     * which happens only on a line that overflows the staff.
     * <p>
     * A paired grace note whose syllable is at least as wide as the pair draws no extender to its
     * host. A host ends the extender of a melisma that started on an earlier note only when it holds
     * the melisma's end, as any note does. Every other connector passes through a host.
     *
     * @param columns one column for each element of the line, in line order, at their final X
     *                positions, so that a column's position is the index of its element
     * @return the mark into the next line is {@link EnteringMark#EXTENDER} when a melisma runs off
     *         the line, {@link EnteringMark#HYPHEN} when a word does, and {@link EnteringMark#NONE}
     *         when neither does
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
            placeLineStartMark(columns.get(columnIndex));
        }

        var markIntoNextLine = endLine();

        return new Result(boxes, placeholders, connectors, markIntoNextLine, lineStartMarkCentersXSs);
    }

    private void placeLineStartMark(ElementColumn column) {
        if (column.linePlace() != LinePlace.LINE_START) {
            return;
        }

        lineStartMarkCentersXSs.put(
            column.getElement(), column.isRest() ? column.getNoteheadCenterXSs() : markCenterLeftOfNoteXSs(column));
    }

    private double markCenterLeftOfNoteXSs(ElementColumn column) {
        var element = column.getElement();
        var box = boxes.get(element);

        if (box == null) {
            box = placeholders.get(element);
        }

        var leftEdgeXSs = box != null ? box.xSs() : column.getNoteheadLeftEdgeXSs();

        return leftEdgeXSs - LineStartMarkLayout.CENTER_LEFT_OF_CONTENT_SS;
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
                passColumnWithNoLyric(columnIndex);
            }
            case ElementColumn.CarriedLyric carried -> {
                openEnteringHyphenAtCarrier(columnIndex);
                passCarrier(carried, column);
            }
            case ElementColumn.NoLyric _ -> passColumnWithNoLyric(columnIndex);
        }
    }

    private void placeSyllable(int columnIndex, ElementColumn.MeasuredSyllable measured, LyricPlace place) {
        var syllable = measured.syllable();
        var widthSs = measured.widthSs();
        var boxXSs = place.textLeftXSs();
        var box = new LyricBoxLayout(boxXSs, widthSs, syllable.text().value());
        boxes.put(columns.get(columnIndex).getElement(), box);

        closeMarkAtSyllable(columns.get(columnIndex), boxXSs);

        var syllableEndXSs = boxXSs + widthSs;

        if (syllable.end().continuesWord()) {
            openMark = PendingHyphen.after(syllableEndXSs, columnIndex);
        } else if (place.opensExtender()) {
            openMark = new OpenExtender(syllableEndXSs, new LyricConnectorLayout.OnThisLine(columnIndex));
        }
    }

    private void closeMarkAtSyllable(ElementColumn syllableColumn, double boxLeftXSs) {
        // Always the lyric space width: a melisma is sung on a single (non-hyphenated) syllable,
        // so the gap before the following word is a word space, never a hyphen cell.
        var extenderLimitXSs = boxLeftXSs - widths.spaceWidthSs();

        switch (openMark) {
            case EnteringWord _ -> addEnteringHyphens(boxLeftXSs - widths.hyphenCellWidthSs(), boxLeftXSs);
            // No word passes a rest that starts a line, so the note behind the rest holds no lyric, and the
            // hyphen waits in front of it as it does with no syllable after it.
            case PendingHyphen pending
                when LyricPlace.startingRestBetween(columns, pending.columnIndex(), syllableColumn) != null ->
                endHyphen(pending);
            case PendingHyphen pending -> addHyphen(pending, boxLeftXSs, LyricConnectorLayout.Kind.HYPHEN);
            case OpenExtender open -> addExtender(open, extenderLimitXSs);
            case EndedExtender ended -> addExtender(ended, Math.min(ended.endXSs(), extenderLimitXSs));
            case null -> {}
        }

        openMark = null;
    }

    private void openEnteringHyphenAtCarrier(int columnIndex) {
        if (enteringWordReachesFirstNote(columnIndex)) {
            openMark = PendingHyphen.entering(columns.get(columnIndex).getNoteheadLeftEdgeXSs(), columnIndex);
        }
    }

    private void passColumnWithNoLyric(int columnIndex) {
        if (enteringWordReachesFirstNote(columnIndex)) {
            openMark = null;
        }
    }

    private boolean enteringWordReachesFirstNote(int columnIndex) {
        return openMark instanceof EnteringWord && LyricPlace.canBearSyllableAt(columns, columnIndex);
    }

    /** @return the mark that enters the next line */
    private EnteringMark endLine() {
        var limits = edges.limits();

        return switch (openMark) {
            case OpenExtender open -> {
                addExtender(open, limits.exitXSs());
                yield EnteringMark.EXTENDER;
            }
            case EndedExtender ended -> {
                addExtender(ended, ended.endXSs());
                yield EnteringMark.NONE;
            }
            case EnteringWord _ -> {
                addEnteringHyphens(limits.entryXSs(), limits.exitXSs());
                yield EnteringMark.HYPHEN;
            }
            case PendingHyphen pending -> endHyphen(pending);
            case null -> EnteringMark.NONE;
        };
    }

    /** @return the mark that enters the next line */
    private EnteringMark endHyphen(PendingHyphen hyphen) {
        var emptyNote = LyricPlace.emptyNoteAfter(columns, hyphen.columnIndex());

        if (emptyNote != null) {
            var endXSs = LyricPlace.waitingHyphenEndXSs(
                columns, hyphen.columnIndex(), hyphen.startXSs(), emptyNote);
            addHyphen(hyphen, endXSs, LyricConnectorLayout.Kind.DANGLING_HYPHEN);

            return EnteringMark.NONE;
        }

        addHyphen(hyphen, edges.limits().exitXSs(), LyricConnectorLayout.Kind.HYPHEN);

        return EnteringMark.HYPHEN;
    }

    private void passCarrier(ElementColumn.CarriedLyric carried, ElementColumn column) {
        if (carried.carrier().kind() != Lyric.Carrier.Kind.MELISMA_END
            || !(openMark instanceof OpenExtender open)) {
            return;
        }

        // The notehead's edge and not the column's, so that a stem, a flag or an augmentation
        // dot never shifts where the extender ends.
        var minimumEndXSs = open.startXSs() + LyricMetrics.MIN_MELISMA_LENGTH_SS;
        openMark = new EndedExtender(
            open.startXSs(),
            Math.max(minimumEndXSs, column.getNoteheadRightEdgeXSs()),
            open.anchor());
    }

    private void addExtender(Extender closed, double endXSs) {
        var startXSs = closed.startXSs();
        var anchor = closed.anchor();

        if (anchor instanceof LyricConnectorLayout.OnEarlierLine) {
            // A syllable near the staff header can leave the melisma that entered the line no room at
            // all, and it must still be seen, so it takes its minimum length from the header.
            startXSs = Math.min(startXSs, endXSs - LyricMetrics.MIN_MELISMA_LENGTH_SS);
        } else if (endXSs <= startXSs) {
            return;
        }

        connectors.add(LyricConnectorLayout.between(
            startXSs, endXSs, LyricConnectorLayout.Kind.EXTENDER, anchor));
    }

    private void addHyphen(PendingHyphen hyphen, double endXSs, LyricConnectorLayout.Kind kind) {
        connectors.add(LyricConnectorLayout.between(hyphen.startXSs(), endXSs, kind, hyphen.anchor()));
    }

    private void addEnteringHyphens(double startXSs, double endXSs) {
        connectors.add(LyricConnectorLayout.between(
            startXSs, endXSs, LyricConnectorLayout.Kind.HYPHEN, new LyricConnectorLayout.OnEarlierLine()));
    }

    /** A melisma or a word that is open at one point of the line. The two are never open together. */
    private sealed interface OpenMark {}

    private sealed interface Extender extends OpenMark {
        double startXSs();

        LyricConnectorLayout.AnchorSyllable anchor();
    }

    private record OpenExtender(double startXSs, LyricConnectorLayout.AnchorSyllable anchor) implements Extender {}

    private record EndedExtender(double startXSs, double endXSs, LyricConnectorLayout.AnchorSyllable anchor)
        implements Extender {}

    /** A word that entered the line and has not reached a note that can bear a syllable. */
    private record EnteringWord() implements OpenMark {}

    /** @param columnIndex the column that the hyphen starts from */
    private record PendingHyphen(double startXSs, int columnIndex, LyricConnectorLayout.AnchorSyllable anchor)
        implements OpenMark {

        static PendingHyphen after(double syllableEndXSs, int columnIndex) {
            return new PendingHyphen(
                syllableEndXSs, columnIndex, new LyricConnectorLayout.OnThisLine(columnIndex));
        }

        static PendingHyphen entering(double startXSs, int columnIndex) {
            return new PendingHyphen(startXSs, columnIndex, new LyricConnectorLayout.OnEarlierLine());
        }
    }
}
