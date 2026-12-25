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

package songscribe.ui.component;

import java.awt.Dimension;
import java.util.List;
import javax.swing.JLabel;

/**
 * A label that is always as wide as the widest of its texts. It keeps its width when it changes
 * from one of them to another, and labels that are given the same texts line up in a column.
 */
public final class WidestTextLabel extends JLabel {

    private final List<String> texts;

    /**
     * @param text one of {@code texts}
     */
    public WidestTextLabel(String text, List<String> texts) {
        super(text);
        this.texts = texts;
    }

    @Override
    public Dimension getPreferredSize() {
        // Measured at each call and never stored: the metrics that Swing paints the label with are
        // those of its screen, which the label has only after its window exists. A label that is
        // narrower than its text by those metrics ends the text with an ellipsis.
        var metrics = getFontMetrics(getFont());
        var widestViewPx = texts.stream().mapToInt(metrics::stringWidth).max().orElse(0);
        var insets = getInsets();

        return new Dimension(widestViewPx + insets.left + insets.right, super.getPreferredSize().height);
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
