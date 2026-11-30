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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import songscribe.message.mutation.ElementField;

/**
 * A run of {@link StaffElement}s carrying lyric chains. It gives out one {@link LyricChain} per
 * script, records each write of a chain repair through {@link #modifyElement}, and gives the runs
 * on either side of it, so that a chain is followed across a line break.
 *
 * <p>Two chains run through a script's lyrics, both stored on the individual syllables rather
 * than as spans, so both are repaired element by element whenever an edit changes who a
 * syllable's neighbors are: the <b>syllabic chain</b> ({@link Lyric.Syllabic} plus
 * {@link Lyric.Syllable#compound()}) and the <b>melisma chain</b> ({@link Lyric.Extend}).
 *
 * <p><b>Mutation contract:</b> every repair goes through
 * {@link #modifyElement(int, ElementField, Runnable)}, and on a {@code Line} that method must be
 * called inside an open modification bracket. The per-method "must be called inside a
 * modification bracket" notes are that requirement, and they bind every caller holding a
 * {@code Line}.
 */
public interface LyricRun<R extends LyricRun<R>> extends StaffElementRun {

    /**
     * Makes the change recoverable if the run requires it.
     */
    void modifyElement(int index, ElementField field, Runnable mutator);

    @Nullable R previousRun();

    @Nullable R nextRun();

    /**
     * @throws IllegalArgumentException when this run does not hold {@code element}
     */
    int indexOf(StaffElement element);

    LyricChain<R> lyricChain(Song.Script script);

    /**
     * A chain may cross the gap only where the caller says so. An element that holds no lyric for
     * a script is no neighbor in that script, so the sides are found past any rest, barline,
     * breath mark or key change.
     *
     * <p>Every script is settled, not only those {@link #scripts()} finds: a chain that crosses a
     * gap at a line edge can belong to a script that no element of this run holds.
     *
     * <p>Must be called inside a modification bracket.
     */
    private void settleChainsAcross(int gapIndex, Predicate<Song.Script> scriptsThatMayCross) {
        for (var script : Song.Script.values()) {
            var mayCross = scriptsThatMayCross.test(script);
            var chain = lyricChain(script);

            chain.settleMelismaAcross(gapIndex, mayCross);
            chain.settleWordAcross(gapIndex, mayCross);
        }
    }

    /**
     * Must be called inside a modification bracket, <em>before</em>
     * {@link Line#addElement(int, StaffElement)}, while the pre-insertion indices still hold.
     *
     * <p>The run is judged by {@link ElementType#interruptsLyricChain()} as a whole: one
     * interrupting element in it breaks the chains for the run.
     *
     * <p>Only the lyric half of the repair belongs here. A path that inserts first and records
     * later wants {@link #repairChainsAfterUntrackedInsertion} instead.
     *
     * @param insertedRun must not be empty
     */
    default void repairNeighborsBeforeInsertion(int insertionIndex, List<? extends StaffElement> insertedRun) {
        if (!interruptsLyricChains(insertedRun)) {
            return;
        }

        settleChainsAcross(insertionIndex, script -> false);
    }

    /**
     * @param run must not be empty
     */
    private static boolean interruptsLyricChains(List<? extends StaffElement> run) {
        return run.stream().anyMatch(element -> element.getType().interruptsLyricChain());
    }

    /**
     * Settles the gap in front of the element at {@code insertedIndex} and the gap after it. A
     * chain walk that starts on a repeat ends there, so the gap in front alone leaves open the
     * chain after an inserted repeat; for an element that is not a repeat the second settle
     * writes nothing.
     *
     * <p>Must be called inside a modification bracket, after the element is on the run.
     */
    default void repairChainsAfterUntrackedInsertion(int insertedIndex) {
        settleChainsAcross(insertedIndex, script -> false);
        settleChainsAcross(insertedIndex + 1, script -> false);
    }

    default Set<Song.Script> scriptsWithWordEndIn(ElementRange range) {
        var scripts = EnumSet.noneOf(Song.Script.class);

        for (var index = range.begin(); index <= range.end(); index++) {
            for (var lyric : getElement(index).getLyrics()) {
                if (lyric instanceof Lyric.Syllable && !LyricChain.isWordContinuingLyric(lyric)) {
                    scripts.add(lyric.script());
                }
            }
        }

        return scripts;
    }

