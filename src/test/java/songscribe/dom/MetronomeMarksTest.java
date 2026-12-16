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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.ElementField;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactElement;
import static songscribe.dom.SongFactory.loadSongOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.TempoSongs.NO_MARK;
import static songscribe.dom.TempoSongs.beatChange;
import static songscribe.dom.TempoSongs.lines;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.dom.TempoSongs.marks;
import static songscribe.dom.TempoSongs.songOf;
import static songscribe.dom.TempoSongs.songOfElements;
import static songscribe.dom.TempoSongs.tempo;
import static songscribe.dom.TempoSongs.tempoChange;

/**
 * {@link MetronomeMarks#settle} as it holds when an edit's modification bracket closes and when a
 * load ends: a redundant tempo change or beat change is removed, and so is a mark on the song's
 * first element. Each removal is reported under the heading of its kind on its line, and one undo
 * of an edit restores the marks and the edit together.
 *
 * <p>Every song starts at {@link Tempo#DEFAULT}, and its marks are {@link TempoSongs}'.
 */
class MetronomeMarksTest extends UnitTest {

    private static final Tempo SONG_TEMPO = Tempo.DEFAULT;

    private static final int SONG_BPM = SONG_TEMPO.beatsPerMinute().value();
    private static final int SLOWER_STEP_BPM = 20;
    private static final int SLOWER_BPM = SONG_BPM - SLOWER_STEP_BPM;
    private static final int SECTION_END_BPM = SONG_BPM - SLOWER_STEP_BPM / 2;

    /** A minim beat at this speed is as fast as the song's crotchet beat. */
    private static final int MINIM_BPM = SONG_BPM / 2;

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    private static final String GRACE_NOTE_TOKEN = "g3";
    private static final String HOST_TOKEN = "5";
    private static final int GRACE_NOTE_INDEX = 0;
    private static final int HOST_INDEX = 1;

    /**
     * @param description the case, as the test's display name
     * @param song        builds the song before the edit
     * @param edit        the edit, which runs inside a modification bracket
     * @param removals    the marks that the edit makes redundant, in song order
     */
    private record RedundantEditCase(
        String description,
        Supplier<Song> song,
        Consumer<Song> edit,
        List<Removal> removals
    ) {}

    /**
     * @param location  where the removed mark stands after the edit
     * @param heading   the heading its removal is reported under
     * @param reason the reason the removal gives
     */
    private record Removal(ElementLocation location, ChangeHeading heading, ChangeReason reason) {

        ReportedChange report() {
            var line = location.lineIndex();

            return new ReportedChange(heading, reason, new LineRange(line, line));
        }
    }

    private static Removal redundantTempoChange(int lineIndex, int elementIndex) {
        return new Removal(
            new ElementLocation(lineIndex, elementIndex), ChangeHeading.TEMPO_CHANGES_REMOVED,
            ChangeReason.General.TEMPO_CHANGE_REDUNDANT);
    }

    /** The state of a song that an undo must restore. */
    private record Shape(List<List<ElementType>> types, List<@Nullable Object> marks, Tempo tempo) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("redundantEditCases")
    void testAnEditThatMakesAMarkRedundantRemovesAndReportsItAndOneUndoRestoresTheSong(RedundantEditCase testCase) {
        var song = testCase.song().get();
        var before = shapeOf(song);
        var recorder = new BatchRecorder();

        try {
            ReportRecorder.whileRecording(reports -> {
                song.edit(null, () -> testCase.edit().accept(song));

                for (var removal : testCase.removals()) {
                    assertThat(song.elementAt(removal.location()).findAttachment(AttachmentKind.METRONOME)).isNull();
                }

                assertThat(TempoMap.of(song).redundantMarks()).isEmpty();
                assertThat(reports.reports()).singleElement()
                    .isEqualTo(testCase.removals().stream().map(Removal::report).toList());
            });

            assertThat(recorder.batches()).hasSize(1);

            recorder.edits().getFirst().undo();

            assertThat(shapeOf(song)).isEqualTo(before);
        } finally {
            recorder.dispose();
        }
    }

