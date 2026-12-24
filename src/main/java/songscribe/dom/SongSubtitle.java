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
package songscribe.dom;

import songscribe.util.StringUtils;
import songscribe.util.StringUtils.ShortA;

/**
 * The line below the title of a song. The record normalizes the text, so a caller may pass raw text.
 *
 * @param text empty for a song with no subtitle
 */
public record SongSubtitle(String text) {

    /** A subtitle of more lines has them joined into one with single spaces. */
    public static final int MAX_LINES = 1;

    /**
     * @param text raw text, as typed or read from storage
     * @invariant {@link #text} is a single line: it holds no line break and no carriage return
     * @invariant {@link #text} is cleaned as {@link StringUtils#processText} states under
     *     {@link ShortA#STRIP}, so a short A becomes a plain {@code a}
     * @invariant {@link #text} is empty when the raw text has no
     *     {@linkplain StringUtils#hasVisibleText visible text}
     * @invariant idempotent: {@code new SongSubtitle(subtitle.text())} equals {@code subtitle}
     */
    public SongSubtitle {
        text = StringUtils.processText(StringUtils.foldSurplusLineBreaks(text, MAX_LINES), ShortA.STRIP);
    }
}
