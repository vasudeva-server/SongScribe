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

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import songscribe.message.mutation.ElementField;

/**
 * A run of {@link StaffElement}s that carries lyric chains, and that reaches the runs on either
 * side of it, so that a chain is followed across a line break.
 *
 * <p>On a run that records edits, {@link #modifyElement} and every method that writes a lyric must
 * be called inside a modification bracket.
 *
 * <p>A paired grace note on the run has its host directly after it.
 */
public interface LyricRun<R extends LyricRun<R>> extends StaffElementRun {

    void modifyElement(int index, ElementField field, Runnable mutator);

    /**
     * {@code null} for the song's first line, and for a run that belongs to no line.
     */
    @Nullable R previousRun();

    /**
     * {@code null} for the song's last line, and for a run that belongs to no line.
     */
    @Nullable R nextRun();

    /**
     * {@code element} is on this run.
     */
    int indexOf(StaffElement element);

    boolean contains(StaffElement element);

    LyricChain<R> lyricChain(Script script);

    /**
     * Every script is settled, not only those that this run's elements hold: a chain that crosses
     * a gap at a line edge can belong to a script that no element of this run holds.
     */
    private void settleChainsAcross(int gapIndex, Function<Script, LyricChain.GapCrossing> crossingOf) {
        for (var script : Script.values()) {
            var crossing = crossingOf.apply(script);
            var chain = lyricChain(script);

            chain.settleMelismaAcross(gapIndex, crossing);
            chain.settleWordAcross(gapIndex, crossing);
        }
    }

    /**
     * Must be called <em>before</em> {@link Line#addElement(int, StaffElement)}, while the
     * pre-insertion indices still hold.
     */
    default void settleLyricChainsBeforeInsertion(int insertionIndex, List<? extends StaffElement> insertedRun) {
        if (!interruptsLyricChains(insertedRun)) {
            return;
        }

        settleChainsAcross(insertionIndex, script -> LyricChain.GapCrossing.BREAKS);
    }

    private static boolean interruptsLyricChains(List<? extends StaffElement> run) {
        return run.stream().anyMatch(element -> element.getType().interruptsLyricChain());
    }

    /**
     * The element at {@code insertedIndex} is on the run, and it interrupts lyric chains
     * ({@link ElementType#interruptsLyricChain()}).
     */
    default void repairChainsAfterUntrackedInsertion(int insertedIndex) {
        settleChainsAcross(insertedIndex, script -> LyricChain.GapCrossing.BREAKS);
    }

    default Set<Script> scriptsWithWordEndIn(ElementRange range) {
        var scripts = EnumSet.noneOf(Script.class);

        for (var index = range.begin(); index <= range.end(); index++) {
            getElement(index).getLyrics().forEach((script, lyric) -> {
                if (lyric instanceof Lyric.Syllable syllable && !syllable.end().continuesWord()) {
                    scripts.add(script);
                }
            });
        }

        return scripts;
    }

    /**
     * Must be called <em>after</em> the removal. The repairs are recorded after the removal they
     * belong to, which reverse-order undo needs.
     *
     * @param scriptsWithWordEnd what {@link #scriptsWithWordEndIn} answered for the range before
     *     it was removed
     */
    default void repairChainsAfterDeletion(int gapIndex, Set<Script> scriptsWithWordEnd) {
        settleChainsAcross(gapIndex, script -> scriptsWithWordEnd.contains(script)
            ? LyricChain.GapCrossing.BREAKS
            : LyricChain.GapCrossing.CROSSES);
    }

    /**
     * An element at {@code index} that interrupts lyric chains
     * ({@link ElementType#interruptsLyricChain()}) ends every word and melisma on both sides of
     * it. Any other element at {@code index} closes them up across it as a deletion of the
     * element it replaced would.
     *
     * <p>Must be called <em>after</em> the replacement, inside its bracket.
     *
     * @param scriptsWithWordEnd what {@link #scriptsWithWordEndIn} answered for the replaced
     *     element before the replacement
     */
    default void repairChainsAfterReplacement(int index, Set<Script> scriptsWithWordEnd) {
        if (getElement(index).getType().interruptsLyricChain()) {
            settleChainsAcross(index, script -> LyricChain.GapCrossing.BREAKS);
            settleChainsAcross(index + 1, script -> LyricChain.GapCrossing.BREAKS);
        } else {
            repairChainsAfterDeletion(index, scriptsWithWordEnd);
        }
    }

