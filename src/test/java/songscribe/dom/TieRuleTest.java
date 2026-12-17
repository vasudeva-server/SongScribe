/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.dom;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static songscribe.dom.LineEdits.move;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * {@link TieRule#apply}: when the outermost modification bracket closes, each tie on a line the
 * edit touched, or on the line before one, stays only while {@link Tie#judge} finds it to hold.
 * Each tie removed is reported with its reason and its lines, and no beam stays over both notes of
 * a tie that stays.
 */
class TieRuleTest extends UnitTest {

    /** The staff position every tied note starts at. */
    private static final int TIED = 3;

    /** Another staff position, at a different pitch. */
    private static final int OTHER = 4;

    private static final int ANCHOR = 0;
    private static final int END = 1;
    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    /**
     * The place of a removal when the edit leaves the tie from the first line with no element to
     * reach in another line.
     */
    private static final LineRange ON_FIRST_LINE = new LineRange(FIRST_LINE, FIRST_LINE);

    /**
     * The place of a removal when the edit leaves the tie from the first line with an element to
     * reach in the second.
     */
    private static final LineRange ACROSS_THE_LINE_BREAK = new LineRange(FIRST_LINE, SECOND_LINE);

    /** A line with a tie from its first note to its second, and a note after them. */
    private static final String TIED_PAIR = TIED + " ~ " + TIED + " " + OTHER;

    /** A line of two quavers, which a beam can join. */
    private static final String QUAVER_PAIR = "Q Q";

    /**
     * One edit to the line {@link #TIED_PAIR} builds, and what it leaves of the tie.
     *
     * @param description the edit, as the test's display name
     * @param edit        makes the edit, inside a modification bracket
     * @param endIndex    the index the tie from the first element ends on afterwards, or
     *                    {@code null} when the first element is no longer tied
     * @param reason      the reason the rule reports the removal under
     *                    {@link ChangeHeading#TIES_REMOVED}, or {@code null} when the edit
     *                    reports no tie
     */
    private record EditCase(
        String description, Consumer<Line> edit, @Nullable Integer endIndex, @Nullable ChangeReason reason
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("editCases")
    void testAnEditKeepsATieOnTheLineItEditsOnlyWhileTheTieHolds(EditCase testCase) {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED_PAIR);
        var line = song.getLine(FIRST_LINE);

        ReportRecorder.whileRecording(reports -> {
            song.withModification(() -> testCase.edit().accept(line));

            var first = (NoteElement) line.getElement(ANCHOR);
            var expectedEnd = testCase.endIndex();

            assertTieReport(reports, testCase.reason(), ON_FIRST_LINE);

            if (expectedEnd == null) {
                assertThat(first.isTiedToNext()).as("the tie is removed, not only broken").isFalse();
                return;
            }

            var tie = first.tie();

            assertThat(tie).isNotNull();
            assertThat(tie.end()).isSameAs(line.getElement(expectedEnd));
        });
    }

    /**
     * Asserts that the reports hold one tie removal under {@code reason}, placed on
     * {@code where}, or none when {@code reason} is {@code null}.
     */
    private static void assertTieReport(
        ReportRecorder reports, @Nullable ChangeReason reason, @Nullable LineRange where
    ) {
        var tieEntries = reports.reports().stream()
            .flatMap(List::stream)
            .filter(change -> change.heading().equals(ChangeHeading.TIES_REMOVED))
            .toList();

        if (reason == null) {
            assertThat(tieEntries).as("the edit reports no tie").isEmpty();
            return;
        }

        assertThat(tieEntries).singleElement()
            .extracting(ReportedChange::reason, ReportedChange::where)
            .containsExactly(reason, where);
    }

    static Stream<EditCase> editCases() {
        return Stream.of(
            new EditCase("moving one note to another pitch removes it",
                line -> move(line, END, OTHER), null, Tie.Judgment.Reason.NOT_HELD),
            new EditCase("moving both notes to one new pitch keeps it",
                line -> {
                    move(line, ANCHOR, OTHER);
                    move(line, END, OTHER);
                },
                END, null),
            new EditCase("a same-pitch note inserted between them keeps it, ending on that note",
                line -> line.addElement(END, note(TIED)), END, null),
            new EditCase("a note at another pitch inserted between them removes it",
                line -> line.addElement(END, note(OTHER)), null, Tie.Judgment.Reason.NOT_HELD),
            new EditCase("replacing the end with a rest removes it, with no note following",
                line -> line.setElement(END, crotchetRest()),
                null, Tie.Judgment.Reason.NO_FOLLOWING_NOTE)
        );
    }

    @Test
    void testATiedNoteInsertedInsideABeamKeepsItsTieAndTheBeamGoes() {
        var song = compactSong(Key.NO_ACCIDENTALS, QUAVER_PAIR);
        var line = song.getLine(FIRST_LINE);
        var pitch = ((NoteElement) line.getElement(END)).getStaffPosition().value();
        var tied = quaver(pitch, Stem.AUTO);

        addWithoutTracking(song, () -> beamOver(line, new ElementRange(ANCHOR, END)));

        ReportRecorder.whileRecording(reports -> {
            song.withModification(() -> {
                line.addElement(END, tied);
                line.addTie(tied);
            });

            assertThat(tied.isTiedTo((NoteElement) line.getElement(END + 1)))
                .as("the tie stays on its notes").isTrue();
            assertThat(line.spanRegistry().findBeamAt(END)).as("no beam holds both tied notes").isNull();
            assertThat(reports.reports()).singleElement().satisfies(entries ->
                assertThat(entries)
                    .extracting(ReportedChange::heading, ReportedChange::reason)
                    .containsExactly(tuple(
                        ChangeHeading.BEAMS_REMOVED,
                        ChangeReason.General.BEAM_TIED_NOTES)));
        });
    }

    /**
     * An edit that leaves the first line as it is, and breaks the tie from that line's last note
     * into the second line.
     *
     * @param description the edit, as the test's display name
     * @param lines       the song's lines in compact notation; the first line ends in {@code ~}, so
     *                    its last note is tied to the second line's first
     * @param edit        makes the edit, inside a modification bracket
     * @param reason      the reason the rule reports the removal under
     *                    {@link ChangeHeading#TIES_REMOVED}
     * @param where       the place the rule reports the removal at
     */
    private record CrossLineCase(
        String description, String[] lines, Consumer<Song> edit, ChangeReason reason, LineRange where
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("crossLineCases")
    void testAnEditAfterTheLineOfAnAnchorRemovesTheTieItBreaks(CrossLineCase testCase) {
        var song = compactSong(Key.NO_ACCIDENTALS, testCase.lines());
        var firstLine = song.getLine(FIRST_LINE);
        var anchor = (NoteElement) firstLine.getElement(firstLine.elementCount() - 1);

        assertThat(anchor.isTiedTo((NoteElement) song.getLine(SECOND_LINE).getElement(ANCHOR)))
            .as("the fixture reaches the case only if the tie crosses into the second line")
            .isTrue();

        ReportRecorder.whileRecording(reports -> {
            song.withModification(() -> testCase.edit().accept(song));

            assertThat(anchor.isTiedToNext()).isFalse();
            assertTieReport(reports, testCase.reason(), testCase.where());
        });
    }

    static Stream<CrossLineCase> crossLineCases() {
        return Stream.of(
            new CrossLineCase("moving the next line's first note to another pitch removes it",
                new String[] {TIED + " ~", TIED + " " + OTHER},
                song -> move(song.getLine(SECOND_LINE), ANCHOR, OTHER),
                Tie.Judgment.Reason.NOT_HELD, ACROSS_THE_LINE_BREAK),
            new CrossLineCase("inserting an empty line between the two lines removes it, with no note following",
                new String[] {TIED + " ~", "" + TIED},
                song -> song.insertEmptyLine(SECOND_LINE),
                Tie.Judgment.Reason.NO_FOLLOWING_NOTE, ON_FIRST_LINE)
        );
    }
}
