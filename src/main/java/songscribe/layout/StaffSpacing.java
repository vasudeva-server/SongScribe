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

/**
 * The vertical positions of a song's staff lines. The distance between adjacent staff midlines
 * is uniform down the whole song, while each line is as high as its own paint extents. The
 * distance is that of the worst adjacent pair, so adjacent lines' <em>content</em> is always at
 * least the inter-line gap apart, the paint extents of two lines never overlap, and content above
 * the first line's staff translates the whole block without widening the spacing.
 */
public final class StaffSpacing {

    private static final double INTER_LINE_GAP_SS = 3.0;

    private final List<LayoutResult> lineLayouts;

    private final double spacingSs;

    private StaffSpacing(List<LayoutResult> lineLayouts, double spacingSs) {
        this.lineLayouts = lineLayouts;
        this.spacingSs = spacingSs;
    }

    /**
     * @param lineLayouts the layout of each line, top to bottom; at least one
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

    private double midlineYSs(int lineIndex) {
        // Anchored on the painted extent so the first line's headroom cannot fall above
        // y = 0, where the panel edge would clip it.
        return lineLayouts.getFirst().paintAboveMidlineSs() + lineIndex * spacingSs;
    }

    public Ss lineTop(int lineIndex) {
        return new Ss(midlineYSs(lineIndex) - lineLayouts.get(lineIndex).paintAboveMidlineSs());
    }

    public Ss lineHeight(int lineIndex) {
        return lineLayouts.get(lineIndex).paintLineHeightSs();
    }

    public Ss totalHeight() {
        var last = lineLayouts.size() - 1;
        return new Ss(midlineYSs(last) + lineLayouts.get(last).paintBelowMidlineSs());
    }
}