    /**
     * Must be called inside a modification bracket, <em>after</em> the removal. The repairs are
     * recorded after the removal they belong to, which reverse-order undo needs.
     *
     * @param scriptsWithWordEnd what {@link #scriptsWithWordEndIn} answered for the range before
     *     it was removed
     */
    default void repairChainsAfterDeletion(int gapIndex, Set<Song.Script> scriptsWithWordEnd) {
        settleChainsAcross(gapIndex, script -> !scriptsWithWordEnd.contains(script));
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
                settleChainsAcross(index, script -> false);
                settleChainsAcross(index + 1, script -> false);
            }
        }
    }

    /**
     * Idempotent.
     */
    default void backfillSyllabic() {
        for (var index = 0; index < elementCount(); index++) {
            // Snapshot the scripts first: backfillSyllabicAt writes the element's lyrics.
            for (var script : scriptsOf(getElement(index))) {
                lyricChain(script).backfillSyllabicAt(index);
            }
        }
    }

    /**
     * The elements a span covers are sung on the syllable that opened it, so they hold no
     * syllable of their own.
     */
    static boolean opensLyricSpan(Lyric lyric) {
        return lyric.extend() == Lyric.Extend.START || LyricChain.isWordContinuingLyric(lyric);
    }

    private static List<Song.Script> scriptsOf(StaffElement element) {
        var scripts = new ArrayList<Song.Script>();

        for (var lyric : element.getLyrics()) {
            scripts.add(lyric.script());
        }

        return scripts;
    }

    /**
     * Must be called inside a modification bracket.
     */
    default void transferLyrics(int fromIndex, int toIndex) {
        if (fromIndex < 0 || fromIndex >= effectiveElementCount()) {
            return;
        }

        // Snapshot the scripts first: transferLyric mutates the source's lyric list.
        for (var script : scriptsOf(getElement(fromIndex))) {
            lyricChain(script).transferLyric(fromIndex, toIndex);
        }
    }

    /**
     * When a grace-host pair carries a lyric the syllable belongs to the grace and the host may
     * not carry one of its own, so a melisma must run from the grace across its host.
     *
     * <p>Idempotent, and derived from live state rather than from a transition: a call site only
     * invokes this inside the bracket that changed the pairing.
     *
     * <p>Melismas that merely pass through the pair are left alone: a host already marked
     * {@link Lyric.Extend#CONTINUE} keeps carrying its chain onward, and a host {@code STOP}
     * whose chain began before the grace is not this pair's to tear down.
     *
     * <p>Must be called inside a modification bracket.
     */
    default void syncGraceHostMelisma(int graceIndex) {
        var hostIndex = graceIndex + 1;

        if (graceIndex < 0 || hostIndex >= effectiveElementCount()) {
            return;
        }

        var isPaired = isPairedGraceNote(graceIndex);
        var scripts = new LinkedHashSet<>(scriptsOf(getElement(graceIndex)));
        scripts.addAll(scriptsOf(getElement(hostIndex)));

        for (var script : scripts) {
            lyricChain(script).syncGraceHostMelisma(graceIndex, isPaired);
        }
    }

    /**
     * Whether a grace–host pair carries the melisma of its own that {@link #syncGraceHostMelisma}
     * maintains: the grace starts one and the host stops it.
     *
     * @param graceLyric null if the grace has none for the script in question
     * @param hostLyric  null if the host has none for the same script
     */
    static PairMelisma pairMelisma(@Nullable Lyric graceLyric, @Nullable Lyric hostLyric) {
        var carried = graceLyric instanceof Lyric.Syllable graceSyllable
            && graceSyllable.melisma() == Lyric.Syllable.Melisma.STARTS
            && !Lyric.syllabicContinues(graceSyllable.syllabic())
            && hostLyric instanceof Lyric.Carrier hostCarrier
            && hostCarrier.end() == Lyric.Carrier.End.STOPS;

        return carried ? PairMelisma.CARRIED : PairMelisma.NONE;
    }

    enum PairMelisma {
        CARRIED,
        NONE
    }

    /**
     * Normalizes every grace-host pair in this run to the automatic grace-host melisma.
     *
     * <p>When <em>both</em> elements carry a syllable, the grace's wins and the host's is
     * discarded. The grace is left alone when it holds a text-less carrier, since that carrier
     * belongs to a melisma that began before the pair.
     *
     * <p>Convergence is {@link #syncGraceHostMelisma}'s, so a repaired file lands in exactly the
     * state editing would have produced, and a second load is a no-op.
     *
     * <p>Must be called during a load.
     */
    default void repairGraceHostMelismas() {
        for (var index = 0; index < elementCount(); index++) {
            if (!isPairedGraceNote(index) || index + 1 >= elementCount()) {
                continue;
            }

            moveHostSyllablesToGrace(index);
            syncGraceHostMelisma(index);
        }
    }

    private void moveHostSyllablesToGrace(int graceIndex) {
        // Snapshot the scripts first: transferLyric mutates the host's lyric list.
        for (var script : scriptsOf(getElement(graceIndex + 1))) {
            lyricChain(script).moveHostSyllableToGrace(graceIndex);
        }
    }

    /**
     * Ends every lyric chain that runs off either end of this run, so no syllable and no melisma
     * carrier is left pointing at an element the run does not contain. A run lifted out of a
     * longer one, such as a clipboard {@link songscribe.ui.clipboard.Fragment}, would otherwise
     * attach itself to whatever now sits next to it.
     *
     * <p>Idempotent.
     */
    default void endDanglingChains() {
        for (var script : scripts()) {
            lyricChain(script).endDanglingChains();
        }
    }

    /**
     * Each script once, in first-seen order.
     */
    default List<Song.Script> scripts() {
        var scripts = new LinkedHashSet<Song.Script>();

        for (var index = 0; index < effectiveElementCount(); index++) {
            scripts.addAll(scriptsOf(getElement(index)));
        }

        return List.copyOf(scripts);
    }
}
