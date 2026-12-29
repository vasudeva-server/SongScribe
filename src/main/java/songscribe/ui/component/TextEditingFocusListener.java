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

import songscribe.message.MessageCenter;
import songscribe.message.notification.TextEditingDidChangeNotification;
import songscribe.message.notification.TextEditingDidChangeNotification.TextEditing;

/**
 * Posts {@link TextEditingDidChangeNotification} when the component that it listens to gains and
 * loses focus.
 */
final class TextEditingFocusListener implements FocusListener {

    private final MessageCenter messageCenter;

    TextEditingFocusListener(MessageCenter messageCenter) {
        this.messageCenter = messageCenter;
    }

    @Override
    public void focusGained(FocusEvent e) {
        messageCenter.post(new TextEditingDidChangeNotification(TextEditing.STARTED));
    }

    @Override
    public void focusLost(FocusEvent e) {
        messageCenter.post(new TextEditingDidChangeNotification(TextEditing.ENDED));
    }
}
