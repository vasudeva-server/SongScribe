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

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

/**
 * A run of {@link StaffElement}s that carries lyric chains, and that reaches the runs on either
 * side of it, so that a chain is followed across a line break.
 *
 * <p>On a run that records edits, {@link #write} and every method that writes a lyric must be
 * called inside a modification bracket.
 *
 * <p>A paired grace note on the run has its host directly after it.
 */
public interface LyricRun<R extends LyricRun<R>> extends StaffElementRun {

    /**
     * {@code element} is on this run.
     */
    <E extends StaffElement> void write(E element, ElementWrite<? super E> write);

    /**
     * {@code element} is on this run.
     */
    default void writeLyric(StaffElement element, Script script, LyricWrite lyricWrite) {
        write(element, lyricWrite.toElementWrite(script));
    }

    /**
     * {@code element} is on this run.
     */
    default void writeLinePlace(DottableElement element, LinePlace place) {
        write(element, new ElementWrite.SetLinePlace(place));
    }

    /**
     * In at least one script the element holds a syllable that begins a word, and in no script it
     * holds a carrier or a later syllable of a word.
     */
    default boolean holdsWordStart(int index) {
        var holdings = EnumSet.noneOf(LyricChain.Holding.class);

        for (var script : Script.values()) {
            holdings.add(lyricChain(script).holdingAt(index));
        }

        return holdings.contains(LyricChain.Holding.WORD_START)
            && !holdings.contains(LyricChain.Holding.WITHIN_WORD);
    }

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
     * Makes an insertion with the repairs that it owes to the elements around it.
     *
     * @param insertion puts {@code inserted} on this run at {@code index}, and repairs nothing
     */
    default void insertWithRepairs(int index, List<? extends StaffElement> inserted, Runnable insertion) {
        settleLyricChainsBeforeInsertion(index, inserted);
        insertion.run();
        settleGlissandoOutOf(index - 1);
    }

    /**
     * Makes a removal with the repairs that it owes to the elements around it.
     *
     * @param removal takes {@code range} off this run, and repairs no lyric and no glissando
     */
    default void removeWithRepairs(ElementRange range, Runnable removal) {
        var scriptsWithWordEnd = scriptsWithWordEndIn(range);

        // Recorded like every other change here — stripping it raw would leave undo restoring the
        // deleted elements but not the glissando.
        removeGlissandoInto(range.begin());

        removal.run();
        repairChainsAfterDeletion(range.begin(), scriptsWithWordEnd);
    }

    /**
     * Makes a replacement with the repairs that it owes to the elements around it.
     *
     * @param newElements each replaced index, mapped to the element that takes the place
     * @param replacement puts {@code newElements} on this run, and repairs nothing
     */
    default void replaceWithRepairs(SortedMap<Integer, ? extends StaffElement> newElements, Runnable replacement) {
        var scriptsWithWordEndByIndex = new TreeMap<Integer, Set<Script>>();

        newElements.forEach((index, element) -> {
            if (changesLyricChains(index, element)) {
                scriptsWithWordEndByIndex.put(index, scriptsWithWordEndIn(ElementRange.single(index)));
            }
        });

        replacement.run();
        scriptsWithWordEndByIndex.forEach(this::repairChainsAfterReplacement);
        newElements.keySet().forEach(index -> settleGlissandoOutOf(index - 1));
    }

    private boolean changesLyricChains(int index, StaffElement replacing) {
        var replacedType = getElement(index).getType();
        var replacingType = replacing.getType();

        return !holdsLyricsOf(replacing, index)
            || replacedType.bearsSyllableText() != replacingType.bearsSyllableText()
            || replacedType.interruptsLyricChain() != replacingType.interruptsLyricChain();
    }

    private boolean holdsLyricsOf(StaffElement element, int index) {
        return Arrays.stream(Script.values())
            .allMatch(script -> Objects.equals(lyricAt(index, script), element.getLyricForScript(script)));
    }

    /**
     * Removes the glissando of the note at {@code index} when no pitched note follows it, after an
     * insertion or a replacement puts the element in front of {@code index + 1}.
     *
     * @param index can be -1, before the first element, and nothing is then done
     */
    private void settleGlissandoOutOf(int index) {
        if (hasGlissandoWithoutSecondNote(index)) {
            removeSlide(index);
            reportGlissandoRemoved();
        }
    }

