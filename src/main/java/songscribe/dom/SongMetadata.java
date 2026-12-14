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

    private static final int LYRICS_TITLE_BUFFER_CAPACITY = 50;

    /**
     * The result is not normalized; {@link #normalizeTitle} is still the step between this and a
     * committed title.
     *
     * @param maxWords at least 1
     */
    public static String titleFromLyrics(String lyrics, int maxWords) {
        var words = new StringBuilder(LYRICS_TITLE_BUFFER_CAPACITY);
        var wordCount = 0;
        var firstLetter = false;
        var lastHyphen = false;

        goThruString:
        for (var i = 0; i < lyrics.length(); i++) {
            switch (lyrics.charAt(i)) {
                case ' ', '\n' -> {
                    if (!words.isEmpty() && words.charAt(words.length() - 1) == ' ') {
                        continue;
                    }

                    wordCount++;

                    if (wordCount >= maxWords) {
                        break goThruString;
                    }

                    words.append(' ');
                    firstLetter = true;
                }
                case '-' -> {
                    if (lastHyphen) {
                        words.append('-');
                        wordCount++;
                        firstLetter = true;
                    }

                    lastHyphen = !lastHyphen;
                }
                case '_' -> {
                }
                default -> {
                    if (firstLetter) {
                        words.append(
                            String.valueOf(lyrics.charAt(i)).toUpperCase()
                        );
                        firstLetter = false;
                    } else {
                        words.append(lyrics.charAt(i));
                    }

                    lastHyphen = false;
                }
            }
        }

        // Lyrics made up only of separators (e.g. all underscores) leave the buffer empty;
        // guard before indexing the last character so the trim does not throw on an empty
        // buffer.
        if (!words.isEmpty() && !Character.isLetter(words.charAt(words.length() - 1))) {
            words.deleteCharAt(words.length() - 1);
        }

        return words.toString();
    }

}
