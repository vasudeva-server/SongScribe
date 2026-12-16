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
     * @param fileDate the date that a file states for the words
     * @return this credit with that date, or with no date when its year is out of the years of
     *     {@link #lyricist}
     * @effects {@code report} gets at most one entry: for a date that the file states and the
     *     credit does not hold
     */
    public WordsCredit withFileDate(FileDate fileDate, Consumer<RecordedChange> report) {
        return withDate(fileDate.dateWithin(lyricist.years(), ChangeReason.DatedPart.WORDS, report));
    }

    WordsCredit withoutDate() {
        return withDate(PartialDate.EmptyDate.INSTANCE);
    }

    private WordsCredit withDate(PartialDate newDate) {
        return new WordsCredit(lyricist, source, newDate);
    }

    CreditForm creditForm() {
        return source.creditForm().creditedTo(lyricist);
    }
}
