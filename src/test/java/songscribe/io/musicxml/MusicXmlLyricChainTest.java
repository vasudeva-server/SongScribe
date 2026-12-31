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

package songscribe.io.musicxml;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.EditRelay;
import songscribe.dom.FermataAttachment;
import songscribe.dom.LineStartNotation;
import songscribe.dom.Lyric;
import songscribe.dom.Script;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllableEnd;
import songscribe.dom.Tempo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.melismaStoppingOnAPairedGraceNote;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.ReportedChanges.placesReportedUnder;
import static songscribe.dom.SongFactory.loadSongOfLines;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.crotchetWithGlissando;
import static songscribe.dom.StaffElementFactory.finalDoubleBarline;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.dom.TempoSongs.tempoChange;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.DocumentCase;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.assertRefused;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * A word and a melisma, in each form a syllable and a carrier can store and through a rest, a
 * breath mark and a single barline, read back as written. A song that a load repaired, in each of
 * the ways that {@link #repairCases} names, loads clean after a save. The lyrics are compared in the
 * notation of {@code LyricNotes.notation}.
 *
 * <p>Every line start reads back as written, and the lyric before it says to other programs that a line
 * ends there. A document that does not say that it states its line starts gets the default ones.
 */
class MusicXmlLyricChainTest extends UnitTest {

    /** A speed that is not the default, so that the mark that states it is not redundant. */
    private static final int CHANGED_BPM = 2 * Tempo.DEFAULT.beatsPerMinute().value();

    /**
     * A song whose lyrics a write and a read must leave as they were.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, each holding the elements that open, continue and close
     *                    the chain
     */
    private record ChainCase(String description, List<List<StaffElement>> lines) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ChainCase> chainCases() {
        return Stream.of(
            new ChainCase("a hyphenated word across a line break",
                List.of(List.of(syllable("hel", SyllableEnd.CONTINUES)), List.of(syllable("lo", SyllableEnd.WORD_END)))),
            new ChainCase("a melisma across a line break",
                List.of(List.of(syllable("la", SyllableEnd.MELISMA)), List.of(carrier(Lyric.Carrier.Kind.MELISMA_END)))),
            new ChainCase("a syllable that starts a melisma, stopped by a carrier",
                List.of(List.of(syllable("la", SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA_END)))),
            new ChainCase("a syllable that continues its word",
                List.of(List.of(syllable("hel", SyllableEnd.CONTINUES), syllable("lo", SyllableEnd.WORD_END)))),
            new ChainCase("a syllable that continues a compound word",
                List.of(List.of(syllable("sun", SyllableEnd.CONTINUES_COMPOUND), syllable("rise", SyllableEnd.WORD_END)))),
            new ChainCase("a carrier that continues a melisma",
                List.of(List.of(syllable("la", SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA_END)))),
            new ChainCase("a carrier inside a hyphenated word",
                List.of(List.of(syllable("hel", SyllableEnd.CONTINUES), carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lo", SyllableEnd.WORD_END)))),
            new ChainCase("a carrier inside a compound word, on the line after its syllable",
                List.of(
                    List.of(syllable("sun", SyllableEnd.CONTINUES_COMPOUND)),
                    List.of(carrier(Lyric.Carrier.Kind.COMPOUND), syllable("rise", SyllableEnd.WORD_END)))),
            new ChainCase("a melisma through a rest",
                List.of(List.of(syllable("la", SyllableEnd.MELISMA), crotchetRest(),
                    carrier(Lyric.Carrier.Kind.MELISMA_END)))),
            new ChainCase("a melisma through a breath mark",
                List.of(List.of(syllable("la", SyllableEnd.MELISMA), breathMark(),
                    carrier(Lyric.Carrier.Kind.MELISMA_END)))),
            new ChainCase("a hyphenated word through a barline",
                List.of(List.of(syllable("hel", SyllableEnd.CONTINUES), singleBarline(),
                    syllable("lo", SyllableEnd.WORD_END))))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("chainCases")
    void testAWriteAndAReadLeaveEveryWordAndMelismaAsItWas(ChainCase testCase) throws Exception {
        var song = songOfLines(testCase.lines());

        var read = roundTrip(song);

        assertThat(notation(read)).isEqualTo(withTerminalBarline(notation(song)));
    }

    /**
     * A song whose line starts a write and a read must leave as they were, in the notation of
     * {@link LineStartNotation}.
     *
     * @param endedLyrics every {@code <lyric>} of the document in order, as {@link #writtenLyrics} gives
     *                    them
     */
    private record LineStartCase(String description, List<String> lines, List<String> endedLyrics) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LineStartCase> lineStartCases() {
        return Stream.of(
            new LineStartCase("behind a barline and first on a line",
                List.of("*N=a N=b | *N=c N=d", "*N=e N=f"),
                List.of("1:a", "1:b/", "1:c", "1:d/", "1:e", "1:f")),
            new LineStartCase("a line with none",
                List.of("*N=a N=b", "N=c N=d"),
                List.of("1:a", "1:b", "1:c", "1:d")),
            new LineStartCase("on a note with no syllable, which a barline separates from the next syllable",
                List.of("*N=a N=b | *N | N=c N=d"),
                List.of("1:a", "1:b/", "1:c", "1:d")),
            new LineStartCase("on a grace note",
                List.of("*N=a N=b | *g/=c_ N=| N=d"),
                List.of("1:a", "1:b/", "1:c", "1:", "1:d")),
            new LineStartCase("behind a rest and its barline",
                List.of("*N=a N=b | R | *N=c N=d"),
                List.of("1:a", "1:b/", "1:c", "1:d")),
            new LineStartCase("on a rest in front of a syllable",
                List.of("*N=a N=b | *R N=c N=d"),
                List.of("1:a", "1:b/", "1:c", "1:d")),
            new LineStartCase("on the rest that opens the song, and on one that opens a later line",
                List.of("*R N=a N=b", "*R N=c N=d"),
                List.of("1:a", "1:b/", "1:c", "1:d")),
            new LineStartCase("behind the end of a melisma",
                List.of("*N=a N=b_ N=| | *N=c N=d"),
                List.of("1:a", "1:b", "1:/", "1:c", "1:d")),
            new LineStartCase("on a note with a syllable in one script only",
                List.of("*N=a;e N=b;f | *N=;g N=c;h"),
                List.of("1:a", "2:e", "1:b/", "2:f/", "2:g", "1:c", "2:h")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineStartCases")
    void testAWriteAndAReadLeaveEveryLineStartAsItWas(LineStartCase testCase) throws Exception {
        var song = LineStartNotation.song(testCase.lines().toArray(String[]::new));

        assertThat(LineStartNotation.notation(roundTrip(song)))
            .isEqualTo(withFinalBarline(testCase.lines()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineStartCases")
    void testTheLyricBeforeALineStartEndsALineInEachScript(LineStartCase testCase) throws Exception {
        var document = writeToString(LineStartNotation.song(testCase.lines().toArray(String[]::new)));

        assertThat(writtenLyrics(document)).isEqualTo(testCase.endedLyrics());
    }

    @Test
    void testADocumentThatPredatesLineStartsGetsTheDefaultOnes() throws Exception {
        var document = writeToString(LineStartNotation.song("*N=a N=b | *N=c N=d", "N=e N=f"))
            .replaceAll("<supports[^>]*\"" + MusicXmlTags.END_LINE + "\"[^>]*/>", "")
            .replaceAll("<" + MusicXmlTags.OTHER_NOTATION + "[^>]*>[^<]*</" + MusicXmlTags.OTHER_NOTATION + ">", "")
            .replaceAll("<" + MusicXmlTags.END_LINE + "\\s*/>", "");

        assertThat(document).doesNotContain(MusicXmlTags.END_LINE, MusicXmlTags.LYRIC_LINE_START);
        assertThat(LineStartNotation.notation(parse(document)))
            .containsExactly("*N=a N=b | N=c N=d", "*N=e N=f F");
    }

    @Test
    void testAFileWithAnUnknownTextInTheLineStartStatementIsRefused() throws Exception {
        var document = writeToString(LineStartNotation.song("*N=a N=b"));

        assertRefused(new DocumentCase("another text in the line-start statement",
            () -> document.replace(MusicXmlTags.LYRIC_LINE_START, "no-such-statement")));
    }

    /** A load ends the last line with a final double barline. */
    private static List<String> withFinalBarline(List<String> lines) {
        var expected = new ArrayList<>(lines);
        expected.add(expected.removeLast() + " F");

        return expected;
    }

    private static final Pattern LYRIC = Pattern.compile("<lyric[^>]*number=\"(\\d+)\"[^>]*>(.*?)</lyric>", Pattern.DOTALL);

    private static final Pattern LYRIC_TEXT = Pattern.compile("<text>(.*?)</text>");

    /**
     * Each {@code <lyric>} of {@code document}: its number, a colon, its text, which is empty for a
     * melisma that ends, and a slash when it holds {@code <end-line/>}.
     */
    private static List<String> writtenLyrics(String document) {
        return LYRIC.matcher(document).results().map(lyric -> {
            var content = lyric.group(2);
            var text = LYRIC_TEXT.matcher(content);
            var endLine = content.contains("<" + MusicXmlTags.END_LINE) ? "/" : "";

            return lyric.group(1) + ":" + (text.find() ? text.group(1) : "") + endLine;
        }).toList();
    }

    /** A load ends the last line with a barline, which carries no lyric. */
    private static List<List<String>> withTerminalBarline(List<List<String>> lines) {
        var expected = new ArrayList<List<String>>(lines);
        var last = new ArrayList<>(expected.removeLast());

        last.add("");
        expected.add(last);

        return expected;
    }

    @Test
    void testCasesCoverEveryStoredEnd() {
        var syllableEnds = new HashSet<SyllableEnd>();
        var carrierEnds = new HashSet<Lyric.Carrier.Kind>();

        chainCases().flatMap(chain -> chain.lines().stream())
                    .flatMap(List::stream)
                    .map(element -> element.getLyricForScript(Script.LATIN))
                    .forEach(lyric -> {
                        switch (lyric) {
                            case Lyric.Syllable syllable -> syllableEnds.add(syllable.end());
                            case Lyric.Carrier carrier -> carrierEnds.add(carrier.kind());
                            case null -> { }
                        }
                    });

        assertThat(syllableEnds).containsExactlyInAnyOrder(SyllableEnd.values());
        assertThat(carrierEnds).containsExactlyInAnyOrder(Lyric.Carrier.Kind.values());
    }

    /**
     * A song that one reported load repair changes on its first load.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, as a reader leaves them
     * @param heading     the heading the repair reports under
     */
    private record RepairCase(String description, List<List<StaffElement>> lines, ChangeHeading heading) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * A mark that its element cannot hold, a mark that the song cannot keep, and damage to the
     * glissandos, barlines, breath marks, words and melismas of a song. No type lists the repairs of
     * a load, so nothing checks that each repair has a row.
     */
    static Stream<RepairCase> repairCases() {
        return Stream.of(
            new RepairCase("a fermata on a barline, which cannot hold it",
                List.of(List.of(crotchet(), marked(singleBarline(), new FermataAttachment()), crotchet())),
                ChangeHeading.FERMATAS_REMOVED),
            new RepairCase("a tempo change on the song's first element",
                List.of(List.of(
                    marked(crotchet(), tempoChange(Tempo.DEFAULT.beat(), CHANGED_BPM)), crotchet())),
                ChangeHeading.TEMPO_CHANGES_REMOVED),
            new RepairCase("a glissando from a grace note that ends its line",
                List.of(List.of(crotchet(), pairedGrace(null)), List.of(crotchet())),
                ChangeHeading.GLISSANDOS_REMOVED),
            new RepairCase("a glissando between two notes of the same pitch",
                List.of(List.of(crotchetWithGlissando(), crotchet())),
                ChangeHeading.GLISSANDOS_REMOVED),
            new RepairCase("a final barline that is not the song's last element",
                List.of(List.of(crotchet(), finalDoubleBarline()), List.of(crotchet())),
                ChangeHeading.FINAL_BARLINES_REMOVED),
            new RepairCase("a word that continues across a repeat",
                List.of(List.of(syllable("a", SyllableEnd.CONTINUES), repeatRight(), syllable("b", SyllableEnd.WORD_END))),
                ChangeHeading.LYRIC_CHAINS_ENDED),
            new RepairCase("a word that continues past the song's end",
                List.of(List.of(syllable("a", SyllableEnd.CONTINUES))),
                ChangeHeading.WORDS_ENDED),
            new RepairCase("a melisma that runs past the song's end",
                List.of(List.of(syllable("a", SyllableEnd.MELISMA))),
                ChangeHeading.MELISMAS_ENDED),
            new RepairCase("a melisma that stops on a paired grace note",
                List.of(melismaStoppingOnAPairedGraceNote()),
                ChangeHeading.MELISMAS_SHORTENED),
            new RepairCase("a breath mark after a breath mark",
                List.of(List.of(crotchet(), breathMark(), breathMark(), crotchet())),
                ChangeHeading.BREATH_MARKS_REMOVED),
            new RepairCase("a barline that stands first in the song",
                List.of(List.of(singleBarline(), crotchet())),
                ChangeHeading.LEADING_BARS_REMOVED)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("repairCases")
    void testASongRepairedOnLoadLoadsCleanAndUnchangedAfterASave(RepairCase testCase) throws Exception {
        var loaded = loadSongOfLines(testCase.lines());
        assertThat(placesReportedUnder(loaded.report(), testCase.heading()))
            .as("the fixture is repaired on its first load")
            .isNotEmpty();

        var repaired = EditRelay.open(loaded);
        var reloaded = parseResult(writeToString(repaired));

        assertThat(reloaded.report().changes()).isEmpty();
        assertThat(notation(EditRelay.open(reloaded))).isEqualTo(notation(repaired));
    }
}
