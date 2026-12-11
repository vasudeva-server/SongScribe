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

package songscribe.prefs;

import org.jspecify.annotations.Nullable;

/**
 * A preference value that is one of the evenly spaced notches of a slider.
 *
 * <p>The notches are counted by the constants' {@linkplain Enum#ordinal() positions}, because the
 * values the constants stand for need not be evenly spaced and a slider draws its ticks evenly.
 */
public interface SliderStep extends PrefsValue {

    /** @return the text under this step's notch, or {@code null} for a notch the product leaves unmarked */
    @Nullable String label();

    /** @return the position of every constant of {@code type}, in declaration order */
    static <E extends Enum<E> & SliderStep> int[] positions(Class<E> type) {
        var positions = new int[type.getEnumConstants().length];

        for (var i = 0; i < positions.length; i++) {
            positions[i] = i;
        }

        return positions;
    }

    /** @return the label of every constant of {@code type}, in declaration order */
    static <E extends Enum<E> & SliderStep> @Nullable String[] labels(Class<E> type) {
        var steps = type.getEnumConstants();
        @Nullable String[] labels = new String[steps.length];

        for (var i = 0; i < labels.length; i++) {
            labels[i] = steps[i].label();
        }

        return labels;
    }

    /**
     * @param position the {@linkplain Enum#ordinal() position} of a constant of {@code type}
     * @return that constant
     */
    static <E extends Enum<E> & SliderStep> E atPosition(Class<E> type, int position) {
        return type.getEnumConstants()[position];
    }
}
