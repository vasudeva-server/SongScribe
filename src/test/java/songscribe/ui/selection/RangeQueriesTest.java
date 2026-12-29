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
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.TupletGrade;
import songscribe.ui.selection.RangeQueries.HairpinResolution;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LineSpans.SPAN_ADJACENCY_REACH;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.dupletOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.crotchetWithGlissando;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * The beam toggle removes the beam that holds both ends of the selection, adds one to any other
 * selection that can carry one, also across an end of a beam, and is ineligible for the rest.
 * <p>
 * The trill toggle removes a trill the selection overlaps, also where it could not add one. The
 * trill it adds leaves out a rest or a barline at either edge of the selection.
 * <p>
 * The fall toggle acts on every pitched note that is not a grace note, and on a grace note only
 * when it already has a fall.
 * <p>
 * The tie {@link RangeQueries#tieToggle} acts on for a selection, or that it names none; across the
 * edges of a one-note line the tie in comes before the tie out. The toggle
 * {@link RangeQueries#tieToggleWithPredecessor} gives for a tie that ends on a note, which never
 * is one for a tie that starts on it.
 * <p>
 * The tuplets the menu offers for a selection, and the one it checks, which it does only when the
 * selection is exactly a tuplet. A grace note at either end does not count. A selection of only
 * some of the elements of one tuplet offers none. One that holds a tuplet and more, or crosses an
 * end of one, is judged as a whole and offers each number that fits it, with none checked.
 * <p>
 * The source of the glissando the toggle adds or removes for a selection, or that there is none.
 * <p>
 * What the hairpin menu resolves to for a selection: a crescendo that is flush with the selection,
 * or overlaps it without covering it, is extended by the crescendo item over both, also when the
 * selection is a single note, while the diminuendo item judges the selection alone. A selection the
 * hairpin rule refuses for its own range is ineligible; one it refuses because another hairpin is in
 * the way, or that a same-kind hairpin already covers, is blocked.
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

    /** The toggle expected of a song, which names the notes of the song. */
    private interface ExpectedToggle extends Function<Song, RangeQueries.TieToggle> {}

    /** Adds a tie from the first note of the line at {@code anchorLine}. */
    private static ExpectedToggle adds(int anchorLine) {
        return song -> new RangeQueries.TieToggle.Add(firstNote(song, anchorLine));
    }

    /** Removes the tie from the first note of the line at {@code anchorLine}. */
    private static ExpectedToggle removes(int anchorLine) {
        return song -> new RangeQueries.TieToggle.Remove(firstNote(song, anchorLine));
    }

    private static ExpectedToggle ineligible() {
        return song -> new RangeQueries.TieToggle.Ineligible();
    }

    private static NoteElement firstNote(Song song, int line) {
        return (NoteElement) song.getLine(line).getElement(FIRST_ELEMENT);
    }

    /**
     * A song, a selection in it, and what the tie toggle does for that selection.
     *
     * @param description the selection, as the test's display name
     * @param song        builds the song
     * @param selected    the selection
     * @param expected    the toggle
     */
    private record TieSelectionCase(
        String description, Supplier<Song> song, Selected selected, ExpectedToggle expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("tieSelectionCases")
    void testTheTieToggleActsOnTheOneTieThatASelectionNames(TieSelectionCase testCase) {
        var song = testCase.song().get();
        var selected = testCase.selected();
        var selection = new ElementRangeInLine(song.getLine(selected.line()), selected.range());

        assertThat(RangeQueries.tieToggle(selection)).isEqualTo(testCase.expected().apply(song));
    }

    static Stream<TieSelectionCase> tieSelectionCases() {
        return Stream.of(
            new TieSelectionCase("two adjacent notes at one staff position",
                notated(PITCH + " " + PITCH), new Selected(FIRST_LINE, FIRST_TWO), adds(FIRST_LINE)),
            new TieSelectionCase("two notes at one staff position on either side of a barline",
                notated(PITCH + " | " + PITCH), new Selected(FIRST_LINE, FIRST_THREE), adds(FIRST_LINE)),
            new TieSelectionCase("a note and the barline after it",
                notated(PITCH + " | " + PITCH), new Selected(FIRST_LINE, FIRST_TWO), ineligible()),
            new TieSelectionCase("a note and the two barlines after it",
                notated(PITCH + " | | " + PITCH), new Selected(FIRST_LINE, FIRST_THREE), ineligible()),
            new TieSelectionCase("three notes at one staff position",
                notated(PITCH + " " + PITCH + " " + PITCH), new Selected(FIRST_LINE, FIRST_THREE), ineligible()),
            new TieSelectionCase("four notes at one staff position",
                notated(PITCH + " " + PITCH + " " + PITCH + " " + PITCH), new Selected(FIRST_LINE, FIRST_FOUR),
                ineligible()),
            new TieSelectionCase("two notes at one staff position on either side of a key change",
                notated(PITCH + " K:" + Key.ONE_FLAT.name() + " " + PITCH),
                new Selected(FIRST_LINE, FIRST_THREE), ineligible()),
            new TieSelectionCase("two notes at different staff positions",
                notated(PITCH + " " + OTHER_PITCH), new Selected(FIRST_LINE, FIRST_TWO), ineligible()),
            new TieSelectionCase("two quavers that one beam holds",
                beamedOverFirstTwo("Q Q"), new Selected(FIRST_LINE, FIRST_TWO), ineligible()),
            new TieSelectionCase("two tied notes",
                notated(PITCH + " ~ " + PITCH), new Selected(FIRST_LINE, FIRST_TWO), removes(FIRST_LINE)),
            new TieSelectionCase("a line's last note, with the same note starting the next line",
                notated("" + PITCH, "" + PITCH), new Selected(FIRST_LINE, FIRST_ONLY), adds(FIRST_LINE)),
            new TieSelectionCase("the first of several notes, with the same note ending the previous line",
                notated("" + PITCH, PITCH + " " + OTHER_PITCH), new Selected(SECOND_LINE, FIRST_ONLY),
                adds(FIRST_LINE)),
            new TieSelectionCase("a line's last note before a barline, with the same note starting the next line",
                notated(PITCH + " |", "" + PITCH), new Selected(FIRST_LINE, FIRST_ONLY), adds(FIRST_LINE)),
            new TieSelectionCase("a line's first note after a barline, with the same note ending the previous line",
                notated("" + PITCH, "| " + PITCH), new Selected(SECOND_LINE, ElementRange.single(SECOND_ELEMENT)),
                adds(FIRST_LINE)),
            new TieSelectionCase("a line's last note, with another staff position starting the next line",
                notated("" + PITCH, "" + OTHER_PITCH), new Selected(FIRST_LINE, FIRST_ONLY), ineligible()),
            new TieSelectionCase("a one-note line that only the previous line can tie to",
                notated("" + PITCH, "" + PITCH, "" + OTHER_PITCH), new Selected(SECOND_LINE, FIRST_ONLY),
                adds(FIRST_LINE)),
            new TieSelectionCase("a one-note line that only the next line can tie to",
                notated("" + OTHER_PITCH, "" + PITCH, "" + PITCH), new Selected(SECOND_LINE, FIRST_ONLY),
                adds(SECOND_LINE)),
            new TieSelectionCase("a one-note line with a tie in and a tie out",
                notated("" + PITCH, "" + PITCH, "" + PITCH), new Selected(SECOND_LINE, FIRST_ONLY),
                adds(FIRST_LINE)),
            new TieSelectionCase("a one-note line that neither neighboring line can tie to",
                notated("" + OTHER_PITCH, "" + PITCH, "" + OTHER_PITCH), new Selected(SECOND_LINE, FIRST_ONLY),
                ineligible())
        );
    }

    /**
     * A note, and the toggle of the tie that ends on it.
     *
     * @param description the case, as the test's display name
     * @param song        builds the song
     * @param line        the index of the note's line
     * @param index       the index of the note in its line
     * @param expected    the toggle
     */
    private record TieToggleOfNoteCase(
        String description, Supplier<Song> song, int line, int index, ExpectedToggle expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("tieToggleOfNoteCases")
    void testTheTieToggleOfANoteIsForATieThatEndsOnIt(TieToggleOfNoteCase testCase) {
        var song = testCase.song().get();

        assertThat(RangeQueries.tieToggleWithPredecessor(song.getLine(testCase.line()), testCase.index()))
            .isEqualTo(testCase.expected().apply(song));
    }

    static Stream<TieToggleOfNoteCase> tieToggleOfNoteCases() {
        return Stream.of(
            new TieToggleOfNoteCase("an adjacent pair",
                notated(PITCH + " " + PITCH), FIRST_LINE, SECOND_ELEMENT, adds(FIRST_LINE)),
            new TieToggleOfNoteCase("a tied pair",
                notated(PITCH + " ~ " + PITCH), FIRST_LINE, SECOND_ELEMENT, removes(FIRST_LINE)),
            new TieToggleOfNoteCase("a pair around a barline",
                notated(PITCH + " | " + PITCH), FIRST_LINE, THIRD_ELEMENT, adds(FIRST_LINE)),
            new TieToggleOfNoteCase("a tie back to the previous line",
                notated("" + PITCH, "" + PITCH), SECOND_LINE, FIRST_ELEMENT, adds(FIRST_LINE)),
            new TieToggleOfNoteCase("only a tie forward to the next line",
                notated("" + PITCH, "" + PITCH), FIRST_LINE, FIRST_ELEMENT, ineligible()),
            new TieToggleOfNoteCase("a grace note",
                notated(PITCH + " g" + PITCH + " " + PITCH), FIRST_LINE, SECOND_ELEMENT, ineligible())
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
     * A selection, and what the beam toggle does for it.
     *
     * @param description the selection, as the test's display name
     * @param line        builds the line
     * @param selection   the selected elements
     * @param expected    the kind of toggle
     */
    private record BeamToggleCase(
        String description,
        Supplier<Line> line,
        ElementRange selection,
        Class<? extends RangeQueries.BeamToggle> expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("beamToggleCases")
    void testTheBeamToggleRemovesTheBeamThatHoldsTheSelectionAndAddsOneToAnyOtherThatCanCarryIt(BeamToggleCase testCase) {
        var line = testCase.line().get();
        var selection = testCase.selection();

        var toggle = RangeQueries.beamToggle(new ElementRangeInLine(line, selection));

        assertThat(toggle).isInstanceOf(testCase.expected());

        if (toggle instanceof RangeQueries.BeamToggle.Remove(var beam)) {
            assertThat(beam).isSameAs(line.spanRegistry().findBeamAt(selection.begin()));
        }
    }

    static Stream<BeamToggleCase> beamToggleCases() {
        return Stream.of(
            new BeamToggleCase("notes with no beam",
                () -> songLineOf(quaver(), quaver()), FIRST_TWO, RangeQueries.BeamToggle.Add.class),
            new BeamToggleCase("notes inside a beam",
                () -> threeQuaversBeamedOver(FIRST_THREE), FIRST_TWO, RangeQueries.BeamToggle.Remove.class),
            new BeamToggleCase("notes across the end of a beam",
                () -> threeQuaversBeamedOver(FIRST_TWO), new ElementRange(SECOND_ELEMENT, THIRD_ELEMENT),
                RangeQueries.BeamToggle.Add.class),
            new BeamToggleCase("notes that cannot be beamed",
                () -> songLineOf(crotchet(), crotchet()), FIRST_TWO, RangeQueries.BeamToggle.Ineligible.class)
        );
    }

    private static Line threeQuaversBeamedOver(ElementRange beamed) {
        var line = songLineOf(quaver(), quaver(), quaver());
        addInEdit(line.getSong(), () -> beamOver(line, beamed));

        return line;
    }

    /**
     * A selection on a line that has a trill over its first element or none, and what the trill
     * toggle does for it.
     *
     * @param description the selection, as the test's display name
     * @param elements    makes the line's elements, in order; the whole line is selected
     * @param trilled     whether a trill already stands on the first element
     * @param expected    the kind of toggle
     * @param added       the elements under the trill to add, or {@code null} when none is added
     */
    private record TrillToggleCase(
        String description,
        Supplier<List<StaffElement>> elements,
        ExistingTrill trilled,
        Class<? extends RangeQueries.TrillToggle> expected,
        @Nullable ElementRange added
    ) {}

    private enum ExistingTrill {
        NONE,
        ON_FIRST_ELEMENT
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("trillToggleCases")
    void testTheTrillToggleRemovesAnOverlappedTrillOrAddsOneOverTheNotesAlone(TrillToggleCase testCase) {
        var line = songLineOf(testCase.elements().get().toArray(StaffElement[]::new));

        if (testCase.trilled() == ExistingTrill.ON_FIRST_ELEMENT) {
            addInEdit(line.getSong(), () -> trillOver(line, FIRST_ONLY));
        }

        var selection = new ElementRangeInLine(line, wholeRangeOf(line));

        var toggle = RangeQueries.trillToggle(selection);

        assertThat(toggle).isInstanceOf(testCase.expected());

        if (toggle instanceof RangeQueries.TrillToggle.Add(var trill)) {
            assertThat(trill.range()).isEqualTo(testCase.added());
        }
    }

    static Stream<TrillToggleCase> trillToggleCases() {
        Supplier<List<StaffElement>> notes = () -> List.of(quaver(), quaver());
        Supplier<List<StaffElement>> notesAroundARest = () -> List.of(quaver(), crotchetRest(), quaver());

        Supplier<List<StaffElement>> notesBetweenARestAndABarline =
            () -> List.of(crotchetRest(), quaver(), quaver(), singleBarline());

        return Stream.of(
            new TrillToggleCase("notes with no trill", notes, ExistingTrill.NONE,
                RangeQueries.TrillToggle.Add.class, FIRST_TWO),
            new TrillToggleCase("a rest before the notes and a barline after them", notesBetweenARestAndABarline,
                ExistingTrill.NONE, RangeQueries.TrillToggle.Add.class,
                new ElementRange(SECOND_ELEMENT, THIRD_ELEMENT)),
            new TrillToggleCase("notes that overlap a trill", notes, ExistingTrill.ON_FIRST_ELEMENT,
                RangeQueries.TrillToggle.Remove.class, null),
            new TrillToggleCase("a rest between two notes", notesAroundARest, ExistingTrill.NONE,
                RangeQueries.TrillToggle.Ineligible.class, null),
            new TrillToggleCase("a rest between two notes, overlapping a trill", notesAroundARest,
                ExistingTrill.ON_FIRST_ELEMENT, RangeQueries.TrillToggle.Remove.class, null)
        );
    }

    /**
     * One selected element, and whether the fall toggle acts on it.
     *
     * @param description the element, as the test's display name
     * @param element     makes the element
     * @param actedOn     whether the toggle acts on it
     */
    private record FallCase(String description, Supplier<StaffElement> element, boolean actedOn) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("fallCases")
    void testTheFallToggleActsOnPitchedNotesAndOnAnyNoteThatAlreadyHasAFall(FallCase testCase) {
        var selection = new ElementRangeInLine(songLineOf(testCase.element().get()), FIRST_ONLY);
        var expected = testCase.actedOn() ? new int[] { FIRST_ELEMENT } : new int[0];

        assertThat(RangeQueries.fallIndices(selection)).isEqualTo(expected);
    }

    static Stream<FallCase> fallCases() {
        return Stream.of(
            new FallCase("a pitched note", StaffElementFactory::crotchet, true),
            new FallCase("a rest", StaffElementFactory::crotchetRest, false),
            new FallCase("a grace note", StaffElementFactory::graceQuaver, false),
            new FallCase("a grace note that already has a fall", StaffElementFactory::graceQuaverWithFall, true)
        );
    }

    /** The grades that three quavers can carry under a crotchet beat. */
    private static final Set<TupletGrade> GRADES_OF_THREE_QUAVERS = Set.of(TupletGrade.TRIPLET, TupletGrade.SEXTUPLET);

    /** The grades that six quavers, which fill three crotchets, can carry under a crotchet beat. */
    private static final Set<TupletGrade> GRADES_OF_SIX_QUAVERS = Set.of(TupletGrade.TRIPLET, TupletGrade.SEXTUPLET);

    private static final int FOUR_QUAVERS = 4;
    private static final int SIX_QUAVERS = 6;
    private static final ElementRange ALL_SIX = new ElementRange(0, SIX_QUAVERS - 1);
    private static final ElementRange LAST_THREE_OF_SIX = new ElementRange(FIRST_THREE.end() + 1, SIX_QUAVERS - 1);

    /**
     * A selection, and what the tuplet menu shows for it.
     *
     * @param description the selection, as the test's display name
     * @param line        builds the line
     * @param selection   the selected elements
     * @param offered     the grades the menu offers
     * @param checked     the grade the menu checks, or {@code null} for none
     */
    private record TupletSelectionCase(
        String description,
        Supplier<Line> line,
        ElementRange selection,
        Set<TupletGrade> offered,
        @Nullable TupletGrade checked
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("tupletSelectionCases")
    void testTupletsAreOfferedForTheSelectionWithoutItsEdgeGraceNotesAndNeverForPartOfATuplet(TupletSelectionCase testCase) {
        var selection = new ElementRangeInLine(testCase.line().get(), testCase.selection());

        assertThat(RangeQueries.tupletMenuState(selection))
            .isEqualTo(new TupletMenuState(testCase.offered(), testCase.checked()));
    }

    static Stream<TupletSelectionCase> tupletSelectionCases() {
        return Stream.of(
            new TupletSelectionCase("three quavers",
                () -> songLineOf(quaver(), quaver(), quaver()), FIRST_THREE, GRADES_OF_THREE_QUAVERS, null),
            new TupletSelectionCase("a barline between the quavers",
                () -> songLineOf(quaver(), singleBarline(), quaver(), quaver()), FIRST_FOUR, Set.of(), null),
            new TupletSelectionCase("part of a triplet",
                RangeQueriesTest::lineWithTripletOverFirstThree, FIRST_TWO, Set.of(), null),
            new TupletSelectionCase("three quavers that cross the end of a triplet",
                RangeQueriesTest::lineWithTripletOverFirstThree, new ElementRange(1, 3),
                GRADES_OF_THREE_QUAVERS, null),
            new TupletSelectionCase("a triplet and the three quavers after it",
                () -> quaversWithTriplets(SIX_QUAVERS, FIRST_THREE), ALL_SIX, GRADES_OF_SIX_QUAVERS, null),
            new TupletSelectionCase("two whole triplets",
                () -> quaversWithTriplets(SIX_QUAVERS, FIRST_THREE, LAST_THREE_OF_SIX), ALL_SIX,
                GRADES_OF_SIX_QUAVERS, null),
            new TupletSelectionCase("exactly one triplet",
                RangeQueriesTest::lineWithTripletOverFirstThree, FIRST_THREE,
                GRADES_OF_THREE_QUAVERS, TupletGrade.TRIPLET),
            new TupletSelectionCase("exactly one duplet that the beat in force would not give",
                RangeQueriesTest::lineWithDupletOverTwoQuavers, FIRST_TWO,
                Set.of(TupletGrade.DUPLET), TupletGrade.DUPLET),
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
        return quaversWithTriplets(FOUR_QUAVERS, FIRST_THREE);
    }

    private static Line lineWithDupletOverTwoQuavers() {
        var line = lineOfQuavers(FIRST_TWO.end() + 1);
        addInEdit(line.getSong(), () -> dupletOver(line, FIRST_TWO, NoteValue.EIGHTH));

        return line;
    }

    private static Line quaversWithTriplets(int quaverCount, ElementRange... triplets) {
        var line = lineOfQuavers(quaverCount);

        for (var triplet : triplets) {
            addInEdit(line.getSong(), () -> tripletOver(line, triplet, NoteValue.EIGHTH));
        }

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

    /** The width of every crescendo that is flush with a selection, and of a selection that can carry one. */
    private static final int NOTES_PER_HAIRPIN = 2;

    /** A selection that begins the line, where nothing comes before it for a hairpin to reach into. */
    private static final ElementRange AT_LINE_START = new ElementRange(0, NOTES_PER_HAIRPIN - 1);

    /** A selection with room for a hairpin on either side, clear of both ends of the line. */
    private static final ElementRange MID_LINE = new ElementRange(
        NOTES_PER_HAIRPIN + SPAN_ADJACENCY_REACH, 2 * NOTES_PER_HAIRPIN + SPAN_ADJACENCY_REACH - 1);

    private static final int LINE_LENGTH = MID_LINE.end() + SPAN_ADJACENCY_REACH + NOTES_PER_HAIRPIN;

    /** Shares two elements with {@link #OVERLAPPING}, and begins before it. */
    private static final ElementRange OVERLAPPED = new ElementRange(0, 2);

    private static final ElementRange OVERLAPPING = new ElementRange(1, 3);

    /** Holds the whole of {@link #INSIDE}, and an element on either side of it. */
    private static final ElementRange COVERING = new ElementRange(0, 3);

    private static final ElementRange INSIDE = new ElementRange(1, 2);

    /**
     * One selection with a crescendo already on the line that is flush with it, or overlaps it
     * without covering it.
     *
     * @param description the case, as the test's display name
     * @param selection   the selected elements
     * @param crescendo   the crescendo already on the line
     * @param diminuendo  the kind of resolution the diminuendo item gets: it adds its own hairpin
     *                    over the selection, the selection is ineligible, or the crescendo is in the
     *                    way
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
    void testACrescendoFlushWithOrOverlappingTheSelectionExtendsOverBothWhileADiminuendoNeedsASelectionThatCanCarryIt(NeighborCase testCase) {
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
                FIRST_ONLY, flushAfter(FIRST_ONLY), HairpinResolution.Ineligible.class),
            new NeighborCase("a crescendo that overlaps the start of the selection",
                OVERLAPPING, OVERLAPPED, HairpinResolution.Blocked.class),
            new NeighborCase("a crescendo inside a longer selection",
                COVERING, INSIDE, HairpinResolution.Blocked.class)
        );
    }

    @ParameterizedTest
    @EnumSource(Hairpin.Kind.class)
    void testWithNoHairpinNearbyEveryItemAddsOverTheSelection(Hairpin.Kind kind) {
        var line = lineOfQuavers(LINE_LENGTH);

        assertCarries(resolveHairpin(line, AT_LINE_START, kind), HairpinResolution.Add.class, AT_LINE_START);
    }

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
