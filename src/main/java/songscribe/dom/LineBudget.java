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

import java.util.ArrayList;
import java.util.List;

/**
 * The number of lines that a text of a song may hold.
 *
 * <p>The budget is spent on lines that {@linkplain TextRule#hasVisibleText have visible text}. A
 * line without any is an artifact of where the text came from, so it is dropped and takes no line:
 * a title pasted with a leading empty line still arrives as two lines. The lines that stay keep
 * their order, and those past the budget are joined onto the last one with single spaces.
 *
 * @param lines at least 1
 */
public record LineBudget(int lines) {

    private static final String LINE_FEED = "\n";

    public LineBudget {
        if (lines < 1) {
            throw new IllegalArgumentException("A line budget needs at least 1 line: " + lines);
        }
    }

    /**
     * @param text each line break of it is a line feed
     * @return whether a field may hold {@code text} as it is while the user edits it: at most
     *     {@link #lines} lines, each with {@linkplain TextRule#hasVisibleText visible text} except
     *     the last, which is the line that the user is about to type
     */
    public boolean allowsWhileEditing(String text) {
        var typedLines = List.of(text.split(LINE_FEED, -1));

        return typedLines.size() <= lines
            && typedLines.subList(0, typedLines.size() - 1).stream().allMatch(TextRule::hasVisibleText);
    }

    /**
     * Folds a text that a field still edits.
     *
     * <p>A trailing blank line is kept while the budget has room for it. After a paste of text
     * that ends in a line break, that empty last row is the one the caret is on. Dropping it would
     * move the caret off the line that the user is about to type.
     *
     * @return the folded text, with each line break as a line feed
     * @invariant the result holds at most {@link #lines} lines
     * @invariant no line of the result is blank, except a trailing one carried over from
     *     {@code text} ending in a line break
     * @invariant word order and content are unchanged; apart from each line break becoming a line
     *     feed, the only difference is a surplus break becoming a space
     * @invariant idempotent: folding an already-folded text returns it unchanged
     */
    public String foldWhileEditing(String text) {
        var folded = new ArrayList<>(fold(text));

        if (TextRule.withLineFeeds(text).endsWith(LINE_FEED) && folded.size() < lines) {
            folded.add("");
        }

        return String.join(LINE_FEED, folded);
    }

    /**
     * @return the lines of {@code text} that {@linkplain TextRule#hasVisibleText have visible
     *     text}, at most {@link #lines} of them, with the surplus joined onto the last
     */
    List<String> fold(String text) {
        var visible = TextRule.withLineFeeds(text).lines().filter(TextRule::hasVisibleText).toList();

        if (visible.size() <= lines) {
            return visible;
        }

        var kept = new ArrayList<>(visible.subList(0, lines - 1));
        kept.add(String.join(" ", visible.subList(lines - 1, visible.size())));

        return kept;
    }
}
