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

package songscribe.ui.component.score;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

import org.jspecify.annotations.Nullable;

import songscribe.layout.LayoutResult;
import songscribe.layout.LyricLayoutBuilder;
import songscribe.ui.ViewScale;
import songscribe.ui.component.ScoreView;

/**
 * Panel containing all staff lines of a song.
 */
public class StaffPanel extends JPanel {

    private final List<LinePanel> linePanels = new ArrayList<>();

    private final ScoreView scoreView;

    public StaffPanel(ScoreView scoreView) {
        this.scoreView = scoreView;
        setLayout(new StaffLinesLayout(this));
        setOpaque(false);
    }

    ViewScale viewScale() {
        return scoreView.getViewScale();
    }

    /** Builds one line panel for each line of the score view's current song. */
    public void rebuildLayout() {
        removeAll();
        linePanels.clear();

        var song = scoreView.getSong();
        var lineCount = song.lineCount();

        for (var i = 0; i < lineCount; i++) {
            var line = song.getLine(i);
            var linePanel = new LinePanel(scoreView, line, i);
            linePanel.setAlignmentX(LEFT_ALIGNMENT);
            linePanels.add(linePanel);

            add(linePanel);
        }

        revalidate();
        repaint();
    }

    public List<LinePanel> getLinePanels() {
        return linePanels;
    }

    /**
     * @return null if index is out of bounds
     */
    @Nullable
    public LinePanel getLinePanel(int index) {
        if (index < 0 || index >= linePanels.size()) {
            return null;
        }

        return linePanels.get(index);
    }

    /**
     * @return null if point is not in any line
     */
    @Nullable
    public LinePanel getLinePanelAt(Point pointViewPx) {
        for (var linePanel : linePanels) {
            if (linePanel.getBounds().contains(pointViewPx)) {
                return linePanel;
            }
        }

        return null;
    }

    /**
     * @return the layout of each line, in the order of the line panels
     */
    List<LayoutResult> layOutLines() {
        var results = new ArrayList<LayoutResult>(linePanels.size());
        var enteringLyricMark = LyricLayoutBuilder.EnteringMark.NONE;

        for (var linePanel : linePanels) {
            var lineComponent = linePanel.getLineComponent();
            lineComponent.setEnteringLyricMark(enteringLyricMark);
            var result = lineComponent.requireLayoutResult();
            enteringLyricMark = result.getLyricMarkIntoNextLine();
            results.add(result);
        }

        return results;
    }
}
