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

/**
 * Who the words of a song come from, how, and when.
 *
 * <p>The constructor throws {@link IllegalArgumentException} when the year of {@code date} is out
 * of the years of {@code lyricist}, so no instance holds such a date.
 */
public record WordsCredit(Person lyricist, LyricsSource source, PartialDate date) {

    public WordsCredit {
        lyricist.years().requireContains(date);
    }

    /**
     * The credit that a file states, with no date when the year of {@code date} is out of the
     * years of {@code lyricist}.
     *
     * @effects {@code report} gets at most one entry: for a date that the file states and the
     *     credit does not hold
     */
    public static WordsCredit ofFile(
        Person lyricist,
        LyricsSource source,
        FileDate date,
        Consumer<RecordedChange> report
    ) {
        return new WordsCredit(
            lyricist, source, date.dateWithin(lyricist.years(), ChangeReason.DatedPart.WORDS, report));
    }

    /**
     * Sri Chinmoy is always credited as a lyricist, whatever {@link #source} says.
     */
    LyricsSource creditedSource() {
        return lyricist.isSriChinmoy() ? LyricsSource.LYRICIST : source;
    }

    WordsCredit withoutDate() {
        return new WordsCredit(lyricist, source, PartialDate.EmptyDate.INSTANCE);
    }
}
