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
package songscribe.io.musicxml;

import java.time.Year;
import java.util.List;
import java.util.stream.Stream;

import songscribe.dom.ChangeReason;
import songscribe.dom.PartialDate;
import songscribe.dom.Person;
import songscribe.dom.PersonYears;

/**
 * The people and the dates that a MusicXML file states, and what the reader makes of them when a year
 * is out of the range of its person.
 *
 * @param music the year of the music
 * @param words the year of the words, or {@code ""} for a file that states none
 * @param reasons the reason of each entry that the load reports of a date
 */
record PersonDateCase(
    String description,
    String composer,
    String music,
    String lyricist,
    String words,
    PartialDate expectedMusic,
    PartialDate expectedWords,
    List<ChangeReason> reasons
) {

    private static final String VIVEKANANDA = "Swami Vivekananda";

    @Override
    public String toString() {
        return description;
    }

    static Stream<PersonDateCase> all() {
        var none = PartialDate.EmptyDate.INSTANCE;
        var musicFrom2015 = outOfSriChinmoysYears(ChangeReason.DatedPart.MUSIC, "2015");

        return Stream.of(
            new PersonDateCase(
                "music by Sri Chinmoy from 2015",
                Person.SRI_CHINMOY.name(), "2015", VIVEKANANDA, "", none, none, musicFrom2015),
            new PersonDateCase(
                "words with no lyricist from 1895, music by Sri Chinmoy from 1997",
                Person.SRI_CHINMOY.name(), "1997", "", "1895", year("1997"), none,
                outOfSriChinmoysYears(ChangeReason.DatedPart.WORDS, "1895")),
            new PersonDateCase(
                "words by Swami Vivekananda and music by Sri Chinmoy, both from 2015",
                Person.SRI_CHINMOY.name(), "2015", VIVEKANANDA, "2015", none, year("2015"), musicFrom2015),
            new PersonDateCase(
                "words by Swami Vivekananda from 1895, music by Sri Chinmoy from 1997",
                Person.SRI_CHINMOY.name(), "1997", VIVEKANANDA, "1895", year("1997"), year("1895"), List.of())
        );
    }

    private static PartialDate.YearOnly year(String year) {
        return new PartialDate.YearOnly(Year.parse(year));
    }

    private static List<ChangeReason> outOfSriChinmoysYears(ChangeReason.DatedPart part, String stated) {
        return List.of(new ChangeReason.DateOutOfRange(part, year(stated), PersonYears.SRI_CHINMOY));
    }
}