    /**
     * Ends every word and every melisma that runs across a repeat, which a chain walk does not
     * cross. A file can hold one that does.
     *
     * <p>Must be called during a load. Idempotent.
     */
    default void endChainsAtRepeats() {
        for (var index = 0; index < elementCount(); index++) {
            if (!getElement(index).getType().bearsLyricChain()) {
                settleChainsAcross(index, script -> LyricChain.GapCrossing.BREAKS);
                settleChainsAcross(index + 1, script -> LyricChain.GapCrossing.BREAKS);
            }
        }
    }

    /**
     * Gives, in each script, every note between a syllable on this run and its word's next
     * syllable the word's carrier, because a file stores no lyric on those notes. A word that
     * reaches no next syllable gets none.
     *
     * <p>Must be called during a load. Idempotent.
     */
    default void fillWordGaps() {
        for (var script : Script.values()) {
            var chain = lyricChain(script);

            for (var index = 0; index < elementCount(); index++) {
                chain.fillWordGapAfter(index);
            }
        }
    }

    /**
     * Ends, in each script, the word that the song's last syllable continues, because no syllable
     * follows it. A file can hold one.
     *
     * <p>Must be called during a load, on the song's last line. Idempotent.
     */
    default void endWordsAtSongEnd() {
        for (var script : Script.values()) {
            lyricChain(script).settleWordAcross(elementCount(), LyricChain.GapCrossing.BREAKS);
        }
    }

    /**
     * Stops, in each script, the melisma that the song's last lyric sustains, because no note
     * follows to carry it: on its last carrier, or, when it has none, by ending its syllable's word.
     * A file can hold one.
     *
     * <p>Must be called during a load, on the song's last line. Idempotent.
     */
    default void stopMelismasAtSongEnd() {
        stopMelismasAt(elementCount());
    }

    /**
     * Stops, in each script, the melisma that crosses the gap on the last lyric before it. The notes
     * after the gap that held its carriers hold no lyric. A word that crosses the gap still does.
     */
    default void stopMelismasAt(int gapIndex) {
        for (var script : Script.values()) {
            lyricChain(script).settleMelismaAcross(gapIndex, LyricChain.GapCrossing.BREAKS);
        }
    }

    /**
     * A syllable that stays on a grace note this removal unpairs ends its word, and holds no
     * melisma across the former host.
     *
     * @param index the index of a note that carries a slide
     */
    default void removeSlide(int index) {
        // Read before the removal, which takes away the glissando that pairs the grace note.
        var wasPairedGraceNote = isPairedGraceNote(index);
        var note = (NoteElement) getElement(index);

        modifyElement(index, ElementField.SLIDE, note::removeSlide);

        if (wasPairedGraceNote) {
            syncGraceHostMelisma(index);
        }
    }

    /**
     * An element follows {@code graceIndex} on this run.
     */
    private void syncGraceHostMelisma(int graceIndex) {
        var scripts = new LinkedHashSet<>(getElement(graceIndex).getLyrics().keySet());
        scripts.addAll(getElement(graceIndex + 1).getLyrics().keySet());

        for (var script : scripts) {
            lyricChain(script).syncGraceHostMelisma(graceIndex);
        }
    }

    /**
     * Afterwards, in each script, a host's syllable stands on its paired grace note when the grace
     * note held no lyric or only a word carrier, and every word-final syllable on a paired grace
     * note sustains a melisma over its host.
     *
     * <p>Must be called during a load.
     */
    default void repairGraceHostMelismas() {
        for (var index = 0; index < elementCount(); index++) {
            if (!isPairedGraceNote(index)) {
                continue;
            }

            normalizeGracePair(index);
        }
    }

    /**
     * The element at {@code graceIndex} is a paired grace note.
     */
    default void normalizeGracePair(int graceIndex) {
        moveHostSyllablesToGrace(graceIndex);
        syncGraceHostMelisma(graceIndex);
    }

    /**
     * Afterwards, in each script, every melisma that stopped on a paired grace note stops on the
     * lyric before the grace note, and the grace note holds no lyric.
     *
     * <p>Must be called during a load. Idempotent.
     */
    default void endMelismasBeforePairedGraceNotes() {
        for (var index = 0; index < elementCount(); index++) {
            if (!isPairedGraceNote(index)) {
                continue;
            }

            for (var script : Script.values()) {
                lyricChain(script).endMelismaBeforeGrace(index);
            }
        }
    }

    private void moveHostSyllablesToGrace(int graceIndex) {
        // moveHostSyllableToGrace changes the host's lyrics, so the loop reads a copy of them.
        for (var script : getElement(graceIndex + 1).getLyrics().keySet()) {
            lyricChain(script).moveHostSyllableToGrace(graceIndex);
        }
    }
}
