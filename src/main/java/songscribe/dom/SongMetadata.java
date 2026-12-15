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

package songscribe.dom;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import songscribe.util.StringUtils;
import songscribe.util.StringUtils.ShortA;

/**
 * Immutable record holding the song's editable descriptive metadata.
 * <p>
 * The compact constructor normalizes the number, the title and the subtitle, idempotently, and
 * {@link Attribution} normalizes the credits, so all construction paths yield identical
 * canonical values.
 */
public record SongMetadata(
    String number,
    String title,
    String subtitle,
    Attribution attribution,
    boolean unofficialTranslation
) {

    public static final int MAX_TITLE_LINES = 2;

    public static final int MAX_SUBTITLE_LINES = 1;

    public SongMetadata {
        number = number.trim();
        title = normalizeTitle(title);
        subtitle = normalizeSubtitle(subtitle);
    }

    public String numberedTitle() {
        return numberedTitle(number, title);
    }

    public static String numberedTitle(String number, String title) {
        if (number.isEmpty()) {
            return title;
        }

        return number + ". " + title;
    }

    /**
     * Static because the song settings dialog asks it of values that are in no record yet.
     */
    public static boolean creditsTranslation(boolean unofficialTranslation, boolean hasTranslation) {
        return !unofficialTranslation && hasTranslation;
    }

    private static String normalizeLine(String text) {
        return StringUtils.processText(text, ShortA.STRIP);
    }

    /**
     * A blank last line is dropped.
     *
     * @invariant idempotent: normalizing an already-normalized title returns it unchanged
     * @invariant the result holds at most {@value #MAX_TITLE_LINES} lines
     * @invariant no line of the result is blank
     * @invariant no line of the result carries leading or trailing whitespace
     * @invariant no carriage return survives
     * @invariant a title of nothing but whitespace yields the empty string
     */
    public static String normalizeTitle(String text) {
        return StringUtils.LF_PATTERN
            .splitAsStream(StringUtils.foldSurplusLineBreaks(text, MAX_TITLE_LINES))
            .map(SongMetadata::normalizeLine)
            .filter(line -> !line.isEmpty())
            .collect(Collectors.joining("\n"));
    }

    /**
     * @invariant idempotent: normalizing an already-normalized subtitle returns it unchanged
     * @invariant the result is a single line — it holds no line break and no carriage return
     * @invariant the result carries no leading or trailing whitespace
     */
    public static String normalizeSubtitle(String text) {
        return normalizeLine(StringUtils.foldSurplusLineBreaks(text, MAX_SUBTITLE_LINES));
    }

    /**
     * The first letter of each word after the first, and of each part of a compound after its
     * first part, with the punctuation that opens it.
     */
    private static final Pattern CAPITALIZED_START_PATTERN =
        Pattern.compile("(?<=[ -])[^\\p{L}\\p{N} -]*\\p{L}");

    private static final Pattern DROPPED_CLOSING_PATTERN = Pattern.compile("[\\s\\p{Pd},;:.…]+$");

    /**
     * A title made of the first {@code maxWords} words, or of all of them when there are fewer,
     * with one space between two words.
     * <p>
     * The result is not normalized; {@link #normalizeTitle} is still the step between this and a
     * committed title.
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
    public static String titleFromLyricWords(List<String> words, int maxWords) {
        var joined = words.stream().limit(maxWords).collect(Collectors.joining(" "));
        var capitalized = CAPITALIZED_START_PATTERN
            .matcher(joined)
            .replaceAll(start -> Matcher.quoteReplacement(start.group().toUpperCase(Locale.ROOT)));

        return DROPPED_CLOSING_PATTERN.matcher(capitalized).replaceFirst("");
    }

}
