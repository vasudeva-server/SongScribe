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

package songscribe.lint;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.Lyric;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.arrange;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * Which slots {@link MissingLyricCheck} reports: a slot that holds no lyric of the active script,
 * including a paired grace note, and no slot that holds a carrier of a word or a melisma, that a tie
 * reaches, that is the host of a paired grace note, or that only another script leaves bare.
 */
class MissingLyricCheckTest extends UnitTest {

    /** A song, the active script, and the marks the check must report on the song. */
    private record Scenario(Song song, Script activeScript, List<LintMark.MissingLyric> expected) {

        /** A scenario with the Latin script active. */
        Scenario(Song song, List<LintMark.MissingLyric> expected) {
            this(song, Script.LATIN, expected);
        }
    }

    private record LyricCase(String description, Supplier<Scenario> scenario) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricCases")
    void testReportsExactlyTheSlotsNoSyllableIsSungOn(LyricCase testCase) {
        var scenario = testCase.scenario().get();

        var violations = new MissingLyricCheck().check(scenario.song(), scenario.activeScript());

        assertThat(violations).extracting(Violation::mark).containsExactlyInAnyOrderElementsOf(scenario.expected());
        assertThat(violations).allSatisfy(violation -> {
            assertThat(violation.heading()).isEqualTo(LintHeading.LYRIC_MISSING);
            assertThat(violation.description()).isEqualTo(Strings.get(Strings.LINT_REASON_LYRIC_MISSING));
        });
    }

    static Stream<LyricCase> lyricCases() {
        return Stream.of(
            new LyricCase("a slot with no lyric and no open chain is flagged with its script",
                MissingLyricCheckTest::bareSlotAfterSyllable),
            new LyricCase("the inner notes of a melisma, which hold its carriers, are not flagged",
                MissingLyricCheckTest::melisma),
            new LyricCase("the inner notes of a word, which hold its carriers, are not flagged",
                MissingLyricCheckTest::hyphenRun),
            new LyricCase("an empty note between two syllables of a word is flagged",
                MissingLyricCheckTest::emptyNoteInsideWord),
            new LyricCase("an empty note between a melisma's syllable and its carrier is flagged",
                MissingLyricCheckTest::emptyNoteInsideMelisma),
            new LyricCase("a chain across a line break is not flagged", MissingLyricCheckTest::chainAcrossLineBreak),
            new LyricCase("after a chain across a line break, only the bare slot is flagged",
                MissingLyricCheckTest::bareSlotAfterChainAcrossLineBreak),
            new LyricCase("the host of a paired grace note is not flagged",
                MissingLyricCheckTest::pairedGraceNoteHost),
            new LyricCase("a paired grace note with no syllable is flagged and its host is not",
                MissingLyricCheckTest::bareGraceNoteOfPair),
            new LyricCase("the note a tie from the note before it reaches is not flagged",
                MissingLyricCheckTest::tiedNote),
            new LyricCase("rests and barlines are not flagged", MissingLyricCheckTest::restAndBarline),
            new LyricCase("with the Latin script active, a slot only the Bengali script leaves bare is not flagged",
                MissingLyricCheckTest::secondScriptMissingOnOneNote),
            new LyricCase("with the Bengali script active, a slot the Bengali lyrics leave bare is flagged for Bengali",
                MissingLyricCheckTest::bengaliActiveBengaliBare),
            new LyricCase("with the Bengali script active, a slot only the Latin lyrics leave bare is not flagged",
                MissingLyricCheckTest::bengaliActiveLatinBare),
            new LyricCase("a song with no lyrics at all flags every slot",
                MissingLyricCheckTest::noLyricsAtAll),
            new LyricCase("a song with lyrics only in the other script flags every slot",
                MissingLyricCheckTest::lyricsOnlyInOtherScript),
            new LyricCase("an unpaired grace note is a slot", MissingLyricCheckTest::unpairedGraceNote)
        );
    }

    private static Scenario bengaliActiveBengaliBare() {
        var complete = syllable(Script.BENGALI, "da", SyllableEnd.WORD_END);
        var onlyLatin = syllable("la", SyllableEnd.WORD_END);
        var song = songOfLine(complete, onlyLatin);

        return new Scenario(song, Script.BENGALI, List.of(new LintMark.MissingLyric(onlyLatin, Script.BENGALI)));
    }

    private static Scenario bengaliActiveLatinBare() {
        var complete = syllable("la", SyllableEnd.WORD_END);
        complete.putLyric(Script.BENGALI, new Lyric.Syllable(text("da"), SyllableEnd.WORD_END));

        var onlyBengali = syllable(Script.BENGALI, "de", SyllableEnd.WORD_END);
        var song = songOfLine(complete, onlyBengali);

        return new Scenario(song, Script.BENGALI, List.of());
    }

    private static Scenario noLyricsAtAll() {
        var first = crotchet();
        var second = crotchet();

        return new Scenario(songOfLine(first, second),
                            List.of(new LintMark.MissingLyric(first, Script.LATIN),
                                    new LintMark.MissingLyric(second, Script.LATIN)));
    }

