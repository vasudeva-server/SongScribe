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
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.FragmentPasteFactory.captured;
import static songscribe.dom.FragmentPasteFactory.readyPaste;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.ProjectedWalks.assertWalkAgreesWithLanding;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.SongFactory.songWithKeyedSecondLine;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * {@link ProjectedEdit}'s promise, stated on its class Javadoc: an edit's preview and its result
 * cannot disagree about a note. A projected walk, taken before anything commits, is compared
 * against the same edit committed for real, over every note: one the projection restamped holds
 * the state it predicted, and every other note keeps the state it had. The projected lyrics are
 * compared in the same way, and so are the notes that a beam joins, the line starts, the barlines in
 * front of them, and the places where a span or a glissando stands.
 */
class ProjectedEditTest extends UnitTest {

    private static final int F = 3;
    private static final int OTHER = 4;

    private static final int SECOND_NOTE = 1;

    /** The index of the first note of the beam of each {@link BeamCase}. */
    private static final int FIRST_BEAMED = 1;

    private static final int SECOND_LINE = 1;

    /** A song, the projected edit, and the same edit committed through the live route. */
    private record Fixture(Song song, ProjectedEdit edit, Runnable land) {}

    private record ProjectionCase(String description, Supplier<Fixture> arrange) {
        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("projectionCases")
    void testAProjectedWalkAgreesWithWhatActuallyLandsWhenTheEditCommits(ProjectionCase testCase) {
        var fixture = testCase.arrange().get();
        var edit = fixture.edit();

        assertWalkAgreesWithLanding(fixture.song(), edit.inserted(), edit.walk(), fixture.land());
    }

