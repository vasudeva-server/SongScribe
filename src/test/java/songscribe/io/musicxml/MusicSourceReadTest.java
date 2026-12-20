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

import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Attribution;
import songscribe.dom.Credit;
import songscribe.dom.CreditedName;
import songscribe.dom.LyricsSource;
import songscribe.dom.MusicCredit;
import songscribe.dom.MusicSource;
import songscribe.dom.PartialDate;
import songscribe.dom.SongFactory;
import songscribe.dom.SongMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.miscellaneousField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithIdentification;

/**
 * The source of the music in a MusicXML file, and what a file that states none gives.
 */
class MusicSourceReadTest extends UnitTest {

    private static final CreditedName TRADITIONAL = new CreditedName("Traditional");

    static Stream<Arguments> sourcePairs() {
        return Arrays.stream(MusicSource.values())
            .flatMap(music -> Arrays.stream(LyricsSource.values()).map(words -> Arguments.of(music, words)));
    }

    @ParameterizedTest(name = "music from {0}, words from {1}")
    @MethodSource("sourcePairs")
    void testTheSourceOfTheMusicSurvivesARoundTripWhateverTheSourceOfTheWords(
        MusicSource source,
        LyricsSource wordsSource
    ) throws Exception {
        var noDate = PartialDate.EmptyDate.INSTANCE;
        var song = SongFactory.buildSong(line -> line.append(crotchet()));
        var metadata = song.getMetadata();
        var attribution = new Attribution(
            "",
            new MusicCredit(new Credit<>(TRADITIONAL, source, noDate), false),
            new Credit<>(TRADITIONAL, wordsSource, noDate),
            false);
        song.setMetadata(new SongMetadata(metadata.number(), metadata.title(), metadata.subtitle(), attribution));

        assertThat(roundTrip(song).getMetadata().attribution()).isEqualTo(attribution);
    }

    @ParameterizedTest(name = "words from {0}")
    @EnumSource(LyricsSource.class)
    void testAFileWithNoSourceOfTheMusicGivesTheMusicTheColonOnlyWhenTheWordsHaveIt(
        LyricsSource wordsSource
    ) throws Exception {
        var expected = wordsSource == LyricsSource.OTHER ? MusicSource.OTHER : MusicSource.PERSON;
        var xml = scoreWithIdentification(
            "", miscellaneousField(MiscellaneousField.LYRICS_SOURCE, LyricsSourceMapping.toMusicXml(wordsSource)));

        assertThat(parse(xml).getMetadata().attribution().music().credit().source()).isEqualTo(expected);
    }
}
