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

package songscribe.ui.clipboard;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Fragment;
import songscribe.error.RuntimeError;
import songscribe.message.MessageCenter;
import songscribe.message.notification.ClipboardDidChangeNotification;

/**
 * The clipboard: what Copy or Cut last took. Its content stays when another song is opened.
 */
public final class ClipboardManager {

    private final MessageCenter messageCenter;

    private @Nullable Fragment fragment;

    public ClipboardManager(MessageCenter messageCenter) {
        this.messageCenter = messageCenter;
    }

    /** The clipboard must hold content. */
    public Fragment requireFragment() {
        if (fragment == null) {
            throw RuntimeError.exit("the clipboard is empty");
        }

        return fragment;
    }

    public boolean hasFragment() {
        return fragment != null;
    }

    /** @param fragment {@code null} empties the clipboard */
    public void setFragment(@Nullable Fragment fragment) {
        this.fragment = fragment;
        messageCenter.post(new ClipboardDidChangeNotification());
    }
}
