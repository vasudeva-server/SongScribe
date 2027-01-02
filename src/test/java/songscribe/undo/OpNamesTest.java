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
package songscribe.undo;

import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.LyricEdit;
import songscribe.dom.LyricWrite;
import songscribe.dom.OpName;
import songscribe.dom.Ss;
import songscribe.dom.StaffElementRun;
import songscribe.dom.SyllableEnd;
import songscribe.font.DocumentFonts;
import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.FontChange;
import songscribe.message.mutation.FootnotesChange;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.LyricsChange;
import songscribe.message.mutation.LyricsField;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.MutationBatch;
import songscribe.message.mutation.PageSetupChange;
import songscribe.message.mutation.RowHeightAdjustmentChange;
import songscribe.message.mutation.SongMetadataChange;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;
import songscribe.message.mutation.TempoChange;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;
import songscribe.util.SealedTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.NullGuards.assertNonNull;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SpanFactory.beamOver;

/**
 * That an edit is named for what it acted on: the category every element shares, and how many
 * of them there were; whether a lyric edit adds, deletes or edits one; and which change names an
 * edit that holds several.
 *
 * <p>Every name method is a pure function of its arguments, so each case is the arguments and the
 * name they must produce — no document, no window, nothing arranged.
 *
 * <p><b>The expected values are built from the same {@code Strings} keys the production code
 * reads</b>, never from the English text, which would duplicate the resource file into the test
 * and pin a wording nobody promised. What each case actually claims is therefore the mapping —
 * that <em>this</em> list of types selects <em>that</em> key, and that the count reaching the
 * key is the number of elements rather than a constant. The plural assertions would pass
 * against a key whose choice pattern was broken in a way that moved both forms together, so
 * each also asserts that the two forms differ.
 *
 * <p>The table has one row for each element kind, and a test holds it complete.
 */
class OpNamesTest extends UnitTest {

    /** The count every plural case uses. Two is the smallest number that is not one. */
    private static final int SEVERAL = 2;

