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

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.error.RuntimeError;
import songscribe.message.mutation.ElementField;
import songscribe.util.LogUtils;

/**
 * The syllabic chain and the melisma chain of one script's lyrics on one {@link LyricRun}.
 *
 * @param <R> the kind of run the chain lives on
 */
public final class LyricChain<R extends LyricRun<R>> {

    private static final Logger LOG = LoggerFactory.getLogger(LyricChain.class);

    private final R run;

    private final Song.Script script;

    public LyricChain(R run, Song.Script script) {
        this.run = run;
        this.script = script;
    }

    /**
     * A chain may cross the gap only where the caller says so. An element that holds no lyric for
     * the script is no neighbor, so the sides are found past any rest, barline, breath mark or key
     * change.
     *
     * <p>Must be called inside a modification bracket.
     */
    void settleMelismaAcross(int gapIndex, boolean mayCross) {
        var before = previousLyricBearing(gapIndex);
        var after = lyricBearingAtOrAfter(LyricPosition.atOrAfterGap(run, gapIndex));
        var beforeLyric = before == null ? null : lyricAt(before);
        var afterLyric = after == null ? null : lyricAt(after);
        var isOpenBefore = beforeLyric != null && sustainsMelisma(beforeLyric.extend());
        var isCarriedAfter = afterLyric instanceof Lyric.Carrier;
        var crosses = mayCross && isOpenBefore && isCarriedAfter;

        if (crosses) {
            return;
        }

        if (isOpenBefore && before != null) {
            closeMelismaAt(before);
        }

        if (isCarriedAfter && after != null) {
            removeCarriersFrom(after);
        }
    }

    /**
     * Must be called inside a modification bracket.
     */
    void settleWordAcross(int gapIndex, boolean mayCross) {
        var beforeGap = LyricPosition.beforeGap(run, gapIndex);
        var before = textBearingAtOrBefore(beforeGap);

        if (before != null) {
            var beforeLyric = lyricAt(before);
            var crosses = mayCross && hasFollowingTextBearingLyric(before);

            if (beforeLyric != null && isWordContinuingLyric(beforeLyric) && !crosses) {
                endWordAt(before);
            }
        }

        fixSuccessorSyllabic(LyricPosition.atOrAfterGap(run, gapIndex), previousLyricContinues(beforeGap));
    }

    private void removeCarriersFrom(LyricPosition<R> start) {
        for (var position = inChain(start); position != null; position = stepForward(position)) {
            var lyric = lyricAt(position);

            if (lyric == null) {
                continue;
            }

            if (!(lyric instanceof Lyric.Carrier carrier)) {
                break;
            }

            // A carrier has no text of its own, so a carrier kept in place of an empty lyric
            // would still count as lyric-bearing for lyric navigation. Drop the entry instead.
            eraseLyric(position);

            if (carrier.end() == Lyric.Carrier.End.STOPS) {
                break;
            }
        }
    }

    private void closeMelismaAt(LyricPosition<R> position) {
        var lyric = lyricAt(position);

        switch (lyric) {
            case Lyric.Carrier carrier when carrier.end() == Lyric.Carrier.End.CONTINUES ->
                replaceLyric(position, carrier.withEnd(Lyric.Carrier.End.STOPS));
            case Lyric.Syllable syllable when syllable.melisma() == Lyric.Syllable.Melisma.STARTS ->
                replaceLyric(position, syllable.withMelisma(Lyric.Syllable.Melisma.NONE));
            case null, default -> {
            }
        }
    }

    /**
     * The caller supplies any modification bracket the write requires.
     */
    void backfillSyllabicAt(int index) {
        var position = at(index);

        // Carriers never need backfill: they hold no syllabic.
        if (!(lyricAt(position) instanceof Lyric.Syllable syllable)) {
            return;
        }

        // The nearest earlier lyric of any kind, carrier included: a carrier holds no syllabic,
        // and a melisma running into this syllable calls for "does not continue".
        var previous = previousLyricBearing(index);
        var prevContinues = previous != null
            && lyricAt(previous) instanceof Lyric.Syllable previousSyllable
            && Lyric.syllabicContinues(previousSyllable.syllabic());

        // A best-guess load assigns BEGIN to mean "this syllable continues to the next".
        var derived = deriveSyllabic(prevContinues, Lyric.syllabicContinues(syllable.syllabic()));

        if (derived == syllable.syllabic()) {
            return;
        }

        position.element().putLyric(new Lyric.Syllable(
            script, syllable.text(), derived, syllable.compound(), syllable.melisma()));
    }

