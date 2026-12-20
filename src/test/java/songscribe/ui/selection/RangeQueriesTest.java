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

package songscribe.ui.selection;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeReason;
import songscribe.dom.Ending;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Song;
import songscribe.dom.Spanning;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Trill;
import songscribe.dom.TupletGrade;
import songscribe.ui.selection.RangeQueries.HairpinResolution;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LineSpans.SPAN_ADJACENCY_REACH;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.quaverRest;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * The range {@link RangeQueries#trillOver} asks {@link Trill#spanning} about: the selection
 * trimmed to its first and last pitched notes. And the selections
 * {@link RangeQueries#canToggleTie} accepts: those that name one tie that holds. And what the
 * hairpin menu resolves to for a selection: a crescendo flush with the selection is extended by
 * the crescendo item over both, while the diminuendo item adds its own hairpin over the
 * selection. A selection the hairpin rule refuses for its own
 * range is ineligible; one it refuses because another hairpin is in the way, or that a same-kind
 * hairpin already covers, is blocked.
 */
class RangeQueriesTest extends UnitTest {

    private static final int PITCH = 3;
    private static final int OTHER_PITCH = 4;

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int FIRST_ELEMENT = 0;
    private static final int SECOND_ELEMENT = 1;
    private static final int THIRD_ELEMENT = 2;

    private static final ElementRange FIRST_ONLY = new ElementRange(FIRST_ELEMENT, FIRST_ELEMENT);
    private static final ElementRange FIRST_TWO = new ElementRange(FIRST_ELEMENT, SECOND_ELEMENT);
    private static final ElementRange FIRST_THREE = new ElementRange(FIRST_ELEMENT, THIRD_ELEMENT);

    /** The elements of one line of a song that a test selects. */
    private record Selected(int line, ElementRange range) {}

    /**
     * A song, a selection in it, and whether the tie toggle accepts that selection.
     *
     * @param description the selection, as the test's display name
     * @param song        builds the song
     * @param selected    the selection
     * @param accepted    whether {@link RangeQueries#canToggleTie} accepts it
     */
    private record TieSelectionCase(String description, Supplier<Song> song, Selected selected, boolean accepted) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("tieSelectionCases")
    void testTheTieToggleAcceptsASelectionThatNamesOneTieThatHolds(TieSelectionCase testCase) {
        var song = testCase.song().get();
        var selected = testCase.selected();
        var selection = new ElementSelection(song.getLine(selected.line()), selected.range());

        assertThat(RangeQueries.canToggleTie(selection)).isEqualTo(testCase.accepted());
    }

    static Stream<TieSelectionCase> tieSelectionCases() {
        return Stream.of(
            new TieSelectionCase("two adjacent notes at one staff position",
                notated(PITCH + " " + PITCH), new Selected(FIRST_LINE, FIRST_TWO), true),
            new TieSelectionCase("two notes at one staff position on either side of a barline",
                notated(PITCH + " | " + PITCH), new Selected(FIRST_LINE, FIRST_THREE), true),
            new TieSelectionCase("a note and the barline after it",
                notated(PITCH + " | " + PITCH), new Selected(FIRST_LINE, FIRST_TWO), false),
            new TieSelectionCase("a note and the two barlines after it",
                notated(PITCH + " | | " + PITCH), new Selected(FIRST_LINE, FIRST_THREE), false),
            new TieSelectionCase("three notes at one staff position",
                notated(PITCH + " " + PITCH + " " + PITCH), new Selected(FIRST_LINE, FIRST_THREE), false),
            new TieSelectionCase("two notes at one staff position on either side of a key change",
                notated(PITCH + " K:" + Key.ONE_FLAT.name() + " " + PITCH), new Selected(FIRST_LINE, FIRST_THREE), false),
            new TieSelectionCase("two notes at different staff positions",
                notated(PITCH + " " + OTHER_PITCH), new Selected(FIRST_LINE, FIRST_TWO), false),
            new TieSelectionCase("two quavers that one beam holds",
                beamedOverFirstTwo("Q Q"), new Selected(FIRST_LINE, FIRST_TWO), false),
            new TieSelectionCase("two tied notes",
                notated(PITCH + " ~ " + PITCH), new Selected(FIRST_LINE, FIRST_TWO), true),
            new TieSelectionCase("a line's last note, with the same note starting the next line",
                notated("" + PITCH, "" + PITCH), new Selected(FIRST_LINE, FIRST_ONLY), true),
            new TieSelectionCase("a line's last note, with another staff position starting the next line",
                notated("" + PITCH, "" + OTHER_PITCH), new Selected(FIRST_LINE, FIRST_ONLY), false),
            new TieSelectionCase("a one-note line that the previous line cannot tie into, but that ties to the next",
                notated("" + OTHER_PITCH, "" + PITCH, "" + PITCH), new Selected(SECOND_LINE, FIRST_ONLY), true),
            new TieSelectionCase("a one-note line that neither neighboring line can tie to",
                notated("" + OTHER_PITCH, "" + PITCH, "" + OTHER_PITCH), new Selected(SECOND_LINE, FIRST_ONLY), false)
        );
    }

    private static Supplier<Song> notated(String... lines) {
        return () -> compactSong(Key.NO_ACCIDENTALS, lines);
    }

    /** A one-line song of {@code notation}, with a beam over its first two elements. */
    private static Supplier<Song> beamedOverFirstTwo(String notation) {
        return () -> {
            var song = compactSong(Key.NO_ACCIDENTALS, notation);
            var line = song.getLine(FIRST_LINE);

            addInEdit(song, () -> beamOver(line, FIRST_TWO));

            return song;
        };
    }

    /**
     * A selected line, and what the trill toggle answers for it.
     *
     * @param description the selection, as the test's display name
     * @param elements    makes the line's elements, in order; the whole line is selected
     * @param trilled     the range the trill covers, or {@code null} when it is refused
     * @param reason      the refusal, or {@code null} when it is not
     */
    private record TrillSelectionCase(
        String description,
        Supplier<List<StaffElement>> elements,
        @Nullable ElementRange trilled,
        @Nullable ChangeReason reason
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("trillSelectionCases")
    void testATrillCoversTheSelectionFromItsFirstPitchedNoteToItsLast(TrillSelectionCase testCase) {
        var line = lineOf(testCase.elements().get().toArray(StaffElement[]::new));
        var selection = new ElementSelection(line, wholeRangeOf(line));
        var answer = RangeQueries.trillOver(selection);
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

    static Stream<TrillSelectionCase> trillSelectionCases() {
        return Stream.of(
            new TrillSelectionCase("notes only",
                () -> List.of(quaver(), quaver(), quaver()), new ElementRange(0, 2), null),
            new TrillSelectionCase("a rest before the first note and a barline after the last",
                () -> List.of(crotchetRest(), quaver(), quaver(), singleBarline()), new ElementRange(1, 2), null),
            new TrillSelectionCase("a breath mark before a single note",
                () -> List.of(breathMark(), quaver()), new ElementRange(1, 1), null),
            new TrillSelectionCase("no pitched note",
                () -> List.of(crotchetRest(), crotchetRest()), null, ChangeReason.General.TRILL_ENDPOINT_UNUSABLE),
            new TrillSelectionCase("a rest between the first note and the last",
                () -> List.of(crotchetRest(), quaver(), crotchetRest(), quaver()),
                null, ChangeReason.General.TRILL_REST_OR_BREATH_MARK)
        );
    }

    /**
     * A selected line, and whether the tuplet toggle offers the triplet for it.
     *
     * @param description the selection, as the test's display name
     * @param elements    makes the line's elements, in order; the whole line is selected
     * @param offered     whether {@link RangeQueries#tupletToggleInfo} offers a triplet
     */
    private record TupletSelectionCase(String description, Supplier<List<StaffElement>> elements, boolean offered) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("tupletSelectionCases")
    void testATripletIsOfferedOnlyForASelectionTheStrictRulesAccept(TupletSelectionCase testCase) {
        var elements = testCase.elements().get();
        var line = buildSong(builder -> elements.forEach(builder::append)).getLine(FIRST_LINE);
        var selection = new ElementSelection(line, wholeRangeOf(line));

        assertThat(RangeQueries.tupletToggleInfo(selection).validGrades().contains(TupletGrade.TRIPLET))
            .isEqualTo(testCase.offered());
    }

    static Stream<TupletSelectionCase> tupletSelectionCases() {
        return Stream.of(
            new TupletSelectionCase("three quavers",
                () -> List.of(quaver(), quaver(), quaver()), true),
            new TupletSelectionCase("two quaver rests and a quaver",
                () -> List.of(quaverRest(), quaverRest(), quaver()), true),
            new TupletSelectionCase("three quaver rests",
                () -> List.of(quaverRest(), quaverRest(), quaverRest()), false),
            new TupletSelectionCase("a barline between the quavers",
                () -> List.of(quaver(), singleBarline(), quaver(), quaver()), false),
            new TupletSelectionCase("a breath mark between the quavers",
                () -> List.of(quaver(), breathMark(), quaver(), quaver()), false),
            new TupletSelectionCase("a barline after three quavers",
                () -> List.of(quaver(), quaver(), quaver(), singleBarline()), false),
            new TupletSelectionCase("a breath mark before three quavers",
                () -> List.of(breathMark(), quaver(), quaver(), quaver()), false)
        );
    }

    /**
     * A selection, and the ending the first/second ending toggle makes over it.
     *
     * @param description the selection, as the test's display name
     * @param notation    the one line the selection is on
     * @param selected    the selected elements
     * @param ending      the range the ending covers, or {@code null} when it is refused
     */
    private record EndingSelectionCase(
        String description,
        String notation,
        ElementRange selected,
        @Nullable ElementRange ending
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("endingSelectionCases")
    void testAnEndingCoversTheSelectionExtendedOverTheTerminalAndAnchoredOnItsOpeningElement(
        EndingSelectionCase testCase
    ) {
        var line = compactSong(Key.NO_ACCIDENTALS, testCase.notation()).getLine(FIRST_LINE);
        var answer = RangeQueries.firstSecondEnding(new ElementSelection(line, testCase.selected()));
        var covered = testCase.ending();

        if (covered == null) {
            assertThat(answer).isInstanceOf(Spanning.Refused.class);
            return;
        }

        assertThat(answer).isInstanceOf(Spanning.Spanned.class);

        var ending = ((Spanning.Spanned<Ending>) answer).span();

        assertThat(ending.getAnchorElement()).isSameAs(line.getElement(covered.begin()));
        assertThat(ending.getEndElement()).isSameAs(line.getElement(covered.end()));
    }

    static Stream<EndingSelectionCase> endingSelectionCases() {
        return Stream.of(
            new EndingSelectionCase("a selection ending just before the terminal reaches it",
                PITCH + " :| " + PITCH + " F", FIRST_THREE, new ElementRange(0, 3)),
            new EndingSelectionCase("a selection ending elsewhere stops there",
                PITCH + " :| " + PITCH + " " + PITCH + " F", FIRST_THREE, FIRST_THREE),
            new EndingSelectionCase("a selection that begins on the note after a single barline anchors on the barline",
                PITCH + " | " + PITCH + " :| " + PITCH, new ElementRange(2, 4), new ElementRange(1, 4)),
            new EndingSelectionCase("a single note holds no right repeat to split an ending",
                "" + PITCH, FIRST_ONLY, null)
        );
    }

    /** The width of every hairpin and selection in the hairpin cases: two notes. */
    private static final int NOTES_PER_HAIRPIN = 2;

    /** A selection that begins the line, where nothing comes before it for a hairpin to reach into. */
    private static final ElementRange AT_LINE_START = new ElementRange(0, NOTES_PER_HAIRPIN - 1);

    /** A selection with room for a hairpin on either side, clear of both ends of the line. */
    private static final ElementRange MID_LINE = new ElementRange(
        NOTES_PER_HAIRPIN + SPAN_ADJACENCY_REACH, 2 * NOTES_PER_HAIRPIN + SPAN_ADJACENCY_REACH - 1);

    private static final int LINE_LENGTH = MID_LINE.end() + SPAN_ADJACENCY_REACH + NOTES_PER_HAIRPIN;

    /**
     * One selection with a crescendo already on the line, within reach of it.
     *
     * @param description the case, as the test's display name
     * @param selection   the selected elements
     * @param crescendo   the crescendo already on the line
     */
    private record NeighborCase(String description, ElementRange selection, ElementRange crescendo) {}

    /** The crescendo that begins within reach of {@code selection}'s end. */
    private static ElementRange flushAfter(ElementRange selection) {
        var begin = selection.end() + SPAN_ADJACENCY_REACH;

        return new ElementRange(begin, begin + NOTES_PER_HAIRPIN - 1);
    }

    /** The crescendo that ends within reach of {@code selection}'s start. */
    private static ElementRange flushBefore(ElementRange selection) {
        var end = selection.begin() - SPAN_ADJACENCY_REACH;

        return new ElementRange(end - NOTES_PER_HAIRPIN + 1, end);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("neighborCases")
    void testACrescendoFlushWithTheSelectionExtendsWhileADiminuendoAddsOnTheSameLine(NeighborCase testCase) {
        var line = lineWithCrescendo(testCase.crescendo(), new ElementRange(0, LINE_LENGTH - 1));
        var selection = testCase.selection();
        var crescendo = testCase.crescendo();
        var joined = new ElementRange(
            Math.min(selection.begin(), crescendo.begin()), Math.max(selection.end(), crescendo.end()));

        assertCarries(resolveHairpin(line, selection, Hairpin.Kind.CRESCENDO), HairpinResolution.Extend.class, joined);
        assertCarries(resolveHairpin(line, selection, Hairpin.Kind.DIMINUENDO), HairpinResolution.Add.class, selection);
    }

    /** Asserts that {@code resolution} is of {@code expected} and carries a hairpin over {@code range}. */
    private static void assertCarries(
        HairpinResolution resolution,
        Class<? extends HairpinResolution.Applicable> expected,
        ElementRange range
    ) {
        assertThat(resolution).isInstanceOf(expected);
        assertThat(((HairpinResolution.Applicable) resolution).hairpin().range()).isEqualTo(range);
    }

    static Stream<NeighborCase> neighborCases() {
        return Stream.of(
            new NeighborCase("a crescendo flush after a selection at the line start",
                AT_LINE_START, flushAfter(AT_LINE_START)),
            new NeighborCase("a crescendo flush after a selection mid-line",
                MID_LINE, flushAfter(MID_LINE)),
            new NeighborCase("a crescendo flush before a selection mid-line",
                MID_LINE, flushBefore(MID_LINE))
        );
    }

    @ParameterizedTest
    @EnumSource(Hairpin.Kind.class)
    void testWithNoHairpinNearbyEveryItemAddsOverTheSelection(Hairpin.Kind kind) {
        var line = lineOfQuavers(LINE_LENGTH);

        assertCarries(resolveHairpin(line, AT_LINE_START, kind), HairpinResolution.Add.class, AT_LINE_START);
    }

    /** A crescendo that a diminuendo over {@link #OVERLAPPING} shares two elements with. */
    private static final ElementRange OVERLAPPED = new ElementRange(0, 2);

    private static final ElementRange OVERLAPPING = new ElementRange(1, 3);

    /** A crescendo that holds the whole of {@link #INSIDE}. */
    private static final ElementRange COVERING = new ElementRange(0, 3);

    private static final ElementRange INSIDE = new ElementRange(1, 2);

    /**
     * One selection, and the kind of resolution a hairpin item gets for it.
     *
     * @param description the case, as the test's display name
     * @param line        builds the line, with any crescendo already on it
     * @param selection   the selected elements
     * @param kind        the kind of the item asked
     * @param expected    the kind of resolution the item gets
     */
    private record HairpinSelectionCase(
        String description,
        Supplier<Line> line,
        ElementRange selection,
        Hairpin.Kind kind,
        Class<? extends HairpinResolution> expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("hairpinSelectionCases")
    void testARefusalOfTheRangeIsIneligibleAndAnotherHairpinInTheWayIsBlocked(HairpinSelectionCase testCase) {
        var line = testCase.line().get();

        assertThat(resolveHairpin(line, testCase.selection(), testCase.kind())).isInstanceOf(testCase.expected());
    }

    static Stream<HairpinSelectionCase> hairpinSelectionCases() {
        return Stream.of(
            new HairpinSelectionCase("one note and the rest after it is ineligible",
                () -> lineOf(quaver(), crotchetRest()), new ElementRange(0, 1), Hairpin.Kind.CRESCENDO,
                HairpinResolution.Ineligible.class),
            new HairpinSelectionCase("a diminuendo sharing two elements with a crescendo is blocked",
                () -> lineWithCrescendo(OVERLAPPED, OVERLAPPING), OVERLAPPING, Hairpin.Kind.DIMINUENDO,
                HairpinResolution.Blocked.class),
            new HairpinSelectionCase("a selection a crescendo already covers leaves nothing to extend",
                () -> lineWithCrescendo(COVERING, COVERING), INSIDE, Hairpin.Kind.CRESCENDO,
                HairpinResolution.Blocked.class)
        );
    }

    private static HairpinResolution resolveHairpin(Line line, ElementRange selection, Hairpin.Kind kind) {
        return RangeQueries.resolveHairpin(new ElementSelection(line, selection), kind);
    }

    /** A line of quavers long enough for {@code extent}, holding a crescendo over {@code crescendo}. */
    private static Line lineWithCrescendo(ElementRange crescendo, ElementRange extent) {
        var line = lineOfQuavers(extent.end() + 1);
        addInEdit(line.getSong(), () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, crescendo));
        return line;
    }
}
