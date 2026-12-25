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

package songscribe.dom;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Gives the lyrics of a loaded song the form that {@link LyricChain} and {@link GracePairLyrics}
 * state for an edited song.
 */
final class LyricLoadPass {

    private LyricLoadPass() {
    }

    /**
     * @param song the song being loaded, with at least one line
     * @invariant afterwards, in each script, no word or melisma runs across a repeat, and none runs
     *     on past the end of the song
     * @invariant afterwards, in each script, a host's syllable stands on its paired grace note when
     *     the grace note held no lyric or only a word carrier, and every word-final syllable on a
     *     paired grace note sustains a melisma over its host
     * @invariant afterwards, in each script, a host holds no syllable
     * @invariant afterwards, in each script, a rest holds no syllable. A carrier on a rest
     *     stays while its word or melisma still has its syllable.
     * @effects gives every note between a syllable and its word's next syllable the word's carrier,
     *     and records nothing for it; a word that reaches no next syllable gets none
     * @effects a syllable on a rest is erased as {@link LyricChain#commit} promises for an erase: a
     *     word that ended on it ends on the syllable before it, a syllable inside a word leaves the
     *     word's carrier on the rest, and a melisma that started on it is removed with it
     * @effects records to the load's report one entry on each line whose lyrics a repair changed,
     *     or on each line that the item names, in line order, for each of these repairs, in this
     *     order:
     *     <ul>
     *       <li>{@link ChangeHeading#LYRICS_REMOVED} with
     *           {@link ChangeReason.General#SYLLABLE_ON_REST}: a syllable on a rest is removed, and
     *           the entry is on each line that held one;</li>
     *       <li>{@link ChangeHeading#WORDS_ENDED} with {@link ChangeReason.General#WORD_CUT}: a word
     *           that ended on a removed syllable is ended on the syllable before it, and the entry
     *           is on the line of that syllable;</li>
     *       <li>{@link ChangeHeading#LYRIC_CHAINS_ENDED} with
     *           {@link ChangeReason.General#LYRIC_CHAIN_ACROSS_REPEAT}: a word or melisma that ran
     *           across a repeat is ended;</li>
     *       <li>{@link ChangeHeading#WORDS_ENDED} with
     *           {@link ChangeReason.General#WORD_AT_SONG_END}: the word that the song's last
     *           syllable continued is ended;</li>
     *       <li>{@link ChangeHeading#MELISMAS_ENDED} with
     *           {@link ChangeReason.General#MELISMA_AT_SONG_END}: a melisma that no note followed
     *           is stopped;</li>
     *       <li>{@link ChangeHeading#MELISMAS_SHORTENED} with
     *           {@link ChangeReason.General#MELISMA_ON_GRACE_NOTE}: a melisma that stopped on a
     *           paired grace note stops on the lyric before it.</li>
     *     </ul>
     * @effects records nothing for a syllable that moves from a host to its paired grace note
     * @throws ConflictingHostSyllableException when, in a script, a host holds a syllable, and its
     *     paired grace note holds a syllable or a melisma that does not stop there
     */
    static void repair(Song song) throws ConflictingHostSyllableException {
        // First, because it judges the lyrics as the file wrote them, and each repair of a grace
        // pair relies on a host's syllable that its grace note can take.
        refuseConflictingHostSyllables(song);

        var lines = song.getLines();

        // Before the syllables on rests are removed, because the erase finds the word before a rest
        // through its carriers. Not reported, because a file stores no lyric on a note inside a word.
        lines.forEach(LyricLoadPass::fillWordGaps);
        removeSyllablesOnRests(song);

        // The repairs that end words and melismas come before the shortening of a melisma that
        // stops on a paired grace note, because each of them can stop a melisma there.
        repairReported(
            song, () -> lines.forEach(LyricLoadPass::endChainsAtRepeats), RecordedChange::lyricChainsEnded);

        var lastLine = lines.getLast();
        var songEnd = lastLine.elementCount();
        repairReported(song, () -> endWordsAt(lastLine, songEnd), RecordedChange::songEndWordEnded);
        repairReported(song, () -> lastLine.stopMelismasAt(songEnd), RecordedChange::songEndMelismaStopped);

        repairReported(
            song,
            () -> lines.forEach(LyricLoadPass::endMelismasBeforePairedGraceNotes),
            RecordedChange::melismasShortened);

        // Last, because it moves a host's syllable only onto an empty grace note, and because it
        // gives a word-final syllable on a paired grace note its melisma over the host, which an
        // ended word can need.
        lines.forEach(LyricLoadPass::normalizeGracePairs);
    }

    private static void refuseConflictingHostSyllables(Song song) throws ConflictingHostSyllableException {
        for (var lineIndex = 0; lineIndex < song.lineCount(); lineIndex++) {
            var line = song.getLine(lineIndex);
            var graceIndex = pairedGraceNotes(line)
                .filter(index -> holdsConflictingHostSyllable(line, index))
                .findFirst();

            if (graceIndex.isPresent()) {
                throw new ConflictingHostSyllableException(
                    new ElementLocation(lineIndex, graceIndex.getAsInt() + 1));
            }
        }
    }

