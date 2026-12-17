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
package songscribe.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import songscribe.UnitTest;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ChangeHeading;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.LineRange;
import songscribe.dom.MarkDamage;
import songscribe.dom.NoteElement;
import songscribe.dom.ReportedChange;
import songscribe.dom.SongFactory;
import songscribe.dom.SongLoad;
import songscribe.dom.SongNumber;
import songscribe.dom.TempoChangeAttachment;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.originalDocument;
import static songscribe.io.XmlFixtures.originalNewline;
import static songscribe.io.XmlFixtures.originalNote;
import static songscribe.io.XmlFixtures.originalTempoChange;

/**
 * {@link LegacySongLoader#load} on a version 1.0 file: the notes, the header and the tempo changes
 * that {@code OriginalBodyReader} places by their positions in the run of notes.
 */
class OriginalVersionReadTest extends UnitTest {

    private static final int SONG_NUMBER = 7;
    private static final String SONG_TITLE = "Morning Song";
    private static final int SHARPS_IN_KEY = 2;

    private static final int SONG_TEMPO_SPEED = 100;
    private static final int CHANGED_TEMPO_SPEED = 140;

    private static final int FIRST_NOTE_POSITION_SP = 2;
    private static final int SECOND_NOTE_POSITION_SP = -1;
    private static final int THIRD_NOTE_POSITION_SP = 3;
    private static final int FOURTH_NOTE_POSITION_SP = 0;

    private static final int SONG_TEMPO_POSITION = 0;
    private static final int SECOND_LINE_SECOND_NOTE_POSITION = 4;
    private static final int POSITION_AFTER_LAST_NOTE = 5;

    private static final int FIRST_LINE_INDEX = 0;
    private static final int SECOND_LINE_INDEX = 1;

    private static final String HEADER_TAGS = element(LineIO.XML_KEYS, String.valueOf(SHARPS_IN_KEY))
        + element(LineIO.XML_KEYTYPE, "SHARPS")
        + element(SongIO.XML_NUMBER, String.valueOf(SONG_NUMBER))
        + element(SongIO.XML_TITLE, SONG_TITLE);

    private static final String TWO_LINES_OF_TWO_NOTES = originalNote(FIRST_NOTE_POSITION_SP)
        + originalNote(SECOND_NOTE_POSITION_SP)
        + originalNewline()
        + originalNote(THIRD_NOTE_POSITION_SP)
        + originalNote(FOURTH_NOTE_POSITION_SP);

    @Test
    void testTheNotesOfEachLineAndTheHeaderAreRead(@TempDir Path directory) throws IOException {
        var song = load(directory, originalDocument(HEADER_TAGS, TWO_LINES_OF_TWO_NOTES)).song();

        assertThat(notePositions(song.getLine(FIRST_LINE_INDEX)))
            .containsExactly(FIRST_NOTE_POSITION_SP, SECOND_NOTE_POSITION_SP);
        assertThat(notePositions(song.getLine(SECOND_LINE_INDEX)))
            .containsExactly(THIRD_NOTE_POSITION_SP, FOURTH_NOTE_POSITION_SP);
        assertThat(song.getMetadata().number()).isEqualTo(SongNumber.of(String.valueOf(SONG_NUMBER)));
        assertThat(song.getMetadata().title().text()).isEqualTo(SONG_TITLE);
        assertThat(song.getStartingKey()).isEqualTo(Key.ofFifths(SHARPS_IN_KEY));
    }

    @Test
    void testATempoChangeAtPositionZeroIsTheTempoOfTheSongAndOneOnANoteIsOnThatNote(@TempDir Path directory)
        throws IOException {
        var document = originalDocument(
            HEADER_TAGS,
            TWO_LINES_OF_TWO_NOTES,
            originalTempoChange(SONG_TEMPO_POSITION, SONG_TEMPO_SPEED),
            originalTempoChange(SECOND_LINE_SECOND_NOTE_POSITION, CHANGED_TEMPO_SPEED));

        var loaded = load(directory, document);
        var song = loaded.song();
        var changed = song.getLine(SECOND_LINE_INDEX).getElements().stream()
            .filter(element -> element.findAttachment(AttachmentKind.METRONOME) != null)
            .toList();

        assertThat(song.getTempo().beatsPerMinute().value()).isEqualTo(SONG_TEMPO_SPEED);
        assertThat(changed).hasSize(1);
        assertThat(changed.getFirst()).isSameAs(song.getLine(SECOND_LINE_INDEX).getElement(1));
        assertThat(changed.getFirst().findAttachment(AttachmentKind.METRONOME))
            .isInstanceOfSatisfying(
                TempoChangeAttachment.class,
                tempoChange -> assertThat(tempoChange.getTempo().beatsPerMinute().value())
                    .isEqualTo(CHANGED_TEMPO_SPEED));
        assertThat(song.getLine(FIRST_LINE_INDEX).getElements())
            .noneMatch(element -> element.findAttachment(AttachmentKind.METRONOME) != null);
        assertThat(loaded.report().isEmpty()).isTrue();
    }

    @Test
    void testATempoChangeAfterTheLastNoteIsDroppedAndReportedOnTheLastLine(@TempDir Path directory)
        throws IOException {
        var document = originalDocument(
            HEADER_TAGS,
            TWO_LINES_OF_TWO_NOTES,
            originalTempoChange(POSITION_AFTER_LAST_NOTE, CHANGED_TEMPO_SPEED));

        var loaded = load(directory, document);
        var song = loaded.song();

        for (var index = 0; index < song.lineCount(); index++) {
            assertThat(song.getLine(index).getElements())
                .noneMatch(element -> element.findAttachment(AttachmentKind.METRONOME) != null);
        }

        assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.TEMPO_CHANGES_REMOVED,
            MarkDamage.UNBOUND,
            new LineRange(SECOND_LINE_INDEX, SECOND_LINE_INDEX)));
    }

    private static SongLoad.LoadedSong load(Path directory, String document) throws IOException {
        var file = directory.resolve("original.mssw");
        Files.writeString(file, document);

        var result = LegacySongLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH);

        assertThat(result).isInstanceOf(SongLoadResult.Success.class);
        return ((SongLoadResult.Success) result).loaded();
    }

    private static List<Integer> notePositions(Line line) {
        return line.getElements().stream()
            .filter(NoteElement.class::isInstance)
            .map(note -> ((NoteElement) note).getStaffPosition().value())
            .toList();
    }
}
