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
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeReason;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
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
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.crotchetWithGlissando;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.semibreve;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * The range {@link RangeQueries#trillOver} asks {@link Trill#spanning} about: the selection
 * trimmed to its first and last pitched notes.
 * <p>
 * The selections {@link RangeQueries#canToggleTie} accepts: those that name one tie that holds. The
 * tie {@link RangeQueries#boundaryTieAt} gives for the note of a one-note line: the tie in before the
 * tie out. The toggle {@link RangeQueries#tieToggleWithPredecessor} gives for a tie that ends
 * on a note, which never is one for a tie that starts on it.
 * <p>
 * The tuplets the menu offers for a selection, and the one it shows as current: a grace note at
 * either end does not count, and part of a tuplet offers none.
 * <p>
 * The source of the glissando the toggle adds or removes for a selection, or that there is none.
 * <p>
 * What the hairpin menu resolves to for a selection: a crescendo flush with the selection is
 * extended by the crescendo item over both, also when the selection is a single note, while the
 * diminuendo item judges the selection alone. A selection the hairpin rule refuses for its own
 * range is ineligible; one it refuses because another hairpin is in the way, or that a same-kind
 * hairpin already covers, is blocked.
 * <p>
 * The selections whose stem direction can change: those that hold a note with a stem that is not
 * a grace note.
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
    private static final ElementRange FIRST_FOUR = new ElementRange(FIRST_ELEMENT, THIRD_ELEMENT + 1);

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
        var selection = new ElementRangeInLine(song.getLine(selected.line()), selected.range());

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
            new TieSelectionCase("the first of several notes, with the same note ending the previous line",
                notated("" + PITCH, PITCH + " " + OTHER_PITCH), new Selected(SECOND_LINE, FIRST_ONLY), true),
            new TieSelectionCase("a line's last note, with another staff position starting the next line",
                notated("" + PITCH, "" + OTHER_PITCH), new Selected(FIRST_LINE, FIRST_ONLY), false),
            new TieSelectionCase("a one-note line that the previous line cannot tie into, but that ties to the next",
                notated("" + OTHER_PITCH, "" + PITCH, "" + PITCH), new Selected(SECOND_LINE, FIRST_ONLY), true),
            new TieSelectionCase("a one-note line that neither neighboring line can tie to",
                notated("" + OTHER_PITCH, "" + PITCH, "" + OTHER_PITCH), new Selected(SECOND_LINE, FIRST_ONLY), false)
        );
    }

    /**
     * A one-note line between two others, and the tie across its edges.
     *
     * @param description the ties the note can take part in, as the test's display name
     * @param song        builds the song
     * @param anchorLine  the index of the line whose note anchors the tie, or {@code null} when there is
     *                    no tie
     */
    private record BoundaryTieCase(String description, Supplier<Song> song, @Nullable Integer anchorLine) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("boundaryTieCases")
    void testTheTieAcrossAnEdgeOfAOneNoteLineIsTheTieInBeforeTheTieOut(BoundaryTieCase testCase) {
        var song = testCase.song().get();
        var tie = RangeQueries.boundaryTieAt(song.getLine(SECOND_LINE), FIRST_ELEMENT);
        var anchorLine = testCase.anchorLine();

        if (anchorLine == null) {
            assertThat(tie).isNull();
            return;
        }

        assertThat(tie).isNotNull();
        assertThat(tie.anchor()).isSameAs(song.getLine(anchorLine).getElement(FIRST_ELEMENT));
        assertThat(tie.end()).isSameAs(song.getLine(anchorLine + 1).getElement(FIRST_ELEMENT));
    }

    static Stream<BoundaryTieCase> boundaryTieCases() {
        return Stream.of(
            new BoundaryTieCase("only a tie in",
                notated("" + PITCH, "" + PITCH, "" + OTHER_PITCH), FIRST_LINE),
            new BoundaryTieCase("only a tie out",
                notated("" + OTHER_PITCH, "" + PITCH, "" + PITCH), SECOND_LINE),
            new BoundaryTieCase("a tie in and a tie out",
                notated("" + PITCH, "" + PITCH, "" + PITCH), FIRST_LINE),
            new BoundaryTieCase("no tie",
                notated("" + OTHER_PITCH, "" + PITCH, "" + OTHER_PITCH), null)
        );
    }

    /**
     * A note, and the toggle of the tie that ends on it.
     *
     * @param description the case, as the test's display name
     * @param song        builds the song
     * @param line        the index of the note's line
     * @param index       the index of the note in its line
     * @param anchorLine  the index of the line whose first note anchors the tie to add, or
     *                    {@code null} when no tie can end on the note
     */
    private record TieCandidateCase(
        String description, Supplier<Song> song, int line, int index, @Nullable Integer anchorLine
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("tieCandidateCases")
    void testTheTieCandidateOfANoteIsForATieThatEndsOnIt(TieCandidateCase testCase) {
        var song = testCase.song().get();
        var anchorLine = testCase.anchorLine();
        var expected = anchorLine == null
            ? new RangeQueries.TieToggle.Ineligible()
            : new RangeQueries.TieToggle.Add((NoteElement) song.getLine(anchorLine).getElement(FIRST_ELEMENT));

        assertThat(RangeQueries.tieToggleWithPredecessor(song.getLine(testCase.line()), testCase.index()))
            .isEqualTo(expected);
    }

    static Stream<TieCandidateCase> tieCandidateCases() {
        return Stream.of(
            new TieCandidateCase("an adjacent pair",
                notated(PITCH + " " + PITCH), FIRST_LINE, SECOND_ELEMENT, FIRST_LINE),
            new TieCandidateCase("a pair around a barline",
                notated(PITCH + " | " + PITCH), FIRST_LINE, THIRD_ELEMENT, FIRST_LINE),
            new TieCandidateCase("a tie back to the previous line",
                notated("" + PITCH, "" + PITCH), SECOND_LINE, FIRST_ELEMENT, FIRST_LINE),
            new TieCandidateCase("only a tie forward to the next line",
                notated("" + PITCH, "" + PITCH), FIRST_LINE, FIRST_ELEMENT, null),
            new TieCandidateCase("a grace note",
                notated(PITCH + " g" + PITCH + " " + PITCH), FIRST_LINE, SECOND_ELEMENT, null)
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
        var selection = new ElementRangeInLine(line, wholeRangeOf(line));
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

    /** The grades that three quavers can carry under a crotchet beat. */
    private static final Set<TupletGrade> GRADES_OF_THREE_QUAVERS = Set.of(TupletGrade.TRIPLET, TupletGrade.SEXTUPLET);

    /**
     * A selection, and what the tuplet menu shows for it.
     *
     * @param description the selection, as the test's display name
     * @param line        builds the line
     * @param selection   the selected elements
     * @param offered     the grades the menu offers
     * @param current     the grade the menu shows as current, or {@code null} for none
     */
    private record TupletSelectionCase(
        String description,
        Supplier<Line> line,
        ElementRange selection,
        Set<TupletGrade> offered,
        @Nullable TupletGrade current
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("tupletSelectionCases")
    void testTupletsAreOfferedForTheSelectionWithoutItsEdgeGraceNotesAndNeverForPartOfATuplet(TupletSelectionCase testCase) {
        var selection = new ElementRangeInLine(testCase.line().get(), testCase.selection());

        assertThat(RangeQueries.tupletToggleInfo(selection))
            .isEqualTo(new TupletToggleInfo(testCase.offered(), testCase.current()));
    }

    static Stream<TupletSelectionCase> tupletSelectionCases() {
        return Stream.of(
            new TupletSelectionCase("three quavers",
                () -> songLineOf(quaver(), quaver(), quaver()), FIRST_THREE, GRADES_OF_THREE_QUAVERS, null),
            new TupletSelectionCase("a barline between the quavers",
                () -> songLineOf(quaver(), singleBarline(), quaver(), quaver()), FIRST_FOUR, Set.of(), null),
            new TupletSelectionCase("part of a triplet",
                RangeQueriesTest::lineWithTripletOverFirstThree, FIRST_TWO, Set.of(), TupletGrade.TRIPLET),
            new TupletSelectionCase("exactly one triplet",
                RangeQueriesTest::lineWithTripletOverFirstThree, FIRST_THREE,
                GRADES_OF_THREE_QUAVERS, TupletGrade.TRIPLET),
            new TupletSelectionCase("a grace note before three quavers",
                () -> songLineOf(graceQuaver(), quaver(), quaver(), quaver()), FIRST_FOUR,
                GRADES_OF_THREE_QUAVERS, null),
            new TupletSelectionCase("a grace note after three quavers",
                () -> songLineOf(quaver(), quaver(), quaver(), graceQuaver()), FIRST_FOUR,
                GRADES_OF_THREE_QUAVERS, null),
            new TupletSelectionCase("only grace notes",
                () -> songLineOf(graceQuaver(), graceQuaver()), FIRST_TWO, Set.of(), null)
        );
    }

    /** The line of a new one-line song of {@code elements}, in order. */
    private static Line songLineOf(StaffElement... elements) {
        return buildSong(draft -> Stream.of(elements).forEach(draft::append)).getLine(FIRST_LINE);
    }

    private static Line lineWithTripletOverFirstThree() {
        var line = songLineOf(quaver(), quaver(), quaver());
        addInEdit(line.getSong(), () -> tripletOver(line, FIRST_THREE, NoteValue.EIGHTH));

        return line;
    }

    /**
     * A selection, and the note the glissando toggle acts on for it.
     *
     * @param description the selection, as the test's display name
     * @param line        builds the line
     * @param selection   the selected elements
     * @param source      the index of the glissando's first note, or {@code null} when the toggle does
     *                    not apply
     */
    private record GlissandoSelectionCase(
        String description, Supplier<Line> line, ElementRange selection, @Nullable Integer source
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("glissandoSelectionCases")
    void testAGlissandoEndsOnASelectedNoteOrJoinsASelectedPairOfTwoPitches(GlissandoSelectionCase testCase) {
        var selection = new ElementRangeInLine(testCase.line().get(), testCase.selection());

        assertThat(RangeQueries.glissandoSourceIndex(selection)).isEqualTo(testCase.source());
    }

    static Stream<GlissandoSelectionCase> glissandoSelectionCases() {
        return Stream.of(
            new GlissandoSelectionCase("one note with a note before it",
                notatedLine(PITCH + " " + OTHER_PITCH), ElementRange.single(SECOND_ELEMENT), FIRST_ELEMENT),
            new GlissandoSelectionCase("the first note of a line",
                notatedLine(PITCH + " " + OTHER_PITCH), FIRST_ONLY, null),
            new GlissandoSelectionCase("a pair",
                notatedLine(PITCH + " " + OTHER_PITCH), FIRST_TWO, FIRST_ELEMENT),
            new GlissandoSelectionCase("three notes",
                notatedLine(PITCH + " " + OTHER_PITCH + " " + PITCH), FIRST_THREE, null),
            new GlissandoSelectionCase("a pair of one pitch",
                notatedLine(PITCH + " " + PITCH), FIRST_TWO, null),
            new GlissandoSelectionCase("a rest as the source",
                notatedLine("R " + PITCH), FIRST_TWO, null),
            new GlissandoSelectionCase("a rest as the target",
                notatedLine(PITCH + " R"), FIRST_TWO, null),
            new GlissandoSelectionCase("an existing glissando between two notes of one pitch",
                () -> songLineOf(crotchetWithGlissando(), crotchet()), FIRST_TWO, FIRST_ELEMENT)
        );
    }

    private static Supplier<Line> notatedLine(String notation) {
        return () -> notated(notation).get().getLine(FIRST_LINE);
    }

    /**
     * A selected line, and whether its stem direction can change.
     *
     * @param description the selection, as the test's display name
     * @param elements    makes the line's elements, in order; the whole line is selected
     * @param accepted    whether {@link RangeQueries#canModifyStemDirection} accepts it
     */
    private record StemSelectionCase(String description, Supplier<List<StaffElement>> elements, boolean accepted) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("stemSelectionCases")
    void testTheStemDirectionChangesOnlyForASelectionWithAStemmedNoteThatIsNotAGraceNote(StemSelectionCase testCase) {
        var line = lineOf(testCase.elements().get());
        var selection = new ElementRangeInLine(line, wholeRangeOf(line));

        assertThat(RangeQueries.canModifyStemDirection(selection)).isEqualTo(testCase.accepted());
    }

    static Stream<StemSelectionCase> stemSelectionCases() {
        return Stream.of(
            new StemSelectionCase("a stemmed note", () -> List.of(crotchet()), true),
            new StemSelectionCase("only a grace note", () -> List.of(graceQuaver()), false),
            new StemSelectionCase("a grace note with a stemmed note", () -> List.of(graceQuaver(), crotchet()), true),
            new StemSelectionCase("a whole note", () -> List.of(semibreve()), false),
            new StemSelectionCase("a rest", () -> List.of(crotchetRest()), false)
        );
    }

    /** The width of every crescendo in the neighbor cases, and of every selection but the single note. */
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
     * @param diminuendo  the kind of resolution the diminuendo item gets: it adds its own hairpin
     *                    over the selection, or the selection is ineligible
     */
    private record NeighborCase(
        String description,
        ElementRange selection,
        ElementRange crescendo,
        Class<? extends HairpinResolution> diminuendo
    ) {}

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
    void testACrescendoFlushWithTheSelectionExtendsOverBothWhileADiminuendoNeedsASelectionThatCanCarryIt(NeighborCase testCase) {
        var line = lineWithCrescendo(testCase.crescendo(), new ElementRange(0, LINE_LENGTH - 1));
        var selection = testCase.selection();
        var crescendo = testCase.crescendo();
        var joined = new ElementRange(
            Math.min(selection.begin(), crescendo.begin()), Math.max(selection.end(), crescendo.end()));

        assertCarries(resolveHairpin(line, selection, Hairpin.Kind.CRESCENDO), HairpinResolution.Extend.class, joined);

        var diminuendo = resolveHairpin(line, selection, Hairpin.Kind.DIMINUENDO);

        assertThat(diminuendo).isInstanceOf(testCase.diminuendo());

        if (diminuendo instanceof HairpinResolution.Applicable applicable) {
            assertThat(applicable.hairpin().range()).isEqualTo(selection);
        }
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
                AT_LINE_START, flushAfter(AT_LINE_START), HairpinResolution.Add.class),
            new NeighborCase("a crescendo flush after a selection mid-line",
                MID_LINE, flushAfter(MID_LINE), HairpinResolution.Add.class),
            new NeighborCase("a crescendo flush before a selection mid-line",
                MID_LINE, flushBefore(MID_LINE), HairpinResolution.Add.class),
            new NeighborCase("a crescendo flush after a single note",
                FIRST_ONLY, flushAfter(FIRST_ONLY), HairpinResolution.Ineligible.class)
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
        return RangeQueries.resolveHairpin(new ElementRangeInLine(line, selection), kind);
    }

    /** A line of quavers long enough for {@code extent}, holding a crescendo over {@code crescendo}. */
    private static Line lineWithCrescendo(ElementRange crescendo, ElementRange extent) {
        var line = lineOfQuavers(extent.end() + 1);
        addInEdit(line.getSong(), () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, crescendo));
        return line;
    }
}
