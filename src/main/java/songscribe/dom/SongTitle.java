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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import songscribe.Strings;
import songscribe.util.StringUtils;
import songscribe.util.StringUtils.ShortA;

/**
 * The title of a song. The record normalizes the text, so a caller may pass raw text.
 */
public record SongTitle(String text) {

    /** A title of more lines has its surplus lines joined onto the last line with single spaces. */
    public static final int MAX_LINES = 2;

    /**
     * The first letter of each word after the first, and of each part of a compound after its
     * first part, with the punctuation that opens it.
     */
    private static final Pattern CAPITALIZED_START_PATTERN =
        Pattern.compile("(?<=[ -])[^\\p{L}\\p{N} -]*\\p{L}");

    private static final Pattern DROPPED_CLOSING_PATTERN = Pattern.compile("[\\s\\p{Pd},;:.…]+$");

    /**
     * @param text raw text, as typed or read from storage
     * @invariant {@link #text} holds at most {@value #MAX_LINES} lines
     * @invariant no line of {@link #text} is blank
     * @invariant each line of {@link #text} is cleaned as {@link StringUtils#processText} states under
     *     {@link ShortA#STRIP}, so a short A becomes a plain {@code a}
     * @invariant no carriage return survives
     * @invariant {@link #text} is empty when the raw text has no
     *     {@linkplain StringUtils#hasVisibleText visible text}
     * @invariant idempotent: {@code new SongTitle(title.text())} equals {@code title}
     */
    public SongTitle {
        text = StringUtils.LF_PATTERN
            .splitAsStream(StringUtils.foldSurplusLineBreaks(text, MAX_LINES))
            .map(line -> StringUtils.processText(line, ShortA.STRIP))
            .filter(line -> !line.isEmpty())
            .collect(Collectors.joining("\n"));
    }

    /**
     * A title made of the first {@code maxWords} words, or of all of them when there are fewer,
     * with one space between two words.
     *
     * @param words    a compound is one word and holds its hyphen
     * @param maxWords at least 1
     * @return empty when there are no words, or when the words hold only characters that a title
     *     drops at its end
     * @invariant each word after the first starts with a capital, and so does each part of a
     *     compound after its first part: "self-giving love" gives "self-Giving Love"
     * @invariant the result does not end in a comma, a semicolon, a colon, a hyphen, a dash, a
     *     period or an ellipsis, whether or not more words follow
     * @invariant any other character at the end of the last word stays: a letter, with its accent,
     *     a digit, a question mark, an exclamation mark, or a closing quotation mark or bracket
     */
    public static SongTitle fromLyricWords(List<String> words, int maxWords) {
        var joined = words.stream().limit(maxWords).collect(Collectors.joining(" "));
        var capitalized = CAPITALIZED_START_PATTERN
            .matcher(joined)
            .replaceAll(start -> Matcher.quoteReplacement(start.group().toUpperCase(Locale.ROOT)));

        return new SongTitle(DROPPED_CLOSING_PATTERN.matcher(capitalized).replaceFirst(""));
    }

    /**
     * @return the number, a period, a space and the title, such as "12. Aspiration", or the title alone
     *     when {@code number} is no number
     */
    public String numbered(SongNumber number) {
        var numberText = number.text();

        return numberText.isEmpty() ? text : Strings.get(Strings.SONG_TITLE_NUMBERED, numberText, text);
    }
}
