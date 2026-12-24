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

import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.AttachmentKind;
import songscribe.dom.Attribution;
import songscribe.dom.Credit;
import songscribe.dom.CreditedName;
import songscribe.dom.ElementWrite;
import songscribe.dom.Lyric;
import songscribe.dom.LyricNotes;
import songscribe.dom.LyricsSource;
import songscribe.dom.MusicCredit;
import songscribe.dom.MusicSource;
import songscribe.dom.PartialDate;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongMetadata;
import songscribe.dom.SongMetadataFactory;
import songscribe.dom.SongSubtitle;
import songscribe.dom.SyllableEnd;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;

/**
 * A text with characters that an XML document cannot hold enters a song without them, and the saved
 * song opens again with the same text. There is one row for each text that a song stores, because each
 * is cleaned at a place of its own.
 */
class UnstorableCharacterRoundTripTest extends UnitTest {

    private static final String PASTED_TEXT = "Dol\u0001ce\uFFFE";

    private static final String STORED_TEXT = "Dolce";

    private static final String OTHER_COMPOSER = "Traditional";

    /**
     * @param description the case, as the test's display name
     * @param songWith    builds a song that was given the text
     * @param textOf      reads the text back from such a song
     */
    private record TextCase(
        String description, Function<String, Song> songWith, Function<Song, String> textOf) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<TextCase> textCases() {
        return Stream.of(
            new TextCase("the title",
                text -> {
                    var song = oneNoteSong();
                    song.setMetadata(SongMetadataFactory.withTitle(song.getMetadata(), text));
                    return song;
                },
                song -> song.getMetadata().title().text()),
            new TextCase("the subtitle",
                text -> {
                    var song = oneNoteSong();
                    var metadata = song.getMetadata();
                    song.setMetadata(new SongMetadata(
                        metadata.number(), metadata.title(), new SongSubtitle(text), metadata.attribution()));
                    return song;
                },
                song -> song.getMetadata().subtitle().text()),
            new TextCase("the place",
                text -> songWithAttribution(
                    text, Attribution.DEFAULT.music().credit(), Attribution.DEFAULT.words()),
                song -> song.getMetadata().attribution().place()),
            new TextCase("the composer",
                text -> songWithAttribution(
                    Attribution.DEFAULT.place(), composer(text), Attribution.DEFAULT.words()),
                song -> song.getMetadata().attribution().music().credit().name().text()),
            new TextCase("the lyricist",
                text -> songWithAttribution(
                    Attribution.DEFAULT.place(), composer(OTHER_COMPOSER), lyricist(text)),
                song -> song.getMetadata().attribution().words().name().text()),
            new TextCase("a syllable",
                text -> buildSong(line -> line.append(LyricNotes.syllable(text, SyllableEnd.WORD_END))),
                song -> ((Lyric.Syllable) Objects.requireNonNull(
                    song.getLine(0).getElement(0).getLyricForScript(Script.LATIN))).text().value()),
            new TextCase("the lyrics below the score",
                text -> {
                    var song = oneNoteSong();
                    song.setUnderLyrics(text);
                    return song;
                },
                Song::getUnderLyrics),
            new TextCase("the Bengali lyrics",
                text -> {
                    var song = oneNoteSong();
                    song.setBanglaLyrics(text);
                    return song;
                },
                Song::getBanglaLyrics),
            new TextCase("the translation",
                text -> {
                    var song = oneNoteSong();
                    song.setTranslatedLyrics(text);
                    return song;
                },
                Song::getTranslatedLyrics),
            new TextCase("the footnotes",
                text -> {
                    var song = oneNoteSong();
                    song.setFootnotes(text);
                    return song;
                },
                Song::getFootnotes),
            new TextCase("an annotation",
                text -> buildSong(line -> {
                    var note = crotchet();
                    ElementWrite.writeDetached(note, new ElementWrite.PutAttachment(new AnnotationAttachment(Annotation.of(text))));
                    line.append(note);
                }),
                song -> Objects.requireNonNull(
                    song.getLine(0).getElement(0).findAttachment(AttachmentKind.ANNOTATION)).getAnnotation().text()),
            new TextCase("the description of a metronome",
                text -> songWithMarking(new TempoMarking.Metronome(text)),
                song -> song.getTempo().marking().description()),
            new TextCase("a tempo that is only a description",
                text -> songWithMarking(new TempoMarking.TextOnly(text)),
                song -> song.getTempo().marking().description()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("textCases")
    void testASongGivenUnstorableCharactersOpensAgainWithTheTextItHeld(TextCase testCase) throws Exception {
        var song = testCase.songWith().apply(PASTED_TEXT);

        assertThat(testCase.textOf().apply(song)).as("the text in the song").isEqualTo(STORED_TEXT);
        assertThat(testCase.textOf().apply(roundTrip(song))).as("the text in the saved song").isEqualTo(STORED_TEXT);
    }

    private static Song oneNoteSong() {
        return buildSong(line -> line.append(crotchet()));
    }

    private static Credit<MusicSource> composer(String name) {
        return new Credit<>(new CreditedName(name), MusicSource.PERSON, PartialDate.EmptyDate.INSTANCE);
    }

    private static Credit<LyricsSource> lyricist(String name) {
        return new Credit<>(new CreditedName(name), LyricsSource.LYRICIST, PartialDate.EmptyDate.INSTANCE);
    }

    private static Song songWithAttribution(
        String place, Credit<MusicSource> music, Credit<LyricsSource> words) {
        var song = oneNoteSong();
        var metadata = song.getMetadata();
        var attribution = new Attribution(place, new MusicCredit(music, false), words, false);
        song.setMetadata(new SongMetadata(metadata.number(), metadata.title(), metadata.subtitle(), attribution));
        return song;
    }

    private static Song songWithMarking(TempoMarking marking) {
        var song = oneNoteSong();
        song.setTempo(new Tempo(Tempo.DEFAULT.beat(), Tempo.DEFAULT.beatsPerMinute(), marking));
        return song;
    }
}
