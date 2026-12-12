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
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.ElementField;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.BatchReplay.NO_FONT_CHANGES;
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
 * The redundant-mark rule ({@link RedundantMarkRule}) as it holds when an edit's modification
 * bracket closes: an edit that makes a tempo change or a beat change redundant removes that mark,
 * reports it under the heading of its kind on its line, and one undo restores the mark and the edit
 * together.
 *
 * <p>Every song starts at {@link Tempo#DEFAULT}, and its marks are {@link TempoSongs}'.
 */
class RedundantMarkRuleTest extends UnitTest {

    private static final Tempo SONG_TEMPO = Tempo.DEFAULT;

    private static final int SONG_BPM = 120;
    private static final int SLOWER_BPM = 100;
    private static final int SLOWEST_BPM = 90;
    private static final int MINIM_BPM = 60;

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    /**
     * @param description the case, as the test's display name
     * @param song        builds the song before the edit
     * @param edit        the edit, which runs inside a modification bracket
     * @param redundant   where the mark that the edit makes redundant stands after the edit
     * @param heading     the heading its removal is reported under
     * @param reasonKey   the {@link Strings} key of the reason the removal gives
     */
    private record RedundantEditCase(
        String description,
        Supplier<Song> song,
        Consumer<Song> edit,
        ElementLocation redundant,
        ChangeHeading heading,
        String reasonKey
    ) {}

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
                song.withModification(() -> testCase.edit().accept(song));

                var line = testCase.redundant().lineIndex();

                assertThat(song.elementAt(testCase.redundant()).findAttachment(AttachmentKind.METRONOME)).isNull();
                assertThat(TempoMap.of(song).redundantMarks()).isEmpty();
                assertThat(reports.reports()).singleElement().isEqualTo(List.of(new ReportedChange(
                    testCase.heading(), Strings.get(testCase.reasonKey()), new LineRange(line, line))));
            });

            assertThat(recorder.batches()).hasSize(1);

            MutationReplayer.undoBatch(song, NO_FONT_CHANGES, recorder.batches().getFirst());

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
                new ElementLocation(FIRST_LINE, 2), ChangeHeading.TEMPO_CHANGES_REMOVED,
                Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT),

            new RedundantEditCase("removing a beat change",
                () -> songOf(SONG_TEMPO, lines(marks(
                    NO_MARK,
                    beatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET),
                    tempoChange(BeatUnit.CROTCHET, SONG_BPM)))),
                song -> removeMark(song, new ElementLocation(FIRST_LINE, 1)),
                new ElementLocation(FIRST_LINE, 2), ChangeHeading.TEMPO_CHANGES_REMOVED,
                Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT),

            new RedundantEditCase("removing a tempo change that makes a beat change redundant",
                () -> songOf(SONG_TEMPO, lines(marks(
                    NO_MARK,
                    tempoChange(BeatUnit.MINIM, MINIM_BPM),
                    beatChange(BeatUnit.CROTCHET, BeatUnit.CROTCHET)))),
                song -> removeMark(song, new ElementLocation(FIRST_LINE, 1)),
                new ElementLocation(FIRST_LINE, 2), ChangeHeading.BEAT_CHANGES_REMOVED,
                Strings.REPORT_REASON_BEAT_CHANGE_REDUNDANT),

            new RedundantEditCase("deleting a note that holds a tempo change",
                () -> songOf(SONG_TEMPO, lines(marks(
                    NO_MARK, tempoChange(BeatUnit.CROTCHET, SLOWER_BPM), NO_MARK,
                    tempoChange(BeatUnit.CROTCHET, SONG_BPM)))),
                song -> {
                    var line = song.getLine(FIRST_LINE);

                    line.deleteRange(line.effectiveRange(ElementRange.single(1)));
                },
                new ElementLocation(FIRST_LINE, 2), ChangeHeading.TEMPO_CHANGES_REMOVED,
                Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT),

            new RedundantEditCase("deleting a line that holds a tempo change",
                () -> songOf(SONG_TEMPO, lines(
                    marks(NO_MARK, NO_MARK),
                    marks(tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)),
                    marks(tempoChange(BeatUnit.CROTCHET, SONG_BPM)))),
                song -> song.deleteLine(SECOND_LINE),
                new ElementLocation(SECOND_LINE, 0), ChangeHeading.TEMPO_CHANGES_REMOVED,
                Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT),

            new RedundantEditCase("changing the song's tempo to that of a tempo change",
                () -> songOf(SONG_TEMPO, lines(marks(NO_MARK, tempoChange(BeatUnit.CROTCHET, SLOWER_BPM)))),
                song -> song.setTempo(tempo(BeatUnit.CROTCHET, SLOWER_BPM)),
                new ElementLocation(FIRST_LINE, 1), ChangeHeading.TEMPO_CHANGES_REMOVED,
                Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT),

            new RedundantEditCase("inserting an element with a redundant tempo change",
                () -> songOf(SONG_TEMPO, lines(marks(NO_MARK, NO_MARK))),
                song -> song.getLine(FIRST_LINE).addElement(
                    1, marked(crotchet(), tempoChange(BeatUnit.CROTCHET, SONG_BPM))),
                new ElementLocation(FIRST_LINE, 1), ChangeHeading.TEMPO_CHANGES_REMOVED,
                Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT),

            new RedundantEditCase("deleting the closing repeat of a section that holds a repeat restatement",
                () -> songOfElements(SONG_TEMPO, List.of(List.of(
                    crotchet(),
                    repeatLeft(),
                    marked(crotchet(), tempoChange(BeatUnit.CROTCHET, SONG_BPM)),
                    marked(crotchet(), tempoChange(BeatUnit.CROTCHET, SLOWEST_BPM)),
                    repeatRight(),
                    crotchet()))),
                song -> {
                    var line = song.getLine(FIRST_LINE);

                    line.deleteRange(line.effectiveRange(ElementRange.single(4)));
                },
                new ElementLocation(FIRST_LINE, 2), ChangeHeading.TEMPO_CHANGES_REMOVED,
                Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT)
        );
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
