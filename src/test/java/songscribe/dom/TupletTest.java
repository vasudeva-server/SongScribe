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

import java.math.RoundingMode;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.engraving.StaffPosition;
import songscribe.util.SealedTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.quavers;
import static songscribe.dom.SpanFactory.DUPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.TRIPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.dupletOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.dottedQuaver;
import static songscribe.dom.StaffElementFactory.doubleBarline;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.quaverRest;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * The sweep every edit runs through {@link Tuplet#outcomeFor}: a structural change strictly inside
 * a tuplet's bracket, or a change to a written duration inside it, removes the tuplet and reports
 * the reason, and so does a fermata written anywhere from the anchor to the end, and a replacement
 * that leaves the bracket only rests. Every other edit keeps it, including an insertion at the
 * anchor's index or just past the end element, a swap of one element that carries no time for
 * another, a swap of a note for a rest of the same value or back while a pitched note remains,
 * and an insertion or a deletion of grace notes only, strictly inside the bracket. Also {@link Tuplet#performedTicks}, which
 * scales a written duration to the time it is performed in.
 *
 * <p>And the two facts the drawn bracket depends on: whether the tuplet's anchor draws an upward
 * stem ({@link Tuplet#anchorStemUp()}), and whether only the number is drawn, which needs the tuplet
 * under one beam with that stem ({@link Tuplet#isNumberOnly()}).
 */
class TupletTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    /** The notes fixture: six quavers, with the triplet over the middle three. */
    private static final int NOTES_LENGTH = 6;

    private static final ElementRange NOTES_TRIPLET = new ElementRange(1, 3);

    private static final int BEFORE_INDEX = NOTES_TRIPLET.begin() - 1;
    private static final int ANCHOR_INDEX = NOTES_TRIPLET.begin();
    private static final int INTERIOR_INDEX = ANCHOR_INDEX + 1;
    private static final int END_INDEX = NOTES_TRIPLET.end();
    private static final int PAST_END_INDEX = END_INDEX + 1;
    private static final int OUTSIDE_INDEX = NOTES_LENGTH - 1;

    /**
     * The barline fixture: a quaver, then the triplet's anchor, a barline, and three more quavers,
     * the last of which ends the triplet, with one quaver after it.
     */
    private static final int BARLINE_INDEX = 2;

    private static final ElementRange BARLINE_TRIPLET = new ElementRange(1, 4);

    /**
     * The key-change fixture: a quaver, then the triplet's anchor, a key change, and two more
     * quavers, the last of which ends the triplet, with one quaver after it.
     */
    private static final int KEY_CHANGE_INDEX = 2;

    private static final ElementRange KEY_CHANGE_TRIPLET = new ElementRange(1, 4);

    private static final StaffPosition MOVED_STAFF_POSITION = new StaffPosition(5);

    private static final double USER_X_OFFSET_SS = 1.5;

    /**
     * The grace fixture: a quaver, then the triplet's anchor, a grace note, and two more quavers,
     * the last of which ends the triplet, with one quaver after it.
     */
    private static final int GRACE_INDEX = 2;

    private static final ElementRange GRACE_TRIPLET = new ElementRange(1, 4);

    /** The duplet fixture: two quavers, under one duplet. */
    private static final ElementRange DUPLET_RANGE = new ElementRange(0, 1);

    private static final long ONE_TICK = 1;

    /** One tick scaled by a duplet's 3:2, which is one and a half ticks, rounded up. */
    private static final long ONE_AND_A_HALF_TICKS_ROUNDED_UP = 2;

    private static final int NOTE_POSITION = 0;

    /** The three elements of the anchor case: the anchor, then two alike that end the triplet. */
    private static final ElementRange ANCHOR_RANGE = new ElementRange(0, 2);

    private static final Stem.Forced UP = new Stem.Forced(Direction.UP);
    private static final Stem.Forced DOWN = new Stem.Forced(Direction.DOWN);

    /** A song of one line, and the tuplet on it. */
    private record Fixture(Song song, Line line, Tuplet tuplet) {}

    /**
     * One edit to a fixture that removes the tuplet, and why.
     *
     * @param description the edit, as the test's display name
     * @param fixture     builds a fresh song holding one tuplet
     * @param edit        makes the edit, inside a modification bracket
     * @param reason      the reason reported
     */
    private record RemovalCase(
        String description, Supplier<Fixture> fixture, Consumer<Line> edit, ChangeReason reason
    ) {}

    /**
     * One edit to a fixture that leaves the tuplet alone.
     *
     * @param description the edit, as the test's display name
     * @param fixture     builds a fresh song holding one tuplet
     * @param edit        makes the edit, inside a modification bracket
     */
    private record KeptCase(String description, Supplier<Fixture> fixture, Consumer<Line> edit) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("removalCases")
    void testAnEditThatUnbalancesTheTupletRemovesItAndReportsWhy(RemovalCase testCase) {
        var fixture = testCase.fixture().get();

        ReportRecorder.whileEditing(fixture.line(), testCase.edit(), reports -> {
            assertThat(fixture.line().spanRegistry().findSpans(Tuplet.class)).isEmpty();
            ReportedChanges.assertOnlyEntry(
                reports.reports(), ChangeHeading.TUPLETS_REMOVED, testCase.reason());
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keptCases")
    void testAnEditThatLeavesTheTupletBalancedKeepsIt(KeptCase testCase) {
        var fixture = testCase.fixture().get();

        ReportRecorder.whileEditing(fixture.line(), testCase.edit(), reports -> {
            assertThat(fixture.line().spanRegistry().findSpans(Tuplet.class)).containsExactly(fixture.tuplet());
            assertThat(reports.reports()).isEmpty();
        });
    }

    static Stream<RemovalCase> removalCases() {
        return Stream.concat(Stream.of(
            interiorRemoval("an insertion strictly inside it",
                TupletTest::notesFixture, line -> line.addElement(INTERIOR_INDEX, quaver())),
            interiorRemoval("an insertion at the end element's index",
                TupletTest::notesFixture, line -> line.addElement(END_INDEX, quaver())),
            interiorRemoval("deleting an interior member",
                TupletTest::notesFixture, line -> line.removeRange(ElementRange.single(INTERIOR_INDEX))),
            interiorRemoval("deleting a grace note together with the note after it",
                TupletTest::graceFixture, line -> line.removeRange(new ElementRange(GRACE_INDEX, GRACE_INDEX + 1))),
            interiorRemoval("deleting only the anchor",
                TupletTest::notesFixture, line -> line.removeRange(ElementRange.single(ANCHOR_INDEX))),
            interiorRemoval("deleting only the end",
                TupletTest::notesFixture, line -> line.removeRange(ElementRange.single(END_INDEX))),
            interiorRemoval("replacing a member with a note of another value",
                TupletTest::notesFixture, line -> line.setElement(INTERIOR_INDEX, crotchet())),
            interiorRemoval("replacing a member with a rest of another value",
                TupletTest::notesFixture, line -> line.setElement(INTERIOR_INDEX, crotchetRest())),
            new RemovalCase("replacing the last pitched note with a rest of the same value",
                TupletTest::restsFixture, line -> line.setElement(END_INDEX, quaverRest()),
                TupletValidator.Reason.ONLY_RESTS),
            interiorRemoval("replacing the anchor with a grace note",
                TupletTest::notesFixture, line -> line.setElement(ANCHOR_INDEX, graceQuaver())),
            interiorRemoval("replacing the end with a grace note",
                TupletTest::notesFixture, line -> line.setElement(END_INDEX, graceQuaver())),
            interiorRemoval("replacing a member with a note of the same value and another dot count",
                TupletTest::notesFixture, line -> line.setElement(INTERIOR_INDEX, dottedQuaver())),
            interiorRemoval("replacing a member and a note outside the bracket",
                TupletTest::notesFixture,
                replacingPairs(OUTSIDE_INDEX, crotchet(), INTERIOR_INDEX, crotchet())),
            interiorRemoval("replacing a member with a note of its own kind, and the end with another value",
                TupletTest::notesFixture,
                replacingPairs(INTERIOR_INDEX, quaver(), END_INDEX, crotchet())),
            fermataRemoval("a fermata added on the anchor", ANCHOR_INDEX),
            fermataRemoval("a fermata added on an interior member", INTERIOR_INDEX),
            fermataRemoval("a fermata added on the end", END_INDEX)
        ), removingWrites().map(removing -> new RemovalCase(
            removing.row().description(), removing.row().fixture(), removing.row().edit(), removing.reason())));
    }

    /** One write on a member of a fixture's tuplet. */
    private record WriteRow(ElementWrite<?> write, Supplier<Fixture> fixture, int index) {
        static WriteRow onInterior(ElementWrite<?> write) {
            return new WriteRow(write, TupletTest::notesFixture, INTERIOR_INDEX);
        }

        String description() {
            return "a " + write.getClass().getSimpleName() + " write on a member";
        }

        Consumer<Line> edit() {
            return writing(index, write);
        }
    }

    /** A write that removes the tuplet, and the reason the contract promises. */
    private record RemovingWrite(WriteRow row, ChangeReason reason) {}

    /** The writes that remove the tuplet: a fermata, and a change to a written duration. */
    private static Stream<RemovingWrite> removingWrites() {
        return Stream.of(
            new RemovingWrite(WriteRow.onInterior(new ElementWrite.SetDots<NoteElement>(Dots.ONE)),
                ChangeReason.General.TUPLET_INTERIOR_CHANGED),
            new RemovingWrite(WriteRow.onInterior(new ElementWrite.PutAttachment(new FermataAttachment())),
                TupletValidator.Reason.FERMATA),
            new RemovingWrite(WriteRow.onInterior(new ElementWrite.RemoveAttachment(AttachmentKind.FERMATA)),
                TupletValidator.Reason.FERMATA)
        );
    }

    /** The writes that leave the tuplet alone: every other kind of write. */
    private static Stream<WriteRow> keptWrites() {
        return Stream.of(
            WriteRow.onInterior(new ElementWrite.SetSlide(Slide.FALL)),
            WriteRow.onInterior(new ElementWrite.RemoveSlide()),
            WriteRow.onInterior(new ElementWrite.SetStem(new Stem.Forced(Direction.UP))),
            WriteRow.onInterior(new ElementWrite.SetStaffPosition(MOVED_STAFF_POSITION)),
            WriteRow.onInterior(new ElementWrite.Choose(Accidental.SHARP)),
            WriteRow.onInterior(new ElementWrite.Adopt()),
            WriteRow.onInterior(new ElementWrite.PutArticulation(new Articulation(ArticulationType.ACCENT))),
            WriteRow.onInterior(new ElementWrite.RemoveArticulation(ArticulationType.ACCENT)),
            WriteRow.onInterior(new ElementWrite.ClearArticulations()),
            WriteRow.onInterior(new ElementWrite.CopyArticulations(quaver())),
            new WriteRow(new ElementWrite.SetKey(Key.TWO_FLATS), TupletTest::keyChangeFixture, KEY_CHANGE_INDEX),
            WriteRow.onInterior(new ElementWrite.SetUserXOffset(new Ss(USER_X_OFFSET_SS))),
            WriteRow.onInterior(new ElementWrite.RemoveAttachment(AttachmentKind.DYNAMIC)),
            WriteRow.onInterior(new ElementWrite.PutLyric(Script.LATIN,
                new Lyric.Syllable(text("la"), SyllableEnd.WORD_END))),
            WriteRow.onInterior(new ElementWrite.RemoveLyric(Script.LATIN))
        );
    }

    /** A write to the element at {@code index}, which the caller guarantees {@code write} fits. */
    @SuppressWarnings("unchecked")
    private static <E extends StaffElement> Consumer<Line> writing(int index, ElementWrite<E> write) {
        return line -> line.write((E) line.getElement(index), write);
    }

    @Test
    void testTheWriteRowsCoverEveryKindOfWrite() {
        var kinds = Stream.concat(
            removingWrites().<Class<?>>map(removing -> removing.row().write().getClass()),
            keptWrites().<Class<?>>map(row -> row.write().getClass())
        ).collect(Collectors.toSet());

        assertThat(kinds).containsExactlyInAnyOrderElementsOf(SealedTypes.leavesOf(ElementWrite.class));
    }

    static Stream<KeptCase> keptCases() {
        return Stream.concat(Stream.of(
            new KeptCase("an insertion at the anchor's index",
                TupletTest::notesFixture, line -> line.addElement(ANCHOR_INDEX, quaver())),
            new KeptCase("an insertion just past the end element",
                TupletTest::notesFixture, line -> line.addElement(PAST_END_INDEX, quaver())),
            new KeptCase("a grace note inserted strictly inside it",
                TupletTest::notesFixture, line -> line.addElement(INTERIOR_INDEX, graceQuaver())),
            new KeptCase("deleting only a grace note strictly inside it",
                TupletTest::graceFixture, line -> line.removeRange(ElementRange.single(GRACE_INDEX))),
            new KeptCase("deleting an element before the bracket",
                TupletTest::notesFixture, line -> line.removeRange(ElementRange.single(BEFORE_INDEX))),
            new KeptCase("deleting the element just past the end",
                TupletTest::notesFixture, line -> line.removeRange(ElementRange.single(PAST_END_INDEX))),
            new KeptCase("replacing a barline with another barline",
                TupletTest::barlineFixture, line -> line.setElement(BARLINE_INDEX, doubleBarline())),
            new KeptCase("replacing an element outside the bracket",
                TupletTest::notesFixture, line -> line.setElement(OUTSIDE_INDEX, crotchet())),
            new KeptCase("replacing two elements outside the bracket",
                TupletTest::notesFixture,
                replacingPairs(BEFORE_INDEX, crotchet(), OUTSIDE_INDEX, crotchet())),
            new KeptCase("replacing a member with a note of its own kind, and an element outside the bracket",
                TupletTest::notesFixture,
                replacingPairs(INTERIOR_INDEX, quaver(), OUTSIDE_INDEX, crotchet())),
            new KeptCase("replacing a member with a rest of the same value, a pitched note left",
                TupletTest::notesFixture, line -> line.setElement(INTERIOR_INDEX, quaverRest())),
            new KeptCase("replacing two members with rests of the same value, a pitched note left",
                TupletTest::notesFixture,
                replacingPairs(ANCHOR_INDEX, quaverRest(), INTERIOR_INDEX, quaverRest())),
            new KeptCase("replacing a rest member with a note of the same value",
                TupletTest::restsFixture, line -> line.setElement(INTERIOR_INDEX, quaver()))
        ), keptWrites().map(row -> new KeptCase(row.description(), row.fixture(), row.edit())));
    }

    /** The removal of a tuplet that an edit to the notes fixture unbalances. */
    private static RemovalCase interiorRemoval(String description, Supplier<Fixture> fixture, Consumer<Line> edit) {
        return new RemovalCase(description, fixture, edit, ChangeReason.General.TUPLET_INTERIOR_CHANGED);
    }

    /** The removal of the notes fixture's tuplet by a fermata written on the element at {@code index}. */
    private static RemovalCase fermataRemoval(String description, int index) {
        return new RemovalCase(description, TupletTest::notesFixture,
            line -> line.write(line.getElement(index), new ElementWrite.PutAttachment(new FermataAttachment())),
            TupletValidator.Reason.FERMATA);
    }

    /** A replacement of two elements, applied as one change. */
    private static Consumer<Line> replacingPairs(
        int firstIndex, StaffElement first, int secondIndex, StaffElement second
    ) {
        return line -> {
            var pairs = new TreeMap<Integer, StaffElement>();
            pairs.put(firstIndex, first);
            pairs.put(secondIndex, second);

            line.replace(new ElementChange.Replacement(line, pairs));
        };
    }

    private static Fixture notesFixture() {
        return fixtureOf(NOTES_TRIPLET, quavers(NOTES_LENGTH).toArray(StaffElement[]::new));
    }

    /** The notes fixture with rests on the triplet's anchor and interior, so its end is its one pitched note. */
    private static Fixture restsFixture() {
        return fixtureOf(NOTES_TRIPLET, quaver(), quaverRest(), quaverRest(), quaver(), quaver(), quaver());
    }

    private static Fixture barlineFixture() {
        return fixtureOf(BARLINE_TRIPLET, quaver(), quaver(), singleBarline(), quaver(), quaver(), quaver());
    }

    private static Fixture keyChangeFixture() {
        return fixtureOf(KEY_CHANGE_TRIPLET, quaver(), quaver(), keyChange(Key.ONE_SHARP), quaver(), quaver(), quaver());
    }

    private static Fixture graceFixture() {
        return fixtureOf(GRACE_TRIPLET, quaver(), quaver(), graceQuaver(), quaver(), quaver(), quaver());
    }

    /** A song of one line of {@code elements}, holding a triplet of quavers over {@code range}. */
    private static Fixture fixtureOf(ElementRange range, StaffElement... elements) {
        var song = buildSong(line -> {
            for (var element : elements) {
                line.append(element);
            }
        });
        var line = song.getLine(FIRST_LINE);
        var tuplet = addWithoutTracking(song, () -> tripletOver(line, range, NoteValue.EIGHTH));

        return new Fixture(song, line, tuplet);
    }

    /** A duplet of quavers on a line of two quavers. */
    private static Tuplet dupletOfQuavers() {
        var song = buildSong(line -> quavers(DUPLET_RANGE.size()).forEach(line::append));
        var line = song.getLine(FIRST_LINE);

        return addWithoutTracking(song, () -> dupletOver(line, DUPLET_RANGE, NoteValue.EIGHTH));
    }

    /**
     * A tuplet, a written duration, and the duration it is performed in.
     *
     * @param description  the case, as the test's display name
     * @param tuplet       builds the tuplet
     * @param writtenTicks the written duration to scale
     * @param rounding     how a result that is not a whole number of ticks is rounded
     * @param expected     the performed duration
     */
    private record PerformedCase(
        String description, Supplier<Tuplet> tuplet, long writtenTicks, RoundingMode rounding, long expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("performedCases")
    void testAWrittenDurationIsScaledByNormalNotesOverGrade(PerformedCase testCase) {
        var tuplet = testCase.tuplet().get();

        assertThat(tuplet.performedTicks(testCase.writtenTicks(), testCase.rounding()))
            .isEqualTo(testCase.expected());
    }

    @Test
    void testAnInexactScalingIsRefusedWhenNoRoundingIsAllowed() {
        var tuplet = notesFixture().tuplet();

        assertThatThrownBy(() -> tuplet.performedTicks(ONE_TICK, RoundingMode.UNNECESSARY))
            .isInstanceOf(ArithmeticException.class);
    }

    static Stream<PerformedCase> performedCases() {
        Supplier<Tuplet> triplet = () -> notesFixture().tuplet();

        return Stream.of(
            new PerformedCase("a triplet's whole group of ticks is performed in the normal notes' time",
                triplet, TupletGrade.TRIPLET.number(), RoundingMode.UNNECESSARY, TRIPLET_NORMAL_NOTES),
            new PerformedCase("a duplet's whole group of ticks is performed in the normal notes' time",
                TupletTest::dupletOfQuavers, TupletGrade.DUPLET.number(), RoundingMode.UNNECESSARY,
                DUPLET_NORMAL_NOTES),
            new PerformedCase("no written time is no performed time",
                triplet, 0, RoundingMode.UNNECESSARY, 0),
            new PerformedCase("a triplet's two thirds of a tick round up to a tick",
                triplet, ONE_TICK, RoundingMode.HALF_UP, ONE_TICK),
            new PerformedCase("a triplet's two thirds of a tick round down to none",
                triplet, ONE_TICK, RoundingMode.DOWN, 0),
            new PerformedCase("a duplet's one and a half ticks round up",
                TupletTest::dupletOfQuavers, ONE_TICK, RoundingMode.HALF_UP, ONE_AND_A_HALF_TICKS_ROUNDED_UP),
            new PerformedCase("a duplet's one and a half ticks round half down",
                TupletTest::dupletOfQuavers, ONE_TICK, RoundingMode.HALF_DOWN, ONE_TICK)
        );
    }

    /**
     * A tuplet anchor and whether it draws an upward stem. The two elements after the anchor
     * are alike, and the triplet's share of the whole group is the value that makes the three a
     * triplet.
     *
     * @param description the anchor, as the test's display name
     * @param anchor      makes the anchor element
     * @param follower    makes each of the two elements after the anchor
     * @param share       the written value of one normal note of the triplet
     * @param expected    whether the anchor draws an upward stem
     */
    private record AnchorCase(
        String description,
        Supplier<StaffElement> anchor,
        Supplier<StaffElement> follower,
        NoteValue share,
        boolean expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("anchorCases")
    void testOnlyAStemmedNoteWithAnUpwardStemDrawsAnUpwardStem(AnchorCase testCase) {
        var song = buildSong(line -> {
            line.append(testCase.anchor().get());
            line.append(testCase.follower().get());
            line.append(testCase.follower().get());
        });
        var line = song.getLine(FIRST_LINE);
        var tuplet = addWithoutTracking(song, () -> tripletOver(line, ANCHOR_RANGE, testCase.share()));

        assertThat(tuplet.anchorStemUp()).isEqualTo(testCase.expected());
    }

    static Stream<AnchorCase> anchorCases() {
        return Stream.of(
            new AnchorCase("a note with a forced upward stem does",
                () -> quaver(NOTE_POSITION, UP), StaffElementFactory::quaver, NoteValue.EIGHTH, true),
            new AnchorCase("a note with a forced downward stem does not",
                () -> quaver(NOTE_POSITION, DOWN), StaffElementFactory::quaver, NoteValue.EIGHTH, false),
            new AnchorCase("a rest has no stem to draw",
                StaffElementFactory::quaverRest, StaffElementFactory::quaver, NoteValue.EIGHTH, false),
            new AnchorCase("a semibreve has no stem to draw, whichever way it is forced",
                TupletTest::semibreveForcedUp, StaffElementFactory::crotchet, NoteValue.HALF, false)
        );
    }

    private static NoteElement semibreveForcedUp() {
        var semibreve = StaffElementFactory.semibreve();
        semibreve.setStem(UP);

        return semibreve;
    }

    /**
     * A line of quavers holding a triplet over {@link #NOTES_TRIPLET}, and the beams over it.
     *
     * @param description the arrangement, as the test's display name
     * @param anchorStem  the stem of the triplet's anchor
     * @param beams       the ranges the beams cover
     * @param expected    whether only the number is drawn
     */
    private record NumberOnlyCase(
        String description, Stem anchorStem, List<ElementRange> beams, boolean expected) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("numberOnlyCases")
    void testOnlyTheNumberIsDrawnWhenOneBeamCoversTheTupletWithAnUpwardAnchorStem(NumberOnlyCase testCase) {
        var song = buildSong(line -> {
            for (var i = 0; i < NOTES_LENGTH; i++) {
                line.append(i == ANCHOR_INDEX
                    ? quaver(NOTE_POSITION, testCase.anchorStem())
                    : quaver(NOTE_POSITION, Stem.AUTO));
            }
        });
        var line = song.getLine(FIRST_LINE);

        for (var range : testCase.beams()) {
            addWithoutTracking(song, () -> beamOver(line, range));
        }

        var tuplet = addWithoutTracking(song, () -> tripletOver(line, NOTES_TRIPLET, NoteValue.EIGHTH));

        assertThat(tuplet.isNumberOnly()).isEqualTo(testCase.expected());
    }

    static Stream<NumberOnlyCase> numberOnlyCases() {
        return Stream.of(
            new NumberOnlyCase("beamed across the whole tuplet with an upward anchor stem",
                UP, List.of(NOTES_TRIPLET), true),
            new NumberOnlyCase("beamed across the whole tuplet with a downward anchor stem",
                DOWN, List.of(NOTES_TRIPLET), false),
            new NumberOnlyCase("beamed at the anchor but not at the end",
                UP, List.of(new ElementRange(ANCHOR_INDEX, END_INDEX - 1)), false),
            new NumberOnlyCase("beamed at the end but not at the anchor",
                UP, List.of(new ElementRange(INTERIOR_INDEX, END_INDEX)), false),
            new NumberOnlyCase("under two beams, one at each end, so the bracket is drawn",
                UP,
                List.of(
                    new ElementRange(ANCHOR_INDEX, INTERIOR_INDEX),
                    new ElementRange(END_INDEX, PAST_END_INDEX)),
                false),
            new NumberOnlyCase("not beamed at all",
                UP, List.of(), false)
        );
    }
}