    /**
     * The lyric at {@code position} must already exist and must not be a carrier. Rewrites that
     * would not change the stored value are skipped, so no redundant {@code ElementModification}
     * is emitted.
     *
     * <p>Must be called from inside a {@link Song#withModification(Runnable)} bracket.
     */
    public void endWordAt(LyricPosition<R> position) {
        var lyric = lyricAt(position);

        if (lyric == null) {
            throw new IllegalStateException(
                "endWordAt requires existing lyric at index " + position.index() + " script " + script);
        }

        if (!(lyric instanceof Lyric.Syllable syllable)) {
            throw new IllegalStateException("endWordAt cannot run on carrier lyric " + lyric);
        }

        var prevContinues = previousLyricContinues(position.previous());
        var newSyllabic = deriveSyllabic(prevContinues, false);

        trace("endWordAt({}): {} -> {}, prevContinues={}",
            position.index(), syllable.syllabic(), newSyllabic, prevContinues);

        if (newSyllabic != syllable.syllabic() || syllable.compound()) {
            position.modifyElement(ElementField.LYRIC, () ->
                replaceSyllabicAndCompound(position, syllable, newSyllabic, false));
        }

        fixSuccessorSyllabic(position.next(), false);
    }

    /**
     * Use this rather than {@link #endWordAt} whenever the text itself is being written:
     * deriving the syllabic here means one {@link ElementField#LYRIC} modification for this
     * element. {@code endWordAt} remains the entry point for ending the word at a lyric whose
     * text is <em>not</em> changing.
     *
     * <p>Blank text on a non-carrier is an erasure rather than a syllable, so this removes the
     * script's lyric outright.
     *
     * <p>The next syllable after a written syllable, on whatever line it is, continues the word
     * when the written syllable {@linkplain LyricWrite#continuesIntoNext continues into it}, and
     * begins a word otherwise. A repeat before it leaves it alone.
     *
     * <p>Must be called from inside a {@link Song#withModification(Runnable)} bracket.
     */
    public void write(int index, LyricWrite write) {
        var text = write.text();
        var extend = write.extend();

        // Decided before any Lyric is constructed, since a syllable rejects blank text outright.
        if (write.erases()) {
            trace("write({}, '{}', {}): blank, erasing", index, text, extend);
            removeLyric(index);
            return;
        }

        var position = at(index);
        var isCarrier = write.isCarrier();
        var continuesIntoNext = write.continuesIntoNext();
        Lyric lyric;

        if (isCarrier) {
            lyric = new Lyric.Carrier(script, Lyric.Carrier.End.of(extend));
        } else {
            var syllabic = deriveSyllabic(previousLyricContinues(position.previous()), continuesIntoNext);
            lyric = new Lyric.Syllable(
                script, text, syllabic, write.compound(), Lyric.Syllable.Melisma.of(extend));
        }

        trace("write({}, '{}', {}): {}", index, text, extend, lyric);

        // Skip a write that would store what is already there, as endWordAt and
        // fixSuccessorSyllabic do: an ElementModification costs two element clones plus an undo
        // entry the user could step back into for no visible change.
        if (!lyric.equals(lyricAt(position))) {
            replaceLyric(position, lyric);
        }

        if (!isCarrier) {
            fixSuccessorSyllabic(position.next(), continuesIntoNext);
        }
    }

    /**
     * @param start where the search for the successor begins, itself included; {@code null} when
     *     no element follows, and then nothing is written
     */
    private void fixSuccessorSyllabic(@Nullable LyricPosition<R> start, boolean predecessorContinues) {
        var successor = textBearingAtOrAfter(start);

        if (successor == null) {
            trace("fixSuccessorSyllabic({}): no syllable follows", indexOf(start));
            return;
        }

        if (lyricAt(successor) instanceof Lyric.Syllable successorSyllable) {
            trace("fixSuccessorSyllabic({}): successor {}", indexOf(start), successor.index());
            reletterSyllable(successor, successorSyllable, predecessorContinues);
        }
    }

