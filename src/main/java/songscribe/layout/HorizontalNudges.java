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

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import songscribe.dom.Beam;
import songscribe.dom.NoteOffsetLimits.Cause;
import songscribe.dom.StaffElement;

/**
 * The notator's horizontal nudges of a line's columns, each the element's stored offset, with the
 * nudge of a beamed or tied note limited.
 *
 * <p>A nudge moves the column, not the element within it, so the note and everything drawn with it
 * stay together. As with {@link DecorationLayouts.Builder#applyUserOffsets}, it lands after spacing
 * is solved, no collision pass re-runs, and the notator owns any overlap.
 *
 * <p>The exceptions are a beam and a tie. The members of a beam, nudged, stand in line order, and so do
 * the two notes of a tie, each at least {@link HorizontalSpacingCalculator#calculateMinimumColumnSpacingSs}
 * right of the one before it. The stems of a beam then reach {@link BeamScoring#solve} strictly
 * increasing in X, as it requires, and a tie has room between its notes. Only a nudge that would carry its
 * note closer than that to the neighbor it moves toward is limited, so the note stops at that gap from the
 * neighbor's final place. A note with no nudge stays where spacing put it, and no note is
 * pushed by another's nudge. When the nudges of two such neighbors move them toward each other, both
 * are limited, each in proportion to its nudge, so the pair ends at that gap.
 *
 * <p>A note whose tie crosses a line break is limited by the place where the tie enters or leaves the
 * line, so that the half keeps at least {@value TieLayout#MIN_HALF_WIDTH_SS} staff space. No nudge is
 * limited to the far side of where spacing put the note.
 *
 * <p>The limit holds whenever a line is laid out, not only when a file opens, because a script
 * switch or an edit that tightens the line can bring a stored offset within the gap again.
 */
final class HorizontalNudges {

    private final LineColumns lineColumns;

    private final Map<ElementColumn, Double> limitedNudgesSs = new IdentityHashMap<>();

    /**
     * What limits a rightward and a leftward nudge of a column. A note is in one beam at most, and the app
     * never beams the two notes of a tie together, so a column has at most one cause on each side.
     */
    private final Map<ElementColumn, Cause> rightwardCauses = new IdentityHashMap<>();
    private final Map<ElementColumn, Cause> leftwardCauses = new IdentityHashMap<>();

    private HorizontalNudges(LineColumns lineColumns) {
        this.lineColumns = lineColumns;
    }

    /**
     * @param lineColumns each at the X that spacing solved, with no nudge applied
     * @param tieLimits   what {@link LineCrossingLimits#forTies} gives for {@code lineColumns} as they stand
     */
    static HorizontalNudges of(LineColumns lineColumns, LineCrossingLimits tieLimits) {
        var nudges = new HorizontalNudges(lineColumns);

        for (var column : lineColumns.columns()) {
            nudges.limitedNudgesSs.put(column, storedNudgeSs(column));
        }

        var nextColumns = nudges.linkBeamedAndTiedColumns();
        nudges.keepRoomForBrokenTies(tieLimits);

        for (var chain : chainsOf(lineColumns.columns(), nextColumns)) {
            nudges.keepApart(chain);
        }

        return nudges;
    }

    /** @return the next column that each column must stay left of */
    private Map<ElementColumn, ElementColumn> linkBeamedAndTiedColumns() {
        var nextColumns = new IdentityHashMap<ElementColumn, ElementColumn>();
        var line = lineColumns.line();

        for (var beam : line.spanRegistry().findSpans(Beam.class)) {
            var members = beam.members().stream().map(member -> lineColumns.require(member.note())).toList();

            for (var i = 1; i < members.size(); i++) {
                link(nextColumns, members.get(i - 1), members.get(i), Cause.BEAM);
            }
        }

        for (var placement : line.ownedTies()) {
            if (placement.holdsAnchor() && placement.holdsEnd()) {
                var tie = placement.tie();
                link(nextColumns, lineColumns.require(tie.anchor()), lineColumns.require(tie.end()), Cause.TIE);
            }
        }

        return nextColumns;
    }

    private void link(
        Map<ElementColumn, ElementColumn> nextColumns, ElementColumn column, ElementColumn next, Cause cause) {
        nextColumns.put(column, next);
        rightwardCauses.put(column, cause);
        leftwardCauses.put(next, cause);
    }

    /**
     * Must run before {@link #keepApart}, which reads the final place of the note at each end of a chain. On a
     * line that overflows, spacing can put a note past the bound, and no nudge carries it farther.
     */
    private void keepRoomForBrokenTies(LineCrossingLimits tieLimits) {
        for (var placement : lineColumns.line().ownedTies()) {
            if (!placement.holdsEnd()) {
                var column = lineColumns.require(placement.tie().anchor());
                rightwardCauses.put(column, Cause.TIE);

                if (storedNudgeSs(column) > 0) {
                    var maxXSs = Math.max(column.getXSs(), TieLayout.maxAnchorXSs(placement, column, tieLimits));
                    placeAt(column, Math.min(nudgedXSs(column), maxXSs));
                }
            } else if (!placement.holdsAnchor()) {
                var column = lineColumns.require(placement.tie().end());
                leftwardCauses.put(column, Cause.TIE);

                if (storedNudgeSs(column) < 0) {
                    var minXSs = Math.min(column.getXSs(), TieLayout.minEndXSs(placement, column, tieLimits));
                    placeAt(column, Math.max(nudgedXSs(column), minXSs));
                }
            }
        }
    }