    static Stream<RedundantEditCase> redundantEditCases() {
        return Stream.of(
            new RedundantEditCase("removing a tempo change",
                () -> songOf(SONG_TEMPO, lines(marks(
                    NO_MARK, tempoChange(BeatUnit.CROTCHET, SLOWER_BPM), tempoChange(BeatUnit.CROTCHET, SONG_BPM)))),
                song -> removeMark(song, new ElementLocation(FIRST_LINE, 1)),
                List.of(redundantTempoChange(FIRST_LINE, 2))),

            new RedundantEditCase("removing a beat change",
                () -> songOf(SONG_TEMPO, lines(marks(
                    NO_MARK,
                    beatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET),
                    tempoChange(BeatUnit.CROTCHET, SONG_BPM)))),
                song -> removeMark(song, new ElementLocation(FIRST_LINE, 1)),
                List.of(redundantTempoChange(FIRST_LINE, 2))),

            new RedundantEditCase("removing a tempo change that makes a beat change redundant",
                () -> songOf(SONG_TEMPO, lines(marks(
                    NO_MARK,
                    tempoChange(BeatUnit.MINIM, MINIM_BPM),
                    beatChange(BeatUnit.CROTCHET, BeatUnit.CROTCHET)))),
                song -> removeMark(song, new ElementLocation(FIRST_LINE, 1)),
                List.of(new Removal(new ElementLocation(FIRST_LINE, 2), ChangeHeading.BEAT_CHANGES_REMOVED,
                    ChangeReason.General.BEAT_CHANGE_REDUNDANT))),

            new RedundantEditCase("deleting a note that holds a tempo change",
                () -> songOf(SONG_TEMPO, lines(marks(
                    NO_MARK, tempoChange(BeatUnit.CROTCHET, SLOWER_BPM), NO_MARK,
                    tempoChange(BeatUnit.CROTCHET, SONG_BPM)))),
                song -> {
                    var line = song.getLine(FIRST_LINE);

                    line.deleteRange(line.effectiveRange(ElementRange.single(1)));
                },
                List.of(redundantTempoChange(FIRST_LINE, 2))),

            new RedundantEditCase("deleting a line that holds a tempo change",
                () -> songOf(SONG_TEMPO, lines(
                    marks(NO_MARK, NO_MARK),
                    marks(tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)),
                    marks(tempoChange(BeatUnit.CROTCHET, SONG_BPM)))),
                song -> song.deleteLine(SECOND_LINE),
                List.of(redundantTempoChange(SECOND_LINE, 0))),