    /**
     * Skips a write that would store what is already there, which would add an undo entry for
     * no visible change. {@code syllable} must be the element's current lyric for the script.
     *
     * <p>Must be called inside a modification bracket.
     */
    private void reletterSyllable(LyricPosition<R> position, Lyric.Syllable syllable,
            boolean predecessorContinues) {
        var newSyllabic = deriveSyllabic(predecessorContinues, Lyric.syllabicContinues(syllable.syllabic()));

        trace("reletterSyllable({}): {} -> {}, predecessorContinues={}",
            position.index(), syllable.syllabic(), newSyllabic, predecessorContinues);

        if (newSyllabic != syllable.syllabic()) {
            position.modifyElement(ElementField.LYRIC, () ->
                replaceSyllabicAndCompound(position, syllable, newSyllabic, syllable.compound()));
        }
    }

    /**
     * {@code syllable} must be that element's current lyric for the script.
     */
    private void replaceSyllabicAndCompound(LyricPosition<R> position, Lyric.Syllable syllable,
            Lyric.Syllabic syllabic, boolean compound) {
        position.element().putLyric(new Lyric.Syllable(
            script, syllable.text(), syllabic, compound, syllable.melisma()));
    }

    /**
     * @param start where the search for the preceding syllable begins, itself included;
     *     {@code null} when no element precedes
     */
    private boolean previousLyricContinues(@Nullable LyricPosition<R> start) {
        var previous = textBearingAtOrBefore(start);

        return previous != null
            && lyricAt(previous) instanceof Lyric.Syllable previousSyllable
            && Lyric.syllabicContinues(previousSyllable.syllabic());
    }

    private @Nullable LyricPosition<R> lyricBearingAtOrAfter(@Nullable LyricPosition<R> start) {
        return find(start, Direction.FORWARD, Sought.ANY_LYRIC);
    }

    private @Nullable LyricPosition<R> lyricBearingAtOrBefore(@Nullable LyricPosition<R> start) {
        return find(start, Direction.BACKWARD, Sought.ANY_LYRIC);
    }

    /**
     * {@code null} if there is none.
     */
    public @Nullable LyricPosition<R> previousLyricBearing(int fromIndex) {
        return lyricBearingAtOrBefore(LyricPosition.beforeGap(run, fromIndex));
    }

    /**
     * {@code null} if there is none. Melisma carriers are skipped: they hold no syllable, and
     * so no syllabic chain position, of their own.
     */
    private @Nullable LyricPosition<R> textBearingAtOrBefore(@Nullable LyricPosition<R> start) {
        return find(start, Direction.BACKWARD, Sought.SYLLABLE);
    }

    /**
     * {@code null} if there is none. Melisma carriers
     * are skipped, as {@link #textBearingAtOrBefore} skips them going backward.
     */
    private @Nullable LyricPosition<R> textBearingAtOrAfter(@Nullable LyricPosition<R> start) {
        return find(start, Direction.FORWARD, Sought.SYLLABLE);
    }

    /**
     * @param start the first position the search tests; {@code null} when there is none
     * @return {@code null} when the search meets a repeat or an end of the song first
     */
    private @Nullable LyricPosition<R> find(@Nullable LyricPosition<R> start, Direction direction,
            Sought sought) {
        for (var position = inChain(start); position != null; position = step(position, direction)) {
            if (sought.matches(lyricAt(position))) {
                return position;
            }
        }

        return null;
    }

    private @Nullable LyricPosition<R> step(LyricPosition<R> position, Direction direction) {
        return switch (direction) {
            case FORWARD -> stepForward(position);
            case BACKWARD -> stepBackward(position);
        };
    }

    /**
     * {@code null} when the element reached is a repeat, which ends every chain, when
     * {@code position} itself is a repeat, and past the end of the song.
     */
    private @Nullable LyricPosition<R> stepForward(LyricPosition<R> position) {
        return carriesChain(position) ? inChain(position.next()) : null;
    }

    /**
     * {@code null} when the element reached is a repeat, which ends every chain, when
     * {@code position} itself is a repeat, and before the start of the song.
     */
    private @Nullable LyricPosition<R> stepBackward(LyricPosition<R> position) {
        return carriesChain(position) ? inChain(position.previous()) : null;
    }

    /**
     * {@code null} when {@code position} is {@code null} or a repeat.
     */
    private static <T extends LyricRun<T>> @Nullable LyricPosition<T> inChain(
            @Nullable LyricPosition<T> position) {
        return position != null && carriesChain(position) ? position : null;
    }

    private static boolean carriesChain(LyricPosition<?> position) {
        return position.element().getType().bearsLyricChain();
    }

