/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.ui.dialog;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Insets;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;

import songscribe.ui.FlatLafKey;

/** The titled border of a section of a dialog. */
final class StandardTitledBorder extends TitledBorder {

    private final Insets insets;
    private final int labelIndent = FlatLafKey.DIALOG_LABEL_INDENT.get();

    StandardTitledBorder(String title, Insets insets) {
        super(title);
        this.insets = new Insets(insets.top, insets.left, insets.bottom, insets.right);
    }

    @Override
    public Border getBorder() {
        var textInset = FlatLafKey.DIALOG_TITLED_BORDER_TEXT_INSET.get();
        return new LeftAdjustedBorder(super.getBorder(), textInset - labelIndent);
    }

    @Override
    public Insets getBorderInsets(Component c, Insets insets) {
        insets.left = this.insets.left;
        insets.right = this.insets.right;
        insets.top = this.insets.top;
        insets.bottom = this.insets.bottom;
        return insets;
    }

    /** A border that paints as another one does, with a left inset of its own. */
    private static class LeftAdjustedBorder extends AbstractBorder {

        private final Border delegate;
        private final int adjustedLeft;

        LeftAdjustedBorder(Border delegate, int adjustedLeft) {
            this.delegate = delegate;
            this.adjustedLeft = adjustedLeft;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            delegate.paintBorder(c, g, x, y, width, height);
        }

        @Override
        public Insets getBorderInsets(Component c, Insets insets) {
            var delegateInsets = delegate.getBorderInsets(c);
            insets.set(delegateInsets.top, adjustedLeft, delegateInsets.bottom, delegateInsets.right);
            return insets;
        }
    }
}
