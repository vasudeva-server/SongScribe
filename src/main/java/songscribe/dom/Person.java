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
 * Who a song credits with its music or its words. The name can hold several people, on one line or
 * more.
 *
 * <p>The record normalizes the name, so a caller may pass raw text, as typed or read from storage.
 */
public record Person(String name) {

    private static final String SRI_CHINMOY_NAME = "Sri Chinmoy";

    private static final Pattern BLANK_LINE_RUN = Pattern.compile("(\\s*\\n){2,}");

    /** Sri Chinmoy alone, whom a blank name credits. */
    public static final Person SRI_CHINMOY = new Person(SRI_CHINMOY_NAME);

    /**
     * @param name raw text
     * @invariant {@link #name} has no whitespace around it, no blank line, each run of spaces after
     *     other text as one space, and its quotes, dashes and dots typographic; a short A stays
     * @invariant {@link #name} is that of {@link #SRI_CHINMOY} when the raw text carries no other
     *     content
     * @invariant idempotent: {@code new Person(person.name())} equals {@code person}
     */
    public Person {
        var cleaned = StringUtils.processText(name, ShortA.KEEP);
        var collapsed = BLANK_LINE_RUN.matcher(cleaned).replaceAll("\n");
        name = collapsed.isEmpty() ? SRI_CHINMOY_NAME : collapsed;
    }

    /**
     * Whoever wrote the music is credited with the words too, unless the text names someone else.
     *
     * @param text raw text
     * @return {@code composer} when {@code text} is empty or only whitespace
     */
    public static Person lyricist(String text, Person composer) {
        return text.trim().isEmpty() ? composer : new Person(text);
    }

    /**
     * @return {@code false} for a name that holds Sri Chinmoy and another person
     */
    public boolean isSriChinmoy() {
        return equals(SRI_CHINMOY);
    }

    /**
     * The years that a song by this person may be from.
     */
    public PersonYears years() {
        return isSriChinmoy() ? PersonYears.SRI_CHINMOY : PersonYears.ANYONE_ELSE;
    }
}
