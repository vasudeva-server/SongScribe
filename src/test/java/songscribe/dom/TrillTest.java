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
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfQuavers;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * The range {@link Trill#spanningContentOf} takes from a selection: from its first main note to its
 * last, where a main note is a pitched note that is not a grace note. And the trill invariant, as
 * {@link Trill#spanning} judges a range by it and as the sweep every edit runs through
 * {@link Trill#outcomeFor} keeps it: an edit that leaves an endpoint that is not a main note, or a
 * rest or a breath mark inside the trill, removes the trill and reports the reason, and every other
 * edit keeps it.
 */
class TrillTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    /** The trill every sweep case edits around: an anchor, two interior notes and an end. */
    private static final ElementRange TRILLED = new ElementRange(1, 4);

    private static final int ANCHOR_INDEX = TRILLED.begin();
    private static final int INTERIOR_INDEX = ANCHOR_INDEX + 1;
    private static final int END_INDEX = TRILLED.end();

    /** The note just past the trill's end, where an insertion also lands outside the trill. */
    private static final int OUTSIDE_INDEX = END_INDEX + 1;

    private static final int LINE_LENGTH = OUTSIDE_INDEX + 1;

    /**
     * The elements of a line a trill is asked over, from its first element to its last.
     *
     * @param description the line, as the test's display name
     * @param elements    makes the line's elements, in order
     */
    private record RangeCase(String description, Supplier<List<StaffElement>> elements) {}

    /**
     * A selected line, and what the trill over the selection covers.
     *
     * @param description the selection, as the test's display name
     * @param elements    makes the line's elements, in order; the whole line is selected
     * @param trilled     the range the trill covers, or {@code null} when it is refused
     * @param reason      the refusal, or {@code null} when it is not
     */
    private record SelectionCase(
        String description,
        Supplier<List<StaffElement>> elements,
        @Nullable ElementRange trilled,
        @Nullable ChangeReason reason
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("selectionCases")
    void testATrillCoversTheSelectionFromItsFirstMainNoteToItsLast(SelectionCase testCase) {
        var line = lineOf(testCase.elements().get().toArray(StaffElement[]::new));
        var answer = Trill.spanningContentOf(line, wholeRangeOf(line));
        var trilled = testCase.trilled();

        if (trilled == null) {
            assertThat(answer).isInstanceOf(Spanning.Refused.class);
            assertThat(((Spanning.Refused<Trill>) answer).reason()).isEqualTo(testCase.reason());
            return;
        }

        assertThat(answer).isInstanceOf(Spanning.Spanned.class);

        var trill = ((Spanning.Spanned<Trill>) answer).span();

        assertThat(trill.getAnchorElement()).isSameAs(line.getElement(trilled.begin()));
        assertThat(trill.getEndElement()).isSameAs(line.getElement(trilled.end()));
    }

    static Stream<SelectionCase> selectionCases() {
        return Stream.of(
            new SelectionCase("notes only",
                () -> List.of(quaver(), quaver(), quaver()), new ElementRange(0, 2), null),
            new SelectionCase("a rest before the first note and a barline after the last",
                () -> List.of(crotchetRest(), quaver(), quaver(), singleBarline()), new ElementRange(1, 2), null),
            new SelectionCase("a breath mark before a single note",
                () -> List.of(breathMark(), quaver()), new ElementRange(1, 1), null),
            new SelectionCase("a grace note before the first main note and one after the last",
                () -> List.of(graceQuaver(), quaver(), quaver(), graceQuaver()), new ElementRange(1, 2), null),
            new SelectionCase("no pitched note",
                () -> List.of(crotchetRest(), crotchetRest()), null, ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new SelectionCase("a rest between the first note and the last",
                () -> List.of(crotchetRest(), quaver(), crotchetRest(), quaver()),
                null, ChangeReason.General.TRILL_REST_OR_BREATH_MARK)
        );
    }

    /**
     * A line a trill is refused over, from its first element to its last, and why.
     *
     * @param description the line, as the test's display name
     * @param elements    makes the line's elements, in order
     * @param reason      the reason refused
     */
    private record RefusedRangeCase(String description, Supplier<List<StaffElement>> elements, ChangeReason reason) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptedRanges")
    void testARangeWithPitchedNotesAtBothEndsAndNoRestOrBreathMarkHoldsATrill(RangeCase testCase) {
        var line = lineOf(testCase.elements().get().toArray(StaffElement[]::new));
        var range = wholeRangeOf(line);

        var answer = Trill.spanning(line, range);

        assertThat(answer).isInstanceOf(Spanning.Spanned.class);

        var spanned = (Spanning.Spanned<Trill>) answer;

        assertThat(spanned.span().getAnchorElement()).isSameAs(line.getElement(range.begin()));
        assertThat(spanned.span().getEndElement()).isSameAs(line.getElement(range.end()));
        assertThat(spanned.absorbed()).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedRanges")
    void testARangeThatBreaksTheInvariantIsRefusedWithTheReason(RefusedRangeCase testCase) {
        var line = lineOf(testCase.elements().get().toArray(StaffElement[]::new));

        assertThat(Trill.spanning(line, wholeRangeOf(line))).isEqualTo(new Spanning.Refused<Trill>(
            testCase.reason(), Spanning.Cause.RANGE, ChangeHeading.TRILLS_REMOVED));
    }

    static Stream<RangeCase> acceptedRanges() {
        return Stream.of(
            new RangeCase("a single note", () -> List.of(quaver())),
            new RangeCase("notes only", () -> List.of(quaver(), crotchet(), quaver())),
            new RangeCase("a barline inside", () -> List.of(quaver(), singleBarline(), quaver())),
            new RangeCase("a key change inside", () -> List.of(quaver(), keyChange(Key.ONE_SHARP), quaver())),
            new RangeCase("a grace note inside", () -> List.of(quaver(), graceQuaver(), quaver()))
        );
    }

    static Stream<RefusedRangeCase> refusedRanges() {
        return Stream.of(
            new RefusedRangeCase("a single rest",
                () -> List.of(crotchetRest()), ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new RefusedRangeCase("starting on a rest",
                () -> List.of(crotchetRest(), quaver()), ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new RefusedRangeCase("starting on a grace note",
                () -> List.of(graceQuaver(), quaver()), ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new RefusedRangeCase("ending on a barline",
                () -> List.of(quaver(), singleBarline()), ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new RefusedRangeCase("ending on a key change",
                () -> List.of(quaver(), keyChange(Key.ONE_SHARP)), ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new RefusedRangeCase("ending on a rest, with a rest inside, judged by its end first",
                () -> List.of(quaver(), crotchetRest(), crotchetRest()), ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new RefusedRangeCase("a rest inside",
                () -> List.of(quaver(), crotchetRest(), quaver()), ChangeReason.General.TRILL_REST_OR_BREATH_MARK),
            new RefusedRangeCase("a breath mark inside",
                () -> List.of(quaver(), breathMark(), quaver()), ChangeReason.General.TRILL_REST_OR_BREATH_MARK)
        );
    }

    /** A line of quavers, and the trill over {@link #TRILLED}. */
    private record TrilledLine(Song song, Line line, Trill trill) {}

    /**
     * One edit to a trilled line that removes the trill, and why.
     *
     * @param description the edit, as the test's display name
     * @param edit        makes the edit, inside a modification bracket
     * @param reason      the reason reported
     */
    private record RemovalCase(String description, Consumer<Line> edit, ChangeReason reason) {}

    /**
     * One edit to a trilled line that leaves the trill alone.
     *
     * @param description the edit, as the test's display name
     * @param edit        makes the edit, inside a modification bracket
     */
    private record KeptCase(String description, Consumer<Line> edit) {}

    private static TrilledLine trilledLine() {
        var song = songOfQuavers(LINE_LENGTH);
        var line = song.getLine(FIRST_LINE);
        var trill = addWithoutTracking(song, () -> trillOver(line, TRILLED));

        return new TrilledLine(song, line, trill);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("removalCases")
    void testAnEditThatBreaksTheInvariantRemovesTheTrillAndReportsWhy(RemovalCase testCase) {
        var trilled = trilledLine();

        ReportRecorder.whileEditing(trilled.line(), testCase.edit(), reports -> {
            assertThat(trilled.line().spanRegistry().findSpans(Trill.class)).isEmpty();
            ReportedChanges.assertOnlyEntry(
                reports.reports(), ChangeHeading.TRILLS_REMOVED, testCase.reason());
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keptCases")
    void testAnEditThatLeavesTheInvariantIntactKeepsTheTrill(KeptCase testCase) {
        var trilled = trilledLine();

        ReportRecorder.whileEditing(trilled.line(), testCase.edit(), reports -> {
            assertThat(trilled.line().spanRegistry().findSpans(Trill.class)).containsExactly(trilled.trill());
            assertThat(reports.reports()).isEmpty();
        });
    }

    static Stream<RemovalCase> removalCases() {
        return Stream.of(
            new RemovalCase("deleting the anchor",
                line -> line.removeRange(ElementRange.single(ANCHOR_INDEX)),
                ChangeReason.General.ENDPOINT_DELETED),
            new RemovalCase("deleting the end",
                line -> line.removeRange(ElementRange.single(END_INDEX)),
                ChangeReason.General.ENDPOINT_DELETED),
            new RemovalCase("replacing the anchor with a rest",
                line -> line.setElement(ANCHOR_INDEX, crotchetRest()),
                ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new RemovalCase("replacing the end with a grace note",
                line -> line.setElement(END_INDEX, graceQuaver()),
                ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new RemovalCase("replacing the end with a barline",
                line -> line.setElement(END_INDEX, singleBarline()),
                ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new RemovalCase("replacing an interior note with a rest",
                line -> line.setElement(INTERIOR_INDEX, crotchetRest()),
                ChangeReason.General.TRILL_REST_OR_BREATH_MARK),
            new RemovalCase("replacing an interior note with a breath mark",
                line -> line.setElement(INTERIOR_INDEX, breathMark()),
                ChangeReason.General.TRILL_REST_OR_BREATH_MARK),
            new RemovalCase("inserting a rest inside it",
                line -> line.addElement(INTERIOR_INDEX, crotchetRest()),
                ChangeReason.General.TRILL_REST_OR_BREATH_MARK),
            new RemovalCase("inserting a breath mark inside it",
                line -> line.addElement(INTERIOR_INDEX, breathMark()),
                ChangeReason.General.TRILL_REST_OR_BREATH_MARK)
        );
    }

    static Stream<KeptCase> keptCases() {
        return Stream.of(
            new KeptCase("replacing the anchor with another pitched note",
                line -> line.setElement(ANCHOR_INDEX, crotchet())),
            new KeptCase("deleting an interior note",
                line -> line.removeRange(ElementRange.single(INTERIOR_INDEX))),
            new KeptCase("replacing a note outside the trill with a rest",
                line -> line.setElement(OUTSIDE_INDEX, crotchetRest())),
            new KeptCase("inserting a quaver inside it",
                line -> line.addElement(INTERIOR_INDEX, quaver())),
            new KeptCase("inserting a grace note inside it",
                line -> line.addElement(INTERIOR_INDEX, graceQuaver())),
            new KeptCase("inserting a barline inside it",
                line -> line.addElement(INTERIOR_INDEX, singleBarline())),
            new KeptCase("inserting a key change inside it",
                line -> line.addElement(INTERIOR_INDEX, keyChange(Key.ONE_SHARP))),
            new KeptCase("inserting a rest just before the anchor",
                line -> line.addElement(ANCHOR_INDEX, crotchetRest())),
            new KeptCase("inserting a rest just after the end",
                line -> line.addElement(OUTSIDE_INDEX, crotchetRest()))
        );
    }
}
