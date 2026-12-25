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

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.StaffElementRun.InsertionTarget;
import songscribe.ui.clipboard.Fragment;
import songscribe.ui.clipboard.FragmentPaste;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.keyChangeAt;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * An edit that strands a key change removes it, reports nothing, and is undone in one step. A plain
 * barline in front of the key change goes with it, and any other bar stays. Which bars those are is
 * the subject of {@link StaffElementRunTest.RestatedKeyChanges}.
 */
class StrandedKeyChangeRemovalTest extends UnitTest {

    /** Stands in a notation for the bar in front of the key change that the edit strands. */
    private static final String BAR = "BAR";

    private static final String PLAIN_BARLINE = "|";

    private static final List<String> BARS_THAT_STAY = List.of(":|", "||", "|a");

    private static final String EMPTY_LINE = "";

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int THIRD_LINE = 2;

    private static final int AFTER_FIRST_NOTE = 1;
    private static final int KEY_CHANGE_INDEX = 2;

    /**
     * An edit of a song that starts in {@link Key#NO_ACCIDENTALS}.
     *
     * @param notations    the lines, in the compact notation of
     *                     {@link SongFactory#addCompactElements}, with {@link #BAR} in one
     * @param barLineIndex the index of the line that holds {@link #BAR}
     * @param edit         runs inside a modification bracket
     */
    private record EditCase(
        String description, List<String> notations, int barLineIndex, Consumer<Song> edit
    ) {}

    private record RemovalCase(EditCase edit, String bar) {

        Song song() {
            return compactSong(
                Key.NO_ACCIDENTALS,
                edit.notations().stream().map(notation -> notation.replace(BAR, bar)).toArray(String[]::new));
        }

        boolean barStays() {
            return BARS_THAT_STAY.contains(bar);
        }

        @Override
        public String toString() {
            return edit.description() + ", behind " + bar;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("removalCases")
    void testTheKeyChangeGoesWithOnlyAPlainBarlineUnreportedAndOneUndoRestoresTheSong(RemovalCase testCase) {
        var song = testCase.song();
        var line = song.getLine(testCase.edit().barLineIndex());
        var stranded = line.getElements().stream()
            .filter(KeyChangeElement.class::isInstance)
            .findFirst()
            .orElseThrow();
        var bar = line.getElement(line.getElementIndex(stranded) - 1);
        var annotation = bar.findAttachment(AttachmentKind.ANNOTATION);
        var before = SongReading.from(song);

        ReportRecorder.whileRecording(reportRecorder -> {
            BatchRecorder.whileRecording(song, batchRecorder -> {
                song.withModification(() -> testCase.edit().edit().accept(song));

                assertThat(line.getElements()).doesNotContain(stranded);
                assertThat(line.getElements().contains(bar)).as("the bar stays").isEqualTo(testCase.barStays());
                assertThat(bar.findAttachment(AttachmentKind.ANNOTATION)).isSameAs(annotation);
                assertThat(reportRecorder.reports()).isEmpty();
                assertThat(batchRecorder.edits()).hasSize(1);

                batchRecorder.edits().getFirst().undo();

                assertThat(SongReading.from(song)).isEqualTo(before);
            });
        });
    }

    static Stream<RemovalCase> removalCases() {
        return editCases().flatMap(edit -> Stream.concat(Stream.of(PLAIN_BARLINE), BARS_THAT_STAY.stream())
                                                 .map(bar -> new RemovalCase(edit, bar)));
    }

    private static Stream<EditCase> editCases() {
        return Stream.of(
            new EditCase("a line key change strands a key change on its own line",
                List.of("N BAR K:ONE_SHARP N", EMPTY_LINE), FIRST_LINE,
                song -> writeKey(new KeyChangeSite.LineKey(song.getLine(FIRST_LINE)), Key.ONE_SHARP)),
            new EditCase("a line key change strands a key change on the next line",
                List.of("N", "N BAR K:ONE_SHARP N", EMPTY_LINE), SECOND_LINE,
                song -> writeKey(new KeyChangeSite.LineKey(song.getLine(FIRST_LINE)), Key.ONE_SHARP)),
            new EditCase("an inserted key change strands a later one",
                List.of("N N BAR K:ONE_SHARP N", EMPTY_LINE), FIRST_LINE,
                song -> writeKey(
                    new KeyChangeSite.NewPosition(song.getLine(FIRST_LINE), AFTER_FIRST_NOTE), Key.ONE_SHARP)),
            new EditCase("a key change is set to the key in front of it",
                List.of("N BAR K:ONE_SHARP N", EMPTY_LINE), FIRST_LINE,
                song -> writeKey(
                    new KeyChangeSite.ExistingKeyChange(keyChangeAt(song.getLine(FIRST_LINE), KEY_CHANGE_INDEX)),
                    Key.NO_ACCIDENTALS)),
            new EditCase("a deleted line strands a key change on the line after it",
                List.of("N", "N | K:ONE_SHARP N", "N BAR K:NO_ACCIDENTALS N", EMPTY_LINE), THIRD_LINE,
                song -> song.deleteLine(SECOND_LINE)),
            new EditCase("a deleted key change strands a key change on the next line",
                List.of("N | K:ONE_SHARP N", "N BAR K:NO_ACCIDENTALS N", EMPTY_LINE), SECOND_LINE,
                song -> {
                    var line = song.getLine(FIRST_LINE);
                    line.deleteElements(line.effectiveRange(ElementRange.single(KEY_CHANGE_INDEX)));
                }),
            new EditCase("a pasted key change strands a later one on its line",
                List.of("N N BAR K:ONE_SHARP N", EMPTY_LINE), FIRST_LINE,
                StrandedKeyChangeRemovalTest::pasteKeyChange),
            new EditCase("a pasted key change strands a key change on the next line",
                List.of("N N", "N BAR K:ONE_SHARP N", EMPTY_LINE), SECOND_LINE,
                StrandedKeyChangeRemovalTest::pasteKeyChange)
        );
    }

    private static void writeKey(KeyChangeSite site, Key key) {
        KeyEdit.of(site, key).apply();
    }

    private static void pasteKeyChange(Song song) {
        var fragment = new Fragment(List.of(singleBarline(), keyChange(Key.ONE_SHARP), crotchet()), List.of());

        FragmentPaste.paste(
            song.getLine(FIRST_LINE),
            new InsertionTarget.AtIndex(AFTER_FIRST_NOTE),
            new Fragment.Reduction(fragment, List.of()));
    }
}
