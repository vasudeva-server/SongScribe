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
package songscribe.ui.component;

import java.awt.event.KeyEvent;
import javax.swing.JTextArea;

import org.jspecify.annotations.Nullable;

import songscribe.ui.binding.BoundText;
import songscribe.ui.binding.RoutesTextWrites;

public class MyJTextArea extends JTextArea implements RoutesTextWrites {

    private TextFocusDelegate delegate;

    public MyJTextArea() {
        init();
    }

    public MyJTextArea(String text) {
        super(text);
        init();
    }

    public MyJTextArea(int rows, int columns) {
        super(rows, columns);
        init();
    }

    private void init() {
        delegate = createDelegate();
        setCaret(new SelectionHidingCaret());
    }

    protected TextFocusDelegate createDelegate() {
        return new TextFocusDelegate(this);
    }

    /** @param text {@code null} to empty the area */
    @Override
    public void setText(@Nullable String text) {
        BoundText.setText(this, text, super::setText);
    }

    @Override
    protected void processKeyEvent(KeyEvent e) {
        if (!delegate.processKeyEvent(e)) {
            super.processKeyEvent(e);
        }
    }
}
