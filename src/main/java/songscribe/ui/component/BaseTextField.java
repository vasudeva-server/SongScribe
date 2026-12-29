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

import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import javax.swing.JTextField;

import org.jspecify.annotations.Nullable;

import songscribe.message.MessageCenter;
import songscribe.message.notification.TextEditingDidChangeNotification;
import songscribe.message.notification.TextEditingDidChangeNotification.TextEditing;
import songscribe.ui.binding.BoundText;
import songscribe.ui.binding.RoutesTextWrites;

/**
 * A single-line text input. While it has the focus, the score's key bindings are off. A plain
 * {@link JTextField} leaves them on.
 */
public class BaseTextField extends JTextField implements RoutesTextWrites {

    private final MessageCenter messageCenter;

    public BaseTextField(MessageCenter messageCenter) {
        this(messageCenter, new Columns(0));
    }

    public BaseTextField(MessageCenter messageCenter, Columns columns) {
        super(columns.value());
        this.messageCenter = messageCenter;
        addFocusListener(new FocusListener() {

            @Override
            public void focusGained(FocusEvent e) {
                editingFocusGained(e);
            }

            @Override
            public void focusLost(FocusEvent e) {
                editingFocusLost(e);
            }
        });
        setCaret(new SelectionHidingCaret());
    }

    /**
     * An override that does not call this must post {@link TextEditingDidChangeNotification} with
     * {@link TextEditing#STARTED} when the editing starts.
     */
    protected void editingFocusGained(FocusEvent e) {
        messageCenter.post(new TextEditingDidChangeNotification(TextEditing.STARTED));
    }

    /**
     * An override that does not call this must post {@link TextEditingDidChangeNotification} with
     * {@link TextEditing#ENDED} when the editing ends.
     */
    protected void editingFocusLost(FocusEvent e) {
        messageCenter.post(new TextEditingDidChangeNotification(TextEditing.ENDED));
    }

    /** @param text {@code null} to empty the field */
    @Override
    public void setText(@Nullable String text) {
        BoundText.setText(this, text, super::setText);
    }
}
