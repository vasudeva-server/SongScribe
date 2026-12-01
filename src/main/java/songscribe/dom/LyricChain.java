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
    void settleMelismaAcross(int gapIndex, GapCrossing crossing) {
        var before = previousLyricBearing(gapIndex);
        var after = lyricBearingAtOrAfter(LyricPosition.atOrAfterGap(run, gapIndex));
        var isOpenBefore = before != null && before.lyric().sustainsMelisma();
        var isCarriedAfter = after != null && after.lyric() instanceof Lyric.Carrier;

        if (crossing == GapCrossing.CROSSES && isOpenBefore && isCarriedAfter) {
            return;
        }

        if (before != null) {
            closeMelismaAt(before);
        }

        if (after != null) {
            removeCarriersFrom(after.position());
        }
    }

    /**
     * Must be called inside a modification bracket.
     */
    void settleWordAcross(int gapIndex, GapCrossing crossing) {
        var before = syllableAtOrBefore(LyricPosition.beforeGap(run, gapIndex));

        if (before == null) {
            return;
        }

        var crosses = crossing == GapCrossing.CROSSES && hasFollowingTextBearingLyric(before.position());

        if (!crosses) {
            endWordAt(before);
        }
    }

    /**
     * Whether a chain may cross a gap.
     */
    enum GapCrossing {
        CROSSES,
        BREAKS
    }

    private void removeCarriersFrom(@Nullable LyricPosition<R> start) {
        for (var position = inChain(start); position != null; position = position.nextInChain()) {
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

    private void closeMelismaAt(LyricAt<R, ? extends Lyric> found) {
        var lyric = found.lyric();
        var closed = lyric.withMelismaClosed();

        if (closed != lyric) {
            replaceLyric(found.position(), closed);
        }
    }

    /**
     * Rewrites that would not change the stored value are skipped, so no redundant
     * {@code ElementModification} is emitted.
     *
     * <p>Must be called from inside a {@link Song#withModification(Runnable)} bracket.
     */
    private void endWordAt(LyricAt<R, Lyric.Syllable> found) {
        var syllable = found.lyric();
        var end = syllable.end();

        if (!end.continuesWord()) {
            return;
        }

        var position = found.position();

        trace("endWordAt({}): {} -> {}", position.index(), end, SyllableEnd.WORD_END);
        replaceLyric(position, syllable.withEnd(SyllableEnd.WORD_END));
    }

    /**
     * Must be called from inside a {@link Song#withModification(Runnable)} bracket.
     */
    public void write(int index, LyricWrite write) {
        var existing = lyricAt(at(index));
        var stored = switch (write) {
            case LyricWrite.Erase() -> null;
            case LyricWrite.Stored storedWrite -> storedWrite.lyric(script);
        };

        // The write stops the element sustaining a melisma, so the carriers it fed are orphaned.
        // They are cleared before the write, so the boundary fix that follows sees the first real
        // syllable ahead rather than a carrier that is about to disappear.
        if (existing != null && existing.sustainsMelisma() && (stored == null || !stored.sustainsMelisma())) {
            trace("write({}): melisma dropped ({} -> {}), clearing the carriers it fed", index, existing, stored);
            clearForwardCarriers(index);
        }

        if (stored == null) {
            trace("write({}): erasing", index);
            removeLyric(index);
        } else {
            trace("write({}): {}", index, stored);

            // An ElementModification costs two element clones plus an undo entry the user
            // could step back into for no visible change.
            if (!stored.equals(existing)) {
                replaceLyric(at(index), stored);
            }
        }

        // A syllable on a paired grace note implies a melisma across its host, so the extender
        // follows the text: established by this write, torn down when the text is deleted.
        // Guarded on the pairing because the sync tears down the two-element chain at
        // index/index + 1, which for an unpaired element is an ordinary melisma.
        if (run.isPairedGraceNote(index)) {
            run.syncGraceHostMelisma(index);
        }
    }

    private @Nullable LyricAt<R, Lyric> lyricBearingAtOrAfter(@Nullable LyricPosition<R> start) {
        return find(start, Direction.FORWARD);
    }

    private @Nullable LyricAt<R, Lyric> lyricBearingAtOrBefore(@Nullable LyricPosition<R> start) {
        return find(start, Direction.BACKWARD);
    }

    /**
     * {@code null} if there is none.
     */
    public @Nullable LyricAt<R, Lyric> previousLyricBearing(int fromIndex) {
        return lyricBearingAtOrBefore(LyricPosition.beforeGap(run, fromIndex));
    }

    /**
     * {@code null} if there is none. Melisma carriers are skipped: they hold no syllable, and
     * so no syllabic chain position, of their own.
     */
    private @Nullable LyricAt<R, Lyric.Syllable> syllableAtOrBefore(@Nullable LyricPosition<R> start) {
        return findSyllable(start, Direction.BACKWARD);
    }

    /**
     * {@code null} if there is none. Melisma carriers
     * are skipped, as {@link #syllableAtOrBefore} skips them going backward.
     */
    private @Nullable LyricAt<R, Lyric.Syllable> syllableAtOrAfter(@Nullable LyricPosition<R> start) {
        return findSyllable(start, Direction.FORWARD);
    }

    /**
     * @param start the first position the search tests; {@code null} when there is none
     * @return {@code null} when the search meets a repeat or an end of the song first
     */
    private @Nullable LyricAt<R, Lyric> find(@Nullable LyricPosition<R> start, Direction direction) {
        for (var position = inChain(start); position != null; position = step(position, direction)) {
            var lyric = lyricAt(position);

            if (lyric != null) {
                return new LyricAt<>(position, lyric);
            }
        }

        return null;
    }

    /**
     * @param start the first position the search tests; {@code null} when there is none
     * @return {@code null} when the search meets a repeat or an end of the song first
     */
    private @Nullable LyricAt<R, Lyric.Syllable> findSyllable(@Nullable LyricPosition<R> start,
            Direction direction) {
        for (var position = inChain(start); position != null; position = step(position, direction)) {
            switch (lyricAt(position)) {
                case Lyric.Syllable syllable -> {
                    return new LyricAt<>(position, syllable);
                }
                case Lyric.Carrier _ -> {
                }
                case null -> {
                }
            }
        }

        return null;
    }

    private static <T extends LyricRun<T>> @Nullable LyricPosition<T> step(LyricPosition<T> position,
            Direction direction) {
        return switch (direction) {
            case FORWARD -> position.nextInChain();
            case BACKWARD -> position.previousInChain();
        };
    }

    /**
     * {@code null} when {@code position} is {@code null} or a repeat.
     */
    private static <T extends LyricRun<T>> @Nullable LyricPosition<T> inChain(
            @Nullable LyricPosition<T> position) {
        return position != null && position.carriesChain() ? position : null;
    }

    private enum Direction {
        FORWARD,
        BACKWARD
    }

    /**
     * Melisma carriers between the two neither count nor hide it: a word runs on past its own
     * melisma.
     */
    public boolean hasFollowingTextBearingLyric(LyricPosition<R> from) {
        return syllableAtOrAfter(from.next()) != null;
    }

    public @Nullable Span<R> lyricSpan(LyricPosition<R> opener) {
        var lyric = lyricAt(opener);

        if (lyric == null || !lyric.opensLyricSpan()) {
            return null;
        }

        return new Span<>(opener, lyricSpanEnd(opener));
    }

    /**
     * @return what {@link Span#end()} answers for the span {@code opener} opens
     */
    private LyricPosition<R> lyricSpanEnd(LyricPosition<R> opener) {
        var lastCovered = opener;

        for (var position = opener.nextInChain(); position != null; position = position.nextInChain()) {
            switch (lyricAt(position)) {
                case null -> lastCovered = position;
                case Lyric.Carrier carrier when carrier.sustainsMelisma() ->
                    lastCovered = position;
                case Lyric.Carrier _ -> {
                    return position;
                }
                case Lyric.Syllable _ -> {
                    return lastCovered;
                }
            }
        }

        return lastCovered;
    }

    /**
     * The lyric span that covers {@code position}, on whatever line its opener is, or
     * {@code null} when no span covers it.
     */
    public @Nullable Span<R> coveringLyricSpan(LyricPosition<R> position) {
        var opener = syllableAtOrBefore(position.previous());

        if (opener == null) {
            return null;
        }

        var span = lyricSpan(opener.position());

        return span != null && span.covers(position) ? span : null;
    }

    /**
     * The elements sung on the syllable that opens a lyric span.
     *
     * @param <R> the kind of run the span lives on
     */
    public static final class Span<R extends LyricRun<R>> {

        private final LyricPosition<R> opener;

        private final LyricPosition<R> end;

        private Span(LyricPosition<R> opener, LyricPosition<R> end) {
            this.opener = opener;
            this.end = end;
        }

        public LyricPosition<R> opener() {
            return opener;
        }

        /**
         * The last position the span covers, on whatever line that is, or the opener when it
         * covers none.
         *
         * <p>Walking forward from the element after the opener, the span covers every element
         * that holds no lyric of the script and every {@link Lyric.Carrier.End#CONTINUES}
         * carrier. It ends at the first of:
         *
         * <ul>
         *   <li>a {@link Lyric.Carrier.End#STOPS} carrier, which closes the melisma and is
         *       covered;</li>
         *   <li>a syllable, which starts a span of its own and is not covered;</li>
         *   <li>a repeat, which ends every chain, and which is not covered;</li>
         *   <li>the end of the song, where the last element is covered.</li>
         * </ul>
         */
        public LyricPosition<R> end() {
            return end;
        }

        /**
         * Whether {@code position} lies after the opener, up to and including {@link #end()}.
         */
        public boolean covers(LyricPosition<R> position) {
            if (end.equals(opener)) {
                return false;
            }

            for (var covered = opener.nextInChain(); covered != null; covered = covered.nextInChain()) {
                if (covered.equals(position)) {
                    return true;
                }

                if (covered.equals(end)) {
                    return false;
                }
            }

            return false;
        }
    }

    /**
     * Must be called inside a modification bracket, after the lyric at {@code index}
     * has already been cleared.
     */
    public void adjustNeighborsForLyricDeletion(int index) {
        var back = previousLyricBearing(index);
        trace("adjustNeighborsForLyricDeletion({}): predecessor={}", index, indexOf(back));

        if (back == null) {
            return;
        }

        var backPosition = back.position();

        switch (back.lyric()) {
            case Lyric.Carrier _ -> closeMelismaAt(back);
            case Lyric.Syllable syllable -> endDanglingWord(new LyricAt<>(backPosition, syllable));
        }
    }

    /**
     * Must be called inside a modification bracket.
     */
    private void endDanglingWord(LyricAt<R, Lyric.Syllable> found) {
        var position = found.position();

        if (!found.lyric().end().continuesWord() || hasFollowingTextBearingLyric(position)) {
            return;
        }

        trace("endDanglingWord({}): ending dangling word", position.index());

        endWordAt(found);
    }

    /**
     * Must be called inside a modification bracket.
     */
    public void deleteLyric(int index) {
        removeLyric(index);
        adjustNeighborsForLyricDeletion(index);
    }

    /**
     * Stronger than closing a lyric's melisma, which keeps a lyric that still counts as
     * lyric-bearing for lyric navigation.
     *
     * <p>Must be called inside a modification bracket.
     */
    void removeLyric(int index) {
        var position = at(index);

        if (lyricAt(position) == null) {
            return;
        }

        eraseLyric(position);
    }

    /**
     * The melisma is not carried across: the grace receives the syllable with its melisma
     * closed, and {@link LyricRun#syncGraceHostMelisma} re-establishes one if the pairing still
     * calls for it.
     *
     * <p>A script the grace already occupies — with a syllable or with a carrier — is left
     * untouched, and so is a host that holds no syllable. Must be called inside a modification
     * bracket.
     */
    void moveHostSyllableToGrace(int graceIndex) {
        var gracePosition = at(graceIndex);
        var hostPosition = at(graceIndex + 1);

        if (lyricAt(gracePosition) != null
                || !(lyricAt(hostPosition) instanceof Lyric.Syllable hostSyllable)) {
            return;
        }

        replaceLyric(gracePosition, hostSyllable.withMelismaClosed());
        eraseLyric(hostPosition);
    }

    /**
     * Must be called inside a modification bracket.
     */
    void establishPairMelisma(int graceIndex) {
        var gracePosition = at(graceIndex);
        var hostPosition = at(graceIndex + 1);
        var hostLyric = lyricAt(hostPosition);

        trace("establishPairMelisma(grace={}): host={}", graceIndex, hostLyric);

        if (lyricAt(gracePosition) instanceof Lyric.Syllable syllable
                && !syllable.sustainsMelisma()) {
            replaceLyric(gracePosition, syllable.withEnd(SyllableEnd.MELISMA));
        }

        // A host that already carries the extender onward needs no STOP of its own.
        if (hostLyric instanceof Lyric.Carrier) {
            return;
        }

        replaceLyric(hostPosition, new Lyric.Carrier(script, Lyric.Carrier.End.STOPS));
    }

    /**
     * A melisma that stops on the paired grace note at {@code graceIndex} ends on the lyric before
     * the grace note instead, because a melisma never ends under a grace note that slides into its
     * host.
     *
     * <p>Must be called during a load.
     */
    void endMelismaBeforeGrace(int graceIndex) {
        @Nullable LyricPosition<R> stop = at(graceIndex);

        // Closing the melisma on the lyric before can put the stop on an earlier paired grace
        // note whose host holds no lyric, so the walk repeats until the stop lands elsewhere.
        while (stop != null && stopsOnPairedGrace(stop)) {
            trace("endMelismaBeforeGrace(grace={})", stop.index());
            eraseLyric(stop);
            var before = lyricBearingAtOrBefore(stop.previous());

            if (before == null) {
                return;
            }

            closeMelismaAt(before);
            stop = before.position();
        }
    }

    private boolean stopsOnPairedGrace(LyricPosition<R> position) {
        return position.isPairedGraceNote()
            && lyricAt(position) instanceof Lyric.Carrier carrier
            && carrier.end() == Lyric.Carrier.End.STOPS;
    }

    /**
     * Must be called inside a modification bracket.
     */
    void tearDownPairMelisma(int graceIndex) {
        var hostIndex = graceIndex + 1;
        var gracePosition = at(graceIndex);
        var graceLyric = lyricAt(gracePosition);
        var hostLyric = lyricAt(at(hostIndex));

        trace("tearDownPairMelisma(grace={}): grace={} host={}", graceIndex, graceLyric, hostLyric);

        // Tear down only this pair's own two-element chain: a STOP reached by a chain that
        // began before the grace belongs to that chain, not to the pair.
        var hostStops = hostLyric instanceof Lyric.Carrier hostCarrier
            && hostCarrier.end() == Lyric.Carrier.End.STOPS;

        if (graceLyric instanceof Lyric.Carrier || !hostStops) {
            return;
        }

        removeLyric(hostIndex);

        if (graceLyric instanceof Lyric.Syllable syllable) {
            closeMelismaAt(new LyricAt<>(gracePosition, syllable));
        }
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
        var first = lyricBearingAtOrAfter(LyricPosition.atOrAfterGap(run, 0));

        // A carrier at the head sustains a melisma that began outside the run, so the syllable
        // that started it is gone and it extends nothing — exactly what deleting that syllable
        // leaves behind. A syllable at the head is left alone: a melisma it starts is the run's
        // own.
        if (first != null && first.lyric() instanceof Lyric.Carrier) {
            removeCarriersFrom(first.position());
        }

        var tail = LyricPosition.beforeGap(run, run.elementCount());

        // The tail's chain never reaches its STOP, which is the deleted-STOP case.
        var last = lyricBearingAtOrBefore(tail);

        if (last != null) {
            closeMelismaAt(last);
        }

        var lastSyllable = syllableAtOrBefore(tail);

        if (lastSyllable != null) {
            endDanglingWord(lastSyllable);
        }
    }

    /**
     * The continuing syllable before the element at {@code index}, when that element
     * carries no syllable of its own but sits between that syllable and the one it lands on;
     * otherwise {@code null}. A gap with no syllable after it is not inside a chain: the chain
     * dangles there, for the editor's dismiss adjustment to repair.
     */
    public @Nullable LyricAt<R, Lyric.Syllable> hyphenChainPredecessor(int index) {
        var current = at(index);

        if (lyricAt(current) != null) {
            return null;
        }

        var back = previousLyricBearing(index);

        if (back != null
                && back.lyric() instanceof Lyric.Syllable backSyllable
                && backSyllable.end().continuesWord()
                && hasFollowingTextBearingLyric(current)) {
            return new LyricAt<>(back.position(), backSyllable);
        }

        return null;
    }

    public void breakHyphenChain(LyricAt<R, Lyric.Syllable> predecessor) {
        trace("breakHyphenChain: ending the word at {}", predecessor.position().index());
        endWordAt(predecessor);
    }

    public void breakMelismaChain(int index) {
        trace("breakMelismaChain: giving up the carrier at {}", index);

        eraseLyric(at(index));
        breakChainAt(index);
    }

    public void breakChainAt(int index) {
        closeMelismaBefore(index);
        clearForwardCarriers(index);

        // When the current element is a paired grace note, the carrier cleared just above may
        // have been its host's, which would leave the grace's own melisma without its STOP.
        // The sync converges whichever state the clearing landed in.
        if (run.isPairedGraceNote(index)) {
            run.syncGraceHostMelisma(index);
        }
    }

    private void closeMelismaBefore(int index) {
        var back = previousLyricBearing(index);

        if (back != null && back.lyric().sustainsMelisma()) {
            trace("closeMelismaBefore: {} closes the melisma", back.position().index());
            closeMelismaAt(back);
        }
    }

    public void clearForwardCarriers(int index) {
        removeCarriersFrom(at(index).nextInChain());
    }

    public @Nullable BackwardStretch<R> backwardStretch(LyricPosition<R> current) {
        var back = lyricBearingAtOrBefore(current.previous());

        return back == null ? null : new BackwardStretch<>(back, current.melismaStop());
    }

    /**
     * A melisma extended back from an element to the nearest lyric before it.
     *
     * @param <R> the kind of run the stretch lives on
     */
    public static final class BackwardStretch<R extends LyricRun<R>> {

        private final LyricAt<R, Lyric> back;

        private final LyricPosition<R> current;

        private BackwardStretch(LyricAt<R, Lyric> back, LyricPosition<R> current) {
            this.back = back;
            this.current = current;
        }
    }

    /**
     * Opens no modification bracket of its own: a chain on a detached run has no song, so the
     * caller brackets the call.
     *
     * <p>A syllable at the stretch's back opens a melisma and ends its word; a carrier there
     * continues its melisma. The stretch's current element holds the carrier that closes the
     * melisma.
     */
    public void buildBackwardChain(BackwardStretch<R> stretch) {
        var back = stretch.back;
        var backPosition = back.position();
        var current = stretch.current;

        trace("extendChainBackward: chain root {} ({}), carrier at {}",
            backPosition.index(), back.lyric(), current.index());

        switch (back.lyric()) {
            case Lyric.Carrier carrier when carrier.end() == Lyric.Carrier.End.STOPS ->
                replaceLyric(backPosition, carrier.withEnd(Lyric.Carrier.End.CONTINUES));
            case Lyric.Carrier _ -> {
            }
            case Lyric.Syllable syllable -> replaceLyric(backPosition, syllable.withEnd(SyllableEnd.MELISMA));
        }

        forEachBetween(backPosition, current, position ->
            replaceLyric(position, new Lyric.Carrier(script, Lyric.Carrier.End.CONTINUES)));

        replaceLyric(current, new Lyric.Carrier(script, Lyric.Carrier.End.STOPS));
    }

    public @Nullable ForwardStretch<R> forwardStretch(LyricPosition<R> current) {
        var host = current.melismaStop();
        var reached = host.equals(current) ? current.nextSyllableSlot(AtRepeat.STOP) : host;

        return reached == null ? null : new ForwardStretch<>(current, reached, reached.melismaStop());
    }

    /**
     * A melisma run on from an element to the next element that can bear a syllable, or to the
     * host of a paired grace note: from the grace note itself, or past one that the run reaches.
     *
     * @param <R> the kind of run the stretch lives on
     */
    public static final class ForwardStretch<R extends LyricRun<R>> {

        private final LyricPosition<R> current;

        private final LyricPosition<R> reached;

        private final LyricPosition<R> next;

        private ForwardStretch(LyricPosition<R> current, LyricPosition<R> reached, LyricPosition<R> next) {
            this.current = current;
            this.reached = reached;
            this.next = next;
        }

        /**
         * The first element after the current one that can bear a syllable, or the host of the
         * current paired grace note: a syllable there blocks the melisma, which would replace it.
         */
        public LyricPosition<R> reached() {
            return reached;
        }

        /**
         * Where the melisma stops: {@link #reached()}, or the host of a paired grace note there.
         */
        public LyricPosition<R> next() {
            return next;
        }
    }

    /**
     * The start itself is the editor's commit, so it is not written here.
     *
     * <p>The stretch's next element holds the carrier that closes the melisma, on whatever line
     * it is, and each element between the two that holds a lyric or can bear a syllable holds a
     * carrier that continues it.
     */
    public void markMelismaCarrierRun(ForwardStretch<R> stretch) {
        var next = stretch.next;

        // Elements skipped between here and the carrier — such as a paired grace note that the
        // melisma runs past to its host — now sit inside the chain rather than ending it.
        forEachBetween(stretch.current, next, position -> {
            if (lyricAt(position) != null || position.canBearSyllable()) {
                replaceLyric(position, new Lyric.Carrier(script, Lyric.Carrier.End.CONTINUES));
            }
        });

        replaceLyric(next, new Lyric.Carrier(script, Lyric.Carrier.End.STOPS));
    }

    /**
     * @param to after {@code from}, with no repeat between the two
     */
    private void forEachBetween(LyricPosition<R> from, LyricPosition<R> to, Consumer<LyricPosition<R>> action) {
        for (var position = from.nextInChain(); position != null && !position.equals(to);
                position = position.nextInChain()) {
            action.accept(position);
        }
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

            switch (lyricAt(at(i))) {
                case null -> description.append('-');
                case Lyric.Syllable syllable ->
                    description.append('"').append(syllable.text().value()).append("\"/").append(syllable.end());
                case Lyric.Carrier carrier -> description.append("~/").append(carrier.end());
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

    private static @Nullable Integer indexOf(@Nullable LyricAt<?, ?> found) {
        return found == null ? null : found.position().index();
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
