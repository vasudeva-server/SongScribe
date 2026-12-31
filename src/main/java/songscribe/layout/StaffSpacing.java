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

import java.util.List;

import songscribe.dom.Ss;

/** The distance between a song's staff lines, with the extents of the lines that decide it. */
public final class StaffSpacing {

    public static final double INTER_LINE_GAP_SS = 3.0;

    private final List<LayoutResult> lineLayouts;

    private final double spacingSs;

    private StaffSpacing(List<LayoutResult> lineLayouts, double spacingSs) {
        this.lineLayouts = lineLayouts;
        this.spacingSs = spacingSs;
    }

    /**
     * @param lineLayouts the layout of each line, top to bottom; at least one
     * @invariant the staff midlines of every two adjacent lines are {@link #midlinePitch} apart
     * @invariant that distance is the smallest at which, for every two adjacent lines, the content is at
     *     least {@value #INTER_LINE_GAP_SS} staff spaces apart and the paint extents do not overlap
     */
    public static StaffSpacing of(List<LayoutResult> lineLayouts) {
        // With a single line there are no pairs, so the spacing stays 0.
        var spacingSs = 0.0;

        for (var i = 0; i < lineLayouts.size() - 1; i++) {
            var upper = lineLayouts.get(i);
            var lower = lineLayouts.get(i + 1);
            var contentPairSs = upper.belowMidlineSs() + INTER_LINE_GAP_SS + lower.aboveMidlineSs();
            var boundsPairSs = upper.paintBelowMidlineSs() + lower.paintAboveMidlineSs();
            spacingSs = Math.max(spacingSs, Math.max(contentPairSs, boundsPairSs));
        }

        return new StaffSpacing(List.copyOf(lineLayouts), spacingSs);
    }

    /**
     * @return the distance between the staff midlines of adjacent lines; 0 for a single line
     */
    public Ss midlinePitch() {
        return new Ss(spacingSs);
    }

    public int lineCount() {
        return lineLayouts.size();
    }

    public Ss paintAboveMidline(int lineIndex) {
        return new Ss(lineLayouts.get(lineIndex).paintAboveMidlineSs());
    }

    public Ss paintBelowMidline(int lineIndex) {
        return new Ss(lineLayouts.get(lineIndex).paintBelowMidlineSs());
    }
}
