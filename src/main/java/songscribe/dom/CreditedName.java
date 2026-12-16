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

import java.util.regex.Pattern;

import songscribe.util.StringUtils;
import songscribe.util.StringUtils.ShortA;

/**
 * The name that a song credits with its music or its words. It can be that of a person, of several
 * people, on one line or more, or of a source that is no person, such as a tradition or a book.
 *
 * <p>The record normalizes the name, so a caller may pass raw text, as typed or read from storage.
 */
public record CreditedName(String text) {

    private static final String SRI_CHINMOY_NAME = "Sri Chinmoy";

    private static final Pattern BLANK_LINE_RUN = Pattern.compile("(\\s*\\n){2,}");

    /** Sri Chinmoy alone, whom a blank name credits. */
    public static final CreditedName SRI_CHINMOY = new CreditedName(SRI_CHINMOY_NAME);

    /**
     * @param text raw text
     * @invariant {@link #text} has no whitespace around it, no blank line, each run of spaces after
     *     other text as one space, and its quotes, dashes and dots typographic; a short A stays
     * @invariant {@link #text} is that of {@link #SRI_CHINMOY} when the raw text carries no other
     *     content
     * @invariant idempotent: {@code new CreditedName(name.text())} equals {@code name}
     */
    public CreditedName {
        var cleaned = StringUtils.processText(text, ShortA.KEEP);
        var collapsed = BLANK_LINE_RUN.matcher(cleaned).replaceAll("\n");
        text = collapsed.isEmpty() ? SRI_CHINMOY_NAME : collapsed;
    }

    /**
     * The name that is credited with the music is credited with the words too, unless the text gives
     * another.
     *
     * @param text raw text
     * @return {@code nameForMusic} when {@code text} is empty or only whitespace
     */
    public static CreditedName forWords(String text, CreditedName nameForMusic) {
        return text.isBlank() ? nameForMusic : new CreditedName(text);
    }

    /**
     * @return {@code true} only for the name of Sri Chinmoy alone, so {@code false} for a name that
     *     holds his and another
     */
    public boolean isSriChinmoy() {
        return equals(SRI_CHINMOY);
    }

    public PersonYears years() {
        return isSriChinmoy() ? PersonYears.SRI_CHINMOY : PersonYears.ANYONE_ELSE;
    }
}
