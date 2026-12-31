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

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.layout.LayoutResult;
import songscribe.layout.LyricLayoutBuilder;
import songscribe.message.MessageCenter;
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.LineHighlights;

/**
 * The staff lines of a song. It holds one line component for each line that the song had at
 * construction or at the last {@link #rebuildLineComponents}, in song order, and never none. Each is a
 * child of the main panel, in front of every other child.
 */
final class LineComponents {

    private final List<LineComponent> lineComponents = new ArrayList<>();

    private final ScoreView scoreView;

    private final MainPanel mainPanel;

    private final MessageCenter messageCenter;

    LineComponents(ScoreView scoreView, MainPanel mainPanel, MessageCenter messageCenter) {
        this.scoreView = scoreView;
        this.mainPanel = mainPanel;
        this.messageCenter = messageCenter;
        rebuildLineComponents();
    }

    /** Call after the score view installs a new song, and after its song gains or loses a line. */
    void rebuildLineComponents() {
        lineComponents.forEach(mainPanel::remove);
        lineComponents.clear();

        for (var line : scoreView.getSong().getLines()) {
            var lineComponent = new LineComponent(scoreView, line, messageCenter);

            // The pad of a text component can reach a pixel or two into a line, and the line must take
            // the mouse there, so the lines come first in the Z order.
            mainPanel.add(lineComponent, lineComponents.size());
            lineComponents.add(lineComponent);
        }

        mainPanel.revalidate();
        mainPanel.repaint();
    }

    List<LineComponent> getLineComponents() {
        return Collections.unmodifiableList(lineComponents);
    }

    /** @return as {@link MainPanel#findLineComponent} */
    @Nullable LineComponent findLineComponent(Line line) {
        for (var lineComponent : lineComponents) {
            if (lineComponent.getLine() == line) {
                return lineComponent;
            }
        }

        return null;
    }

    void invalidateLineLayouts() {
        for (var lineComponent : lineComponents) {
            lineComponent.invalidateLayout();
        }
    }

    void invalidateLineLayouts(Set<Line> lines) {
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

    void invalidateFirstLineLayout() {
        lineComponents.getFirst().invalidateLayout();
    }

    /** @param playing as {@link MainPanel#setPlayingNote} takes it */
    void setPlayingNote(LineHighlights.@Nullable Playing playing) {
        var linesReached = playing == null ? null : playing.linesReached();

        for (var lineComponent : lineComponents) {
            var isReached = linesReached != null && linesReached.contains(lineComponent.getLine().index());
            lineComponent.setPlayingNote(isReached ? playing : null);
        }
    }

    /** The same instance for each line whose layout is still valid. */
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
