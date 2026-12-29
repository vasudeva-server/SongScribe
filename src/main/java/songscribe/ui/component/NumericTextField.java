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

import java.util.function.Supplier;

import songscribe.message.MessageCenter;

/**
 * A text field that accepts digits and refuses to yield focus while what it holds is
 * outside a {@link NumericRange}.
 *
 * <p>Text with anything but the digits 0 to 9 in it does not go in, whether the user or the program
 * writes it. The field keeps what it held and beeps.
 */
public class NumericTextField extends BaseTextField {

    public NumericTextField(MessageCenter messageCenter, Columns columns, NumericRange range) {
        this(messageCenter, columns, () -> range, DigitsFilter.NO_MAX_CHARS);
    }

    /**
     * @param range    asked for again at each check, so the range can change while the field shows
     * @param maxChars a write that would make the text longer than this is refused with a beep
     */
    public NumericTextField(
        MessageCenter messageCenter, Columns columns, Supplier<NumericRange> range, int maxChars
    ) {
        super(messageCenter, columns);
        new DigitsFilter(maxChars).installOn(this);
        NumericRangeVerifier.install(this, range);
    }
}
