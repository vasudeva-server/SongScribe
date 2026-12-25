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

import java.util.ArrayList;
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
     * The order has these reasons:
     * <ul>
     *   <li>The refusal precedes every repair, so it judges the lyrics as the file wrote them, and
     *       each repair of a grace pair can rely on a host's syllable that its grace note can
     *       take.</li>
     *   <li>The syllables on rests are removed next, so that the word gaps are filled from the
     *       syllables that stay.</li>
     *   <li>The word gaps are filled then and unreported, because a file stores no lyric on a note
     *       inside a word, and each repair after them then starts from lyrics that hold the rule
     *       that {@link LyricChain} states for the notes of a word.</li>
     *   <li>The chain repairs, which end the chains at a repeat and the words and melismas at the
     *       song's end, precede the shortening of a melisma that stops on a paired grace note,
     *       because each can stop a melisma on a paired grace note, which the shortening then moves
     *       to the lyric before it.</li>
     *   <li>The grace-host melisma repair is last, because it moves a host's syllable only onto an
     *       empty grace note, and because it gives a word-final syllable on a paired grace note its
     *       melisma over the host, which an ended word can need.</li>
     * </ul>
     *
     * @param song the song being loaded, with at least one line
     * @invariant afterwards, in each script, no word or melisma runs across a repeat, and none runs
     *     on past the end of the song
     * @invariant afterwards, in each script, a host's syllable stands on its paired grace note when
     *     the grace note held no lyric or only a word carrier, and every word-final syllable on a
     *     paired grace note sustains a melisma over its host
     * @invariant afterwards, in each script, a host holds no syllable
     * @invariant afterwards, in each script, a rest holds no syllable, and a carrier on a rest stays
     * @effects gives every note between a syllable and its word's next syllable the word's carrier,
     *     and records nothing for it; a word that reaches no next syllable gets none
     * @effects records to the load's report one entry on each line whose lyrics a repair changed,
     *     in line order, for each of these repairs, in this order:
     *     <ul>
     *       <li>{@link ChangeHeading#LYRICS_REMOVED} with
     *           {@link ChangeReason.General#SYLLABLE_ON_REST}: a syllable on a rest is removed;</li>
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
        refuseConflictingHostSyllables(song);

        var lines = song.getLines();
        repairReported(
            song, () -> lines.forEach(LyricLoadPass::removeSyllablesOnRests), RecordedChange::restSyllableDropped);
        lines.forEach(LyricLoadPass::fillWordGaps);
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

    private static void removeSyllablesOnRests(Line line) {
        for (var index = 0; index < line.elementCount(); index++) {
            var element = line.getElement(index);

            if (!element.getType().isRest()) {
                continue;
            }

            for (var script : Script.values()) {
                if (element.getLyricForScript(script) instanceof Lyric.Syllable) {
                    line.lyricChain(script).removeLyric(index);
                }
            }
        }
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
        var lines = song.getLines();
        var before = lines.stream().map(LyricLoadPass::lyricsOf).toList();
        repair.run();

        for (var i = 0; i < lines.size(); i++) {
            var line = lines.get(i);

            if (!lyricsOf(line).equals(before.get(i))) {
                song.report(changeOn.apply(line));
            }
        }
    }

    private static List<Map<Script, Lyric>> lyricsOf(Line line) {
        var lyrics = new ArrayList<Map<Script, Lyric>>();

        for (var index = 0; index < line.elementCount(); index++) {
            lyrics.add(line.getElement(index).getLyrics());
        }

        return lyrics;
    }
}
