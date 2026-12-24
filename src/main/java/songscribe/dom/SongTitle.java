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

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import songscribe.Strings;

/**
 * The title of a song, which always has visible text. The record normalizes the text, so a caller may
 * pass raw text.
 */
public record SongTitle(String text) {

    /** The most lines that a title holds. */
    public static final int MAX_LINES = 2;

    public static final LineBudget LINE_BUDGET = new LineBudget(MAX_LINES);

    /**
     * The first letter of each word after the first, and of each part of a compound after its
     * first part, with the punctuation that opens it.
     */
    private static final Pattern CAPITALIZED_START_PATTERN =
        Pattern.compile("(?<=[ -])[^\\p{L}\\p{N} -]*\\p{L}");

    private static final Pattern DROPPED_CLOSING_PATTERN = Pattern.compile("[\\s\\p{Pd},;:.…]+$");

    /**
     * @param text raw text that has {@linkplain TextRule#hasVisibleText visible text}. The title holds
     *     its {@link #cleanedText}.
     */
    public SongTitle {
        text = cleanedText(text);

        if (text.isEmpty()) {
            throw new IllegalArgumentException("A song title must have visible text");
        }
    }

    /** The title of a song that nobody has named. */
    public static SongTitle untitled() {
        return new SongTitle(Strings.get(Strings.DOCUMENT_UNTITLED));
    }

    /**
     * @param stated the whole text, as the file states it, or {@code ""} when the file states none
     * @return {@link #untitled()} when {@code stated} has no
     *     {@linkplain TextRule#hasVisibleText visible text}
     * @effects {@code report} gets one entry when {@code stated} has no visible text, and nothing
     *     otherwise
     */
    public static SongTitle ofFileText(String stated, Consumer<RecordedChange> report) {
        if (!TextRule.hasVisibleText(stated)) {
            report.accept(RecordedChange.songTitleAdded());
            return untitled();
        }

        return new SongTitle(stated);
    }

    /**
     * The text that a title made of {@code raw} holds.
     *
     * @param raw raw text, as typed or read from storage
     * @return {@code ""} when {@code raw} has no {@linkplain TextRule#hasVisibleText visible text},
     *     which no title can hold
     * @invariant the result holds at most {@value #MAX_LINES} lines
     * @invariant every line of the result has visible text
     * @invariant each line of the result is cleaned by {@link TextRule#TYPOGRAPHIC_PLAIN_A}, so a
     *     short A becomes a plain {@code a}
     * @invariant idempotent: {@code cleanedText(cleanedText(raw))} equals {@code cleanedText(raw)}
     */
    public static String cleanedText(String raw) {
        return LINE_BUDGET.fold(TextRule.TYPOGRAPHIC_PLAIN_A.cleanEachLine(raw));
    }

    /**
     * The text of a title made of the first {@code maxWords} words, or of all of them when there are
     * fewer, with one space between two words.
     *
     * @param words    a compound is one word and holds its hyphen
     * @param maxWords at least 1
     * @return {@link #cleanedText cleaned}, and {@code ""} when there are no words, or when the words
     *     hold only characters that a title drops at its end
     * @invariant each word after the first starts with a capital, and so does each part of a
     *     compound after its first part: "self-giving love" gives "self-Giving Love"
     * @invariant the result does not end in a comma, a semicolon, a colon, a hyphen, a dash, a
     *     period or an ellipsis, whether or not more words follow
     * @invariant any other character at the end of the last word stays: a letter, with its accent,
     *     a digit, a question mark, an exclamation mark, or a closing quotation mark or bracket
     */
    public static String textFromLyricWords(List<String> words, int maxWords) {
        var joined = words.stream().limit(maxWords).collect(Collectors.joining(" "));
        var capitalized = CAPITALIZED_START_PATTERN
            .matcher(joined)
            .replaceAll(start -> Matcher.quoteReplacement(start.group().toUpperCase(Locale.ROOT)));

        return cleanedText(DROPPED_CLOSING_PATTERN.matcher(capitalized).replaceFirst(""));
    }

    /** @return the title as {@link SongNumber#numberedTitle} gives it */
    public String numbered(SongNumber number) {
        return number.numberedTitle(text);
    }
}