    /**
     * One category, named through a representative type rather than through the private enum.
     *
     * @param description the category's name, which doubles as the test's display name
     * @param removeKey   the key {@code OpNames.removeName} must select for these types
     * @param addKey      the key {@code OpNames.addName} must select for {@link #one}'s type
     * @param one         a single element of the category
     * @param several     more than one, all of the category
     */
    private record CategoryCase(
        String description,
        Strings.UnaryKey<Number> removeKey,
        Strings.PlainKey addKey,
        List<ElementType> one,
        List<ElementType> several
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<CategoryCase> categoryCases() {
        return Stream.of(
            new CategoryCase("note",
                Strings.ACTION_EDIT_OP_REMOVE_NOTE, Strings.ACTION_EDIT_OP_ADD_NOTE,
                List.of(ElementType.CROTCHET),
                List.of(ElementType.CROTCHET, ElementType.QUAVER)),

            new CategoryCase("rest",
                Strings.ACTION_EDIT_OP_REMOVE_REST, Strings.ACTION_EDIT_OP_ADD_REST,
                List.of(ElementType.CROTCHET_REST),
                List.of(ElementType.CROTCHET_REST, ElementType.QUAVER_REST)),

            new CategoryCase("barline",
                Strings.ACTION_EDIT_OP_REMOVE_BARLINE, Strings.ACTION_EDIT_OP_ADD_BARLINE,
                List.of(ElementType.SINGLE_BARLINE),
                List.of(ElementType.SINGLE_BARLINE, ElementType.DOUBLE_BARLINE)),

            new CategoryCase("repeat",
                Strings.ACTION_EDIT_OP_REMOVE_REPEAT, Strings.ACTION_EDIT_OP_ADD_REPEAT,
                List.of(ElementType.REPEAT_LEFT),
                List.of(ElementType.REPEAT_LEFT, ElementType.REPEAT_RIGHT)),

            new CategoryCase("breath mark",
                Strings.ACTION_EDIT_OP_REMOVE_BREATH_MARK, Strings.ACTION_EDIT_OP_ADD_BREATH_MARK,
                List.of(ElementType.BREATH_MARK),
                List.of(ElementType.BREATH_MARK, ElementType.BREATH_MARK)),

            new CategoryCase("grace note",
                Strings.ACTION_EDIT_OP_REMOVE_NOTE, Strings.ACTION_EDIT_OP_ADD_GRACE_NOTE,
                List.of(ElementType.GRACE_QUAVER),
                List.of(ElementType.GRACE_QUAVER, ElementType.GRACE_QUAVER)),

            new CategoryCase("key change",
                Strings.ACTION_EDIT_OP_REMOVE_KEY_CHANGE, Strings.ACTION_EDIT_OP_ADD_KEY,
                List.of(ElementType.KEY_CHANGE),
                List.of(ElementType.KEY_CHANGE, ElementType.KEY_CHANGE))
        );
    }

    @Test
    void testCategoryTableHasOneRowForEachElementKind() {
        var kinds = categoryCases()
            .map(testCase -> testCase.one().getFirst().kind())
            .toList();

        assertThat(kinds).containsExactlyInAnyOrder(ElementType.Kind.values());
    }

    /** What a note holds in one script, as the name of a lyric edit depends on it. */
    private enum Holding { NOTHING, CARRIER, SYLLABLE }

    /**
     * @param lyric   the lyric on the note before the edit, or null for none
     * @param holding what {@link #lyric} is
     */
    private record LyricBefore(String description, @Nullable Lyric lyric, Holding holding) {}

    /**
     * @param leaves what the note holds after the edit, as {@code LyricChain.commit} promises
     */
    private record LyricEditCase(String description, LyricEdit edit, Holding leaves) {}

    private record LyricCase(LyricBefore before, LyricEditCase edit) {

        /** The rule {@code OpNames.lyricName} promises, from what the note holds before and after. */
        Strings.PlainKey expectedKey() {
            if (before.holding() != Holding.NOTHING && edit.leaves() == Holding.NOTHING) {
                return Strings.ACTION_EDIT_OP_REMOVE_LYRIC;
            }

            if (before.holding() != Holding.SYLLABLE && edit.leaves() == Holding.SYLLABLE) {
                return Strings.ACTION_EDIT_OP_ADD_LYRIC;
            }

            return Strings.ACTION_EDIT_OP_EDIT_LYRIC;
        }

        @Override
        public String toString() {
            return edit.description() + " on " + before.description();
        }
    }

    static Stream<LyricCase> lyricCases() {
        var syllable = new Lyric.Syllable(text("la"), SyllableEnd.WORD_END);
        var text = text("lo");

        var befores = List.of(
            new LyricBefore("a bare note", null, Holding.NOTHING),
            new LyricBefore("a melisma carrier", new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA), Holding.CARRIER),
            new LyricBefore("a syllable", syllable, Holding.SYLLABLE));

        var edits = List.of(
            new LyricEditCase("an erasure", new LyricEdit.Write(new LyricWrite.Erase()), Holding.NOTHING),
            new LyricEditCase("a carrier stored",
                new LyricEdit.Write(new LyricWrite.Store(new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END))),
                Holding.CARRIER),
            new LyricEditCase("a syllable stored",
                new LyricEdit.Write(new LyricWrite.Store(new Lyric.Syllable(text, SyllableEnd.WORD_END))),
                Holding.SYLLABLE),
            new LyricEditCase("a melisma run on", new LyricEdit.RunMelismaOn(text), Holding.SYLLABLE),
            new LyricEditCase("a melisma extended back", new LyricEdit.ExtendMelismaBack(), Holding.CARRIER),
            new LyricEditCase("a word continued", new LyricEdit.ContinueWord(), Holding.CARRIER));

