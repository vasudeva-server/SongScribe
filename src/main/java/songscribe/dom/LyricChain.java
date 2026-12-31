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
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.util.LogUtils;

/**
 * The syllabic chain and the melisma chain of one script's lyrics, reached from one
 * {@link LyricRun} and followed across line breaks.
 *
 * <p>Every note between two syllables of one word holds a carrier of the word's kind, and every
 * note after a melisma's syllable holds a melisma carrier, the last one ending it. A note that can
 * bear a syllable and holds no lyric is outside every word and every melisma. No word and no
 * melisma runs across a repeat.
 *
 * <p>On a run that records edits, every method that writes a lyric must be called inside a
 * modification bracket.
 *
 * @param <R> the kind of run the chain is reached from
 */
public final class LyricChain<R extends LyricRun<R>> {

    private static final Logger LOG = LoggerFactory.getLogger(LyricChain.class);

    private final R run;

    private final Script script;

    LyricChain(R run, Script script) {
        this.run = run;
        this.script = script;
    }

    void settleMelismaAcross(int gapIndex, GapCrossing crossing) {
        var before = previousLyricBearing(gapIndex);
        var after = lyricBearingAtOrAfter(LyricPosition.atOrAfterGap(run, gapIndex));
        var isOpenBefore = before != null && before.lyric().sustainsMelisma();
        var isCarriedAfter = after != null && isMelismaCarrier(after.lyric());

        if (crossing == GapCrossing.CROSSES && isOpenBefore && isCarriedAfter) {
            return;
        }

        if (before != null) {
            closeMelismaAt(before);
        }

        if (after != null) {
            removeMelismaCarriersFrom(after.position());
        }
    }

