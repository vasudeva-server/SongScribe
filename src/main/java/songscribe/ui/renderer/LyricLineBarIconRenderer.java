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

package songscribe.ui.renderer;

import java.awt.Graphics2D;

import songscribe.layout.LyricLineBarIcon;
import songscribe.util.GraphicsState;

/** Renders the icons above and below each bar where a line of the lyric text begins. */
public final class LyricLineBarIconRenderer {

    private LyricLineBarIconRenderer() {
    }

    public static void render(LineInvariants invariants, ElementFrame.InLine frame, Graphics2D g2) {
        var iconCenterXSs = invariants.layoutResult().lyricLineBarIconCenterXSs(frame.elementIndex());

        if (iconCenterXSs == null || invariants.editingMarks() == LineInvariants.EditingMarks.HIDDEN) {
            return;
        }

        try (var _ = GraphicsState.save(g2)) {
            invariants.translateToLayoutSpace(g2);
            g2.setColor(ScoreColors.getLineStartMarkColor());
            g2.setFont(LyricLineBarIcon.FONT);

            for (var icon : LyricLineBarIcon.ALL) {
                var originSs = icon.originSs(iconCenterXSs);
                g2.drawString(icon.glyph(), (float) originSs.getX(), (float) originSs.getY());
            }
        }
    }
}