    private enum Direction {
        FORWARD,
        BACKWARD
    }

    private enum Sought {
        ANY_LYRIC,
        SYLLABLE;

        boolean matches(@Nullable Lyric lyric) {
            return switch (this) {
                case ANY_LYRIC -> lyric != null;
                case SYLLABLE -> lyric instanceof Lyric.Syllable;
            };
        }
    }

    static boolean isWordContinuingLyric(Lyric lyric) {
        return lyric instanceof Lyric.Syllable syllable
            && (Lyric.syllabicContinues(syllable.syllabic()) || syllable.compound());
    }

    /**
     * Melisma carriers between the two neither count nor hide it: a word runs on past its own
     * melisma.
     */
    public boolean hasFollowingTextBearingLyric(LyricPosition<R> from) {
        return textBearingAtOrAfter(from.next()) != null;
    }

    /**
     * The first position after {@code from}, on whatever line that is, that
     * {@linkplain StaffElementRun#canBearSyllableAt can bear a syllable}.
     *
     * @return {@code null} when a repeat or the end of the song comes first
     */
    public @Nullable LyricPosition<R> nextSyllableSlot(LyricPosition<R> from) {
        for (var position = stepForward(from); position != null; position = stepForward(position)) {
            if (position.run().canBearSyllableAt(position.index())) {
                return position;
            }
        }

        return null;
    }

    /**
     * Where the lyric span that the lyric at {@code opener} opens ends, for the chain's script, on
     * whatever line that is.
     *
     * <p>Walking forward from the element after {@code opener}, the span covers every element that
     * holds no lyric of the script and every {@link Lyric.Carrier.End#CONTINUES} carrier. It ends
     * at the first of:
     *
     * <ul>
     *   <li>a {@link Lyric.Carrier.End#STOPS} carrier, which closes the melisma and is
     *       covered;</li>
     *   <li>a syllable, which starts a span of its own and is not covered;</li>
     *   <li>a repeat, which ends every chain, and which is not covered;</li>
     *   <li>the end of the song, where the last element is covered.</li>
     * </ul>
     *
     * @param opener holds a lyric of the script that {@linkplain LyricRun#opensLyricSpan opens a
     *     span}
     * @return the last position the span covers, or {@code opener} when it covers none
     */
    public LyricPosition<R> lyricSpanEnd(LyricPosition<R> opener) {
        var lastCovered = opener;

        for (var position = stepForward(opener); position != null; position = stepForward(position)) {
            var lyric = lyricAt(position);

            if (lyric == null || lyric.extend() == Lyric.Extend.CONTINUE) {
                lastCovered = position;
                continue;
            }

            return lyric.extend() == Lyric.Extend.STOP ? position : lastCovered;
        }

        return lastCovered;
    }

    /**
     * Whether {@code position} lies after {@code opener}, up to and including
     * {@link #lyricSpanEnd lyricSpanEnd(opener)}. {@code false} when the lyric at {@code opener}
     * opens no span.
     */
    public boolean lyricSpanCovers(LyricPosition<R> opener, LyricPosition<R> position) {
        var lyric = lyricAt(opener);

        if (lyric == null || !LyricRun.opensLyricSpan(lyric)) {
            return false;
        }

        var spanEnd = lyricSpanEnd(opener);

        if (spanEnd.equals(opener)) {
            return false;
        }

        for (var covered = stepForward(opener); covered != null; covered = stepForward(covered)) {
            if (covered.equals(position)) {
                return true;
            }

            if (covered.equals(spanEnd)) {
                return false;
            }
        }

        return false;
    }

    /**
     * The opener of the lyric span that {@linkplain #lyricSpanCovers covers} {@code position}, on
     * whatever line that is, or {@code null} when no span covers it.
     */
    public @Nullable LyricPosition<R> coveringLyricSpanOpener(LyricPosition<R> position) {
        var opener = textBearingAtOrBefore(position.previous());

        return opener != null && lyricSpanCovers(opener, position) ? opener : null;
    }

