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
import songscribe.dom.ElementWrite;
import songscribe.dom.Song;
import songscribe.dom.SongMetadataFactory;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;

/**
 * A text with characters that an XML document cannot hold enters a song without them, and the saved
 * song opens again with the same text. There is one row for each type or setter that cleans its own
 * text; the title stands for each text that goes through {@code StringUtils.processText}.
 */
class UnstorableCharacterRoundTripTest extends UnitTest {

    private static final String PASTED_TEXT = "Dol\u0001ce￾";

    private static final String STORED_TEXT = "Dolce";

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
            new TextCase("the Bengali lyrics",
                text -> {
                    var song = oneNoteSong();
                    song.setBanglaLyrics(text);
                    return song;
                },
                Song::getBanglaLyrics),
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

    private static Song songWithMarking(TempoMarking marking) {
        var song = oneNoteSong();
        song.setTempo(new Tempo(Tempo.DEFAULT.beat(), Tempo.DEFAULT.beatsPerMinute(), marking));
        return song;
    }
}
