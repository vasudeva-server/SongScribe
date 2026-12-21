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

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import songscribe.dom.Beam;
import songscribe.dom.Line;
import songscribe.dom.StaffElement;

/**
 * The notator's horizontal nudges of a line's columns, each the element's stored offset, with the
 * nudge of a beam member limited.
 *
 * <p>A nudge moves the column, not the element within it, so the note and everything drawn with it
 * stay together. As with {@link DecorationLayouts.Builder#applyUserOffsets}, it lands after spacing
 * is solved, no collision pass re-runs, and the notator owns any overlap.
 *
 * <p>The one exception is a beam. Each beam's members, nudged, stand in line order, each at least
 * {@link HorizontalSpacingCalculator#calculateMinimumColumnSpacingSs} right of the member before
 * it, so their stems reach {@link BeamScoring#solve} strictly increasing in X, as it requires; a
 * beam whose stems cross or meet has no shape. Only a nudge that would carry its member closer than
 * that to the neighbor it moves toward is limited, so the member stops at that gap from the
 * neighbor's final place. A member with no nudge stays where spacing put it, and no member is
 * pushed by another's nudge. When two adjacent members' nudges move them toward each other, both
 * are limited, each in proportion to its nudge, so the pair ends at that gap.
 *
 * <p>The limit holds whenever a line is laid out, not only when a file opens, because a script
 * switch or an edit that tightens the line can bring a stored offset within the gap again.
 */
final class HorizontalNudges {

    private final List<ElementColumn> columns;

    private final ColumnsByElement columnsByElement;

    private final Map<ElementColumn, Double> limitedNudgesSs;

    private HorizontalNudges(
        List<ElementColumn> columns, ColumnsByElement columnsByElement, Map<ElementColumn, Double> limitedNudgesSs) {
        this.columns = columns;
        this.columnsByElement = columnsByElement;
        this.limitedNudgesSs = limitedNudgesSs;
    }

    /**
     * @param columns          every column of {@code line}, in line order, each at the X that
     *                         spacing solved, with no nudge applied
     * @param columnsByElement the columns of {@code columns}
     */
    static HorizontalNudges of(List<ElementColumn> columns, Line line, ColumnsByElement columnsByElement) {
        var limitedNudgesSs = new IdentityHashMap<ElementColumn, Double>();

        for (var column : columns) {
            limitedNudgesSs.put(column, storedNudgeSs(column));
        }

        var nudges = new HorizontalNudges(columns, columnsByElement, limitedNudgesSs);

        for (var beam : line.spanRegistry().findSpans(Beam.class)) {
            nudges.keepMembersApart(
                beam.members().stream().map(member -> columnsByElement.require(member.note())).toList());
        }

        return nudges;
    }

    /**
     * @param element an element of the line these nudges were computed for
     * @return how far the element's column stands right of the X that spacing solved for it,
     *     negative for a column left of it
     */
    double limitedNudgeSs(StaffElement element) {
        return limitedNudgeSs(columnsByElement.require(element));
    }

    /**
     * Call it once, on columns that still stand at the X that spacing solved.
     *
     * @effects each column stands its limited nudge right of where it stood
     */
    void apply() {
        for (var column : columns) {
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
     * A rightward nudge is limited by the member after it and a leftward one by the member before
     * it, so the facing pairs are settled first; after that, each member a rightward pass limits
     * depends only on members to its right, and each one a leftward pass limits only on members to
     * its left. A rightward member never faces a leftward member to its left, since those move
     * apart, which no gap can close.
     *
     * @param memberColumns the beam's member columns in line order
     */
    private void keepMembersApart(List<ElementColumn> memberColumns) {
        for (var i = 1; i < memberColumns.size(); i++) {
            limitFacingPair(memberColumns.get(i - 1), memberColumns.get(i));
        }

        for (var i = memberColumns.size() - 2; i >= 0; i--) {
            var column = memberColumns.get(i);

            if (storedNudgeSs(column) > 0) {
                var nextColumn = memberColumns.get(i + 1);
                var maxXSs = nudgedXSs(nextColumn)
                    - HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs(column, nextColumn);
                placeAt(column, Math.min(nudgedXSs(column), maxXSs));
            }
        }

        for (var i = 1; i < memberColumns.size(); i++) {
            var column = memberColumns.get(i);

            if (storedNudgeSs(column) < 0) {
                var prevColumn = memberColumns.get(i - 1);
                var minXSs = nudgedXSs(prevColumn)
                    + HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs(prevColumn, column);
                placeAt(column, Math.max(nudgedXSs(column), minXSs));
            }
        }
    }

    /**
     * Each member gives back a share of the shortfall in proportion to its nudge, so neither is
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
