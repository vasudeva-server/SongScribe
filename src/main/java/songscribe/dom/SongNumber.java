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

import java.util.function.Consumer;

import songscribe.Strings;

/**
 * The number of a song in its collection: nothing, or a whole number from {@value #MIN} to
 * {@value #MAX}.
 */
public sealed interface SongNumber {

    int MIN = 1;
    int MAX = 1000;

    /**
     * The digits 0 to 9 with no leading zero in every locale, or {@code ""} for no number.
     */
    String text();

    /**
     * @param titleText the text of the title, which can be empty while the user edits it
     * @return the number, a period, a space and the title, such as "12. Aspiration", or
     *     {@code titleText} alone when this is no number
     */
    default String numberedTitle(String titleText) {
        var numberText = text();

        return numberText.isEmpty() ? titleText : Strings.get(Strings.SONG_TITLE_NUMBERED, numberText, titleText);
    }

    /**
     * Gives the number that the digits 0 to 9 of {@code text} name. Whitespace around them and zeros
     * in front of them are ignored.
     *
     * @return no number when {@code text} holds anything other than digits, or a value that is not
     *     from {@value #MIN} to {@value #MAX}
     */
    static SongNumber from(String text) {
        var stripped = text.strip();

        // Nine digits after the zeros always fit in an int, and ten may not.
        if (!stripped.matches("0*\\d{1,9}")) {
            return NoNumber.INSTANCE;
        }

        var value = Integer.parseInt(stripped);

        return isInRange(value) ? new Numbered(value) : NoNumber.INSTANCE;
    }

    /**
     * Converts as {@link #from} does.
     *
     * @param stated the whole text, as the file states it
     * @effects {@code report} gets one entry, which quotes {@code stated}, when {@code stated} is not
     *     blank and gives no number, and nothing otherwise
     */
    static SongNumber ofFileText(String stated, Consumer<RecordedChange> report) {
        var number = from(stated);

        if (number instanceof NoNumber && !stated.isBlank()) {
            report.accept(RecordedChange.songNumberRemoved(stated));
        }

        return number;
    }

    private static boolean isInRange(int value) {
        return value >= MIN && value <= MAX;
    }

    enum NoNumber implements SongNumber {
        INSTANCE;

        @Override
        public String text() {
            return "";
        }
    }

    record Numbered(int value) implements SongNumber {

        public Numbered {
            if (!isInRange(value)) {
                throw new IllegalArgumentException("Song number out of range: " + value);
            }
        }

        @Override
        public String text() {
            return Integer.toString(value);
        }
    }
}
