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
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactElement;
import static songscribe.dom.SongFactory.loadCompactSong;
import static songscribe.dom.SongReading.typesOf;
import static songscribe.dom.SpanFactory.TRIPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.ratioOf;

/**
 * {@link TupletContentLoadPass#run}, as {@link SongLoad#run} runs it: each bar, repeat and breath
 * mark strictly inside a tuplet is removed and reported, and the tuplet stays with its ratio. A key
 * change behind a removed bar goes with it, and so does each later key that then restates the key in
 * effect. An ending that the removal breaks is removed and reported after what was removed.
 */
class TupletContentLoadPassTest extends UnitTest {

    /** The line that holds the tuplet: the second, behind a line of its own. */
    private static final int LINE = 1;

    private static final int LATER_LINE = 2;

    private static final String LEADING_LINE = "3";

    private static final Key SONG_KEY = Key.NO_ACCIDENTALS;

    private static final TupletNormalTime TWO_CROTCHETS = ratioOf(TRIPLET_NORMAL_NOTES, NoteValue.QUARTER);

    /** The three notes of the tuplet once nothing stands between them. */
    private static final ElementRange THREE_NOTES = new ElementRange(0, 2);

    /** Three notes with one element between the first and the second. */
    private static final ElementRange AROUND_ONE_ELEMENT = new ElementRange(0, 3);

    /** Three notes with two elements between the first and the second. */
    private static final ElementRange AROUND_TWO_ELEMENTS = new ElementRange(0, 4);

    /** Three notes with a barline and a key change in each of the two gaps between them. */
    private static final ElementRange AROUND_TWO_KEY_CHANGES = new ElementRange(0, 6);

    /** A tuplet whose first bar changes the key, with two notes behind it. */
    private static final String KEY_CHANGE_INSIDE = "3 | K:ONE_SHARP 3 3";

    private static final List<ElementType> THREE_CROTCHETS_AND_TERMINAL = List.of(
        ElementType.CROTCHET, ElementType.CROTCHET, ElementType.CROTCHET, ElementType.FINAL_DOUBLE_BARLINE);

    private static final ReportedChange BAR_REMOVED =
        removedOnLine(ChangeHeading.BARLINES_REMOVED, ChangeReason.General.BAR_INSIDE_TUPLET);

    private static final ReportedChange BAR_AND_KEY_REMOVED =
        removedOnLine(ChangeHeading.BARLINES_REMOVED, ChangeReason.General.BAR_INSIDE_TUPLET_KEY);

    private static final ReportedChange BREATH_MARK_REMOVED =
        removedOnLine(ChangeHeading.BREATH_MARKS_REMOVED, ChangeReason.General.BREATH_MARK_INSIDE_TUPLET);

    /** One token of the compact notation for each type that a tuplet cannot hold inside it. */
    private static final List<String> FORBIDDEN_TOKENS = List.of("|", "||", "F", "|:", ":|", ":|:", "B");

