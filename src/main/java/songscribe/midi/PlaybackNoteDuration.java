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

package songscribe.midi;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.prefs.SliderStep;

/**
 * The share of its written duration a note sounds for, as one of the five steps the user can
 * choose.
 *
 * <p><b>The steps are not evenly spaced</b>, which is why a slider over them is built on their
 * {@linkplain #ordinal positions} rather than on their percentages; see {@link SliderStep}.
 *
 * <p>Two steps have no label: the unmarked notches between the marked ones.
 */
public enum PlaybackNoteDuration implements SliderStep {

    PERCENT_32(32, Strings.LABEL_PREFS_STACCATO),
    PERCENT_49(49, null),
    PERCENT_66(66, Strings.LABEL_PREFS_NORMAL),
    PERCENT_83(83, null),
    PERCENT_100(100, Strings.LABEL_PREFS_LEGATO);

    private final int percent;
    private final @Nullable String labelKey;

    PlaybackNoteDuration(int percent, @Nullable String labelKey) {
        this.percent = percent;
        this.labelKey = labelKey;
    }

    public int percent() {
        return percent;
    }

    @Override
    public @Nullable String label() {
        return labelKey == null ? null : Strings.get(labelKey);
    }

    @Override
    public String storedValue() {
        return Integer.toString(percent);
    }
}
