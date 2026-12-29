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

import java.awt.Dimension;
import java.util.List;
import java.util.Set;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.dom.Ss;
import songscribe.message.MessageCenter;
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.LineHighlights;

/** The content of a score, from the title to the footnotes. */
public class MainPanel extends JPanel {

    private static final Ss SCORE_MARGIN_TOP_SS = new Ss(1.5);

    private final TitleComponent titleComponent;

    private final TitleComponent subtitleComponent;

    private final StaffPanel staffPanel;

    private final LyricBlocksComponent lyricBlocksComponent;

    private final FootnotesComponent footnotesComponent;

    private final ScoreView scoreView;

    public MainPanel(ScoreView scoreView, MessageCenter messageCenter) {
        this.scoreView = scoreView;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        // The title and subtitle size to their text and must be centered on the page.
        // BoxLayout aligns children relative to each other, so a single centered child
        // among left-aligned siblings would be misaligned rather than centered — every
        // child in this stack shares the same alignment.
        titleComponent = new TitleComponent(scoreView, TitleKind.TITLE);
        titleComponent.setAlignmentX(CENTER_ALIGNMENT);

        subtitleComponent = new TitleComponent(scoreView, TitleKind.SUBTITLE);
        subtitleComponent.setAlignmentX(CENTER_ALIGNMENT);

        staffPanel = new StaffPanel(scoreView, messageCenter);
        staffPanel.setAlignmentX(CENTER_ALIGNMENT);

        lyricBlocksComponent = new LyricBlocksComponent(scoreView);
        lyricBlocksComponent.setAlignmentX(CENTER_ALIGNMENT);

        footnotesComponent = new FootnotesComponent(scoreView);
        footnotesComponent.setAlignmentX(CENTER_ALIGNMENT);

        add(titleComponent);
        add(subtitleComponent);
        var scoreMarginTop = new ScoreMarginStrut();
        scoreMarginTop.setAlignmentX(CENTER_ALIGNMENT);

        add(scoreMarginTop);
        add(staffPanel);
        add(lyricBlocksComponent);
        add(footnotesComponent);
    }

    private int scoreMarginTopViewPx() {
        return scoreView.getViewScale().toViewPx(SCORE_MARGIN_TOP_SS).positionPx();
    }

    /**
     * Reports its height on demand, not fixed at construction like {@link Box#createVerticalStrut}:
     * the height is zoom-dependent, and a fixed strut shifted the score block vertically.
     */
    private final class ScoreMarginStrut extends JComponent {

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(0, scoreMarginTopViewPx());
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }
    }

    /** Call after the score view installs a new song. */
    public void songDidChange() {
        staffPanel.rebuildLineComponents();
        titleComponent.invalidate();
        subtitleComponent.invalidate();
        lyricBlocksComponent.invalidate();
        footnotesComponent.invalidate();
        revalidate();
        repaint();
    }

    /** The staff lines are not included: call {@link #invalidateLineLayouts()} for them. */
    public void fontsDidChange() {
        titlesDidChange();
        lyricsDidChange();
        footnotesDidChange();
    }

    public void titlesDidChange() {
        titleComponent.contentDidChange();
        subtitleComponent.contentDidChange();
    }

    public void footnotesDidChange() {
        footnotesComponent.contentDidChange();
    }

    public void lyricsDidChange() {
        lyricBlocksComponent.contentDidChange();
    }

    /** Call after the song gains or loses a line. */
    public void rebuildLineComponents() {
        staffPanel.rebuildLineComponents();
    }

    public void invalidateLineLayouts() {
        staffPanel.invalidateLineLayouts();
    }

    public void invalidateLineLayouts(Set<Line> lines) {
        staffPanel.invalidateLineLayouts(lines);
    }

    public void invalidateFirstLineLayout() {
        staffPanel.invalidateFirstLineLayout();
    }

    /**
     * @param playing the note that plays, or null when no note plays
     */
    public void setPlayingNote(LineHighlights.@Nullable Playing playing) {
        staffPanel.setPlayingNote(playing);
    }

    /**
     * @return null when no component was built for the line, as for a line that left the song
     */
    public @Nullable LineComponent findLineComponent(Line line) {
        return staffPanel.findLineComponent(line);
    }

    List<LineComponent> getLineComponents() {
        return staffPanel.getLineComponents();
    }
}
