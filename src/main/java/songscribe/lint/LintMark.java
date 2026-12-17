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

package songscribe.lint;

import songscribe.dom.StaffElement;

/**
 * Where a lint finding sits in the score, and what the score view draws there.
 *
 * <p>A switch over these kinds has no default, so a new kind does not compile until each switch
 * handles it.
 */
public sealed interface LintMark {

    /** The mark stays on this element when an edit moves it. */
    StaffElement element();

    /** The element itself takes the lint color. */
    record Flagged(StaffElement element) implements LintMark {
    }

    /** The text and the element keep their own colors. */
    record FlaggedAnnotation(StaffElement element) implements LintMark {
    }

    /** Drawn in the lyric row, where the element's syllable would stand. */
    record MissingLyric(StaffElement element) implements LintMark {
    }
}
