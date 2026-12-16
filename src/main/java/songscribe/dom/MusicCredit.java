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
 * Who composed the music of a song, and when.
 *
 * <p>The constructor throws {@link IllegalArgumentException} when the year of {@code date} is out
 * of the years of {@code composer}, so no instance holds such a date.
 *
 * @param arrangement whether the song credits Sri Chinmoy with an arrangement of the music
 */
public record MusicCredit(Person composer, MusicSource source, PartialDate date, boolean arrangement) {

    public MusicCredit {
        composer.years().requireContains(date);
    }

    /**
     * @param fileDate the date that a file states for the music
     * @return this credit with that date, or with no date when its year is out of the years of
     *     {@link #composer}
     * @effects {@code report} gets at most one entry: for a date that the file states and the
     *     credit does not hold
     */
    public MusicCredit withFileDate(FileDate fileDate, Consumer<RecordedChange> report) {
        return new MusicCredit(
            composer,
            source,
            fileDate.dateWithin(composer.years(), ChangeReason.DatedPart.MUSIC, report),
            arrangement);
    }

    CreditForm creditForm() {
        return source.creditForm().creditedTo(composer);
    }
}