    void settleWordAcross(int gapIndex, GapCrossing crossing) {
        var before = syllableAtOrBefore(LyricPosition.beforeGap(run, gapIndex));
        var kind = before == null ? null : before.lyric().wordGapKind();

        if (before == null || kind == null) {
            // No word runs into the gap, so a word carrier after it lost the syllable it was sung on.
            removeWordCarriersFrom(LyricPosition.atOrAfterGap(run, gapIndex));
            return;
        }

        var crosses = crossing == GapCrossing.CROSSES && fillWordGap(new OpenWord<>(before, kind));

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

    private void removeMelismaCarriersFrom(@Nullable LyricPosition<R> start) {
        for (var position = LyricPosition.inChain(start); position != null; position = position.nextInChain()) {
            var lyric = lyricAt(position);

            if (lyric == null) {
                continue;
            }

            if (!(lyric instanceof Lyric.Carrier carrier) || !carrier.kind().isMelisma()) {
                break;
            }

            // A carrier has no text of its own, so a carrier kept in place of an empty lyric
            // would still count as lyric-bearing for lyric navigation. Drop the entry instead.
            eraseLyric(position);

            if (carrier.kind() == Lyric.Carrier.Kind.MELISMA_END) {
                break;
            }
        }
    }

    /**
     * Every word carrier from {@code start} up to the next syllable or melisma carrier has lost its
     * word, empty notes between them included.
     */
    private void removeWordCarriersFrom(@Nullable LyricPosition<R> start) {
        for (var position = LyricPosition.inChain(start); position != null; position = position.nextInChain()) {
            var lyric = lyricAt(position);

            if (isWordCarrier(lyric)) {
                eraseLyric(position);
            } else if (lyric != null) {
                break;
            }
        }
    }

    private void removeWordCarriersAfter(LyricPosition<R> position) {
        removeWordCarriersFrom(position.nextInChain());
    }

    /**
     * A syllable whose word goes on past it, and the carrier of the notes between it and the word's
     * next syllable.
     */
    private record OpenWord<R extends LyricRun<R>>(LyricAt<R, Lyric.Syllable> syllable, Lyric.Carrier.Kind kind) {

        LyricPosition<R> position() {
            return syllable.position();
        }
    }

    /**
     * @return whether the word reaches a next syllable, which gives every note between its syllable
     *     and that one the word's carrier; when it does not, nothing is written
     */
    private boolean fillWordGap(OpenWord<R> word) {
        var kind = word.kind();
        var gap = new ArrayList<LyricPosition<R>>();

        for (var position = word.position().nextInChain(); position != null; position = position.nextInChain()) {
            var lyric = lyricAt(position);

            switch (lyric) {
                case Lyric.Syllable _ -> {
                    var carrier = new Lyric.Carrier(kind);

                    for (var gapPosition : gap) {
                        if (!carrier.equals(lyricAt(gapPosition))) {
                            replaceLyric(gapPosition, carrier);
                        }
                    }

                    return true;
                }
                case Lyric.Carrier carrier when carrier.kind().joinsWord() -> gap.add(position);
                case Lyric.Carrier _ -> {
                    return false;
                }
                case null -> {
                    if (position.canBearSyllable()) {
                        gap.add(position);
                    }
                }
            }
        }

        return false;
    }

    /**
     * Must be called during a load.
     */
    void fillWordGapAfter(int index) {
        var position = at(index);

        if (lyricAt(position) instanceof Lyric.Syllable syllable) {
            var kind = syllable.wordGapKind();

            if (kind != null) {
                fillWordGap(new OpenWord<>(new LyricAt<>(position, syllable), kind));
            }
        }
    }

    private void closeMelismaAt(LyricAt<R, ? extends Lyric> found) {
        var lyric = found.lyric();
        var closed = lyric.withMelismaClosed();

        if (!closed.equals(lyric)) {
            replaceLyric(found.position(), closed);
        }
    }

    private void endWordAt(LyricAt<R, Lyric.Syllable> found) {
        var syllable = found.lyric();
        var end = syllable.end();

        if (!end.continuesWord()) {
            return;
        }

        var position = found.position();

        trace("endWordAt({}): {} -> {}", position.index(), end, SyllableEnd.WORD_END);
        replaceLyric(position, syllable.withEnd(SyllableEnd.WORD_END));
        removeWordCarriersAfter(position);
    }

    /**
     * @param kind the kind the word carriers after {@code position} take; {@code null} removes them
     */
    private void resettleWordCarriersAfter(LyricPosition<R> position, Lyric.Carrier.@Nullable Kind kind) {
        if (kind == null) {
            removeWordCarriersAfter(position);
            return;
        }

        var carrier = new Lyric.Carrier(kind);

        for (var following = position.nextInChain(); following != null; following = following.nextInChain()) {
            var lyric = lyricAt(following);

            if (isWordCarrier(lyric)) {
                if (!carrier.equals(lyric)) {
                    replaceLyric(following, carrier);
                }
            } else if (lyric != null || following.canBearSyllable()) {
                return;
            }
        }
    }

    private void write(int index, LyricWrite write) {
        var position = at(index);
        var existing = lyricAt(position);
        var stored = switch (write) {
            case LyricWrite.Erase() -> null;
            case LyricWrite.Store(var lyric) -> lyric;
        };

        // A melisma carrier that the write replaces takes the element out of its melisma, so the
        // melisma stops on the lyric before it.
        var leavesMelisma = isMelismaCarrier(existing) && !isMelismaCarrier(stored);

        if (leavesMelisma) {
            closeMelismaBefore(index);
        }

        // The carriers the element fed are orphaned. They are cleared before the write, so the
        // boundary fix that follows sees the first real syllable ahead rather than a carrier that
        // is about to disappear.
        var stopsSustaining = existing != null && existing.sustainsMelisma()
            && (stored == null || !stored.sustainsMelisma());

        if (leavesMelisma || stopsSustaining) {
            trace("write({}): melisma dropped ({} -> {}), clearing the carriers it fed", index, existing, stored);
            clearForwardCarriers(index);
        }

        if (stored == null) {
            trace("write({}): erasing", index);
            erase(position, existing);
        } else {
            trace("write({}): {}", index, stored);

            // An ElementModification costs two element clones plus an undo entry the user
            // could step back into for no visible change.
            if (!stored.equals(existing)) {
                replaceLyric(position, stored);
            }

            if (stored instanceof Lyric.Syllable syllable) {
                resettleWordCarriersAfter(position, syllable.wordGapKind());
            }
        }

        // A syllable on a paired grace note implies a melisma across its host, so the extender
        // follows the text: established by this write, torn down when the text is deleted.
        // Guarded on the pairing because the sync tears down the two-element chain at
        // index/index + 1, which for an unpaired element is an ordinary melisma.
        if (run.isPairedGraceNote(index)) {
            syncGraceHostMelisma(index);
        }
    }

    private void erase(LyricPosition<R> position, @Nullable Lyric existing) {
        switch (existing) {
            case null -> {
            }
            case Lyric.Syllable syllable -> {
                var wordBefore = wordRunningInto(position);

                if (!syllable.end().continuesWord()) {
                    eraseLyric(position);

                    if (wordBefore != null) {
                        endWordAt(wordBefore.syllable());
                    }
                } else if (wordBefore != null) {
                    var kind = wordBefore.kind();
                    replaceLyric(position, new Lyric.Carrier(kind));
                    resettleWordCarriersAfter(position, kind);
                } else {
                    eraseLyric(position);
                    removeWordCarriersAfter(position);
                }
            }
            case Lyric.Carrier carrier when carrier.kind().joinsWord() -> {
                var wordBefore = wordRunningInto(position);

                if (wordBefore != null) {
                    endWordAt(wordBefore.syllable());
                } else {
                    eraseLyric(position);
                }
            }
            case Lyric.Carrier _ -> eraseLyric(position);
        }
    }

    private @Nullable LyricAt<R, Lyric> lyricBearingAtOrAfter(@Nullable LyricPosition<R> start) {
        return find(start, LyricPosition.Direction.FORWARD);
    }

    private @Nullable LyricAt<R, Lyric> lyricBearingAtOrBefore(@Nullable LyricPosition<R> start) {
        return find(start, LyricPosition.Direction.BACKWARD);
    }

    /**
     * {@code null} when the start of the song or a repeat comes first.
     */
    public @Nullable LyricAt<R, Lyric> previousLyricBearing(int fromIndex) {
        return lyricBearingAtOrBefore(LyricPosition.beforeGap(run, fromIndex));
    }

    private @Nullable LyricAt<R, Lyric.Syllable> syllableAtOrBefore(@Nullable LyricPosition<R> start) {
        return findSyllable(start, LyricPosition.Direction.BACKWARD);
    }

    /**
     * @param start the first position the search tests; {@code null} when there is none
     * @return {@code null} when the search meets a repeat or an end of the song first
     */
    private @Nullable LyricAt<R, Lyric> find(@Nullable LyricPosition<R> start, LyricPosition.Direction direction) {
        for (var position = LyricPosition.inChain(start); position != null;
                position = position.step(direction, AtRepeat.STOP)) {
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
            LyricPosition.Direction direction) {
        for (var position = LyricPosition.inChain(start); position != null;
                position = position.step(direction, AtRepeat.STOP)) {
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

    /**
     * @return the syllable whose word runs onto {@code position} from before it, or {@code null}
     *     when no word does
     */
    private @Nullable OpenWord<R> wordRunningInto(LyricPosition<R> position) {
        for (var back = position.previousInChain(); back != null; back = back.previousInChain()) {
            switch (lyricAt(back)) {
                case Lyric.Syllable syllable -> {
                    var kind = syllable.wordGapKind();
                    return kind == null ? null : new OpenWord<>(new LyricAt<>(back, syllable), kind);
                }
                case Lyric.Carrier carrier when carrier.kind().joinsWord() -> {
                }
                case Lyric.Carrier _ -> {
                    return null;
                }
                case null -> {
                    if (back.canBearSyllable()) {
                        return null;
                    }
                }
            }
        }

        return null;
    }

    /**
     * What an element holds in the script of a chain.
     */
    enum Holding {
        NOTHING,
        /** The first or the only syllable of a word. */
        WORD_START,
        /** A carrier, a melisma carrier included, or a later syllable of a word. */
        WITHIN_WORD
    }

    Holding holdingAt(int index) {
        var position = at(index);

        return switch (lyricAt(position)) {
            case null -> Holding.NOTHING;
            case Lyric.Carrier _ -> Holding.WITHIN_WORD;
            case Lyric.Syllable _ -> wordRunningInto(position) == null ? Holding.WORD_START : Holding.WITHIN_WORD;
        };
    }

    /**
     * @return {@code null} when the lyric at {@code opener} is not a syllable whose word or
     *     melisma goes on past it
     */
    public @Nullable Span<R> lyricSpan(LyricPosition<R> opener) {
        if (!(lyricAt(opener) instanceof Lyric.Syllable syllable)
                || (!syllable.end().continuesWord() && !syllable.sustainsMelisma())) {
            return null;
        }

        var end = lyricSpanEnd(opener);
        return end.equals(opener) ? null : new Span<>(opener, end);
    }

    /**
     * @return what {@link Span#end()} answers for the span {@code opener} opens, or {@code opener}
     *     when the span covers nothing
     */
    private LyricPosition<R> lyricSpanEnd(LyricPosition<R> opener) {
        var lastCovered = opener;

        for (var position = opener.nextInChain(); position != null; position = position.nextInChain()) {
            switch (lyricAt(position)) {
                case null -> {
                    if (position.canBearSyllable()) {
                        return lastCovered;
                    }

                    lastCovered = position;
                }
                case Lyric.Carrier carrier when carrier.kind() == Lyric.Carrier.Kind.MELISMA_END -> {
                    return position;
                }
                case Lyric.Carrier _ -> lastCovered = position;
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
        for (var back = position.previousInChain(); back != null; back = back.previousInChain()) {
            switch (lyricAt(back)) {
                case Lyric.Syllable _ -> {
                    var span = lyricSpan(back);
                    return span != null && span.covers(position) ? span : null;
                }
                case Lyric.Carrier _ -> {
                }
                case null -> {
                    if (back.canBearSyllable()) {
                        return null;
                    }
                }
            }
        }

        return null;
    }

    /**
     * @return the syllable whose word or melisma runs onto {@code position} from before it, also when
     *     {@code position} holds the next syllable of that word; {@code null} when none does
     */
    public @Nullable LyricPosition<R> syllableRunningInto(LyricPosition<R> position) {
        var covering = coveringLyricSpan(position);

        if (covering != null) {
            return covering.opener();
        }

        var wordBefore = wordRunningInto(position);

        return wordBefore == null ? null : wordBefore.position();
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
         * The last position the span covers, on whatever line that is.
         *
         * <p>Walking forward from the element after the opener, the span covers every carrier and
         * every element that cannot bear a syllable. It ends at the first of:
         *
         * <ul>
         *   <li>a {@link Lyric.Carrier.Kind#MELISMA_END} carrier, which closes the melisma and is
         *       covered;</li>
         *   <li>a syllable, which is not covered;</li>
         *   <li>an element that can bear a syllable and holds no lyric, which is not covered;</li>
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
     * The element at {@code index} gave up its lyric. A melisma before it ends there, and a word
     * before it runs across it to its next syllable or ends there; an element that holds a lyric
     * changes nothing.
     */
    private void adjustNeighborsForLyricDeletion(int index) {
        if (lyricAt(at(index)) != null) {
            return;
        }

        var back = previousLyricBearing(index);
        trace("adjustNeighborsForLyricDeletion({}): predecessor={}", index, indexOf(back));

        if (back == null) {
            return;
        }

        if (isMelismaCarrier(back.lyric())) {
            closeMelismaAt(back);
            return;
        }

        var wordBefore = wordRunningInto(at(index));

        if (wordBefore != null && !fillWordGap(wordBefore)) {
            trace("adjustNeighborsForLyricDeletion({}): ending dangling word", index);
            endWordAt(wordBefore.syllable());
        }
    }

    private void endDanglingWord(LyricAt<R, Lyric.Syllable> found) {
        var position = found.position();

        if (!found.lyric().end().continuesWord() || nextSyllableOfWord(found) != null) {
            return;
        }

        trace("endDanglingWord({}): ending dangling word", position.index());

        endWordAt(found);
    }

    /**
     * @return {@code null} when {@code position} holds no syllable, when its word ends there, or
     *     when the word reaches no further syllable
     */
    public @Nullable LyricPosition<R> nextSyllableOfWord(LyricPosition<R> position) {
        return lyricAt(position) instanceof Lyric.Syllable syllable
            ? nextSyllableOfWord(new LyricAt<>(position, syllable))
            : null;
    }

    /**
     * @return {@code null} when {@code from} ends its word, or when its word reaches no syllable
     *     after it across its carriers
     */
    private @Nullable LyricPosition<R> nextSyllableOfWord(LyricAt<R, Lyric.Syllable> from) {
        if (!from.lyric().end().continuesWord()) {
            return null;
        }

        for (var position = from.position().nextInChain(); position != null; position = position.nextInChain()) {
            var lyric = lyricAt(position);

            if (lyric instanceof Lyric.Syllable) {
                return position;
            }

            if (!isWordCarrier(lyric) && (lyric != null || position.canBearSyllable())) {
                return null;
            }
        }

        return null;
    }

    /**
     * A word that has a syllable on each side of a gap.
     *
     * @param first  the word's first syllable
     * @param before its last syllable before the gap
     * @param after  its first syllable after the gap
     */
    record WordAcross<R extends LyricRun<R>>(LyricPosition<R> first, LyricPosition<R> before, LyricPosition<R> after) {}

    /**
     * @return {@code null} when no word has a syllable on each side of the gap
     */
    @Nullable WordAcross<R> wordAcross(int gapIndex) {
        var before = syllableAtOrBefore(LyricPosition.beforeGap(run, gapIndex));

        if (before == null) {
            return null;
        }

        var after = nextSyllableOfWord(before);

        if (after == null) {
            return null;
        }

        var first = before.position();

        for (var opener = wordRunningInto(first); opener != null; opener = wordRunningInto(first)) {
            first = opener.position();
        }

        return new WordAcross<>(first, before.position(), after);
    }

    /**
     * A melisma that the last syllable of the word starts is deleted with the word.
     *
     * @param firstSyllable on any run
     */
    void deleteWord(LyricPosition<R> firstSyllable) {
        // All are found before the carriers that lead from one to the next are removed.
        syllablesOfWord(firstSyllable).forEach(this::eraseWithCarriers);
    }

    /**
     * @param firstSyllable on any run
     * @return in song order; empty when {@code firstSyllable} holds no syllable
     */
    private List<LyricAt<R, Lyric.Syllable>> syllablesOfWord(LyricPosition<R> firstSyllable) {
        var syllables = new ArrayList<LyricAt<R, Lyric.Syllable>>();
        @Nullable LyricPosition<R> position = firstSyllable;

        while (position != null && lyricAt(position) instanceof Lyric.Syllable syllable) {
            var found = new LyricAt<>(position, syllable);
            syllables.add(found);
            position = nextSyllableOfWord(found);
        }

        return syllables;
    }

    private void eraseWithCarriers(LyricAt<R, Lyric.Syllable> found) {
        var position = found.position();
        var following = position.nextInChain();

        removeWordCarriersFrom(following);

        if (found.lyric().sustainsMelisma()) {
            removeMelismaCarriersFrom(following);
        }

        eraseLyric(position);
    }

    /**
     * A melisma that stops on the grace note is no conflict.
     *
     * @param graceIndex the index of a paired grace note
     */
    boolean hostSyllableConflictsWithGrace(int graceIndex) {
        if (!(lyricAt(at(graceIndex + 1)) instanceof Lyric.Syllable)) {
            return false;
        }

        return switch (lyricAt(at(graceIndex))) {
            case null -> false;
            case Lyric.Syllable _ -> true;
            case Lyric.Carrier carrier -> carrier.kind() == Lyric.Carrier.Kind.MELISMA;
        };
    }

    private void removeLyric(int index) {
        var position = at(index);

        if (lyricAt(position) == null) {
            return;
        }

        eraseLyric(position);
    }

    void moveHostSyllableToGrace(int graceIndex) {
        var gracePosition = at(graceIndex);
        var hostPosition = at(graceIndex + 1);
        var graceLyric = lyricAt(gracePosition);

        if ((graceLyric != null && !isWordCarrier(graceLyric))
                || !(lyricAt(hostPosition) instanceof Lyric.Syllable hostSyllable)) {
            return;
        }

        replaceLyric(gracePosition, hostSyllable);

        if (hostSyllable.sustainsMelisma() && isCarriedOnAfter(hostPosition)) {
            replaceLyric(hostPosition, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA));
        } else {
            eraseLyric(hostPosition);
        }
    }

    private boolean isCarriedOnAfter(LyricPosition<R> position) {
        var after = lyricBearingAtOrAfter(position.nextInChain());
        return after != null && isMelismaCarrier(after.lyric());
    }

    /**
     * An element follows {@code graceIndex} on the run.
     */
    void syncGraceHostMelisma(int graceIndex) {
        if (!run.isPairedGraceNote(graceIndex)) {
            dissolvePair(graceIndex);
        } else if (lyricAt(at(graceIndex)) instanceof Lyric.Syllable syllable) {
            if (syllable.end().continuesWord()) {
                removeLyric(graceIndex + 1);
            } else {
                establishPairMelisma(graceIndex);
            }
        }
    }

    private void establishPairMelisma(int graceIndex) {
        var gracePosition = at(graceIndex);
        var hostPosition = at(graceIndex + 1);
        var hostLyric = lyricAt(hostPosition);

        trace("establishPairMelisma(grace={}): host={}", graceIndex, hostLyric);

        if (lyricAt(gracePosition) instanceof Lyric.Syllable syllable
                && !syllable.sustainsMelisma()) {
            replaceLyric(gracePosition, syllable.withEnd(SyllableEnd.MELISMA));
        }

        // A host that already carries the extender onward needs no STOP of its own.
        if (isMelismaCarrier(hostLyric)) {
            return;
        }

        replaceLyric(hostPosition, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END));
    }

    /**
     * Must be called during a load.
     */
    void endMelismaBeforeGrace(int graceIndex) {
        var stop = at(graceIndex);

        // Closing the melisma on the lyric before can put the stop on an earlier paired grace
        // note whose host holds no lyric, so the walk repeats until the stop lands elsewhere.
        while (stopsOnPairedGrace(stop)) {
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
            && carrier.kind() == Lyric.Carrier.Kind.MELISMA_END;
    }

    /**
     * The element at {@code graceIndex} was a grace note paired with the element after it, and is
     * no longer paired.
     */
    private void dissolvePair(int graceIndex) {
        var hostIndex = graceIndex + 1;
        var gracePosition = at(graceIndex);
        var graceLyric = lyricAt(gracePosition);
        var hostLyric = lyricAt(at(hostIndex));

        trace("dissolvePair(grace={}): grace={} host={}", graceIndex, graceLyric, hostLyric);

        if (graceLyric instanceof Lyric.Syllable continuing && continuing.end().continuesWord()) {
            endWordAt(new LyricAt<>(gracePosition, continuing));
            return;
        }

        // Tear down only this pair's own two-element chain, which exists only when the grace note
        // holds a syllable: a STOP reached by a chain that began before the grace note belongs to
        // that chain, not to the pair.
        var hostStops = hostLyric instanceof Lyric.Carrier hostCarrier
            && hostCarrier.kind() == Lyric.Carrier.Kind.MELISMA_END;

        if (!(graceLyric instanceof Lyric.Syllable syllable) || !hostStops) {
            return;
        }

        removeLyric(hostIndex);
        closeMelismaAt(new LyricAt<>(gracePosition, syllable));
    }

    /**
     * The run belongs to no line, so that its walks stop at its own ends. Idempotent.
     */
    void endDanglingChains() {
        var first = lyricBearingAtOrAfter(LyricPosition.atOrAfterGap(run, 0));

        // A carrier at the head is sung on a syllable outside the run, so the syllable it belongs to
        // is gone — exactly what deleting that syllable leaves behind. A syllable at the head is
        // left alone: a word or a melisma it starts is the run's own.
        if (first != null && first.lyric() instanceof Lyric.Carrier carrier) {
            if (carrier.kind().joinsWord()) {
                removeWordCarriersFrom(first.position());
            } else {
                removeMelismaCarriersFrom(first.position());
            }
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
     * @return the last element the edit leaves a lyric on: the element at {@code index}, or the
     *     stop of the melisma the edit starts or extends; {@code null} when the edit is refused,
     *     with nothing written
     * @effects a {@link LyricEdit.Write} of a lyric: the element holds it. Over a melisma carrier,
     *     the melisma ends on the lyric before the element, and the carriers after the element are
     *     removed. A syllable that ends its word removes the word carriers after it, and one that
     *     continues its word gives them its kind.
     * @effects a {@link LyricEdit.Write} of an erase: a melisma before the element ends on the
     *     lyric before it. An erased word carrier or last syllable ends the word on the syllable
     *     before it, an erased middle syllable leaves the word's carrier in its place, an erased
     *     first syllable removes the word carriers after it, and an erased melisma syllable removes
     *     its carriers. Erasing a paired grace note's syllable removes the carrier on its host. An
     *     erase on an empty element after a syllable that continues its word carries the word over
     *     it to its next syllable, or ends the word on that syllable when no syllable follows.
     * @effects a {@link LyricEdit.RunMelismaOn}: the element holds the text as a syllable that
     *     starts a melisma, which stops on the next note that can take a syllable, or on the host
     *     of a paired grace note. The edit is refused when the end of the song or a repeat comes
     *     first, or when that note holds a syllable.
     * @effects a {@link LyricEdit.ExtendMelismaBack}: the syllable before the element, or the
     *     syllable of the word whose carrier is before it, ends its word and starts the melisma; a
     *     melisma carrier before the element continues its melisma. The melisma stops on the
     *     element, or on its host when the element is a paired grace note, and the carriers after
     *     that note are removed. The edit is refused when the start of the song or a repeat comes
     *     before any lyric.
     * @effects a {@link LyricEdit.ContinueWord}: an empty element after a syllable that continues
     *     its word holds that word's carrier, and an element that holds a word carrier stays as it
     *     is. The edit is refused when the element holds another lyric, or when no word runs onto
     *     it.
     * @effects an edit that leaves the lyric as it was records no change.
     */
    public @Nullable LyricPosition<R> commit(int index, LyricEdit edit) {
        var position = at(index);

        return switch (edit) {
            case LyricEdit.Write(var lyricWrite) -> {
                write(index, lyricWrite);
                adjustNeighborsForLyricDeletion(index);
                yield position;
            }
            case LyricEdit.RunMelismaOn(var text) -> runMelismaOn(position, text);
            case LyricEdit.ExtendMelismaBack() -> extendMelismaBack(position);
            case LyricEdit.ContinueWord() -> continueWordOnto(position) ? position : null;
        };
    }

    private @Nullable LyricPosition<R> runMelismaOn(LyricPosition<R> position, SyllableText text) {
        var stretch = forwardStretch(position);

        if (stretch == null || lyricAt(stretch.reached) instanceof Lyric.Syllable) {
            trace("runMelismaOn({}): refused, no note to carry the melisma", position.index());
            return null;
        }

        write(position.index(), new LyricWrite.Store(new Lyric.Syllable(text, SyllableEnd.MELISMA)));
        markMelismaCarrierRun(stretch);
        return stretch.next;
    }

    private @Nullable LyricPosition<R> extendMelismaBack(LyricPosition<R> position) {
        var stretch = backwardStretch(position);

        if (stretch == null) {
            trace("extendMelismaBack({}): refused, no lyric before it", position.index());
            return null;
        }

        buildBackwardChain(stretch);
        return stretch.current;
    }

    /**
     * @return whether the element at {@code current} holds the carrier of the word that runs onto
     *     it; {@code false}, with nothing written, when it holds another lyric or no word runs onto it
     */
    private boolean continueWordOnto(LyricPosition<R> current) {
        var lyric = lyricAt(current);

        if (isWordCarrier(lyric)) {
            return true;
        }

        var wordBefore = wordRunningInto(current);

        if (lyric != null || wordBefore == null) {
            return false;
        }

        trace("continueWordOnto({}): carrier of the word from {}", current.index(), wordBefore.position().index());
        replaceLyric(current, new Lyric.Carrier(wordBefore.kind()));
        return true;
    }

    private void closeMelismaBefore(int index) {
        var back = previousLyricBearing(index);

        if (back != null && back.lyric().sustainsMelisma()) {
            trace("closeMelismaBefore: {} closes the melisma", back.position().index());
            closeMelismaAt(back);
        }
    }

    private void clearForwardCarriers(int index) {
        removeMelismaCarriersFrom(at(index).nextInChain());
    }

    /**
     * A word carrier before {@code current} extends the melisma from the syllable of its word.
     *
     * @return {@code null} when the start of the song or a repeat comes before any lyric
     */
    private @Nullable BackwardStretch<R> backwardStretch(LyricPosition<R> current) {
        var back = lyricBearingAtOrBefore(current.previous());

        if (back == null) {
            return null;
        }

        if (isWordCarrier(back.lyric())) {
            var opener = wordRunningInto(back.position());

            if (opener == null) {
                return null;
            }

            back = new LyricAt<>(opener.position(), opener.syllable().lyric());
        }

        return new BackwardStretch<>(back, current.melismaStop());
    }

    /**
     * A melisma extended back from an element to the nearest lyric before it.
     *
     * @param <R> the kind of run the stretch lives on
     */
    private static final class BackwardStretch<R extends LyricRun<R>> {

        private final LyricAt<R, Lyric> back;

        private final LyricPosition<R> current;

        private BackwardStretch(LyricAt<R, Lyric> back, LyricPosition<R> current) {
            this.back = back;
            this.current = current;
        }
    }

    private void buildBackwardChain(BackwardStretch<R> stretch) {
        var back = stretch.back;
        var backPosition = back.position();
        var current = stretch.current;

        trace("extendChainBackward: chain root {} ({}), carrier at {}",
            backPosition.index(), back.lyric(), current.index());

        switch (back.lyric()) {
            case Lyric.Carrier carrier when carrier.kind() == Lyric.Carrier.Kind.MELISMA_END ->
                replaceLyric(backPosition, carrier.withKind(Lyric.Carrier.Kind.MELISMA));
            case Lyric.Carrier _ -> {
            }
            case Lyric.Syllable syllable -> replaceLyric(backPosition, syllable.withEnd(SyllableEnd.MELISMA));
        }

        forEachBetween(backPosition, current, position ->
            replaceLyric(position, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA)));

        // A carrier after the current element carried a melisma or a word over it, and that melisma
        // now stops here and that word now ends at the melisma's syllable, so the carrier belongs to
        // a chain that no longer reaches it.
        var after = current.nextInChain();
        removeMelismaCarriersFrom(after);
        removeWordCarriersFrom(after);
        replaceLyric(current, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END));
    }

    /**
     * @return {@code null} when the end of the song or a repeat comes before any element that can
     *     bear a syllable
     */
    private @Nullable ForwardStretch<R> forwardStretch(LyricPosition<R> current) {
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
    private static final class ForwardStretch<R extends LyricRun<R>> {

        private final LyricPosition<R> current;

        private final LyricPosition<R> reached;

        private final LyricPosition<R> next;

        private ForwardStretch(LyricPosition<R> current, LyricPosition<R> reached, LyricPosition<R> next) {
            this.current = current;
            this.reached = reached;
            this.next = next;
        }
    }

    /**
     * Writes nothing on the stretch's current element.
     */
    private void markMelismaCarrierRun(ForwardStretch<R> stretch) {
        var next = stretch.next;

        // Elements skipped between here and the carrier — such as a paired grace note that the
        // melisma runs past to its host — now sit inside the chain rather than ending it.
        forEachBetween(stretch.current, next, position -> {
            if (lyricAt(position) != null || position.canBearSyllable()) {
                replaceLyric(position, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA));
            }
        });

        replaceLyric(next, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END));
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
                case Lyric.Carrier carrier -> description.append("~/").append(carrier.kind());
            }
        }

        return description.toString();
    }

    private static boolean isWordCarrier(@Nullable Lyric lyric) {
        return lyric instanceof Lyric.Carrier carrier && carrier.kind().joinsWord();
    }

    private static boolean isMelismaCarrier(@Nullable Lyric lyric) {
        return lyric instanceof Lyric.Carrier carrier && carrier.kind().isMelisma();
    }

    private LyricPosition<R> at(int index) {
        return LyricPosition.at(run, index);
    }

    private @Nullable Lyric lyricAt(LyricPosition<R> position) {
        return position.lyric(script);
    }

    private void replaceLyric(LyricPosition<R> position, Lyric lyric) {
        position.write(script, new LyricWrite.Store(lyric));
    }

    private void eraseLyric(LyricPosition<R> position) {
        position.write(script, new LyricWrite.Erase());
    }

    private static @Nullable Integer indexOf(@Nullable LyricAt<?, ?> found) {
        return found == null ? null : found.position().index();
    }

    /**
     * These calls run several times per keystroke, so the debug level alone would flood the log.
     */
    private static void trace(String format, @Nullable Object... args) {
        if (LogUtils.isTracingLyrics(LOG)) {
            LOG.debug(format, args);
        }
    }
}