    private static boolean holdsConflictingHostSyllable(Line line, int graceIndex) {
        return Stream.of(Script.values())
            .anyMatch(script -> line.lyricChain(script).hostSyllableConflictsWithGrace(graceIndex));
    }

    private static void removeSyllablesOnRests(Song song) {
        var lines = song.getLines();
        var linesWithSyllableOnRest = lines.stream().filter(LyricLoadPass::holdsSyllableOnRest).toList();
        var linesBefore = LineBefore.ofEachLine(song);

        lines.forEach(LyricLoadPass::eraseSyllablesOnRests);

        linesWithSyllableOnRest.forEach(line -> song.report(RecordedChange.restSyllableDropped(line)));
        reportLines(song, linesBefore.stream().filter(LineBefore::hasWordEnded), RecordedChange::wordEnded);
    }

    private static boolean holdsSyllableOnRest(Line line) {
        return Stream.of(Script.values()).anyMatch(script -> syllablesOnRests(line, script).findAny().isPresent());
    }

    private static void eraseSyllablesOnRests(Line line) {
        for (var script : Script.values()) {
            var chain = line.lyricChain(script);
            syllablesOnRests(line, script)
                .forEach(index -> chain.commit(index, new LyricEdit.Write(new LyricWrite.Erase())));
        }
    }

    private static IntStream syllablesOnRests(Line line, Script script) {
        return IntStream.range(0, line.elementCount()).filter(index -> {
            var element = line.getElement(index);
            return element.getType().isRest() && element.getLyricForScript(script) instanceof Lyric.Syllable;
        });
    }

    private static void fillWordGaps(Line line) {
        for (var script : Script.values()) {
            var chain = line.lyricChain(script);

            for (var index = 0; index < line.elementCount(); index++) {
                chain.fillWordGapAfter(index);
            }
        }
    }

    private static void endChainsAtRepeats(Line line) {
        for (var index = 0; index < line.elementCount(); index++) {
            if (!line.getElement(index).getType().bearsLyricChain()) {
                line.endChainsAround(index);
            }
        }
    }

    private static void endWordsAt(Line line, int gapIndex) {
        for (var script : Script.values()) {
            line.lyricChain(script).settleWordAcross(gapIndex, LyricChain.GapCrossing.BREAKS);
        }
    }

    private static void endMelismasBeforePairedGraceNotes(Line line) {
        pairedGraceNotes(line).forEach(index -> {
            for (var script : Script.values()) {
                line.lyricChain(script).endMelismaBeforeGrace(index);
            }
        });
    }

    private static void normalizeGracePairs(Line line) {
        pairedGraceNotes(line).forEach(line::normalizeGracePair);
    }

    private static IntStream pairedGraceNotes(Line line) {
        return IntStream.range(0, line.elementCount()).filter(line::isPairedGraceNote);
    }

    /**
     * A lyric repair can rewrite a chain on a neighboring line, such as a chain settled at a
     * repeat that stands first or last on its line, so the lines whose lyrics changed are found by
     * comparing the whole song before and after.
     */
    private static void repairReported(Song song, Runnable repair, Function<Line, RecordedChange> changeOn) {
        var linesBefore = LineBefore.ofEachLine(song);
        repair.run();
        reportLines(song, linesBefore.stream().filter(LineBefore::hasChanged), changeOn);
    }

    private static void reportLines(Song song, Stream<LineBefore> lines, Function<Line, RecordedChange> changeOn) {
        lines.forEach(lineBefore -> song.report(changeOn.apply(lineBefore.line())));
    }

    /**
     * A line and the lyrics its elements held before a repair, which must leave its elements in place.
     */
    private record LineBefore(Line line, List<Map<Script, Lyric>> lyrics) {

        static List<LineBefore> ofEachLine(Song song) {
            return song.getLines().stream().map(line -> new LineBefore(line, lyricsOf(line))).toList();
        }

        private static List<Map<Script, Lyric>> lyricsOf(Line line) {
            return line.getElements().stream().map(StaffElement::getLyrics).toList();
        }

        boolean hasChanged() {
            return !lyricsOf(line).equals(lyrics);
        }

        /**
         * Whether a syllable that continued its word is still on the line and now ends its word.
         */
        boolean hasWordEnded() {
            return IntStream.range(0, lyrics.size()).anyMatch(index ->
                lyrics.get(index).entrySet().stream().anyMatch(entry ->
                    entry.getValue() instanceof Lyric.Syllable syllableBefore
                        && syllableBefore.end().continuesWord()
                        && line.getElement(index).getLyricForScript(entry.getKey()) instanceof Lyric.Syllable syllable
                        && !syllable.end().continuesWord()));
        }
    }
}