        return befores.stream().flatMap(before -> edits.stream().map(edit -> new LyricCase(before, edit)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricCases")
    void testLyricNameNamesAnEditByWhatTheNoteHoldsBeforeAndAfter(LyricCase testCase) {
        assertThat(OpNames.lyricName(testCase.before().lyric(), testCase.edit().edit()))
            .isEqualTo(OpName.of(testCase.expectedKey()));
    }

    /**
     * The ranks {@code OpNames.changesName} promises, weakest first. An accidental restamp and a
     * change of where a line of the lyrics begins rank below every other kind, because neither names an
     * edit that holds a change of another kind: the entry of the first note of a song also starts a line
     * there.
     */
    private enum Rank { LINE_PLACE, ACCIDENTAL_RESTAMP, SPAN_OR_TIE, PROPERTY, ELEMENT, LINE }

    /**
     * One change of one concrete kind of {@link Mutation}.
     *
     * @param make the change, on a line of {@link #QUAVERS} quavers
     */
    private record Representative(String description, Rank rank, Function<Line, Mutation> make) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** Two, so that a beam can span the line. */
    private static final int QUAVERS = 2;

    private static List<Representative> representatives() {
        var bothNotes = new StaffElementRun.ElementRange(0, 1);

        return List.of(
            new Representative("a line inserted", Rank.LINE, line -> new LineInsertion(0, line)),
            new Representative("a line deleted", Rank.LINE, line -> new LineDeletion(0, line)),

            new Representative("an element inserted", Rank.ELEMENT,
                line -> new ElementInsertion(line, 0, line.getElement(0))),
            new Representative("an element deleted", Rank.ELEMENT,
                line -> new ElementDeletion(line, 0, List.of(line.getElement(0)))),
            new Representative("an element replaced", Rank.ELEMENT,
                line -> new ElementReplacement(line, 0, line.getElement(0), line.getElement(1))),
            new Representative("an element modified", Rank.ELEMENT,
                line -> ElementModification.begin(line, 0, line.getElement(0), Set.of(ElementField.PITCH))
                    .finish()),

            new Representative("a line's key changed", Rank.PROPERTY,
                line -> new LineKeyChange(line, null, Key.ONE_SHARP)),
            new Representative("the metadata changed", Rank.PROPERTY, line -> {
                var metadata = line.getSong().getMetadata();
                return new SongMetadataChange(metadata, metadata);
            }),
            new Representative("the tempo changed", Rank.PROPERTY, line -> {
                var tempo = line.getSong().getTempo();
                return new TempoChange(tempo, tempo);
            }),
            new Representative("the footnotes changed", Rank.PROPERTY, _ -> new FootnotesChange("", "")),
            new Representative("the page setup changed", Rank.PROPERTY, line -> {
                var pageSetup = line.getSong().getPageSetup();
                return new PageSetupChange(pageSetup, pageSetup);
            }),
            new Representative("the row height changed", Rank.PROPERTY,
                _ -> new RowHeightAdjustmentChange(new Ss(0), new Ss(1))),
            new Representative("the lyrics changed", Rank.PROPERTY,
                _ -> new LyricsChange(LyricsField.UNDER, "", "")),
            new Representative("the fonts changed", Rank.PROPERTY,
                _ -> new FontChange(DocumentFonts.defaultFonts(), DocumentFonts.defaultFonts())),

            new Representative("a span added", Rank.SPAN_OR_TIE,
                line -> new SpanAddition(line, beamOver(line, bothNotes))),
            new Representative("a span removed", Rank.SPAN_OR_TIE,
                line -> new SpanRemoval(line, beamOver(line, bothNotes))),
            new Representative("a tie added", Rank.SPAN_OR_TIE,
                line -> new TieAddition(line, line.noteAt(0))),
            new Representative("a tie removed", Rank.SPAN_OR_TIE,
                line -> new TieRemoval(line, line.noteAt(0))),

            new Representative("a line of the lyrics started", Rank.LINE_PLACE,
                line -> ElementModification.begin(line, 0, line.getElement(0), Set.of(ElementField.LINE_PLACE))
                    .finish()),
            new Representative("an accidental restamped", Rank.ACCIDENTAL_RESTAMP, line -> {
                var note = line.noteAt(0);
                return AccidentalRestamp.stamping(line, note, note.accidentalState());
            }));
    }

    /**
     * @param earlier the change the edit made first
     * @param later   the change the edit made second
     */
    private record RankCase(Representative earlier, Representative later) {

        /**
         * @param earlierChange the change {@link #earlier} makes
         * @param laterChange   the change {@link #later} makes
         */
        OpName expectedName(Mutation earlierChange, Mutation laterChange) {
            var comparison = later.rank().compareTo(earlier.rank());

            if (comparison > 0) {
                return OpNames.changesName(batchOf(laterChange));
            }

            if (comparison < 0) {
                return OpNames.changesName(batchOf(earlierChange));
            }

            return switch (earlier.rank()) {
                case ELEMENT -> OpName.of(Strings.ACTION_EDIT_OP_EDIT_NOTE, SEVERAL);
                case LINE -> OpName.of(Strings.ACTION_EDIT_OP_EDIT_LINES);
                case LINE_PLACE, ACCIDENTAL_RESTAMP, SPAN_OR_TIE, PROPERTY -> OpNames.changesName(batchOf(earlierChange));
            };
        }

        @Override
        public String toString() {
            return earlier + ", then " + later;
        }
    }

    static Stream<RankCase> rankCases() {
        var representatives = representatives();

        return representatives.stream().flatMap(earlier -> representatives.stream()
            .filter(later -> later != earlier)
            .map(later -> new RankCase(earlier, later)));
    }

    @Test
    void testTheRankCasesHaveARepresentativeOfEveryKindOfChange() {
        var line = lineOfQuavers(QUAVERS);
        var kinds = representatives().stream()
            .map(representative -> representative.make().apply(line).getClass())
            .collect(Collectors.toSet());

        assertThat(kinds).isEqualTo(SealedTypes.leavesOf(Mutation.class));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rankCases")
    void testChangesNameNamesAnEditByItsHighestRankedChangeAndAMixOfEqualRankByItsKind(RankCase testCase) {
        var line = lineOfQuavers(QUAVERS);
        var earlier = testCase.earlier().make().apply(line);
        var later = testCase.later().make().apply(line);

        assertThat(OpNames.changesName(batchOf(earlier, later))).isEqualTo(testCase.expectedName(earlier, later));
    }

    @Test
    void testChangesNameCountsTheNotesOfEveryDeletionInTheEdit() {
        var line = lineOfQuavers(QUAVERS);
        var first = new ElementDeletion(line, 0, List.of(line.getElement(0)));
        var second = new ElementDeletion(line, 0, List.of(line.getElement(1)));

        assertThat(OpNames.changesName(batchOf(first, second)))
            .isEqualTo(OpName.of(Strings.ACTION_EDIT_OP_REMOVE_NOTE, QUAVERS));
    }

    /**
     * @param change a change of one kind to the note at an index of the line
     */
    private record NoteChangeCase(String description, BiFunction<Line, Integer, Mutation> change) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NoteChangeCase> noteChangeCases() {
        return Stream.of(
            new NoteChangeCase("modifications", (line, index) ->
                ElementModification.begin(line, index, line.getElement(index), Set.of(ElementField.PITCH)).finish()),
            new NoteChangeCase("accidental restamps", (line, index) -> {
                var note = line.noteAt(index);
                return AccidentalRestamp.stamping(line, note, note.accidentalState());
            }));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("noteChangeCases")
    void testChangesNameCountsTheNotesChangedAndNotTheChanges(NoteChangeCase testCase) {
        var line = lineOfQuavers(QUAVERS);
        var first = testCase.change().apply(line, 0);
        var firstAgain = testCase.change().apply(line, 0);
        var second = testCase.change().apply(line, 1);

        assertThat(OpNames.changesName(batchOf(first, firstAgain)))
            .isEqualTo(OpName.of(Strings.ACTION_EDIT_OP_EDIT_NOTE, 1));
        assertThat(OpNames.changesName(batchOf(first, second)))
            .isEqualTo(OpName.of(Strings.ACTION_EDIT_OP_EDIT_NOTE, QUAVERS));
    }

    private static MutationBatch batchOf(Mutation... mutations) {
        return assertNonNull(MutationBatch.of(List.of(mutations)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("categoryCases")
    void testRemoveNameNamesElementsByCategoryAndCount(CategoryCase testCase) {
        var singular = OpNames.removeName(testCase.one());
        var plural = OpNames.removeName(testCase.several());

        assertThat(singular).isEqualTo(OpName.of(testCase.removeKey(), 1));
        assertThat(plural).isEqualTo(OpName.of(testCase.removeKey(), SEVERAL));

        // The count has to reach the choice pattern, and the pattern has to distinguish on it.
        // Comparing the resolved forms is what catches a pattern whose branches say the same
        // thing, which both assertions above would accept.
        assertThat(plural).isNotEqualTo(singular);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("categoryCases")
    void testAddNameNamesAnInsertionByItsCategory(CategoryCase testCase) {
        var type = testCase.one().getFirst();

        assertThat(OpNames.addName(type)).isEqualTo(OpName.of(testCase.addKey()));
    }

    private record SeveralTypesCase(String description, List<ElementType> types, OpName expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<SeveralTypesCase> severalTypesCases() {
        var noteWithGrace = List.of(ElementType.CROTCHET, ElementType.GRACE_QUAVER);

        return Stream.of(
            new SeveralTypesCase("a grace note folds into its host's category",
                noteWithGrace, OpName.of(Strings.ACTION_EDIT_OP_REMOVE_NOTE, noteWithGrace.size())),

            // The pair a key change's deletion actually produces: Line.effectiveBegin drags the
            // barline the key change sits behind out with it, and the two are in different
            // categories.
            new SeveralTypesCase("a mix of categories is generic",
                List.of(ElementType.SINGLE_BARLINE, ElementType.KEY_CHANGE),
                OpName.of(Strings.ACTION_EDIT_OP_REMOVE_ELEMENTS))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("severalTypesCases")
    void testRemoveNameNamesElementsOfSeveralTypes(SeveralTypesCase testCase) {
        assertThat(OpNames.removeName(testCase.types())).isEqualTo(testCase.expected());
    }
}