    /**
     * Removes the glissando into {@code index}, whatever follows the first note afterwards: a
     * deletion takes the second note away although another note can move into its place. Must be
     * called before the deletion, because an element must stand at {@code index} when the glissando
     * pairs a grace note ({@link #removeSlide}).
     */
    private void removeGlissandoInto(int index) {
        if (hasGlissandoInto(index)) {
            removeSlide(index - 1);
            reportGlissandoRemoved();
        }
    }

    /**
     * Tells the user that an edit removed a glissando of this run on its own.
     */
    default void reportGlissandoRemoved() {
    }

    /**
     * A grace note entry inserts its grace note with mutation tracking suspended, where a repair would
     * be applied but never recorded; {@link ProvisionalInsertion} defers the repairs to the bracket
     * that makes the grace-host pairing undoable and calls this from there.
     *
     * <p>The inserted note is on the run at {@code insertedIndex}. The repairs are recorded after
     * the insertion they belong to, because undo runs in reverse order.
     */
    default void repairNeighborsAfterUntrackedInsertion(int insertedIndex) {
        settleChainsAcross(insertedIndex, script -> LyricChain.GapCrossing.BREAKS);
        settleGlissandoOutOf(insertedIndex - 1);
    }

    /**
     * Must be called <em>before</em> the insertion, while the pre-insertion indices still hold.
     */
    private void settleLyricChainsBeforeInsertion(int insertionIndex, List<? extends StaffElement> insertedRun) {
        if (!interruptsLyricChains(insertedRun)) {
            return;
        }

        settleChainsAcross(insertionIndex, script -> LyricChain.GapCrossing.BREAKS);
    }

    private static boolean interruptsLyricChains(List<? extends StaffElement> run) {
        return run.stream().anyMatch(element -> element.getType().interruptsLyricChain());
    }

    default Set<Script> scriptsWithWordEndIn(ElementRange range) {
        var scripts = EnumSet.noneOf(Script.class);

        for (var index = range.begin(); index <= range.end(); index++) {
            for (var script : Script.values()) {
                if (lyricAt(index, script) instanceof Lyric.Syllable syllable && !syllable.end().continuesWord()) {
                    scripts.add(script);
                }
            }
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
    private void repairChainsAfterReplacement(int index, Set<Script> scriptsWithWordEnd) {
        if (getElement(index).getType().interruptsLyricChain()) {
            endChainsAround(index);
        } else {
            repairChainsAfterDeletion(index, scriptsWithWordEnd);
        }
    }

    default void endChainsAround(int index) {
        settleChainsAcross(index, script -> LyricChain.GapCrossing.BREAKS);
        settleChainsAcross(index + 1, script -> LyricChain.GapCrossing.BREAKS);
    }

    /**
     * The notes after the gap that held carriers of the melisma hold no lyric afterwards. A word that
     * crosses the gap still crosses it.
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

        write(note, new ElementWrite.RemoveSlide());

        if (wasPairedGraceNote) {
            syncGraceHostMelisma(index);
        }
    }

    /**
     * An element follows {@code graceIndex} on this run.
     */
    private void syncGraceHostMelisma(int graceIndex) {
        for (var script : Script.values()) {
            lyricChain(script).syncGraceHostMelisma(graceIndex);
        }
    }

    /**
     * Afterwards, in each script, the host's syllable stands on the grace note when the grace note
     * held no lyric or only a word carrier, and a word-final syllable on the grace note sustains a
     * melisma over the host. A melisma that the host's syllable starts runs from the grace note over
     * the host, to the note that it ended on before.
     *
     * @param graceIndex the index of a paired grace note
     */
    default void normalizeGracePair(int graceIndex) {
        moveHostSyllablesToGrace(graceIndex);
        syncGraceHostMelisma(graceIndex);
    }

    private void moveHostSyllablesToGrace(int graceIndex) {
        for (var script : Script.values()) {
            lyricChain(script).moveHostSyllableToGrace(graceIndex);
        }
    }
}
