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

import songscribe.Strings;

/** A slider step whose text comes from the string resources. */
public interface KeyedLabelStep extends SliderStep {

    /** @return the key of this step's text, or {@code null} for a notch left unmarked */
    Strings.@Nullable PlainKey labelKey();

    @Override
    default @Nullable String label() {
        var key = labelKey();
        return key == null ? null : key.get();
    }
}