            new RedundantEditCase("changing the song's tempo to that of a tempo change",
                () -> songOf(SONG_TEMPO, lines(marks(NO_MARK, tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)))),
                song -> song.setTempo(tempo(BeatUnit.CROTCHET, SLOWER_BPM)),
                List.of(redundantTempoChange(FIRST_LINE, 1))),

            new RedundantEditCase("inserting an element with a redundant tempo change",
                () -> songOf(SONG_TEMPO, lines(marks(NO_MARK, NO_MARK))),
                song -> song.getLine(FIRST_LINE).addElement(
                    1, marked(crotchet(), tempoChange(BeatUnit.CROTCHET, SONG_BPM))),
                List.of(redundantTempoChange(FIRST_LINE, 1))),

            new RedundantEditCase("deleting the closing repeat of a section that holds a repeat restatement",
                () -> songOfElements(SONG_TEMPO, List.of(List.of(
                    crotchet(),
                    repeatLeft(),
                    marked(crotchet(), tempoChange(BeatUnit.CROTCHET, SONG_BPM)),
                    marked(crotchet(), tempoChange(BeatUnit.CROTCHET, SECTION_END_BPM)),
                    repeatRight(),
                    crotchet()))),
                song -> {
                    var line = song.getLine(FIRST_LINE);

                    line.deleteRange(line.effectiveRange(ElementRange.single(4)));
                },
                List.of(redundantTempoChange(FIRST_LINE, 2))),

            new RedundantEditCase("removing a tempo change on each of two lines",
                () -> songOf(SONG_TEMPO, lines(
                    marks(NO_MARK, tempoChange(BeatUnit.CROTCHET, SLOWER_BPM), tempoChange(BeatUnit.CROTCHET, SONG_BPM)),
                    marks(NO_MARK, tempoChange(BeatUnit.CROTCHET, SLOWER_BPM), tempoChange(BeatUnit.CROTCHET, SONG_BPM)))),
                song -> {
                    removeMark(song, new ElementLocation(FIRST_LINE, 1));
                    removeMark(song, new ElementLocation(SECOND_LINE, 1));
                },
                List.of(redundantTempoChange(FIRST_LINE, 2), redundantTempoChange(SECOND_LINE, 2)))
        );
    }

    @Test
    void testAnEditAfterWhichTheSamePitchRuleDeletesTheFirstGraceNoteRemovesAndReportsTheMarkOfItsHost() {
        var mark = tempoChange(BeatUnit.CROTCHET, SLOWER_BPM);
        var song = songOfElements(SONG_TEMPO, List.of(List.of(
            compactElement(GRACE_NOTE_TOKEN), marked(compactElement(HOST_TOKEN), mark), crotchet())));
        var line = song.getLine(FIRST_LINE);

        ReportRecorder.whileRecording(reports -> {
            song.edit(null, () -> {
                var host = line.noteAt(HOST_INDEX);
                var graceStaffPosition = line.noteAt(GRACE_NOTE_INDEX).getStaffPosition();

                line.modifyElement(HOST_INDEX, EnumSet.of(ElementField.PITCH, ElementField.ACCIDENTAL), () -> {
                    host.setStaffPosition(graceStaffPosition);
                    host.adopt();
                });
            });

            assertThat(line.getElement(GRACE_NOTE_INDEX).getType().isGraceNote()).as("the grace note is gone").isFalse();
            assertThat(line.getElement(GRACE_NOTE_INDEX).findAttachment(AttachmentKind.METRONOME)).isNull();
            assertThat(song.getTempo()).as("the song's tempo does not change").isEqualTo(SONG_TEMPO);
            assertThat(reports.reports().stream().flatMap(List::stream).toList())
                .contains(new ReportedChange(
                    ChangeHeading.TEMPO_CHANGES_REMOVED,
                    ChangeReason.General.MARK_FIRST_ELEMENT,
                    new LineRange(FIRST_LINE, FIRST_LINE)));
        });
    }

    @Test
    void testALoadRemovesARedundantTempoChangeAndARedundantBeatChangeAndReportsBothOnTheirLines()
        throws RefusedSongException {
        var loaded = loadSongOfLines(List.of(
            List.of(crotchet(), marked(crotchet(), tempoChange(SONG_TEMPO.beat(), SONG_BPM))),
            List.of(
                marked(crotchet(), beatChange(BeatUnit.CROTCHET, BeatUnit.CROTCHET)),
                marked(crotchet(), tempoChange(SONG_TEMPO.beat(), SLOWER_BPM)))));
        var song = loaded.song();

        assertThat(song.getLine(FIRST_LINE).getElement(1).findAttachment(AttachmentKind.METRONOME)).isNull();
        assertThat(song.getLine(SECOND_LINE).getElement(0).findAttachment(AttachmentKind.METRONOME)).isNull();
        assertThat(song.getLine(SECOND_LINE).getElement(1).findAttachment(AttachmentKind.METRONOME))
            .as("a mark that changes the tempo stays")
            .isNotNull();
        assertThat(loaded.report().changes()).containsExactly(
            new ReportedChange(
                ChangeHeading.TEMPO_CHANGES_REMOVED,
                ChangeReason.General.TEMPO_CHANGE_REDUNDANT,
                new LineRange(FIRST_LINE, FIRST_LINE)),
            new ReportedChange(
                ChangeHeading.BEAT_CHANGES_REMOVED,
                ChangeReason.General.BEAT_CHANGE_REDUNDANT,
                new LineRange(SECOND_LINE, SECOND_LINE)));
    }

    @Test
    void testALoadRemovesAndReportsAMarkOnTheFirstElementAndTheSongsTempoDoesNotChange()
        throws RefusedSongException {
        var loaded = loadSongOfLines(List.of(List.of(
            marked(crotchet(), tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)), crotchet())));
        var song = loaded.song();

        assertThat(song.getLine(FIRST_LINE).getElement(0).findAttachment(AttachmentKind.METRONOME)).isNull();
        assertThat(song.getTempo()).isEqualTo(SONG_TEMPO);
        assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.TEMPO_CHANGES_REMOVED,
            ChangeReason.General.MARK_FIRST_ELEMENT,
            new LineRange(FIRST_LINE, FIRST_LINE)));
    }

    private static void removeMark(Song song, ElementLocation location) {
        var line = song.getLine(location.lineIndex());
        var element = song.elementAt(location);

        line.modifyElement(
            location.elementIndex(), ElementField.METRONOME, () -> element.removeAttachment(AttachmentKind.METRONOME));
    }

    private static Shape shapeOf(Song song) {
        var types = new ArrayList<List<ElementType>>();
        var marks = new ArrayList<@Nullable Object>();

        for (var line : song.getLines()) {
            types.add(line.getElements().stream().map(StaffElement::getType).toList());

            for (var element : line.getElements()) {
                marks.add(switch (element.findAttachment(AttachmentKind.METRONOME)) {
                    case null -> null;
                    case TempoChangeAttachment tempoChange -> tempoChange.getTempo();
                    case BeatChangeAttachment beatChangeAttachment -> beatChangeAttachment.getBeatChange();
                });
            }
        }

        return new Shape(types, marks, song.getTempo());
    }
}
