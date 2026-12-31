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
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.ReportRecorder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.compactElement;
import static songscribe.dom.SongFactory.songOfLines;

/**
 * {@link SamePitchRule}'s promise, kept by every edit: a paired grace note that an edit brings onto
 * the pitch of its host is deleted with the repairs of {@link Line#deleteRange} and reported once, a
 * glissando that an edit brings between two other notes of one pitch is removed unreported, and a
 * grace note with no glissando stays at any pitch.
 */
class SamePitchRuleTest extends UnitTest {

    private static final int GLISSANDO_OWNER_INDEX = 0;

    private static final int MIDDLE_INDEX = 1;

    /** The note after the middle element: its host, when the middle element is a paired grace note. */
    private static final int FOLLOWER_INDEX = 2;

    private static final List<String> THREE_SYLLABLE_WORD = List.of("hal-", "ri-", "le");

    /** {@link #THREE_SYLLABLE_WORD} with a host, which holds no lyric, after its middle syllable. */
    private static final List<String> WORD_OVER_A_GRACE_PAIR = List.of("hal-", "ri-", "", "le");

    /** The edit, inside a modification bracket. */
    @FunctionalInterface
    private interface Edit {
        void apply(Line line);
    }

    /**
     * One edit in a one-line song that {@link #word} or {@link #wordOverAGracePair} makes.
     *
     * @param description      the case, as the test's display name
     * @param elements         the line's elements, in order
     * @param edit             the edit
     * @param expectedNotation the line's {@link LyricNotes#notation(Line)} after the edit
     * @param expectedSlide    the first note's slide after the edit
     * @param expectedHeadings the headings of the edit's report
     */
    private record SamePitchCase(
        String description,
        Supplier<List<StaffElement>> elements,
        Edit edit,
        List<String> expectedNotation,
        @Nullable Slide expectedSlide,
        List<ChangeHeading> expectedHeadings
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samePitchCases")
    void testAnEditThatBringsTwoNotesOntoOnePitchKeepsTheSamePitchRule(SamePitchCase testCase) {
        var song = songOfLines(testCase.elements().get());
        var line = song.getLine(0);
        var glissandoOwner = (NoteElement) line.getElement(GLISSANDO_OWNER_INDEX);

        ReportRecorder.whileRecording(song, reports -> {
            song.withModification(() -> testCase.edit().apply(line));

            assertThat(notation(line)).containsExactlyElementsOf(testCase.expectedNotation());
            assertThat(glissandoOwner.getSlide()).isEqualTo(testCase.expectedSlide());
            assertThat(reports.entries().stream().map(ReportedChange::heading))
                .containsExactlyElementsOf(testCase.expectedHeadings());
        });
    }

    static Stream<SamePitchCase> samePitchCases() {
        return Stream.of(
            graceNoteDeletion("a grace note moved onto its host's pitch is deleted",
                () -> wordOverAGracePair("g3", "5"), line -> moveOnto(line, MIDDLE_INDEX, FOLLOWER_INDEX)),
            graceNoteDeletion("a host moved onto its grace note's pitch deletes the grace note",
                () -> wordOverAGracePair("g3", "5"), line -> moveOnto(line, FOLLOWER_INDEX, MIDDLE_INDEX)),
            graceNoteDeletion("a host whose accidental brings it onto its grace note's pitch deletes the grace note",
                () -> wordOverAGracePair("g3n", "3s"), SamePitchRuleTest::chooseNaturalOnTheHost),
            new SamePitchCase("a host moved to a pitch other than its grace note's deletes nothing and reports nothing",
                () -> wordOverAGracePair("g3", "5"), line -> moveOnto(line, FOLLOWER_INDEX, GLISSANDO_OWNER_INDEX),
                WORD_OVER_A_GRACE_PAIR, Slide.GLISSANDO, List.of()),
            new SamePitchCase("a grace note with no glissando moved onto the pitch of the note after it stays, unreported",
                () -> word("g3", "5"), line -> moveOnto(line, MIDDLE_INDEX, FOLLOWER_INDEX),
                THREE_SYLLABLE_WORD, Slide.GLISSANDO, List.of()),
            new SamePitchCase("a note moved onto the pitch of the note gliding into it loses the glissando, unreported",
                () -> word("3", "5"), line -> moveOnto(line, MIDDLE_INDEX, GLISSANDO_OWNER_INDEX),
                THREE_SYLLABLE_WORD, null, List.of())
        );
    }

    /**
     * A grace note deleted from the middle of the word: the word closes up across the gap and runs
     * over the former host, and the glissando into the grace note goes and is reported, as on a
     * deletion.
     */
    private static SamePitchCase graceNoteDeletion(String description, Supplier<List<StaffElement>> elements, Edit edit) {
        return new SamePitchCase(description, elements, edit,
            List.of("hal-", "-", "le"), null,
            List.of(ChangeHeading.GLISSANDOS_REMOVED, ChangeHeading.GRACE_NOTES_REMOVED));
    }

    /**
     * The word {@link #THREE_SYLLABLE_WORD} over a note on staff position 1 that glides into the
     * middle element.
     *
     * @param middleToken   the compact token of the middle element, which holds no glissando
     * @param followerToken the compact token of the last element
     */
    private static List<StaffElement> word(String middleToken, String followerToken) {
        return List.of(glidingFirstSyllable(), syllableOn(middleToken, "ri", SyllableEnd.CONTINUES),
            syllableOn(followerToken, "le", SyllableEnd.WORD_END));
    }

    /**
     * The word {@link #WORD_OVER_A_GRACE_PAIR} over a note on staff position 1 that glides into a
     * paired grace note, the host of that grace note, and a last note.
     */
    private static List<StaffElement> wordOverAGracePair(String graceToken, String hostToken) {
        var grace = syllableOn(graceToken, "ri", SyllableEnd.CONTINUES);
        grace.setSlide(Slide.GLISSANDO);

        return List.of(glidingFirstSyllable(), grace, compactElement(hostToken),
            syllableOn("5", "le", SyllableEnd.WORD_END));
    }

    private static NoteElement glidingFirstSyllable() {
        var first = syllableOn("1", "hal", SyllableEnd.CONTINUES);
        first.setSlide(Slide.GLISSANDO);

        return first;
    }

    private static NoteElement syllableOn(String token, String syllable, SyllableEnd end) {
        return withLyric((NoteElement) compactElement(token), Script.LATIN, new Lyric.Syllable(text(syllable), end));
    }

    /** Moves the note at {@code index} to the staff position of the note at {@code targetIndex}, as a pitch shift does. */
    private static void moveOnto(Line line, int index, int targetIndex) {
        var note = line.noteAt(index);
        var target = line.noteAt(targetIndex).getStaffPosition();

        line.write(note, new ElementWrite.SetStaffPosition(target), new ElementWrite.Adopt());
    }

    private static void chooseNaturalOnTheHost(Line line) {
        var host = line.noteAt(FOLLOWER_INDEX);
        line.write(host, new ElementWrite.Choose(Accidental.NATURAL));
    }
}