    /**
     * A melisma is sung on a single non-hyphenated syllable, so the chain always ends the word
     * that ran into it.
     *
     * <p>Must be called inside a modification bracket, after the carrier at
     * {@code carrierPosition} has been written.
     */
    public void adjustSuccessorAfterMelismaCarrier(LyricPosition<R> carrierPosition) {
        var successor = textBearingAtOrAfter(carrierPosition.next());

        if (successor == null || !(lyricAt(successor) instanceof Lyric.Syllable syllable)) {
            return;
        }

        trace("adjustSuccessorAfterMelismaCarrier({}): successor {}",
            carrierPosition.index(), successor.index());

        // A melisma is sung on one syllable, so the word running into it always ends at
        // the carrier: nothing before this successor continues into it.
        reletterSyllable(successor, syllable, false);
    }

    /**
     * Must be called inside a modification bracket, after the lyric at {@code index}
     * has already been cleared.
     */
    public void adjustNeighborsForLyricDeletion(int index) {
        var back = previousLyricBearing(index);
        trace("adjustNeighborsForLyricDeletion({}): predecessor={}", index, indexOf(back));

        if (back != null) {
            var backLyric = lyricAt(back);

            if (backLyric == null) {
                return;
            }

            if (backLyric instanceof Lyric.Carrier carrier && carrier.end() == Lyric.Carrier.End.CONTINUES) {
                trace("adjustNeighborsForLyricDeletion({}): closing chain, {} CONTINUES -> STOPS",
                    index, back.index());
                replaceLyric(back, carrier.withEnd(Lyric.Carrier.End.STOPS));
                return;
            }

            endDanglingWord(back);
            return;
        }

        // Nothing before the element holds a lyric in the script, and the element itself was
        // cleared, so its successor is the first syllable from the element on.
        fixSuccessorSyllabic(at(index), false);
    }

    /**
     * Must be called inside a modification bracket.
     */
    private void endDanglingWord(LyricPosition<R> position) {
        var lyric = lyricAt(position);

        if (lyric == null
                || !isWordContinuingLyric(lyric)
                || hasFollowingTextBearingLyric(position)) {
            return;
        }

        trace("endDanglingWord({}): ending dangling word", position.index());

        endWordAt(position);
    }

    /**
     * Stronger than closing a lyric's melisma, which keeps a lyric that still counts as
     * lyric-bearing for lyric navigation.
     *
     * <p>Must be called inside a modification bracket.
     */
    public void removeLyric(int index) {
        if (index < 0 || index >= run.effectiveElementCount()) {
            return;
        }

        var position = at(index);

        if (lyricAt(position) == null) {
            return;
        }

        eraseLyric(position);
    }

    /**
     * The melisma is not carried across: the target receives the syllable with no melisma, and
     * {@link LyricRun#syncGraceHostMelisma} re-establishes one if the pairing still calls for it.
     *
     * <p>No-op when the source has no lyric for the script or only a text-less carrier. Must be
     * called inside a modification bracket.
     */
    void transferLyric(int fromIndex, int toIndex) {
        var elementCount = run.effectiveElementCount();

        if (fromIndex == toIndex
                || fromIndex < 0 || fromIndex >= elementCount
                || toIndex < 0 || toIndex >= elementCount) {
            return;
        }

        if (!(lyricAt(at(fromIndex)) instanceof Lyric.Syllable sourceSyllable)) {
            return;
        }

        // Read off the source before anything is written: putLyric replaces the target's
        // existing script entry with the incoming syllable.
        replaceLyric(at(toIndex), sourceSyllable.withMelisma(Lyric.Syllable.Melisma.NONE));
        removeLyric(fromIndex);
    }

    /**
     * A script the grace already occupies — with a syllable or with a carrier — is left
     * untouched.
     */
    void moveHostSyllableToGrace(int graceIndex) {
        var hostIndex = graceIndex + 1;

        // transferLyric ignores a text-less carrier, so a host STOP stays put.
        if (lyricAt(at(graceIndex)) == null) {
            transferLyric(hostIndex, graceIndex);
        }
    }

