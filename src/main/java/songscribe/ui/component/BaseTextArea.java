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

import java.awt.KeyboardFocusManager;
import javax.swing.JTextArea;

import org.jspecify.annotations.Nullable;

import songscribe.message.MessageCenter;
import songscribe.ui.binding.BoundText;
import songscribe.ui.binding.RoutesTextWrites;

/**
 * A multi-line text input. Tab and Shift+Tab move the focus out of it. While it has the focus, the
 * score's key bindings are off.
 */
public class BaseTextArea extends JTextArea implements RoutesTextWrites {

    public BaseTextArea(MessageCenter messageCenter) {
        this(messageCenter, new Rows(0), new Columns(0));
    }

    public BaseTextArea(MessageCenter messageCenter, Rows rows, Columns columns) {
        super(rows.value(), columns.value());

        // A text area keeps Tab for itself. With null the area inherits the traversal keys of its
        // parent, and BasicTextUI.updateFocusTraversalKeys leaves a value that the client set.
        setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        addFocusListener(new TextEditingFocusListener(messageCenter));
        setCaret(new SelectionHidingCaret());
    }

    /** @param text {@code null} to empty the area */
    @Override
    public void setText(@Nullable String text) {
        BoundText.setText(this, text, super::setText);
    }
}
