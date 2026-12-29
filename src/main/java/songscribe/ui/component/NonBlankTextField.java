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
 * A text field that may not be left blank. When focus leaves it blank, an alert says so, and the
 * field gets back the last text with visible content that it was given by {@link #setText} or that
 * focus left in it. Leading and trailing whitespace is stripped when focus leaves.
 *
 * <p>A field that never had such a text stays blank, so the dialog must still refuse a blank value.
 */
public class NonBlankTextField extends BaseTextField {

    private final NonBlankGuard guard;

    public NonBlankTextField(MessageCenter messageCenter, Columns columns) {
        super(messageCenter, columns);
        guard = new NonBlankGuard(this);
        setInputVerifier(guard);
    }

    @Override
    public void setText(@Nullable String text) {
        super.setText(text);
        guard.rememberCurrentText();
    }
}