    /**
     * Must be called inside a modification bracket.
     */
    void syncGraceHostMelisma(int graceIndex, boolean isPaired) {
        var hostIndex = graceIndex + 1;
        var gracePosition = at(graceIndex);
        var hostPosition = at(hostIndex);
        var graceLyric = lyricAt(gracePosition);
        var hostLyric = lyricAt(hostPosition);
        var graceCarries = graceLyric instanceof Lyric.Carrier;
        var graceHasSyllable = graceLyric instanceof Lyric.Syllable;

        trace("syncGraceHostMelisma(grace={}, host={}): paired={} graceCarries={} graceHasSyllable={} host={}",
            graceIndex, hostIndex, isPaired, graceCarries, graceHasSyllable, hostLyric);

        if (isPaired && graceHasSyllable) {
            setMelisma(gracePosition, Lyric.Syllable.Melisma.STARTS);

            // A host that already carries the extender onward needs no STOP of its own.
            if (hostLyric instanceof Lyric.Carrier) {
                return;
            }

            var hostHadSyllable = hostLyric != null;
            replaceLyric(hostPosition, new Lyric.Carrier(script, Lyric.Carrier.End.STOPS));

            // The host's own syllable is gone, so its neighbors' syllabic chain has to heal
            // exactly as it would after a deletion. adjustNeighborsForLyricDeletion documents
            // a cleared lyric as its precondition, and what sits here now is a carrier rather
            // than nothing — that is equivalent for its purposes, since a carrier is neither the
            // syllable it ends a word at nor the syllable it reletters.
            if (hostHadSyllable) {
                adjustNeighborsForLyricDeletion(hostIndex);
            }

            return;
        }

        // Tear down only this pair's own two-element chain: a STOP reached by a chain that
        // began before the grace belongs to that chain, not to the pair.
        var hostStops = hostLyric instanceof Lyric.Carrier hostCarrier
            && hostCarrier.end() == Lyric.Carrier.End.STOPS;

        if (graceCarries || !hostStops) {
            return;
        }

        removeLyric(hostIndex);
        setMelisma(gracePosition, Lyric.Syllable.Melisma.NONE);
    }

    /**
     * Writes nothing when no syllable is at {@code position}.
     */
    private void setMelisma(LyricPosition<R> position, Lyric.Syllable.Melisma melisma) {
        var element = position.element();

        if (!(element.getLyricForScript(script) instanceof Lyric.Syllable syllable)) {
            return;
        }

        var updated = syllable.withMelisma(melisma);

        if (updated == syllable) {
            return;
        }

        position.modifyElement(ElementField.LYRIC, () -> element.putLyric(updated));
    }

    private static Lyric.Syllabic deriveSyllabic(boolean prevContinues, boolean thisContinues) {
        if (prevContinues) {
            return thisContinues ? Lyric.Syllabic.MIDDLE : Lyric.Syllabic.END;
        }

        return thisContinues ? Lyric.Syllabic.BEGIN : Lyric.Syllabic.SINGLE;
    }

    /**
     * Ends every lyric chain that runs off either end of this run, so no syllable and no melisma
     * carrier is left pointing at an element the run does not contain. A run lifted out of a
     * longer one, such as a clipboard {@link songscribe.ui.clipboard.Fragment}, would otherwise
     * attach itself to whatever now sits next to it.
     *
     * <p>The run must belong to no line, so that its walks stop at its own ends. Idempotent.
     */
    void endDanglingChains() {
        var head = LyricPosition.atOrAfterGap(run, 0);
        var first = lyricBearingAtOrAfter(head);

        // A carrier at the head sustains a melisma that began outside the run, so its
        // START is gone and it extends nothing — exactly what deleting that START leaves
        // behind. A text-bearing head is left alone: a melisma it starts is the run's own.
        if (first != null && lyricAt(first) instanceof Lyric.Carrier) {
            removeCarriersFrom(first);
        }

        // The head has no predecessor at all, so its syllable cannot be continuing one.
        fixSuccessorSyllabic(head, false);

        var tail = LyricPosition.beforeGap(run, run.elementCount());

        // The tail's chain never reaches its STOP, which is the deleted-STOP case.
        var last = lyricBearingAtOrBefore(tail);

        if (last != null) {
            closeMelismaAt(last);
        }

        var lastText = textBearingAtOrBefore(tail);

        if (lastText != null) {
            endDanglingWord(lastText);
        }
    }

    /**
     * Whether the element at {@code currentIndex} carries no syllable of its own but sits between
     * a continuing syllable and the one it lands on. A gap with no syllable after it is not one:
     * the chain dangles there, for the editor's dismiss adjustment to repair.
     */
    public boolean isInsideHyphenChain(int currentIndex) {
        var current = at(currentIndex);

        if (lyricAt(current) != null) {
            return false;
        }

        var back = previousLyricBearing(currentIndex);

        return back != null
            && lyricAt(back) instanceof Lyric.Syllable backSyllable
            && Lyric.syllabicContinues(backSyllable.syllabic())
            && hasFollowingTextBearingLyric(current);
    }