    /**
     * One note inserted at the end of a one-line song in {@link Key#NO_ACCIDENTALS}.
     *
     * @param description the case, as the test's display name
     * @param notation    the line's compact notation
     * @param inserted    the note to insert
     * @param expected    the alteration the inserted note sounds once the edit lands
     */
    private record DecidedCase(
        String description, String notation, Supplier<NoteElement> inserted, Accidental expected
    ) {
        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("decidedCases")
    void testAnInsertedNoteIsDecidedBeforeItLandsAsTheChainWalkWillDecideIt(DecidedCase testCase) {
        var line = compactSong(Key.NO_ACCIDENTALS, testCase.notation()).getLine(0);
        var inserted = testCase.inserted().get();
        var edit = ProjectedEdit.inserting(line, line.elementCount(), List.of(inserted)).settled();

        assertThat(edit.decidedFor(inserted).sounding()).isEqualTo(testCase.expected());
    }

    /**
     * @param description the case, as the test's display name
     * @param song        builds the song before the edit
     * @param edit        the edit to the first line
     * @param expected    the key the line after the edited one starts in once the edit lands, or null
     *                    when the edited line is the last
     */
    private record NextLineCase(
        String description, Supplier<Song> song, Function<Line, ProjectedEdit> edit, @Nullable Key expected
    ) {
        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nextLineCases")
    void testTheLineAfterTheEditedOneStartsInTheKeyItWillHaveOnceTheEditLands(NextLineCase testCase) {
        var line = testCase.song().get().getLine(0);

        assertThat(testCase.edit().apply(line).projectedLine().nextLineStartKey()).isEqualTo(testCase.expected());
    }

    /**
     * An edit that ends or moves a word or a melisma, or that could.
     *
     * @param arrange builds the song, projects the edit, and gives the same edit through the live route
     */
    private record LyricsCase(String description, Supplier<LyricsFixture> arrange) {
        @Override
        public String toString() {
            return description;
        }
    }

    private record LyricsFixture(Song song, SettledSong settledSong, Runnable land) {

        static LyricsFixture of(Song song, ProjectedEdit edit, Runnable land) {
            return new LyricsFixture(song, edit.settledSong(), land);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricsCases")
    void testTheProjectedLyricsAreTheOnesThatTheEditLeavesOnEveryLine(LyricsCase testCase) {
        var fixture = testCase.arrange().get();
        var song = fixture.song();
        var settledSong = fixture.settledSong();
        var projected = song.getLines().stream()
            .map(line -> lyricsOf(settledSong.projectedLine(line)))
            .toList();

        song.withModification(fixture.land());

        assertThat(projected).isEqualTo(song.getLines().stream().map(ProjectedEditTest::lyricsOf).toList());
    }

    /** The lyric of each element of {@code run}, null for none. */
    private static List<@Nullable Lyric> lyricsOf(StaffElementRun run) {
        return IntStream.range(0, run.elementCount())
            .<@Nullable Lyric>mapToObj(index -> run.lyricAt(index, Script.LATIN))
            .toList();
    }

    /**
     * An edit of a line that holds one beam, with a note before it and a note after it.
     *
     * @param beamedNotes how many notes the beam joins; the first is at {@link #FIRST_BEAMED}
     * @param arrange     projects the edit, and gives the same edit through the live route
     */
    private record BeamCase(String description, int beamedNotes, Function<Line, BeamFixture> arrange) {
        @Override
        public String toString() {
            return description;
        }
    }

    private record BeamFixture(ProjectedEdit edit, Runnable land) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("beamCases")
    void testTheNotesOfAProjectedBeamAreTheOnesThatTheEditLeavesInOne(BeamCase testCase) {
        var beamed = new ElementRange(FIRST_BEAMED, testCase.beamedNotes());
        var line = lineOfQuavers(testCase.beamedNotes() + 2);
        var song = line.getSong();
        addWithoutTracking(song, () -> beamOver(line, beamed));

        var fixture = testCase.arrange().apply(line);
        var projectedLine = fixture.edit().projectedLine();
        var projected = elementsWhere(projectedLine, index -> projectedLine.beamJoining(index) != null);

        song.withModification(fixture.land());

        // StaffElement does not override equals, so this compares by identity.
        assertThat(projected)
            .isEqualTo(elementsWhere(line, index -> line.spanRegistry().findBeamJoining(index) != null));
    }

    private static List<StaffElement> elementsWhere(StaffElementRun run, IntPredicate condition) {
        return IntStream.range(0, run.elementCount())
            .filter(condition)
            .mapToObj(run::getElement)
            .toList();
    }

    static Stream<BeamCase> beamCases() {
        var second = FIRST_BEAMED + 1;
        var third = FIRST_BEAMED + 2;

        return Stream.of(
            new BeamCase("a deletion of the end note of three", 3,
                line -> deletion(line, ElementRange.single(third))),
            new BeamCase("a deletion that leaves one note of three", 3,
                line -> deletion(line, new ElementRange(second, third))),
            new BeamCase("a click that replaces a middle note of four with a crotchet", 4,
                line -> click(line, second, ElementType.CROTCHET)),
            new BeamCase("a click that replaces the end note of three with a crotchet", 3,
                line -> click(line, third, ElementType.CROTCHET)),
            new BeamCase("a click that replaces a quaver with a quaver", 3,
                line -> click(line, second, ElementType.QUAVER)),
            new BeamCase("a change of all the notes to crotchets", 3, ProjectedEditTest::beamToCrotchets),
            new BeamCase("a change that shortens the beam to a new quaver", 3,
                line -> replacement(line, new TreeMap<>(Map.of(second, quaver(), third, crotchet())))),
            new BeamCase("a paste with nothing left to land over a middle note", 3,
                line -> pasteOfNothingOver(line, second)),
            new BeamCase("a quaver inserted inside", 3, line -> insertion(line, second, quaver())),
            new BeamCase("a rest inserted inside", 3, line -> insertion(line, second, crotchetRest())),
            new BeamCase("a paste inside", 3, line -> pasteOfOneQuaver(line, second)));
    }

    private static BeamFixture deletion(Line line, ElementRange range) {
        return new BeamFixture(
            ProjectedEdit.replacing(line, range, List.of()).settled(),
            () -> line.deleteRange(line.effectiveRange(range)));
    }

    private static BeamFixture click(Line line, int index, ElementType type) {
        var substitution = new ElementSubstitution(
            line, index, StaffElement.convertedFrom(type, line.getElement(index)));

        return new BeamFixture(substitution.projectedEdit(), substitution::make);
    }

    private static BeamFixture beamToCrotchets(Line line) {
        var crotchets = new TreeMap<Integer, StaffElement>();

        for (var index = FIRST_BEAMED; index < line.elementCount() - 1; index++) {
            crotchets.put(index, StaffElement.convertedFrom(ElementType.CROTCHET, line.getElement(index)));
        }

        return replacement(line, crotchets);
    }

    private static BeamFixture replacement(Line line, SortedMap<Integer, StaffElement> newElements) {
        return new BeamFixture(
            ProjectedEdit.substituting(line, newElements).settled(),
            () -> line.replace(new ElementChange.Replacement(line, new TreeMap<>(newElements))));
    }

    private static BeamFixture insertion(Line line, int index, StaffElement inserted) {
        var run = List.of(inserted);

        return new BeamFixture(ProjectedEdit.inserting(line, index, run).settled(), () -> line.insertRun(index, run));
    }

    private static BeamFixture pasteOfOneQuaver(Line line, int index) {
        var fragment = captured(lineOfQuavers(1), ElementRange.single(0));
        var paste = readyPaste(fragment, line, index);

        return new BeamFixture(paste.projectedEdit(), paste::land);
    }

    /** The fragment is a key change to the key that the line is in, with its barline. */
    private static BeamFixture pasteOfNothingOver(Line line, int index) {
        var source = compactSong(
            Key.ONE_SHARP, OTHER + " | K:" + Key.NO_ACCIDENTALS.name() + " " + OTHER).getLine(0);
        var fragment = captured(source, new ElementRange(1, 2));
        var replaced = line.effectiveRange(ElementRange.single(index));
        var paste = readyPaste(fragment, line, new StaffElementRun.InsertionTarget.Replacing(replaced));

        return new BeamFixture(paste.projectedEdit(), paste::land);
    }

    /**
     * A song, what an edit leaves of it, and the same edit through the live route.
     *
     * @param inserted the elements that the edit puts in the song
     */
    private record SettledFixture(
        Song song, SettledSong settledSong, List<StaffElement> inserted, List<AccidentalChain.Restamp> walk,
        Runnable land
    ) {

        static SettledFixture of(Song song, ProjectedEdit edit, Runnable land) {
            return new SettledFixture(song, edit.settledSong(), edit.inserted(), edit.walk(), land);
        }

        static SettledFixture ofToggle(Song song, LineStartToggle toggle) {
            var settledSong = toggle.settledSong();

            return new SettledFixture(song, settledSong, List.of(), settledSong.walk(), toggle::make);
        }
    }

    /**
     * An edit of a song that holds line starts.
     *
     * @param expected             the song when the edit closes, in the notation of
     *                             {@link LineStartNotation}
     * @param bringsAccidentalBack whether a barline that the song adds gives a note behind it an
     *                             accidental to write
     */
    private record SettledCase(
        String description, Supplier<SettledFixture> arrange, List<String> expected, boolean bringsAccidentalBack
    ) {
        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("settledCases")
    void testThePreviewHoldsTheLineStartsTheBarlinesTheAccidentalsAndTheSpansThatTheEditLeaves(SettledCase testCase) {
        var fixture = testCase.arrange().get();
        var song = fixture.song();
        var walk = fixture.walk();
        var projectedLines = song.getLines().stream().map(fixture.settledSong()::projectedLine).toList();
        var projected = projectedLines.stream().map(LineStartNotation::notation).toList();
        var projectedSpanInteriors = projectedLines.stream().map(ProjectedEditTest::spanInteriorsOf).toList();

        assertThat(projected).isEqualTo(testCase.expected());
        assertThat(walk.stream().anyMatch(restamp -> restamp.state().type() == ChainedAccidental.ChainType.REPETITION))
            .isEqualTo(testCase.bringsAccidentalBack());

        assertWalkAgreesWithLanding(song, fixture.inserted(), walk, fixture.land());

        assertThat(LineStartNotation.notation(song)).isEqualTo(testCase.expected());
        assertThat(projectedSpanInteriors)
            .isEqualTo(song.getLines().stream().map(ProjectedEditTest::spanInteriorsOf).toList());
    }

    /** For each index of {@code run}, whether a barline there would end a span or a glissando. */
    private static List<Boolean> spanInteriorsOf(StaffElementRun run) {
        return IntStream.range(0, run.elementCount()).mapToObj(run::breaksSpanWithBarlineAt).toList();
    }

    static Stream<SettledCase> settledCases() {
        return Stream.of(
            new SettledCase("a rest inserted in front of a line start takes the line start",
                ProjectedEditTest::restBeforeLineStart,
                List.of("*N=a 3=b", "*R 3=c N=d", "R N"), false),
            new SettledCase("a rest pasted in front of a line start takes the line start",
                ProjectedEditTest::pastedRestBeforeLineStart,
                List.of("*N=a 3=b", "*R 3=c N=d", "R N"), false),
            new SettledCase("a line start that moves from a rest to its syllable gets a barline",
                () -> toggled(1, "*N=a 3s=b", "*R 3=c N=d"),
                List.of("*N=a 3=b", "R | *3=c N=d"), false),
            new SettledCase("a new line start gets a barline, and its note writes the sharp in force again behind it",
                () -> toggled(2, "*N=a 3s=b 3=c N=d"),
                List.of("*N=a 3=b | *3=c N=d"), true),
            new SettledCase("the first note of the song deleted, so the next one opens it",
                ProjectedEditTest::firstSyllableDeleted,
                List.of("*3 3=b N=c", "N"), false),
            new SettledCase("a note with no lyric pasted over the first note of the song opens it",
                ProjectedEditTest::noteOverFirstSyllable,
                List.of("*N 3 3=b N=c", "N"), false),
            new SettledCase("a triplet that begins with a rest pasted in front of a line start keeps its bracket",
                () -> spanPastedBeforeLineStart(
                    "R N N", new ElementRange(0, 2), (line, range) -> tripletOver(line, range, NoteValue.QUARTER)),
                List.of("*N=a N=b | *R N N N=c N=d", "R N N"), false),
            new SettledCase("an ending that begins with a rest pasted in front of a line start keeps its brackets",
                () -> spanPastedBeforeLineStart("|: N R N :| N", new ElementRange(2, 5), SpanFactory::endingOver),
                List.of("*N=a N=b | R N :| *N N=c N=d", "|: N R N :| N"), false),
            new SettledCase("the second note of a beam replaced by another quaver keeps the beam",
                () -> substitutionInSpan(
                    "*Q=a Q=b N=c", line -> beamOver(line, new ElementRange(0, 1)), 1, ElementType.QUAVER),
                List.of("*Q=a Q=b N=c"), false),
            new SettledCase("the third note of a triplet replaced by a crotchet ends the triplet",
                () -> substitutionInSpan(
                    "*Q=a Q=b Q=c N=d",
                    line -> tripletOver(line, new ElementRange(0, 2), NoteValue.EIGHTH), 2, ElementType.CROTCHET),
                List.of("*Q=a Q=b N=c N=d"), false));
    }

    private static final String[] LINE_START_BEHIND_A_SHARP = {"*N=a 3s=b", "*3=c N=d", "R N"};

    private static SettledFixture restBeforeLineStart() {
        var song = LineStartNotation.song(LINE_START_BEHIND_A_SHARP);
        var line = song.getLine(SECOND_LINE);
        var inserted = LineStartNotation.elements("R");

        return SettledFixture.of(
            song, ProjectedEdit.inserting(line, 0, inserted).settled(), () -> line.insertRun(0, inserted));
    }

    private static SettledFixture pastedRestBeforeLineStart() {
        var song = LineStartNotation.song(LINE_START_BEHIND_A_SHARP);
        var restLine = song.getLine(song.lineCount() - 1);

        return pasteFixture(readyPaste(
            captured(restLine, ElementRange.single(0)), song.getLine(SECOND_LINE), 0), song);
    }

    /** @param index an index on the last line, where the line start is toggled */
    private static SettledFixture toggled(int index, String... lines) {
        var song = LineStartNotation.song(lines);

        return SettledFixture.ofToggle(
            song, new LineStartToggle(LyricPosition.at(song.getLines().getLast(), index)));
    }

    private static final String[] SHARP_BEHIND_THE_FIRST_SYLLABLE = {"*N=a 3s 3=b N=c", "N"};

    private static SettledFixture firstSyllableDeleted() {
        var song = LineStartNotation.song(SHARP_BEHIND_THE_FIRST_SYLLABLE);
        var line = song.getLine(0);
        var first = ElementRange.single(0);

        return SettledFixture.of(
            song, ProjectedEdit.replacing(line, first, List.of()).settled(),
            () -> line.deleteRange(line.effectiveRange(first)));
    }

    private static SettledFixture noteOverFirstSyllable() {
        var song = LineStartNotation.song(SHARP_BEHIND_THE_FIRST_SYLLABLE);
        var line = song.getLine(0);
        var first = ElementRange.single(0);
        var fragment = captured(song.getLine(SECOND_LINE), first);

        return pasteFixture(
            readyPaste(fragment, line, new StaffElementRun.InsertionTarget.Replacing(line.effectiveRange(first))), song);
    }

    /**
     * @param source the line that the span is copied from
     * @param range  the range of the span, which is what is copied
     */
    private static SettledFixture spanPastedBeforeLineStart(
        String source, ElementRange range, BiFunction<Line, ElementRange, Span<?>> spanOver) {

        var song = LineStartNotation.song("*N=a N=b | *N=c N=d", source);
        var sourceLine = song.getLine(SECOND_LINE);
        var lineStartIndex = 3;
        addWithoutTracking(song, () -> spanOver.apply(sourceLine, range));

        return pasteFixture(readyPaste(captured(sourceLine, range), song.getLine(0), lineStartIndex), song);
    }

    private static SettledFixture substitutionInSpan(
        String notation, Function<Line, Span<?>> spanOn, int index, ElementType newType) {

        var song = LineStartNotation.song(notation);
        var line = song.getLine(0);
        addWithoutTracking(song, () -> spanOn.apply(line));
        var substitution = new ElementSubstitution(
            line, index, StaffElement.convertedFrom(newType, line.getElement(index)));

        return SettledFixture.of(song, substitution.projectedEdit(), substitution::make);
    }

    private static SettledFixture pasteFixture(FragmentPaste paste, Song song) {
        return SettledFixture.of(song, paste.projectedEdit(), paste::land);
    }

    private record TerminalSubstitutionCase(TerminalType current, TerminalType incoming) {}

    static Stream<TerminalSubstitutionCase> terminalSubstitutionCases() {
        return Stream.of(TerminalType.values())
            .flatMap(current -> Stream.of(TerminalType.values())
                .filter(incoming -> incoming != current)
                .map(incoming -> new TerminalSubstitutionCase(current, incoming)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("terminalSubstitutionCases")
    void testASubstitutedFinalBarEndsTheProjectedLineAsItEndsTheRealOne(TerminalSubstitutionCase testCase) {
        var terminal = testCase.current().newElement();
        var song = songOfLines(List.of(crotchet(), terminal));
        var line = song.getLine(0);
        var newBar = testCase.incoming().elementReplacing(terminal);
        var newElements = new TreeMap<Integer, StaffElement>();
        newElements.put(line.elementCount() - 1, newBar);

        var projectedLine = ProjectedEdit.substituting(line, newElements).settled().projectedLine();

        song.withModification(() -> line.replace(new ElementChange.Replacement(line, newElements)));

        assertThat(projectedLine.getElement(projectedLine.elementCount() - 1)).isSameAs(newBar);
        assertThat(typesOf(projectedLine)).isEqualTo(typesOf(line));
    }

    private static List<ElementType> typesOf(StaffElementRun run) {
        return IntStream.range(0, run.elementCount())
            .mapToObj(index -> run.getElement(index).getType())
            .toList();
    }

    static Stream<LyricsCase> lyricsCases() {
        return Stream.of(
            new LyricsCase("a repeat inside a word", () -> insertionAtSecondNote(songWithWord(), repeatLeft())),
            new LyricsCase("a repeat inside a melisma", () -> insertionAtSecondNote(songWithMelisma(), repeatLeft())),
            new LyricsCase("a note inside a melisma", () -> insertionAtSecondNote(songWithMelisma(), crotchet())),
            new LyricsCase("a barline inside a word", () -> insertionAtSecondNote(songWithWord(), singleBarline())),
            new LyricsCase("a rest in the place of a note inside a melisma", () -> restAt(SECOND_NOTE)),
            new LyricsCase("a rest in the place of the note that starts a melisma", () -> restAt(0)),
            new LyricsCase("a paste over the start of a melisma", ProjectedEditTest::pasteOverMelismaStart),
            new LyricsCase("a note at the end of a line that a melisma crosses", ProjectedEditTest::noteAtLineBreak),
            new LyricsCase("new note values for notes of a melisma", ProjectedEditTest::newNoteValues),
            new LyricsCase("a grace note and its host inside a word", ProjectedEditTest::gracePairInWord),
            new LyricsCase("a syllable on a note inside a melisma", ProjectedEditTest::syllableInMelisma));
    }

    private static Song songWithWord() {
        return songOfLines(List.of(
            syllable("a", SyllableEnd.CONTINUES), carrier(Lyric.Carrier.Kind.HYPHEN),
            syllable("b", SyllableEnd.WORD_END)));
    }

    private static Song songWithMelisma() {
        return songOfLines(List.of(
            syllable("a", SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA),
            carrier(Lyric.Carrier.Kind.MELISMA_END), syllable("b", SyllableEnd.WORD_END)));
    }

    private static LyricsFixture insertionAtSecondNote(Song song, StaffElement inserted) {
        var line = song.getLine(0);
        var run = List.of(inserted);

        return LyricsFixture.of(
            song, ProjectedEdit.inserting(line, SECOND_NOTE, run).settled(), () -> line.insertRun(SECOND_NOTE, run));
    }

    private static LyricsFixture restAt(int index) {
        var song = songWithMelisma();
        var line = song.getLine(0);
        var substitution = new ElementSubstitution(
            line, index, StaffElement.convertedFrom(ElementType.CROTCHET_REST, line.getElement(index)));

        return LyricsFixture.of(song, substitution.projectedEdit(), substitution::make);
    }

    private static LyricsFixture pasteOverMelismaStart() {
        var song = songWithMelisma();
        var line = song.getLine(0);
        var replaced = ElementRange.single(0);
        var pasted = List.<StaffElement>of(syllable("c", SyllableEnd.WORD_END));

        return LyricsFixture.of(song, ProjectedEdit.replacing(line, replaced, pasted).settled(), () -> {
            line.deleteRange(line.effectiveRange(replaced));
            line.insertRun(0, pasted);
        });
    }

    private static LyricsFixture noteAtLineBreak() {
        var song = songOfLines(
            List.of(syllable("a", SyllableEnd.MELISMA)),
            List.of(carrier(Lyric.Carrier.Kind.MELISMA_END), syllable("b", SyllableEnd.WORD_END)));
        var line = song.getLine(0);
        var inserted = List.<StaffElement>of(crotchet());

        return LyricsFixture.of(
            song, ProjectedEdit.inserting(line, line.elementCount(), inserted).settled(),
            () -> line.insertRun(line.elementCount(), inserted));
    }

    private static LyricsFixture newNoteValues() {
        var song = songWithMelisma();
        var line = song.getLine(0);
        var minims = new TreeMap<Integer, StaffElement>();

        for (var index : List.of(0, SECOND_NOTE)) {
            minims.put(index, StaffElement.convertedFrom(ElementType.MINIM, line.getElement(index)));
        }

        return LyricsFixture.of(
            song, ProjectedEdit.substituting(line, minims).settled(),
            () -> line.replace(new ElementChange.Replacement(line, minims)));
    }

    private static LyricsFixture gracePairInWord() {
        var song = songWithWord();
        var line = song.getLine(0);
        var host = crotchet();
        var insertion = line.insertProvisionally(SECOND_NOTE, graceQuaver());

        return LyricsFixture.of(song, insertion.projectedPairing(host), () -> insertion.pairWith(() -> {
            line.insertRun(SECOND_NOTE + 1, List.of(host));

            return host;
        }));
    }

    private static LyricsFixture syllableInMelisma() {
        var song = songWithMelisma();
        var line = song.getLine(0);
        var edit = new LyricEdit.Write(
            new LyricWrite.Store(new Lyric.Syllable(LyricNotes.text("c"), SyllableEnd.WORD_END)));

        return new LyricsFixture(
            song, ProjectedSong.afterLyricEdit(LyricPosition.at(line, SECOND_NOTE), Script.LATIN, edit),
            () -> line.lyricChain(Script.LATIN).commit(SECOND_NOTE, edit));
    }

    static Stream<NextLineCase> nextLineCases() {
        return Stream.of(
            new NextLineCase("an edited line that is the last",
                () -> compactSong(Key.NO_ACCIDENTALS, F + " " + OTHER),
                line -> ProjectedEdit.inserting(line, 0, List.of(StaffElementFactory.note(F))).settled(), null),
            new NextLineCase("a following line that inherits the key the edit moves the edited line to",
                () -> compactSong(Key.NO_ACCIDENTALS, F + " " + OTHER, String.valueOf(OTHER)),
                line -> ProjectedEdit.inserting(line, 0, List.of(StaffElementFactory.note(F)))
                    .movingLineKeyTo(Key.ONE_SHARP).settled(),
                Key.ONE_SHARP),
            new NextLineCase("a following line that inherits the key a fragment ends the edited line in",
                () -> compactSong(Key.NO_ACCIDENTALS, F + " " + OTHER, String.valueOf(OTHER)),
                line -> ProjectedEdit.inserting(line, line.elementCount(), List.of(
                    singleBarline(), StaffElementFactory.keyChange(Key.ONE_SHARP))).settled(),
                Key.ONE_SHARP),
            new NextLineCase("a following line with a key of its own",
                () -> songWithKeyedSecondLine(Key.ONE_FLAT, F + " " + OTHER, String.valueOf(OTHER)),
                line -> ProjectedEdit.inserting(line, 0, List.of(StaffElementFactory.note(F)))
                    .movingLineKeyTo(Key.ONE_SHARP).settled(),
                Key.ONE_FLAT)
        );
    }

    static Stream<DecidedCase> decidedCases() {
        return Stream.of(
            new DecidedCase("a bare note adopts the sharp in force at its staff position",
                F + "s " + OTHER, () -> StaffElementFactory.note(F), Accidental.SHARP),
            new DecidedCase("a bare note with nothing in force at its staff position sounds the key's alteration",
                String.valueOf(OTHER), () -> StaffElementFactory.note(F), Accidental.NATURAL),
            new DecidedCase("a note with its own accidental keeps it",
                F + "s " + OTHER, () -> StaffElementFactory.note(F, Accidental.FLAT), Accidental.FLAT)
        );
    }

    static Stream<ProjectionCase> projectionCases() {
        return Stream.of(
            new ProjectionCase("a note replaced by a key change", ProjectedEditTest::replacementCase),
            new ProjectionCase("a fragment holding a key change past its first element, inserted",
                ProjectedEditTest::fragmentWithKeyChangeCase),
            new ProjectionCase("a fragment inserted at the start of the song under a new starting key",
                ProjectedEditTest::newStartingKeyCase),
            new ProjectionCase("a line emptied under a new starting key",
                ProjectedEditTest::emptiedUnderNewStartingKeyCase),
            new ProjectionCase("a key change that makes the own key of the next line redundant",
                ProjectedEditTest::redundantFollowingKeyCase),
            new ProjectionCase("a line after the first, with a key of its own that ends the walk back",
                ProjectedEditTest::ownKeyOfEditedLineAfterTheFirstCase));
    }

    /**
     * The edited line is not the first, so the line before it is not projected, and the key that
     * line leaves off in decides whether the own key of the edited line restates it. It does not,
     * so the own key ends the walk back: an accidental in force at the end of the line before is
     * not in force at the start of the edited line, and the inserted note does not adopt it.
     */
    private static Fixture ownKeyOfEditedLineAfterTheFirstCase() {
        var song = SongFactory.buildSong(
            line -> {
                line.line().setKey(Key.ONE_FLAT);
                line.append(StaffElementFactory.note(F, Accidental.SHARP));
            },
            line -> {
                line.line().setKey(Key.NO_ACCIDENTALS);
                line.append(StaffElementFactory.note(OTHER));
            });
        var line = song.getLine(1);
        var inserted = List.<StaffElement>of(StaffElementFactory.note(F));

        return new Fixture(song, ProjectedEdit.inserting(line, 0, inserted).settled(), () -> line.insertRun(0, inserted));
    }

    private static Fixture replacementCase() {
        var song = compactSong(Key.NO_ACCIDENTALS, F + "f | " + OTHER + " " + F);
        var line = song.getLine(0);
        var keyChange = StaffElementFactory.keyChange(Key.ONE_SHARP);
        var noteBehindTheBarline = 2;

        return new Fixture(song,
            ProjectedEdit.replacing(line, ElementRange.single(noteBehindTheBarline), List.of(keyChange)).settled(),
            () -> line.setElement(noteBehindTheBarline, keyChange));
    }

    /**
     * The paste route: the projection walks the whole fragment as one edit, and the paste lands it
     * through {@link Line#insertRun}, one insertion at a time. The key the fragment brings in
     * moves notes after it on this line and on the line that inherits from it.
     */
    private static Fixture fragmentWithKeyChangeCase() {
        var song = compactSong(Key.NO_ACCIDENTALS, F + "f " + OTHER + " " + F, OTHER + " " + F);
        var line = song.getLine(0);
        var fragment = List.<StaffElement>of(
            StaffElementFactory.note(OTHER), singleBarline(),
            StaffElementFactory.keyChange(Key.ONE_SHARP), StaffElementFactory.note(F, Accidental.NATURAL));

        return new Fixture(song,
            ProjectedEdit.inserting(line, 1, fragment).settled(),
            () -> line.insertRun(1, fragment));
    }

    /**
     * A paste at the start of the song whose dropped key change moves its key onto the line: the
     * projection starts the line in that key, and the paste lands it as the line's own key ahead
     * of the fragment. The fragment carries nothing that ends what is in force, so only the moved
     * key carries the walk past it, to every note on this line and the line that inherits.
     */
    private static Fixture newStartingKeyCase() {
        var song = compactSong(Key.NO_ACCIDENTALS, F + " " + OTHER + " " + F + "s", OTHER + " " + F);
        var line = song.getLine(0);
        var fragment = List.<StaffElement>of(StaffElementFactory.note(F), StaffElementFactory.note(OTHER));

        return new Fixture(song,
            ProjectedEdit.inserting(line, 0, fragment).movingLineKeyTo(Key.ONE_SHARP).settled(),
            () -> {
                line.setKey(Key.ONE_SHARP);
                line.insertRun(0, fragment);
            });
    }

    /**
     * An edit that empties its line and moves the key the line starts in: the scan view answers
     * the moved key for the edited line, and the line after it, which inherits, starts in that key
     * too, so its notes are walked in the new key though no element of the edited line is left to
     * carry the walk there.
     */
    private static Fixture emptiedUnderNewStartingKeyCase() {
        var song = compactSong(Key.NO_ACCIDENTALS, String.valueOf(F), OTHER + " " + F);
        var line = song.getLine(0);
        var emptied = ElementRange.single(0);

        return new Fixture(song,
            ProjectedEdit.replacing(line, emptied, List.of()).movingLineKeyTo(Key.ONE_SHARP).settled(),
            () -> {
                line.setKey(Key.ONE_SHARP);
                line.removeRange(emptied);
            });
    }

    /**
     * A key change in the fragment gives the next line the key that it holds as its own, so the edit
     * clears that key and what is in force on the edited line reaches the next line.
     */
    private static Fixture redundantFollowingKeyCase() {
        var song = songWithKeyedSecondLine(Key.ONE_SHARP, OTHER + " " + F + "n", OTHER + " " + F);
        var line = song.getLine(0);
        var fragment = List.<StaffElement>of(
            singleBarline(), StaffElementFactory.keyChange(Key.ONE_SHARP));

        return new Fixture(song, ProjectedEdit.inserting(line, 1, fragment).settled(), () -> line.insertRun(1, fragment));
    }
}
