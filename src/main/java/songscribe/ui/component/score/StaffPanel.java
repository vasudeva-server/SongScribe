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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import javax.swing.JPanel;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.layout.LayoutResult;
import songscribe.layout.LyricLayoutBuilder;
import songscribe.ui.ViewScale;
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.LineHighlights;

/**
 * The staff lines of a song. It holds one line component for each line that the song had at
 * construction or at the last {@link #rebuildLayout}, in song order, and never none.
 */
public final class StaffPanel extends JPanel {

    private final List<LineComponent> lineComponents = new ArrayList<>();

    private final ScoreView scoreView;

    StaffPanel(ScoreView scoreView) {
        this.scoreView = scoreView;
        setLayout(new StaffLinesLayout(this));
        setOpaque(false);
        rebuildLayout();
    }

    ViewScale viewScale() {
        return scoreView.getViewScale();
    }

    /** Call after the score view installs a new song, and after its song gains or loses a line. */
    public void rebuildLayout() {
        removeAll();
        lineComponents.clear();

        var song = scoreView.getSong();
        var lineCount = song.lineCount();

        for (var i = 0; i < lineCount; i++) {
            var lineComponent = new LineComponent(scoreView, song.getLine(i), i);
            lineComponents.add(lineComponent);

            add(lineComponent);
        }

        revalidate();
        repaint();
    }

    List<LineComponent> getLineComponents() {
        return Collections.unmodifiableList(lineComponents);
    }

    /**
     * @return null when the last {@link #rebuildLayout}, or the construction, built no component for
     *         the line, as for a line inserted since
     */
    public @Nullable LineComponent findLineComponent(Line line) {
        for (var lineComponent : lineComponents) {
            if (lineComponent.getLine() == line) {
                return lineComponent;
            }
        }

        return null;
    }

    public void invalidateLines() {
        for (var lineComponent : lineComponents) {
            lineComponent.invalidateLayout();
        }
    }

    public void invalidateLines(Set<Line> lines) {
        var invalidated = 0;

        for (var lineComponent : lineComponents) {
            if (lines.contains(lineComponent.getLine())) {
                lineComponent.invalidateLayout();
                invalidated++;

                // Every line of the set has been invalidated, so the lines after this one have
                // nothing left to be checked against.
                if (invalidated == lines.size()) {
                    break;
                }
            }
        }
    }

    public void invalidateFirstLine() {
        lineComponents.getFirst().invalidateLayout();
    }

    /**
     * @param playing the note that plays, or null when no note plays
     */
    public void setPlayingNote(LineHighlights.@Nullable Playing playing) {
        var linesReached = playing == null ? null : playing.linesReached();

        for (var lineComponent : lineComponents) {
            var isReached = linesReached != null && linesReached.contains(lineComponent.getLineIndex());
            lineComponent.setPlayingNote(isReached ? playing : null);
        }
    }

    List<LayoutResult> layOutLines() {
        var results = new ArrayList<LayoutResult>(lineComponents.size());
        var enteringLyricMark = LyricLayoutBuilder.EnteringMark.NONE;

        for (var lineComponent : lineComponents) {
            lineComponent.setEnteringLyricMark(enteringLyricMark);
            var result = lineComponent.requireLayoutResult();
            enteringLyricMark = result.getLyricMarkIntoNextLine();
            results.add(result);
        }

        return results;
    }
}