    public void breakHyphenChain(int currentIndex) {
        var back = previousLyricBearing(currentIndex);

        if (back == null) {
            trace("breakHyphenChain: no predecessor to end the word at");
            return;
        }

        // The chain may have been broken from elsewhere while the editor was open.
        if (!(lyricAt(back) instanceof Lyric.Syllable backSyllable)
                || !Lyric.syllabicContinues(backSyllable.syllabic())) {
            trace("breakHyphenChain: predecessor {} no longer continues, nothing to break",
                back.index());
            return;
        }

        trace("breakHyphenChain: ending the word at {}", back.index());
        endWordAt(back);
    }

    public void breakMelismaChain(int currentIndex) {
        trace("breakMelismaChain: giving up the carrier at {}", currentIndex);

        eraseLyric(at(currentIndex));
        breakChainAtCurrentElement(currentIndex);
    }

    public void breakChainAtCurrentElement(int currentIndex) {
        terminatePrecedingContinueChain(currentIndex);
        clearForwardCarriers(currentIndex);

        // When the current element is a paired grace note, the carrier cleared just above may
        // have been its host's, which would leave the grace's own melisma without its STOP.
        // The sync converges whichever state the clearing landed in.
        if (run.isPairedGraceNote(currentIndex)) {
            run.syncGraceHostMelisma(currentIndex);
        }
    }

    private void terminatePrecedingContinueChain(int currentIndex) {
        var back = previousLyricBearing(currentIndex);

        if (back == null) {
            return;
        }

        var backLyric = lyricAt(back);

        if (backLyric != null && sustainsMelisma(backLyric.extend())) {
            trace("terminatePrecedingChain: {} closes the melisma", back.index());
            rewriteLyricExtend(back, backLyric);
        }
    }

    public void clearForwardCarriers(int currentIndex) {
        for (var position = stepForward(at(currentIndex)); position != null; position = stepForward(position)) {
            var forwardLyric = lyricAt(position);

            if (forwardLyric == null) {
                continue;
            }

            if (!(forwardLyric instanceof Lyric.Carrier carrier)) {
                trace("clearForwardCarriers: stopped at the syllable on {}", position.index());
                return;
            }

            trace("clearForwardCarriers: clearing the {} carrier on {}", carrier.end(), position.index());
            eraseLyric(position);

            if (carrier.end() == Lyric.Carrier.End.STOPS) {
                return;
            }
        }
    }

    /**
     * Opens no modification bracket of its own: a chain on a detached run has no song, so the
     * caller brackets the call.
     *
     * <p>A syllable at {@code back} opens a melisma and ends its word; a carrier there continues
     * its melisma. {@code current} holds the carrier that closes the melisma, on whatever line
     * {@code back} is.
     *
     * @param back the nearest position before {@code current} that holds a lyric in the script
     */
    public void buildBackwardChain(LyricPosition<R> current, LyricPosition<R> back) {
        var backLyric = lyricAt(back);

        // Invariant: previousLyricBearing only returns positions with non-null lyrics.
        if (backLyric == null) {
            throw RuntimeError.exit("Predecessor at " + back.index() + " lost script " + script + " lyric between scan and rewrite");
        }

        trace("extendChainBackward: chain root {} ({}), carrier at {}",
            back.index(), backLyric.extend(), current.index());

        if (backLyric instanceof Lyric.Carrier carrier) {
            if (carrier.end() == Lyric.Carrier.End.STOPS) {
                replaceLyric(back, carrier.withEnd(Lyric.Carrier.End.CONTINUES));
            }
        } else if (backLyric instanceof Lyric.Syllable syllable) {
            // The syllable it hyphenated to is now a carrier, so the word ends here — and a
            // syllable that opens a hyphen cannot also open a melisma, since the layout draws
            // the hyphen and drops the extender. Compound follows: it requires a continuing
            // syllabic.
            replaceLyric(back, new Lyric.Syllable(script, syllable.text(),
                wordFinalSyllabic(syllable.syllabic()), false, Lyric.Syllable.Melisma.STARTS));
        }

        forEachBetween(back, current, position ->
            replaceLyric(position, new Lyric.Carrier(script, Lyric.Carrier.End.CONTINUES)));

        replaceLyric(current, new Lyric.Carrier(script, Lyric.Carrier.End.STOPS));

        // Any syllable this element hyphenated to now follows a melisma, so it starts a word.
        adjustSuccessorAfterMelismaCarrier(current);
    }

