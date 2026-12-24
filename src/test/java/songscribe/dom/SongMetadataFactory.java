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

import java.time.LocalDate;
import java.time.Year;

/** Shared factory methods for {@link SongMetadata} used across test classes. */
public final class SongMetadataFactory {

    private static final int SONG_NUMBER = 12;

    private static final LocalDate MUSIC_DATE = LocalDate.of(1850, 3, 4);

    private static final Year WORDS_YEAR = Year.of(1900);

    private SongMetadataFactory() {}

    /**
     * Metadata with a value other than the default in every part, and a different name, source and
     * date for the music and the words.
     */
    public static SongMetadata fullMetadata() {
        var music = new Credit<>(
            new CreditedName("Traditional"), MusicSource.OTHER, new PartialDate.YearMonthDay(MUSIC_DATE));
        var words = new Credit<>(
            new CreditedName("Anonymous"), LyricsSource.OTHER, new PartialDate.YearOnly(WORDS_YEAR));

        return new SongMetadata(
            new SongNumber.Numbered(SONG_NUMBER),
            new SongTitle("A Title"),
            new SongSubtitle("A Subtitle"),
            new Attribution("Zurich, Switzerland", new MusicCredit(music, true), words, true));
    }

    /**
     * @return {@code metadata} with its title replaced by {@code title}
     */
    public static SongMetadata withTitle(SongMetadata metadata, String title) {
        return new SongMetadata(
            metadata.number(), new SongTitle(title), metadata.subtitle(), metadata.attribution());
    }

    /**
     * @return {@code metadata} with its subtitle replaced by {@code subtitle}
     */
    public static SongMetadata withSubtitle(SongMetadata metadata, String subtitle) {
        return new SongMetadata(
            metadata.number(), metadata.title(), new SongSubtitle(subtitle), metadata.attribution());
    }

    /**
     * @return {@code metadata} with its attribution replaced by {@code attribution}
     */
    public static SongMetadata withAttribution(SongMetadata metadata, Attribution attribution) {
        return new SongMetadata(metadata.number(), metadata.title(), metadata.subtitle(), attribution);
    }
}