    private static Scenario lyricsOnlyInOtherScript() {
        var first = syllable(Script.BENGALI, "da", SyllableEnd.WORD_END);
        var second = syllable(Script.BENGALI, "de", SyllableEnd.WORD_END);

        return new Scenario(songOfLine(first, second),
                            List.of(new LintMark.MissingLyric(first, Script.LATIN),
                                    new LintMark.MissingLyric(second, Script.LATIN)));
    }

    private static Scenario emptyNoteInsideWord() {
        var empty = crotchet();
        var song = songOfLine(
            syllable("glo", SyllableEnd.CONTINUES),
            carrier(Lyric.Carrier.Kind.HYPHEN),
            empty,
            syllable("a", SyllableEnd.WORD_END));

        return new Scenario(song, List.of(new LintMark.MissingLyric(empty, Script.LATIN)));
    }

    private static Scenario emptyNoteInsideMelisma() {
        var empty = crotchet();
        var song = songOfLine(
            syllable("la", SyllableEnd.MELISMA),
            empty,
            carrier(Lyric.Carrier.Kind.MELISMA_END));

        return new Scenario(song, List.of(new LintMark.MissingLyric(empty, Script.LATIN)));
    }

    private static Scenario unpairedGraceNote() {
        var grace = graceQuaver();
        var song = songOfLine(grace, syllable("la", SyllableEnd.WORD_END));

        return new Scenario(song, List.of(new LintMark.MissingLyric(grace, Script.LATIN)));
    }

    private static Scenario bareSlotAfterSyllable() {
        var bare = crotchet();
        var song = songOfLine(syllable("la", SyllableEnd.WORD_END), bare);

        return new Scenario(song, List.of(new LintMark.MissingLyric(bare, Script.LATIN)));
    }

    private static Scenario melisma() {
        return new Scenario(
            songOfLine(
                syllable("la", SyllableEnd.MELISMA),
                carrier(Lyric.Carrier.Kind.MELISMA),
                carrier(Lyric.Carrier.Kind.MELISMA_END)),
            List.of());
    }

    private static Scenario hyphenRun() {
        return new Scenario(
            songOfLine(
                syllable("ha", SyllableEnd.CONTINUES),
                carrier(Lyric.Carrier.Kind.HYPHEN),
                syllable("le", SyllableEnd.WORD_END)),
            List.of());
    }

    private static Scenario chainAcrossLineBreak() {
        var firstLine = List.<StaffElement>of(syllable("ha", SyllableEnd.CONTINUES));
        var secondLine = List.<StaffElement>of(
            carrier(Lyric.Carrier.Kind.HYPHEN), syllable("le", SyllableEnd.WORD_END));

        return new Scenario(SongFactory.songOfLines(firstLine, secondLine), List.of());
    }

    private static Scenario bareSlotAfterChainAcrossLineBreak() {
        var bare = crotchet();
        var firstLine = List.<StaffElement>of(syllable("ha", SyllableEnd.CONTINUES));
        var secondLine = List.<StaffElement>of(
            carrier(Lyric.Carrier.Kind.HYPHEN), syllable("le", SyllableEnd.WORD_END), bare);

        return new Scenario(SongFactory.songOfLines(firstLine, secondLine),
                            List.of(new LintMark.MissingLyric(bare, Script.LATIN)));
    }

    private static Scenario pairedGraceNoteHost() {
        return new Scenario(songOfLine(pairedGrace(new Lyric.Syllable(text("la"), SyllableEnd.WORD_END)), crotchet()), List.of());
    }

    private static Scenario bareGraceNoteOfPair() {
        var grace = pairedGrace(null);
        var song = songOfLine(grace, crotchet());

        return new Scenario(song, List.of(new LintMark.MissingLyric(grace, Script.LATIN)));
    }

    private static Scenario tiedNote() {
        var anchor = syllable("la", SyllableEnd.WORD_END);
        var song = songOfLine(anchor, crotchet());

        arrange(song, () -> song.getLine(0).addTie(anchor));

        return new Scenario(song, List.of());
    }

    private static Scenario restAndBarline() {
        return new Scenario(
            songOfLine(
                syllable("la", SyllableEnd.WORD_END),
                crotchetRest(),
                singleBarline(),
                syllable("le", SyllableEnd.WORD_END)),
            List.of());
    }

    private static Scenario secondScriptMissingOnOneNote() {
        var complete = syllable("la", SyllableEnd.WORD_END);
        complete.putLyric(Script.BENGALI, new Lyric.Syllable(text("da"), SyllableEnd.WORD_END));

        var onlyFirstScript = syllable("le", SyllableEnd.WORD_END);

        return new Scenario(songOfLine(complete, onlyFirstScript), List.of());
    }

    private static Song songOfLine(StaffElement... elements) {
        return SongFactory.songOfLines(List.of(elements));
    }
}
