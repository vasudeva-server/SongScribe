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
 *   <li>A missing lyric ({@link ElementColumn#isLyricMissing}) has a "?" where a syllable of its width
 *       would stand. It opens no connector, and a connector runs past it to the next syllable. Only a
 *       hyphen with no syllable after it on the line ends at the note, as {@link #build} states.</li>
 *   <li>The host of a paired grace note has no lyric box, because the syllable is the grace note's. A
 *       {@link Lyric.Carrier.Kind#MELISMA_END} on it ends the extender as on any note, but the extender
 *       that its own grace note opened is not drawn when the syllable already spans the pair, although
 *       the melisma stays in the song. Any other connector passes through the host.</li>
 * </ul>
 * <p>
 * Spans that extend past the last column produce a {@link LyricConnectorLayout.Kind#DANGLING_EXTENDER}
 * that ends at {@link LineEdges#exitLimitXSs}. The caller threads {@link Result#markIntoNextLine()}
 * into the next line's {@link LineEdges#enteringMark}, so that line emits a matching leading
 * extender from {@link #MELISMA_CONTINUATION_GAP_SS} past {@link LineEdges#entryXSs}, or the
 * hyphen of a word that continues onto it.
 */
public final class LyricLayoutBuilder {

    /**
     * How far a melisma continued from the previous line stands off the staff header, the same
     * distance a continued tie stands off it.
     */
    public static final double MELISMA_CONTINUATION_GAP_SS = 0.2;

    private LyricLayoutBuilder() {}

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
        Map<StaffElement, List<LyricBoxLayout>> boxes,
        Map<StaffElement, LyricBoxLayout> placeholders,
        List<LyricConnectorLayout> connectors,
        EnteringMark markIntoNextLine
    ) {}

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
     * @param entryXSs     where a mark that enters through the line's left edge begins:
     *                     the staff header's right edge
     * @param exitLimitXSs where a mark that exits through the line's right edge stops
     */
    public record LineEdges(EnteringMark enteringMark, double entryXSs, double exitLimitXSs) {}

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
     * {@link LyricConnectorLayout.Kind#HYPHEN} that ends at {@link LineEdges#exitLimitXSs}, word
     * carriers on the line included.
     *
     * @param columns per-element columns in line order (X positions already finalized)
     * @return the boxes and connectors for that script, and the mark that enters the next line
     */
    public static Result build(
        List<ElementColumn> columns,
        LyricWidths widths,
        LineEdges edges) {

        var boxesByElement = new HashMap<StaffElement, List<LyricBoxLayout>>(columns.size());
        var placeholders = new HashMap<StaffElement, LyricBoxLayout>(columns.size());
        var connectors = new ArrayList<LyricConnectorLayout>(columns.size());
        var state = new ExtenderState(edges);

        for (var columnIndex = 0; columnIndex < columns.size(); columnIndex++) {
            var column = columns.get(columnIndex);
            var element = column.getElement();

            var lyric = column.getLyric();
            var stopsMelisma = lyric instanceof Lyric.Carrier carrier && carrier.kind() == Lyric.Carrier.Kind.MELISMA_END;

            if (LyricPlace.endingAt(columns, columnIndex).isPair()) {
                if (stopsMelisma) {
                    state.closeGraceHostExtender(
                        connectors, column.getNoteheadRightEdgeXSs(), columnIndex);
                }

                continue;
            }

            if (column.isRest()) {
                if (stopsMelisma) {
                    state.closeExtenderPastHead(connectors, column.getNoteheadRightEdgeXSs());
                }

                continue;
            }

            var hyphenEntersHere = state.hyphenEnters && columnCanBearSyllable(columns, columnIndex);

            if (hyphenEntersHere) {
                state.hyphenEnters = false;

                if (lyric instanceof Lyric.Carrier) {
                    state.pendingHyphen = new PendingHyphen(column.getNoteheadLeftEdgeXSs(), columnIndex);
                }
            }

            var place = LyricPlace.startingAt(columns, columnIndex);

            if (lyric == null) {
                if (place.isLyricMissing()) {
                    placeholders.put(
                        element,
                        new LyricBoxLayout(
                            computeLyricBoxLeftXSs(place),
                            column.getLyricTextWidthSs(),
                            LyricFontMetrics.PLACEHOLDER_TEXT));
                }

                continue;
            }

            if (!(lyric instanceof Lyric.Syllable syllable)) {
                if (stopsMelisma) {
                    state.closeExtenderPastHead(connectors, column.getNoteheadRightEdgeXSs());
                }

                continue;
            }

            var text = syllable.text().value();
            // ElementColumnBuilder measured this syllable's width when it resolved the lyric above;
            // reuse the cached value to avoid a redundant TextLayout allocation per layout pass.
            var widthSs = column.getLyricTextWidthSs();
            var boxXSs = computeLyricBoxLeftXSs(place);
            var box = new LyricBoxLayout(boxXSs, widthSs, text);
            boxesByElement.computeIfAbsent(element, e -> new ArrayList<>()).add(box);

            var pendingHyphen = state.pendingHyphen;

            if (hyphenEntersHere) {
                pendingHyphen = new PendingHyphen(boxXSs - widths.hyphenCellWidthSs(), columnIndex);
            }

            if (pendingHyphen != null) {
                connectors.add(new LyricConnectorLayout(
                    pendingHyphen.startXSs(),
                    boxXSs,
                    LyricConnectorLayout.Kind.HYPHEN,
                    pendingHyphen.columnIndex()));
                state.pendingHyphen = null;
            }

            state.closeExtender(connectors, boxXSs);

            var syllableEndXSs = boxXSs + widthSs;
            var opensHyphen = syllable.end().continuesWord();

            if (opensHyphen) {
                state.pendingHyphen = new PendingHyphen(syllableEndXSs, columnIndex);
            }

            if (syllable.sustainsMelisma()) {
                state.activeExtender = new ActiveExtender(
                    syllableEndXSs,
                    columnIndex,
                    syllableSpansPair(place));
            }
        }

        var activeExtender = state.activeExtender;

        if (activeExtender != null) {
            connectors.add(danglingExtender(activeExtender, edges.exitLimitXSs()));
        }

        // A hyphen that entered a line with no note that can bear a syllable passes on unchanged.
        var wordRunsOffLine = state.hyphenEnters;
        var pendingHyphen = state.pendingHyphen;

        if (pendingHyphen != null) {
            var emptySlot = emptySlotAfter(columns, pendingHyphen.columnIndex());

            if (emptySlot != null) {
                connectors.add(hyphenConnector(
                    pendingHyphen,
                    emptySlot.getLeftEdgeXSs(),
                    LyricConnectorLayout.Kind.DANGLING_HYPHEN));
            } else {
                connectors.add(hyphenConnector(
                    pendingHyphen, edges.exitLimitXSs(), LyricConnectorLayout.Kind.HYPHEN));
                wordRunsOffLine = true;
            }
        }

        EnteringMark markIntoNextLine;

        if (activeExtender != null) {
            markIntoNextLine = EnteringMark.EXTENDER;
        } else if (wordRunsOffLine) {
            markIntoNextLine = EnteringMark.HYPHEN;
        } else {
            markIntoNextLine = EnteringMark.NONE;
        }

        // Always the lyric space width: a melisma is sung on a single (non-hyphenated) syllable,
        // so the gap before the following word is a word space, never a hyphen cell.
        clampExtendersToFollowingSyllable(connectors, boxesByElement, widths.spaceWidthSs());

        return new Result(boxesByElement, placeholders, connectors, markIntoNextLine);
    }

    /**
     * Runs once the whole script is laid out, since the next syllable's box is not known when a
     * MELISMA_END carrier closes its extender. DANGLING_EXTENDER connectors are left untouched.
     */
    private static void clampExtendersToFollowingSyllable(
        List<LyricConnectorLayout> connectors,
        Map<StaffElement, ? extends List<LyricBoxLayout>> boxesByElement,
        double gapSs) {

        for (var i = 0; i < connectors.size(); i++) {
            var connector = connectors.get(i);

            if (connector.kind() != LyricConnectorLayout.Kind.EXTENDER) {
                continue;
            }

            var nextSyllableLeftXSs = firstBoxLeftXSsAfter(boxesByElement, connector.startXSs());

            if (Double.isNaN(nextSyllableLeftXSs)) {
                continue;
            }

            var maxEndXSs = nextSyllableLeftXSs - gapSs;

            if (connector.endXSs() > maxEndXSs) {
                connectors.set(i, new LyricConnectorLayout(
                    connector.startXSs(),
                    maxEndXSs,
                    connector.kind(),
                    connector.sourceElementIndex()));
            }
        }
    }

    /** {@link Double#NaN} if there is none. */
    private static double firstBoxLeftXSsAfter(
        Map<StaffElement, ? extends List<LyricBoxLayout>> boxesByElement,
        double xSs) {

        var nextLeftXSs = Double.NaN;

        for (var boxes : boxesByElement.values()) {
            for (var box : boxes) {
                var boxLeftXSs = box.xSs();

                if (boxLeftXSs > xSs && (Double.isNaN(nextLeftXSs) || boxLeftXSs < nextLeftXSs)) {
                    nextLeftXSs = boxLeftXSs;
                }
            }
        }

        return nextLeftXSs;
    }

    /**
     * A lyric that has one column is centered on the notehead center, excluding the flag and
     * augmentation dots.
     * <p>
     * A paired grace note and its host are one unioned column for lyric layout; the offset comes from
     * {@link HorizontalSpacingCalculator#graceLyricLeftOffsetSs}, which {@link LyricPlace} also reads
     * for the room it asks for, so the box is drawn where space was reserved.
     */
    private static double computeLyricBoxLeftXSs(LyricPlace place) {
        var column = place.textColumn();
        var host = place.host();

        if (host == null) {
            return column.getNoteheadCenterXSs() - column.getLyricTextWidthSs() / 2.0;
        }

        var syllable = place.graceSyllable(spacedUnionWidthSs(column, host));

        return column.getXSs() + HorizontalSpacingCalculator.graceLyricLeftOffsetSs(syllable, column);
    }

    /** Never true for a place that is one column. */
    private static boolean syllableSpansPair(LyricPlace place) {
        var grace = place.textColumn();
        var host = place.host();

        return host != null
            && HorizontalSpacingCalculator.graceSyllableSpansUnion(
                grace.getLyricTextWidthSs(), spacedUnionWidthSs(grace, host));
    }

    /**
     * Measured from the two columns' final X positions rather than rebuilt from the ideal gap, which
     * the solver's optical correction, struts and compression all change.
     */
    private static double spacedUnionWidthSs(ElementColumn grace, ElementColumn host) {
        return host.getNoteheadRightEdgeXSs() - grace.getXSs();
    }

    private static boolean columnCanBearSyllable(List<ElementColumn> columns, int index) {
        var predecessor = index >= 1 ? columns.get(index - 1).getElement() : null;
        return columns.get(index).getElement().canBearSyllable(predecessor);
    }

    /**
     * An extender still open at the end of the line continues the melisma onto the next line.
     *
     * @param nextLineEndXSs where an extender into the next line ends
     */
    private static LyricConnectorLayout danglingExtender(
        ActiveExtender extender,
        double nextLineEndXSs
    ) {
        return new LyricConnectorLayout(
            extender.startXSs(),
            nextLineEndXSs,
            LyricConnectorLayout.Kind.DANGLING_EXTENDER,
            extender.sourceColumnIndex());
    }

    /**
     * @return the note that waits for the next syllable of a word left open on this line, or
     *     {@code null} when the word runs off the line
     */
    private static @Nullable ElementColumn emptySlotAfter(List<ElementColumn> columns, int columnIndex) {
        for (var i = columnIndex + 1; i < columns.size(); i++) {
            var column = columns.get(i);

            if (column.getLyric() == null && columnCanBearSyllable(columns, i)) {
                return column;
            }
        }

        return null;
    }

    private static LyricConnectorLayout hyphenConnector(
        PendingHyphen hyphen,
        double endXSs,
        LyricConnectorLayout.Kind kind
    ) {
        return new LyricConnectorLayout(hyphen.startXSs(), endXSs, kind, hyphen.columnIndex());
    }

    /**
     * @param sourceColumnIndex           {@code null} for a leading continuation carried in from
     *                                    the previous line
     * @param syllableSpansGraceHostUnion whether the extender starts at a grace whose syllable
     *                                    already spans the grace–host union; such an extender is
     *                                    dropped rather than drawn (see
     *                                    {@link ExtenderState#closeGraceHostExtender})
     */
    private record ActiveExtender(
        double startXSs,
        @Nullable Integer sourceColumnIndex,
        boolean syllableSpansGraceHostUnion
    ) {
        static ActiveExtender leadingContinuation(double entryXSs) {
            return new ActiveExtender(entryXSs + MELISMA_CONTINUATION_GAP_SS, null, false);
        }
    }

    private record PendingHyphen(double startXSs, int columnIndex) {}

    /** Mutable scratch state for one script pass. */
    private static final class ExtenderState {
        @Nullable ActiveExtender activeExtender;
        @Nullable PendingHyphen pendingHyphen = null;
        boolean hyphenEnters;

        ExtenderState(LineEdges edges) {
            activeExtender = edges.enteringMark() == EnteringMark.EXTENDER
                ? ActiveExtender.leadingContinuation(edges.entryXSs())
                : null;
            hyphenEnters = edges.enteringMark() == EnteringMark.HYPHEN;
        }

        void closeExtender(List<? super LyricConnectorLayout> connectors, double endXSs) {
            if (activeExtender != null) {
                connectors.add(new LyricConnectorLayout(
                    activeExtender.startXSs(),
                    endXSs,
                    LyricConnectorLayout.Kind.EXTENDER,
                    activeExtender.sourceColumnIndex()));
                activeExtender = null;
            }
        }

        void closeExtenderPastHead(List<? super LyricConnectorLayout> connectors, double headRightEdgeXSs) {
            if (activeExtender == null) {
                return;
            }

            // The notehead's edge and not the column's, so that a stem, a flag or an augmentation
            // dot never shifts where the extender ends.
            var minimumEndXSs = activeExtender.startXSs() + LyricWidths.MIN_MELISMA_LENGTH_SS;
            closeExtender(connectors, Math.max(minimumEndXSs, headRightEdgeXSs));
        }

        /**
         * Ends at {@code hostColumnIndex}'s host the melisma that reaches it. The extender is
         * dropped, not drawn (the melisma stays in the model), only when this host's <em>own</em>
         * grace started it and that grace's syllable already spans the pair
         * ({@link HorizontalSpacingCalculator#graceSyllableSpansUnion}). A melisma started at
         * another grace and running through this host must not be dropped.
         */
        void closeGraceHostExtender(
            List<? super LyricConnectorLayout> connectors,
            double headRightEdgeXSs,
            int hostColumnIndex) {

            if (activeExtender != null && activeExtender.syllableSpansGraceHostUnion()) {
                var sourceColumnIndex = activeExtender.sourceColumnIndex();

                if (sourceColumnIndex != null && sourceColumnIndex == hostColumnIndex - 1) {
                    activeExtender = null;
                    return;
                }
            }

            closeExtenderPastHead(connectors, headRightEdgeXSs);
        }
    }
}
