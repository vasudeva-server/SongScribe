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

import org.jspecify.annotations.Nullable;

import songscribe.message.MessageCenter;

/**
 * The multi-row counterpart of {@link NonBlankTextField}. The strip when focus leaves takes leading
 * and trailing line breaks along with spaces, and leaves an interior break alone.
 */
public class NonBlankTextArea extends BaseTextArea {

    private final NonBlankGuard guard;

    public NonBlankTextArea(MessageCenter messageCenter, Rows rows, Columns columns) {
        super(messageCenter, rows, columns);
        guard = new NonBlankGuard(this);
        setInputVerifier(guard);
    }

    @Override
    public void setText(@Nullable String text) {
        super.setText(text);
        guard.rememberCurrentText();
    }
}