    /** @return each longest run of linked columns, in line order */
    private static List<List<ElementColumn>> chainsOf(
        List<ElementColumn> columns, Map<ElementColumn, ElementColumn> nextColumns) {
        Set<ElementColumn> followers = Collections.newSetFromMap(new IdentityHashMap<>());
        followers.addAll(nextColumns.values());

        return columns.stream()
            .filter(column -> nextColumns.containsKey(column) && !followers.contains(column))
            .map(first -> Stream.iterate(first, Objects::nonNull, nextColumns::get).toList())
            .toList();
    }

    /**
     * @param element an element whose stored offset these nudges limit
     * @return what limits it
     */
    Cause limitCause(StaffElement element) {
        var column = lineColumns.require(element);
        var causes = storedNudgeSs(column) > 0 ? rightwardCauses : leftwardCauses;

        return Objects.requireNonNull(causes.get(column), () -> "nothing limits the nudge of " + column);
    }

    LineColumns lineColumns() {
        return lineColumns;
    }

    /**
     * @param element an element of the line these nudges were computed for
     * @return how far the element's column stands right of the X that spacing solved for it,
     *     negative for a column left of it
     */
    double limitedNudgeSs(StaffElement element) {
        return limitedNudgeSs(lineColumns.require(element));
    }

    /**
     * Call it once, on columns that still stand at the X that spacing solved.
     *
     * @effects each column stands its limited nudge right of where it stood
     */
    void apply() {
        for (var column : lineColumns.columns()) {
            column.setXSs(column.getXSs() + limitedNudgeSs(column));
        }
    }

    private double limitedNudgeSs(ElementColumn column) {
        var nudgeSs = limitedNudgesSs.get(column);

        if (nudgeSs == null) {
            throw new IllegalStateException("no nudge for " + column + " in the line being laid out");
        }

        return nudgeSs;
    }

    private static double storedNudgeSs(ElementColumn column) {
        return column.getElement().getUserXOffset().value();
    }

    private double nudgedXSs(ElementColumn column) {
        return column.getXSs() + limitedNudgeSs(column);
    }

    private void placeAt(ElementColumn column, double xSs) {
        limitedNudgesSs.put(column, xSs - column.getXSs());
    }

    /**
     * A rightward nudge is limited by the column after it and a leftward one by the column before
     * it, so the facing pairs are settled first; after that, each column a rightward pass limits
     * depends only on columns to its right, and each one a leftward pass limits only on columns to
     * its left. A rightward column never faces a leftward column to its left, since those move
     * apart, which no gap can close.
     *
     * @param chain linked columns in line order
     */
    private void keepApart(List<ElementColumn> chain) {
        for (var i = 1; i < chain.size(); i++) {
            limitFacingPair(chain.get(i - 1), chain.get(i));
        }

        for (var i = chain.size() - 2; i >= 0; i--) {
            var column = chain.get(i);

            if (storedNudgeSs(column) > 0) {
                var nextColumn = chain.get(i + 1);
                var maxXSs = nudgedXSs(nextColumn)
                    - HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs(column, nextColumn);
                placeAt(column, Math.min(nudgedXSs(column), maxXSs));
            }
        }

        for (var i = 1; i < chain.size(); i++) {
            var column = chain.get(i);

            if (storedNudgeSs(column) < 0) {
                var prevColumn = chain.get(i - 1);
                var minXSs = nudgedXSs(prevColumn)
                    + HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs(prevColumn, column);
                placeAt(column, Math.max(nudgedXSs(column), minXSs));
            }
        }
    }

    /**
     * Each column gives back a share of the shortfall in proportion to its nudge, so neither is
     * carried back past where spacing put it: the pair stood at least the gap apart there, so the
     * shortfall is never more than the two nudges together.
     */
    private void limitFacingPair(ElementColumn leftColumn, ElementColumn rightColumn) {
        var leftNudgeSs = storedNudgeSs(leftColumn);
        var rightNudgeSs = storedNudgeSs(rightColumn);

        if (leftNudgeSs <= 0 || rightNudgeSs >= 0) {
            return;
        }

        var shortfallSs = HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs(leftColumn, rightColumn)
            - (nudgedXSs(rightColumn) - nudgedXSs(leftColumn));

        if (shortfallSs <= 0) {
            return;
        }

        var approachSs = leftNudgeSs - rightNudgeSs;
        placeAt(leftColumn, nudgedXSs(leftColumn) - shortfallSs * leftNudgeSs / approachSs);
        placeAt(rightColumn, nudgedXSs(rightColumn) - shortfallSs * rightNudgeSs / approachSs);
    }
}
