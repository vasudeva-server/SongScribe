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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementWrite;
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
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * Which slots {@link CompleteLyricsCheck} reports: a slot that holds no lyric of the active script,
 * including a paired grace note, and no slot that holds a carrier of a word or a melisma, that a tie
 * reaches, that is the host of a paired grace note, or that only another script leaves bare.
 */
class CompleteLyricsCheckTest extends UnitTest {

    /** A song, the active script, and the slots the check must report on the song. */
    private record Scenario(Song song, Script activeScript, List<StaffElement> expected) {

        /** A scenario with the Latin script active. */
        Scenario(Song song, List<StaffElement> expected) {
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

        var findings = new CompleteLyricsCheck().check(scenario.song(), scenario.activeScript());

        assertThat(findings).extracting(LintFinding::element).containsExactlyInAnyOrderElementsOf(scenario.expected());
        assertThat(findings).extracting(LintFinding::reason)
            .allSatisfy(reason -> assertThat(reason).isEqualTo(LintReason.LYRIC_MISSING));
    }

    @ParameterizedTest
    @EnumSource(Lyric.Carrier.Kind.class)
    void testANoteHoldingACarrierOfAnyKindIsNotReported(Lyric.Carrier.Kind kind) {
        var song = songOfLine(carrier(kind));

        var findings = new CompleteLyricsCheck().check(song, Script.LATIN);

        assertThat(findings).isEmpty();
    }

    static Stream<LyricCase> lyricCases() {
        return Stream.of(
            new LyricCase("a slot with no lyric after a finished word is flagged",
                CompleteLyricsCheckTest::bareSlotAfterSyllable),
            new LyricCase("an empty note between two syllables of a word is flagged",
                CompleteLyricsCheckTest::emptyNoteInsideWord),
            new LyricCase("an empty note between a melisma's syllable and its carrier is flagged",
                CompleteLyricsCheckTest::emptyNoteInsideMelisma),
            new LyricCase("a bare slot on a later line is flagged",
                CompleteLyricsCheckTest::bareSlotOnLaterLine),
            new LyricCase("the host of a paired grace note is not flagged",
                CompleteLyricsCheckTest::pairedGraceNoteHost),
            new LyricCase("a paired grace note with no syllable is flagged and its host is not",
                CompleteLyricsCheckTest::bareGraceNoteOfPair),
            new LyricCase("the note a tie from the note before it reaches is not flagged",
                CompleteLyricsCheckTest::tiedNote),
            new LyricCase("rests and barlines are not flagged", CompleteLyricsCheckTest::restAndBarline),
            new LyricCase("with the Latin script active, a slot only the Bengali script leaves bare is not flagged",
                CompleteLyricsCheckTest::secondScriptMissingOnOneNote),
            new LyricCase("with the Bengali script active, a slot the Bengali lyrics leave bare is flagged",
                CompleteLyricsCheckTest::bengaliActiveBengaliBare),
            new LyricCase("with the Bengali script active, a slot only the Latin lyrics leave bare is not flagged",
                CompleteLyricsCheckTest::bengaliActiveLatinBare),
            new LyricCase("a song with no lyrics at all flags every slot",
                CompleteLyricsCheckTest::noLyricsAtAll),
            new LyricCase("a song with lyrics only in the other script flags every slot",
                CompleteLyricsCheckTest::lyricsOnlyInOtherScript),
            new LyricCase("an unpaired grace note is a slot", CompleteLyricsCheckTest::unpairedGraceNote)
        );
    }

    private static Scenario bengaliActiveBengaliBare() {
        var complete = syllable(Script.BENGALI, "da", SyllableEnd.WORD_END);
        var onlyLatin = syllable("la", SyllableEnd.WORD_END);
        var song = songOfLine(complete, onlyLatin);

        return new Scenario(song, Script.BENGALI, List.of(onlyLatin));
    }

    private static Scenario bengaliActiveLatinBare() {
        var complete = syllable("la", SyllableEnd.WORD_END);
        ElementWrite.writeDetached(complete,
            new ElementWrite.PutLyric(Script.BENGALI, new Lyric.Syllable(text("da"), SyllableEnd.WORD_END)));

        var onlyBengali = syllable(Script.BENGALI, "de", SyllableEnd.WORD_END);
        var song = songOfLine(complete, onlyBengali);

        return new Scenario(song, Script.BENGALI, List.of());
    }

    private static Scenario noLyricsAtAll() {
        var first = crotchet();
        var second = crotchet();

        return new Scenario(songOfLine(first, second), List.of(first, second));
    }

    private static Scenario lyricsOnlyInOtherScript() {
        var first = syllable(Script.BENGALI, "da", SyllableEnd.WORD_END);
        var second = syllable(Script.BENGALI, "de", SyllableEnd.WORD_END);

        return new Scenario(songOfLine(first, second), List.of(first, second));
    }

    private static Scenario emptyNoteInsideWord() {
        var empty = crotchet();
        var song = songOfLine(
            syllable("glo", SyllableEnd.CONTINUES),
            carrier(Lyric.Carrier.Kind.HYPHEN),
            empty,
            syllable("a", SyllableEnd.WORD_END));

        return new Scenario(song, List.of(empty));
    }

    private static Scenario emptyNoteInsideMelisma() {
        var empty = crotchet();
        var song = songOfLine(
            syllable("la", SyllableEnd.MELISMA),
            empty,
            carrier(Lyric.Carrier.Kind.MELISMA_END));

        return new Scenario(song, List.of(empty));
    }

    private static Scenario unpairedGraceNote() {
        var grace = graceQuaver();
        var song = songOfLine(grace, syllable("la", SyllableEnd.WORD_END));

        return new Scenario(song, List.of(grace));
    }

    private static Scenario bareSlotAfterSyllable() {
        var bare = crotchet();
        var song = songOfLine(syllable("la", SyllableEnd.WORD_END), bare);

        return new Scenario(song, List.of(bare));
    }

    private static Scenario bareSlotOnLaterLine() {
        var bare = crotchet();
        var firstLine = List.<StaffElement>of(syllable("ha", SyllableEnd.CONTINUES));
        var secondLine = List.<StaffElement>of(
            carrier(Lyric.Carrier.Kind.HYPHEN), syllable("le", SyllableEnd.WORD_END), bare);

        return new Scenario(SongFactory.songOfLines(firstLine, secondLine),
                            List.of(bare));
    }

    private static Scenario pairedGraceNoteHost() {
        return new Scenario(songOfLine(pairedGrace(new Lyric.Syllable(text("la"), SyllableEnd.WORD_END)), crotchet()), List.of());
    }

    private static Scenario bareGraceNoteOfPair() {
        var grace = pairedGrace(null);
        var song = songOfLine(grace, crotchet());

        return new Scenario(song, List.of(grace));
    }

    private static Scenario tiedNote() {
        var anchor = syllable("la", SyllableEnd.WORD_END);
        var song = songOfLine(anchor, crotchet());

        song.withModification(() -> song.getLine(0).addTie(anchor));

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
        ElementWrite.writeDetached(complete,
            new ElementWrite.PutLyric(Script.BENGALI, new Lyric.Syllable(text("da"), SyllableEnd.WORD_END)));

        var onlyFirstScript = syllable("le", SyllableEnd.WORD_END);

        return new Scenario(songOfLine(complete, onlyFirstScript), List.of());
    }

    private static Song songOfLine(StaffElement... elements) {
        return SongFactory.songOfLines(List.of(elements));
    }
}