    /**
     * A tuplet with content that it cannot hold.
     *
     * @param description    the case, as the test's display name
     * @param notation       the elements of {@link #LINE}
     * @param tuplet         the elements that the tuplet covers in {@code notation}
     * @param expectedReport the whole report of the load
     */
    private record RemovedCase(
        String description, String notation, ElementRange tuplet, List<ReportedChange> expectedReport
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("removedCases")
    void testWhatATupletCannotHoldIsRemovedAndReportedAndTheTupletStays(RemovedCase testCase)
        throws RefusedSongException {
        var loaded = load(testCase.tuplet(), LEADING_LINE, testCase.notation());
        var line = EditRelay.open(loaded).getLine(LINE);

        assertThat(typesOf(line)).isEqualTo(THREE_CROTCHETS_AND_TERMINAL);
        assertThat(line.keyAtEndOfLine()).isEqualTo(SONG_KEY);
        assertThat(loaded.report().changes()).isEqualTo(testCase.expectedReport());
        assertThat(line.spanRegistry().findSpans(Tuplet.class)).singleElement().satisfies(tuplet -> {
            assertThat(tuplet.range()).isEqualTo(THREE_NOTES);
            assertThat(tuplet.getRatio()).isEqualTo(TWO_CROTCHETS);
        });
    }

    static Stream<RemovedCase> removedCases() {
        var singleElements = FORBIDDEN_TOKENS.stream().map(token -> {
            var type = compactElement(token).getType();

            return new RemovedCase(
                "a " + type, "3 " + token + " 3 3", AROUND_ONE_ELEMENT,
                List.of(type.isBreathMark() ? BREATH_MARK_REMOVED : BAR_REMOVED));
        });

        return Stream.concat(singleElements, Stream.of(
            new RemovedCase("a barline and the key change behind it",
                KEY_CHANGE_INSIDE, AROUND_TWO_ELEMENTS, List.of(BAR_AND_KEY_REMOVED)),
            new RemovedCase("two key changes, the second back to the key from before the first",
                "3 | K:ONE_SHARP 3 | K:NO_ACCIDENTALS 3", AROUND_TWO_KEY_CHANGES,
                List.of(BAR_AND_KEY_REMOVED, BAR_AND_KEY_REMOVED)),
            new RemovedCase("a breath mark directly behind a barline has its own entry",
                "3 | B 3 3", AROUND_TWO_ELEMENTS, List.of(BAR_REMOVED, BREATH_MARK_REMOVED)),
            new RemovedCase("an annotation on a removed barline is reported",
                "3 |a 3 3", AROUND_ONE_ELEMENT,
                List.of(
                    BAR_REMOVED,
                    removedOnLine(ChangeHeading.ANNOTATIONS_REMOVED, ChangeReason.General.BAR_INSIDE_TUPLET)))));
    }

    @Test
    void testTheSingleElementCasesCoverEveryTypeThatATupletForbidsInside() {
        assertThat(FORBIDDEN_TOKENS.stream().map(token -> compactElement(token).getType()))
            .containsExactlyInAnyOrderElementsOf(
                Stream.of(ElementType.values()).filter(Tuplet::forbidsInside).toList());
    }

    @Test
    void testALaterLineThatInheritsItsKeyIsInTheKeyFromBeforeTheRemovedKeyChange() throws RefusedSongException {
        var loaded = load(AROUND_TWO_ELEMENTS, LEADING_LINE, KEY_CHANGE_INSIDE, "3");

        assertThat(EditRelay.open(loaded).getLine(LATER_LINE).getRunningKey()).isEqualTo(SONG_KEY);
        assertThat(loaded.report().changes()).containsExactly(BAR_AND_KEY_REMOVED);
    }

    @Test
    void testALaterKeyChangeThatThenRestatesTheKeyGoesWithNoEntry() throws RefusedSongException {
        var loaded = load(AROUND_TWO_ELEMENTS, LEADING_LINE, KEY_CHANGE_INSIDE, "3 | K:NO_ACCIDENTALS 3");

        assertThat(typesOf(EditRelay.open(loaded).getLine(LATER_LINE))).containsExactly(
            ElementType.CROTCHET, ElementType.CROTCHET, ElementType.FINAL_DOUBLE_BARLINE);
        assertThat(loaded.report().changes()).containsExactly(BAR_AND_KEY_REMOVED);
    }

    @Test
    void testALaterLinesOwnKeyThatThenRestatesTheKeyGoesWithNoEntry() throws RefusedSongException {
        var loaded = loadCompactSong(
            song -> {
                song.getLine(LATER_LINE).setKey(SONG_KEY);

                return PendingMarksFactory.tuplets(List.of(tripletOver(song, AROUND_TWO_ELEMENTS)));
            },
            SONG_KEY, LEADING_LINE, KEY_CHANGE_INSIDE, "3");

        assertThat(EditRelay.open(loaded).getLine(LATER_LINE).getKey()).isNull();
        assertThat(loaded.report().changes()).containsExactly(BAR_AND_KEY_REMOVED);
    }

    @Test
    void testAWordThatARemovedKeyChangeFollowedIsEndedAndReported() throws RefusedSongException {
        var loaded = loadCompactSong(
            song -> {
                LyricNotes.withLyric(
                    song.getLine(LATER_LINE).noteAt(0), Script.LATIN,
                    new Lyric.Syllable(LyricNotes.text("a"), SyllableEnd.CONTINUES));

                return PendingMarksFactory.tuplets(List.of(tripletOver(song, AROUND_TWO_ELEMENTS)));
            },
            SONG_KEY, LEADING_LINE, KEY_CHANGE_INSIDE, "3 | K:NO_ACCIDENTALS 3");
        var laterLine = EditRelay.open(loaded).getLine(LATER_LINE);

        assertThat(typesOf(laterLine)).containsExactly(
            ElementType.CROTCHET, ElementType.CROTCHET, ElementType.FINAL_DOUBLE_BARLINE);
        assertThat(laterLine.getElement(0).getLyricForScript(Script.LATIN))
            .isEqualTo(new Lyric.Syllable(LyricNotes.text("a"), SyllableEnd.WORD_END));
        assertThat(loaded.report().changes()).containsExactly(
            BAR_AND_KEY_REMOVED,
            new ReportedChange(
                ChangeHeading.WORDS_ENDED,
                ChangeReason.General.WORD_AT_SONG_END,
                ReportedChanges.onLine(LATER_LINE)));
    }

    @Test
    void testANoteBehindARemovedKeyChangeSoundsAsBeforeAndDrawsItsAccidental() throws RefusedSongException {
        var loaded = load(AROUND_TWO_ELEMENTS, LEADING_LINE, KEY_CHANGE_INSIDE);
        // The first F that stood behind the key change.
        var accidental = EditRelay.open(loaded).getLine(LINE).noteAt(1).accidentalState();

        assertThat(accidental.sounding()).isEqualTo(Accidental.SHARP);
        assertThat(accidental.drawn()).isEqualTo(Accidental.SHARP);
    }

    /**
     * A song with one ending that depends on a repeat inside a tuplet on {@link #LINE}.
     *
     * @param description    the case, as the test's display name
     * @param lines          the song's lines, in compact notation
     * @param tuplet         the elements that the tuplet covers
     * @param endingLine     the index of the line that holds the ending
     * @param expectedReason the reason reported for the removed ending
     */
    private record EndingCase(
        String description, List<String> lines, ElementRange tuplet, int endingLine, ChangeReason expectedReason
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** The ending of an {@link EndingCase}: its first note, the right repeat, a note, and its last note. */
    private static final ElementRange ENDING = new ElementRange(1, 4);

    @ParameterizedTest(name = "{0}")
    @MethodSource("endingCases")
    void testAnEndingThatDependedOnARemovedRepeatIsReportedAfterTheRepeat(EndingCase testCase)
        throws RefusedSongException {
        var endingLine = testCase.endingLine();
        var loaded = loadCompactSong(
            song -> new PendingMarks(
                List.of(tripletOver(song, testCase.tuplet())),
                List.of(new PendingEnding(MarkEnds.in(song.getLine(endingLine), ENDING), UserOffset.NONE)),
                List.of(), List.of(), List.of(), List.of(), PendingMarks.LineStartMarks.STATED),
            SONG_KEY, testCase.lines().toArray(String[]::new));

        assertThat(EditRelay.open(loaded).getLine(endingLine).spanRegistry().findEndings()).isEmpty();
        assertThat(loaded.report().changes()).containsExactly(
            BAR_REMOVED,
            new ReportedChange(
                ChangeHeading.ENDINGS_REMOVED, testCase.expectedReason(), ReportedChanges.onLine(endingLine)));
    }

    static Stream<EndingCase> endingCases() {
        return Stream.of(
            new EndingCase("the repeat that ends its first bracket",
                List.of(LEADING_LINE, "3 3 :| 3 3"), AROUND_ONE_ELEMENT, LINE,
                ChangeReason.General.ENDING_NOT_VALID),
            new EndingCase("the repeat that opens its section, on an earlier line",
                List.of("3 :|", "3 |: 3 3", "3 3 :| 3 3"), AROUND_ONE_ELEMENT, LATER_LINE,
                ChangeReason.General.ENDING_NO_OPEN_SECTION));
    }

    @Test
    void testABarlineDirectlyBeforeOrDirectlyAfterATupletStays() throws RefusedSongException {
        var tuplet = new ElementRange(2, 4);
        var loaded = load(tuplet, LEADING_LINE, "3 | 3 3 3 | 3");
        var line = EditRelay.open(loaded).getLine(LINE);

        assertThat(loaded.report().isEmpty()).isTrue();
        assertThat(line.getElement(tuplet.begin() - 1).getType()).isEqualTo(ElementType.SINGLE_BARLINE);
        assertThat(line.getElement(tuplet.end() + 1).getType()).isEqualTo(ElementType.SINGLE_BARLINE);
        assertThat(line.spanRegistry().findSpans(Tuplet.class)).singleElement()
            .satisfies(kept -> assertThat(kept.range()).isEqualTo(tuplet));
    }

    /** Loads a song of {@code notations} with one pending triplet of crotchets, on {@link #LINE}. */
    private static SongLoad.LoadedSong load(ElementRange tuplet, String... notations) throws RefusedSongException {
        return loadCompactSong(
            song -> PendingMarksFactory.tuplets(List.of(tripletOver(song, tuplet))), SONG_KEY, notations);
    }

    private static PendingTuplet tripletOver(Song song, ElementRange range) {
        return new PendingTuplet(
            MarkEnds.in(song.getLine(LINE), range), TupletGrade.TRIPLET, TWO_CROTCHETS, UserOffset.NONE);
    }

    private static ReportedChange removedOnLine(ChangeHeading heading, ChangeReason reason) {
        return new ReportedChange(heading, reason, ReportedChanges.onLine(LINE));
    }
}
