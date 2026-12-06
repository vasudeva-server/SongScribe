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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * The one syllable a paired grace note and its host hold. This is a corpus test of these rules:
 * <ul>
 *   <li>A paired grace note and its host hold one syllable, the grace note's. A word-final
 *       syllable on the grace note sustains a melisma that stops on the host, one that continues
 *       its word leaves the host empty, and a melisma that began before the grace note stays as
 *       it is, whether it runs past the host or stops on it.</li>
 *   <li>When a grace note stops being paired, its melisma to the former host goes, and its
 *       syllable ends its word.</li>
 *   <li>A load moves a host's syllable onto its empty paired grace note, and keeps the grace
 *       note's syllable when both hold one.</li>
 * </ul>
 * Each expected lyric is written in the notation of {@link LyricNotes#notation(Line)}; a loaded line
 * ends in the song's terminal barline, which adds {@code ""} at its end.
 */
class GracePairLyricsTest extends UnitTest {

    private static final int GRACE_NOTE = 0;

    private static final int GRACE_AFTER_A_SYLLABLE = 1;

    private static final String GRACE_SYLLABLE = "la";

    private static final String HOST_SYLLABLE = "ta";

    private static final String EARLIER_SYLLABLE = "ma";

    /** Makes the one-line song of {@code elements} whose lyrics a row asserts. */
    @FunctionalInterface
    private interface Arrange {
        Song songOf(List<StaffElement> elements) throws StrandedKeyChangeException;
    }

    /** Edits the one line of a song, inside a modification bracket the test opens. */
    @FunctionalInterface
    private interface EditStep {
        void edit(Line line);
    }

    /**
     * A one-line song, how it is made, and its line's lyrics afterwards.
     *
     * @param description the case, as the test's display name
     * @param elements    the line's elements, in order
     * @param arrange     makes the song from {@code elements}
     * @param expected    the line's lyrics afterwards
     */
    private record PairCase(
        String description, List<StaffElement> elements, Arrange arrange, List<String> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<PairCase> pairCases() {
        return Stream.of(
            new PairCase("a word-final syllable written on a paired grace note sustains a melisma that stops on its host",
                List.of(pairedGrace(null), crotchet()),
                edited(line -> writeGraceSyllable(line, SyllableEnd.WORD_END)),
                List.of("la_", "|")),
            new PairCase("a syllable that continues its word written on a paired grace note leaves its host empty",
                List.of(
                    pairedGrace(graceSyllable(SyllableEnd.MELISMA)),
                    carrier(Lyric.Carrier.Kind.MELISMA_END),
                    syllable(HOST_SYLLABLE, SyllableEnd.WORD_END)),
                edited(line -> writeGraceSyllable(line, SyllableEnd.CONTINUES)),
                List.of("la-", "", "ta")),
            new PairCase("removing the slide from a paired grace note removes its melisma to the former host and ends its word",
                List.of(pairedGrace(graceSyllable(SyllableEnd.MELISMA)), carrier(Lyric.Carrier.Kind.MELISMA_END)),
                edited(slideRemovedAt(GRACE_NOTE)),
                List.of("la", "")),
            new PairCase("removing the slide from a paired grace note whose syllable continues its word ends its word",
                List.of(
                    pairedGrace(graceSyllable(SyllableEnd.CONTINUES)),
                    crotchet(),
                    syllable(HOST_SYLLABLE, SyllableEnd.WORD_END)),
                edited(slideRemovedAt(GRACE_NOTE)),
                List.of("la", "", "ta")),
            new PairCase("removing the slide from a paired grace note whose syllable continues its word removes its word's carriers",
                List.of(
                    pairedGrace(graceSyllable(SyllableEnd.CONTINUES)),
                    crotchet(),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable(HOST_SYLLABLE, SyllableEnd.WORD_END)),
                edited(slideRemovedAt(GRACE_NOTE)),
                List.of("la", "", "", "ta")),
            new PairCase("removing the slide from a paired grace note leaves a melisma that began before it",
                List.of(
                    syllable(EARLIER_SYLLABLE, SyllableEnd.MELISMA),
                    pairedGrace(new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA)),
                    carrier(Lyric.Carrier.Kind.MELISMA_END)),
                edited(slideRemovedAt(GRACE_AFTER_A_SYLLABLE)),
                List.of("ma_", "~", "|")),
            new PairCase("a load keeps the stop on the host of a melisma that began before an empty paired grace note",
                List.of(
                    syllable(EARLIER_SYLLABLE, SyllableEnd.MELISMA),
                    pairedGrace(null),
                    carrier(Lyric.Carrier.Kind.MELISMA_END)),
                GracePairLyricsTest::loaded,
                List.of("ma_", "", "|", "")),
            new PairCase("a load moves a host's syllable onto its empty paired grace note",
                List.of(pairedGrace(null), syllable(HOST_SYLLABLE, SyllableEnd.WORD_END)),
                GracePairLyricsTest::loaded,
                List.of("ta_", "|", "")),
            new PairCase("a load moves a host's syllable onto its paired grace note inside a word",
                List.of(
                    syllable(EARLIER_SYLLABLE, SyllableEnd.CONTINUES),
                    pairedGrace(null),
                    syllable(HOST_SYLLABLE, SyllableEnd.WORD_END)),
                GracePairLyricsTest::loaded,
                List.of("ma-", "ta_", "|", "")),
            new PairCase("a load keeps the grace note's syllable when the grace note and its host both hold one",
                List.of(
                    pairedGrace(graceSyllable(SyllableEnd.WORD_END)),
                    syllable(HOST_SYLLABLE, SyllableEnd.WORD_END)),
                GracePairLyricsTest::loaded,
                List.of("la_", "|", ""))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairCases")
    void testAPairedGraceNoteAndItsHostHoldOneSyllableTheGraceNotes(PairCase testCase)
        throws StrandedKeyChangeException {
        var song = testCase.arrange().songOf(testCase.elements());

        assertThat(notation(song.getLine(0))).isEqualTo(testCase.expected());
    }

    private static Arrange edited(EditStep step) {
        return elements -> {
            var song = songOfLines(List.of(elements));
            var line = song.getLine(0);

            song.withModification(() -> step.edit(line));

            return song;
        };
    }

    private static Song loaded(List<StaffElement> elements) throws StrandedKeyChangeException {
        return loadSong(line -> elements.forEach(line::append)).song();
    }

    private static void writeGraceSyllable(Line line, SyllableEnd end) {
        line.lyricChain(Song.Script.LATIN)
            .commit(GRACE_NOTE, new LyricEdit.Write(LyricWrite.syllable(GRACE_SYLLABLE, end)));
    }

    private static EditStep slideRemovedAt(int graceIndex) {
        return line -> line.removeSlide(graceIndex);
    }

    private static Lyric graceSyllable(SyllableEnd end) {
        return new Lyric.Syllable(text(GRACE_SYLLABLE), end);
    }
}