    /**
     * The start itself is the editor's commit, so it is not written here.
     *
     * <p>{@code next} holds the carrier that closes the melisma, on whatever line it is, and each
     * element between the two that holds a lyric holds a carrier that continues it.
     *
     * @param next after {@code current}, with no repeat between the two
     */
    public void markMelismaCarrierRun(LyricPosition<R> current, LyricPosition<R> next) {
        // Elements skipped between here and the carrier — such as the host of a paired
        // grace note, which the commit's melisma sync just marked STOP — now sit inside
        // the chain rather than ending it.
        forEachBetween(current, next, position -> {
            if (lyricAt(position) != null) {
                replaceLyric(position, new Lyric.Carrier(script, Lyric.Carrier.End.CONTINUES));
            }
        });

        replaceLyric(next, new Lyric.Carrier(script, Lyric.Carrier.End.STOPS));

        // The commit's boundary fix stops at the carrier; the first syllable past the chain
        // still has to lose any word continuation that ran through it.
        adjustSuccessorAfterMelismaCarrier(next);
    }

    /**
     * @param to after {@code from}, with no repeat between the two
     */
    private void forEachBetween(LyricPosition<R> from, LyricPosition<R> to, Consumer<LyricPosition<R>> action) {
        var position = stepForward(from);

        while (!to.equals(position)) {
            if (position == null) {
                throw RuntimeError.exit("No chain runs from " + from.index() + " to " + to.index()
                    + " for script " + script);
            }

            action.accept(position);
            position = stepForward(position);
        }
    }

    /**
     * Closes the melisma {@code existing} sustains, keeping its kind.
     */
    private void rewriteLyricExtend(LyricPosition<R> position, Lyric existing) {
        var closed = switch (existing) {
            case Lyric.Carrier carrier -> carrier.withEnd(Lyric.Carrier.End.STOPS);
            case Lyric.Syllable syllable -> syllable.withMelisma(Lyric.Syllable.Melisma.NONE);
        };

        replaceLyric(position, closed);
    }

    public static boolean sustainsMelisma(Lyric.Extend extend) {
        return extend == Lyric.Extend.START || extend == Lyric.Extend.CONTINUE;
    }

    private static Lyric.Syllabic wordFinalSyllabic(Lyric.Syllabic syllabic) {
        return switch (syllabic) {
            case BEGIN -> Lyric.Syllabic.SINGLE;
            case MIDDLE -> Lyric.Syllabic.END;
            case SINGLE, END -> syllabic;
        };
    }

    /**
     * Call only with tracing on: it walks the whole run.
     */
    public String lyricRowDescription() {
        var description = new StringBuilder();

        for (var i = 0; i < run.elementCount(); i++) {
            if (i > 0) {
                description.append(' ');
            }

            description.append(i).append('=');
            var lyric = lyricAt(at(i));

            if (lyric == null) {
                description.append('-');
                continue;
            }

            if (lyric instanceof Lyric.Syllable syllable) {
                description.append('"').append(syllable.text()).append("\"/").append(syllable.syllabic());

                if (syllable.compound()) {
                    description.append("/compound");
                }
            } else {
                description.append('~');
            }

            if (lyric.extend() != Lyric.Extend.NONE) {
                description.append('/').append(lyric.extend());
            }
        }

        return description.toString();
    }

    private LyricPosition<R> at(int index) {
        return LyricPosition.at(run, index);
    }

    private @Nullable Lyric lyricAt(LyricPosition<R> position) {
        return position.element().getLyricForScript(script);
    }

    private void replaceLyric(LyricPosition<R> position, Lyric lyric) {
        var element = position.element();
        position.modifyElement(ElementField.LYRIC, () -> element.putLyric(lyric));
    }

    private void eraseLyric(LyricPosition<R> position) {
        var element = position.element();
        position.modifyElement(ElementField.LYRIC, () -> element.removeLyricForScript(script));
    }

    private static @Nullable Integer indexOf(@Nullable LyricPosition<?> position) {
        return position == null ? null : position.index();
    }

    /**
     * Gated on {@code DEBUG_LYRICS} as well as the log level, since these run several times per
     * keystroke.
     */
    private static void trace(String format, @Nullable Object... args) {
        if (LogUtils.isTracingLyrics(LOG)) {
            LOG.debug(format, args);
        }
    }
}
