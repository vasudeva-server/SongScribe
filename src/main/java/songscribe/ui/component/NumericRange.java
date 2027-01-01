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

import songscribe.Strings;
import songscribe.ui.LocalizedMessage;

/**
 * The set of integers a numeric input accepts, and whether it also accepts nothing
 * at all.
 */
public record NumericRange(Bounds bounds, Blank blank) implements EntryRule {

    /**
     * The least and the greatest integer a range holds. {@code min} is not above {@code max}.
     */
    public record Bounds(int min, int max) {}

    /** Whether an input with no number in it is accepted. */
    public enum Blank {
        ACCEPTED,

        REJECTED
    }

    /**
     * Surrounding whitespace is ignored. Blank text is accepted exactly when {@link #blank} is
     * {@link Blank#ACCEPTED}, and other text when it is an integer within {@link #bounds}.
     */
    @Override
    public boolean acceptsInput(String text) {
        if (text.isBlank()) {
            return blank == Blank.ACCEPTED;
        }

        try {
            var value = Integer.parseInt(text.strip());

            return value >= bounds.min() && value <= bounds.max();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public Strings.PlainKey alertTitleKey() {
        return Strings.ALERT_TITLE_NUMBER_OUT_OF_RANGE;
    }

    @Override
    public LocalizedMessage alertMessage(String refused) {
        return LocalizedMessage.of(Strings.ALERT_NUMBER_OUT_OF_RANGE, bounds.min(), bounds.max());
    }
}
