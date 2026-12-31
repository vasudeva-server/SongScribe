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
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.LyricPosition.Direction;
import songscribe.dom.StaffElementRun.ElementRange;

/**
 * The rules of the places at which a line of the lyric text begins, and of the barlines in front of
 * them. {@link StaffElementRun} defines the musical start and the lyric start of such a line. The rules
 * judge the whole song and not one line of it, because the opening of the song and the start of a word
 * can depend on another line.
 *
 * <p>These hold when a load settles and when an edit's modification bracket closes. They do not hold
 * between the mutations of an edit.
 *
 * @invariant the opening of the song, its first note, grace note or rest, always is a musical start,
 *     also when the song has no lyrics. The song never adds a barline for it, and no barline behind it
 *     is protected
 * @invariant every other musical start is the first element on its {@link Line}, or stands behind a bar
 *     ({@link StaffElementRun#isBehindBar}). The song adds a {@link ElementType#SINGLE_BARLINE} where
 *     the bar is missing
 * @invariant a rest that is not the opening of the song is a musical start only while its lyric start is
 *     on the same {@link Line}, and nothing but rests and at most one breath mark stand between the two
 * @invariant a rest that a word or a melisma passes through or ends on is no musical start, and does not
 *     stand between a musical start and its lyric start
 * @invariant the lyric start of a line that is not the first holds no lyric, or it holds a syllable that
 *     begins a word in at least one script, and no carrier and no later syllable of a word in any script
 * @invariant no musical start but the opening of the song stands inside a beam, a tuplet or a glissando.
 *     A load drops a line start that its file states where a barline would break a span or a glissando,
 *     and keeps the music
 * @invariant when an edit puts elements directly in front of a musical start, so that it stands neither
 *     first on its {@link Line} nor behind a bar, the line begins at the first of them, behind the last
 *     bar among them, that can be a musical start: the lyric start that it gives the line holds no lyric
 *     or begins a word, and a barline in front of it breaks no span and no glissando. When there is
 *     none, the line start stays
 * @invariant when an edit deletes the musical start of a line and leaves its lyric start, the line
 *     begins at the first element that is left of its opening. When an edit puts a bar, a key change or
 *     a second breath mark between the two, or gives a carrier to the starting rest or to a rest between
 *     the two, the line begins at the first note or rest behind that
 * @invariant a line start that is not the opening of the song is lost when its lyric start is deleted,
 *     becomes a rest or loses its last syllable, and when an edit joins the lyric start to the word or
 *     the melisma before it in any script, also while another script still begins a word there. No other
 *     note takes the line start over
 * @invariant when another element becomes the opening of the song, the one that was the opening keeps
 *     its line start only where it is first on its {@link Line} or behind a bar
 * @invariant a {@link ElementType#SINGLE_BARLINE} without an annotation directly in front of a musical
 *     start goes when the line start is lost or stopped. Every other bar there stays, and so does the
 *     barline of a line start that moves
 */
public final class LineStarts {

    /**
     * What a request to change the line start of an element does.
     */
    public enum Toggle {
        STARTS,

        /** The line that begins before the element begins at the element instead. */
        MOVES,

        STOPS,
        REFUSED
    }

    /**
     * The line starts of a song before an edit, which the settlement of the edit compares with.
     */
    static final class Before {

        /** Nothing stood before, as in a load, so no line start moves and no barline is removed. */
        static final Before NONE = new Before();

        /**
         * The opening of a line of the lyric text.
         *
         * @param lyricStart     {@code null} when it was not on the same {@link Line}
         * @param heldSyllable   whether the lyric start held a syllable
         * @param between        the elements between the musical start and the lyric start
         * @param elementInFront {@code null} when the musical start was the first element on its
         *                       {@link Line}
         */
        private record Opening(
            StaffElement musicalStart,
            @Nullable StaffElement lyricStart,
            boolean heldSyllable,
            List<StaffElement> between,
            @Nullable StaffElement elementInFront
        ) {
        }

        // StaffElement overrides neither equals nor hashCode, so this compares by identity.
        private final Set<StaffElement> elements = new HashSet<>();
        private final List<Opening> openings = new ArrayList<>();

        /** {@code null} when the song held no note and no rest. */
        private @Nullable StaffElement openingOfSong = null;

        private Before() {
        }

        static Before of(Song song) {
            var before = new Before();
            song.getLines().forEach(before::add);

            return before;
        }

        private void add(Line line) {
            StaffElement elementInFront = null;

            for (var index = 0; index < line.elementCount(); index++) {
                var element = line.getElement(index);

                // A grace note that waits for its host is on the line already, but it is the edit that
                // this is the start of that enters it.
                if (line.getSong().isProvisional(element)) {
                    continue;
                }

                if (openingOfSong == null && element instanceof DottableElement) {
                    openingOfSong = element;
                }

                if (line.startsLineAt(index)) {
                    openings.add(openingAt(line, index, elementInFront));
                }

                elements.add(element);
                elementInFront = element;
            }
        }

        private static Opening openingAt(Line line, int index, @Nullable StaffElement elementInFront) {
            var musicalStart = line.getElement(index);
            var lyricStart = line.lyricStartOf(index);

            if (lyricStart != null && line.getSong().isProvisional(line.getElement(lyricStart))) {
                lyricStart = line.firstNoteIndexFrom(lyricStart + 1);
            }

            if (lyricStart == null) {
                return new Opening(musicalStart, null, false, List.of(), elementInFront);
            }

            return new Opening(
                musicalStart, line.getElement(lyricStart), holdsSyllable(line, lyricStart),
                IntStream.range(index + 1, lyricStart).mapToObj(line::getElement).toList(),
                elementInFront);
        }

        private boolean held(StaffElement element) {
            return elements.contains(element);
        }

        private boolean isOpeningOfSong(Opening opening) {
            return opening.musicalStart() == openingOfSong;
        }
    }

    /**
     * A barline that the settlement added or removed.
     *
     * @param place where the barline stands, or stood, in the song as this change left it
     */
    private record BarlineChange(Kind kind, Cursor place, StaffElement barline) {

        enum Kind {
            ADDED,
            REMOVED
        }

        /**
         * @return where the element that stood at {@code other} before this change stands after it
         */
        Cursor shift(Cursor other) {
            if (other.lineIndex() != place.lineIndex()) {
                return other;
            }

            var index = other.index();
            var barlineIndex = place.index();

            return switch (kind) {
                case ADDED -> index >= barlineIndex ? other.next() : other;
                case REMOVED -> index > barlineIndex ? new Cursor(other.lineIndex(), index - 1) : other;
            };
        }

        ChainEdit chainEditAt(Cursor settledPlace) {
            return switch (kind) {
                case ADDED -> ChainEdit.inserted(settledPlace, List.of(barline));
                case REMOVED -> ChainEdit.removed(settledPlace, List.of(barline));
            };
        }
    }

    /**
     * What a settlement changed.
     */
    static final class Settled {

        /** In the order they were made. */
        private final List<BarlineChange> barlineChanges;

        private final boolean lostLineStart;

        private Settled(List<BarlineChange> barlineChanges, boolean lostLineStart) {
            this.barlineChanges = List.copyOf(barlineChanges);
            this.lostLineStart = lostLineStart;
        }

        /**
         * Whether a line start went that the user did not stop. One that moves is not lost, and the
         * opening of the song never is, because the song always has one.
         */
        boolean lostLineStart() {
            return lostLineStart;
        }

        /**
         * @param place in the song before the settlement
         * @return where the element that stood there stands in the settled song
         */
        Cursor settledPlaceOf(Cursor place) {
            return shiftedByChangesFrom(0, place);
        }

        /**
         * One for each barline that was added or removed, in the coordinates of the settled song.
         */
        List<ChainEdit> chainEdits() {
            var edits = new ArrayList<ChainEdit>(barlineChanges.size());

            for (var i = 0; i < barlineChanges.size(); i++) {
                var change = barlineChanges.get(i);
                edits.add(change.chainEditAt(shiftedByChangesFrom(i + 1, change.place())));
            }

            return edits;
        }

        private Cursor shiftedByChangesFrom(int firstChange, Cursor place) {
            var shifted = place;

            for (var change : barlineChanges.subList(firstChange, barlineChanges.size())) {
                shifted = change.shift(shifted);
            }

            return shifted;
        }
    }

    private LineStarts() {
    }

    /**
     * What a request to change the line start of the element does. The song is not changed, and no edit
     * of it is open.
     *
     * @param index the index of an element on {@code line}
     * @return {@link Toggle#REFUSED} for the opening of the song.
     *     <p>{@link Toggle#STOPS} for every other musical start.
     *     <p>{@link Toggle#REFUSED} for every other element between the opening of the song and its lyric
     *     start, the lyric start included.
     *     <p>{@link Toggle#MOVES} for a note, a grace note or a rest between the musical start and the
     *     lyric start of a later line, the lyric start included, and {@link Toggle#STARTS} for a note, a
     *     grace note or a rest anywhere else, when all of these hold:
     *     <ul>
     *       <li>only rests and at most one breath mark stand between the element and the first note or
     *           grace note at or after it, on the same line, and no word and no melisma passes through
     *           or ends on one of these rests, the element itself included;</li>
     *       <li>that note holds a syllable that begins a word in at least one script, and no carrier and
     *           no later syllable of a word in any script. For a line start that moves, it can also hold
     *           no lyric;</li>
     *       <li>the element is first on {@code line}, or stands behind a bar, or can take a barline in
     *           front of it that breaks no span and no glissando;</li>
     *       <li>neither neighbor would leave a stretch of text that is too short: the text from the line
     *           start before to the element, or from the element to the line start after, would hold
     *           exactly one syllable in some script, or none in every script. That text crosses line
     *           breaks and repeats. The line start that moves does not count as a neighbor, and where no
     *           line start stands on a side, that side refuses nothing.</li>
     *     </ul>
     *     <p>{@link Toggle#REFUSED} for every other element
     */
    public static Toggle toggleAt(Line line, int index) {
        var position = LyricPosition.at(line, index);
        var opening = openingOf(line.getSong().getLines());

        if (position.equals(opening)) {
            return Toggle.REFUSED;
        }

        if (line.startsLineAt(index)) {
            return Toggle.STOPS;
        }

        if (opening == null || leadsUpToLyricStart(opening, position)) {
            return Toggle.REFUSED;
        }

        var movedIndex = lineStartLeadingTo(line, index);
        var canStand = movedIndex == null ? canStart(line, index) : canHoldLineStart(line, index);
        var moved = movedIndex == null ? null : line.getElement(movedIndex);

        if (!canStand || Arrays.stream(Direction.values())
                .anyMatch(direction -> leavesShortStretch(position, direction, moved))) {
            return Toggle.REFUSED;
        }

        return movedIndex == null ? Toggle.STARTS : Toggle.MOVES;
    }

    /**
     * @param index not the index of a musical start
     * @return the index of the musical start of the line whose opening holds the element, the lyric start
     *     included; {@code null} when the element is in no opening
     */
    static @Nullable Integer lineStartLeadingTo(StaffElementRun run, int index) {
        var nearest = run.lineStartIndexes().filter(lineStart -> lineStart < index).max();

        if (nearest.isEmpty()) {
            return null;
        }

        var lineStart = nearest.getAsInt();
        var lyricStart = run.lyricStartOf(lineStart);

        return lyricStart != null && lyricStart >= index ? lineStart : null;
    }

    /**
     * Whether {@code position} stands between the opening of the song and its lyric start, which can be
     * on a later line, the lyric start included.
     */
    private static boolean leadsUpToLyricStart(LyricPosition<Line> opening, LyricPosition<Line> position) {
        for (@Nullable LyricPosition<Line> passed = opening; passed != null; passed = passed.next()) {
            if (passed.equals(position)) {
                return true;
            }

            if (passed.element() instanceof NoteElement) {
                return false;
            }
        }

        return false;
    }

    /**
     * @param end after {@code start}; not a part of the stretch
     */
    private record Stretch(LyricPosition<Line> start, LyricPosition<Line> end) {

        static Stretch between(LyricPosition<Line> position, LyricPosition<Line> neighbor, Direction direction) {
            return switch (direction) {
                case FORWARD -> new Stretch(position, neighbor);
                case BACKWARD -> new Stretch(neighbor, position);
            };
        }

        boolean isTooShort() {
            var syllableCounts = new EnumMap<Script, Integer>(Script.class);

            for (@Nullable LyricPosition<Line> position = start;
                    position != null && !position.equals(end);
                    position = position.step(Direction.FORWARD, AtRepeat.CROSS)) {

                for (var script : Script.values()) {
                    if (position.lyric(script) instanceof Lyric.Syllable) {
                        syllableCounts.merge(script, 1, Integer::sum);
                    }
                }
            }

            return syllableCounts.isEmpty() || syllableCounts.containsValue(1);
        }
    }

    /**
     * @param moved the musical start that is no neighbor, because it goes; {@code null} when none goes
     */
    private static boolean leavesShortStretch(
        LyricPosition<Line> position, Direction direction, @Nullable StaffElement moved) {

        var neighbor = nearestLineStart(position, direction, moved);

        return neighbor != null && Stretch.between(position, neighbor, direction).isTooShort();
    }

    private static @Nullable LyricPosition<Line> nearestLineStart(
        LyricPosition<Line> from, Direction direction, @Nullable StaffElement ignored) {

        var position = from.step(direction, AtRepeat.CROSS);

        while (position != null
                && (position.element() == ignored || !position.run().startsLineAt(position.index()))) {
            position = position.step(direction, AtRepeat.CROSS);
        }

        return position;
    }

    /**
     * Whether a line that begins at the element begins a word.
     */
    private static boolean canStart(LyricRun<?> run, int index) {
        var lyricStart = lyricStartReachedFrom(run, index);

        return lyricStart != null && run.holdsWordStart(lyricStart) && hasOrCanTakeBar(run, index);
    }

    /**
     * Whether the element can be the musical start of a line that is not the first. It asks less than
     * {@link #canStart}, because a line start can stand in front of a note that has no lyric yet.
     */
    private static boolean canHoldLineStart(LyricRun<?> run, int index) {
        var lyricStart = lyricStartReachedFrom(run, index);

        return lyricStart != null
            && (!holdsLyric(run, lyricStart) || run.holdsWordStart(lyricStart))
            && hasOrCanTakeBar(run, index);
    }

    /**
     * @return the index of the first note or grace note at or after {@code index}; {@code null} when the
     *     element is not a note, a grace note or a rest, when no note follows it on the run, when more
     *     than rests and one breath mark stand between the two, and when one of these rests, the element
     *     itself included, holds a carrier
     */
    private static @Nullable Integer lyricStartReachedFrom(StaffElementRun run, int index) {
        var lyricStart = run.firstNoteIndexFrom(index);

        if (lyricStart == null || !(run.getElement(index) instanceof DottableElement)) {
            return null;
        }

        var breathMarkCount = 0;

        for (var passed = index; passed < lyricStart; passed++) {
            if (run.isBreathMarkAt(passed)) {
                breathMarkCount++;
            } else if (!run.getElement(passed).getType().isRest() || holdsLyric(run, passed)) {
                return null;
            }
        }

        return breathMarkCount <= 1 ? lyricStart : null;
    }

    /**
     * Whether a line start at {@code index} is first on the run, or stands behind a bar, or can get a
     * barline that breaks nothing.
     */
    private static boolean hasOrCanTakeBar(StaffElementRun run, int index) {
        return isFirstOrBehindBar(run, index) || !run.breaksSpanWithBarlineAt(index);
    }

    private static boolean isFirstOrBehindBar(StaffElementRun run, int index) {
        return index == 0 || run.isBehindBar(index);
    }

    private static boolean holdsLyric(StaffElementRun run, int index) {
        return Arrays.stream(Script.values()).anyMatch(script -> run.lyricAt(index, script) != null);
    }

    private static boolean holdsSyllable(StaffElementRun run, int index) {
        return Arrays.stream(Script.values())
            .anyMatch(script -> run.lyricAt(index, script) instanceof Lyric.Syllable);
    }

    /**
     * @param runs every line of the song, in song order
     * @return {@code null} when the song has no note and no rest
     */
    private static <R extends LyricRun<R>> @Nullable LyricPosition<R> openingOf(List<R> runs) {
        for (var run : runs) {
            for (var index = 0; index < run.elementCount(); index++) {
                if (run.getElement(index) instanceof DottableElement) {
                    return LyricPosition.at(run, index);
                }
            }
        }

        return null;
    }

    /**
     * Starts one line of the lyric text on each {@link Line}, for a song whose file does not state its
     * line starts: at the first note that can start one, or, when only rests and at most one breath mark
     * stand between that note and the start of the {@link Line}, or the bar that opens it, at the first
     * of those rests, unless a word or a melisma passes through or ends on one of them. The {@link Line}
     * that holds the opening of the song gets none, because the song always has that line start, and
     * neither does one that comes before the lyric start of the opening or holds it, because its text
     * belongs to the first line of the lyrics.
     *
     * <p>The opening of the song is not marked and the barlines are not added yet: {@link #settle} must
     * follow.
     *
     * @param song in a load, with every lyric and every span in place
     */
    static void markDefaults(Song song) {
        var isPastOpening = false;

        for (var line : song.getLines()) {
            if (isPastOpening) {
                markDefault(line);
            } else {
                isPastOpening = line.firstNoteIndexFrom(0) != null;
            }
        }
    }

    private static void markDefault(Line line) {
        for (var index = 0; index < line.elementCount(); index++) {
            if (line.getElement(index) instanceof NoteElement && canStart(line, index)) {
                writeLinePlace(line, defaultMusicalStart(line, index), LinePlace.LINE_START);
                return;
            }
        }
    }

    private static int defaultMusicalStart(Line line, int noteIndex) {
        for (var index = 0; index < noteIndex; index++) {
            if (line.getElement(index) instanceof DottableElement) {
                var lyricStart = lyricStartReachedFrom(line, index);

                return lyricStart != null && lyricStart == noteIndex ? index : noteIndex;
            }
        }

        return noteIndex;
    }

    private static void writeLinePlace(LyricRun<?> run, int index, LinePlace place) {
        if (run.getElement(index) instanceof DottableElement element) {
            run.writeLinePlace(element, place);
        }
    }

    /**
     * Makes the invariants of this class hold. Nothing is reported.
     *
     * <p>Must run exactly one time for an edit, because a second settlement compares a settled song
     * with {@code before} and does not know what the first one changed.
     *
     * @param runs       every line of the song, in song order; on a song, in a load or in an open
     *                   modification bracket
     * @param before     the line starts when the edit began
     * @param successors what the edit put in the place of what
     */
    static <R extends LyricRun<R> & EditableRun> Settled settle(
        List<R> runs, Before before, ElementSuccessors successors) {

        return new Settlement<>(runs, before, successors).run();
    }

    private static final class Settlement<R extends LyricRun<R> & EditableRun> {

        private final List<R> runs;
        private final Before before;
        private final ElementSuccessors successors;

        /** The musical starts that the settled song has. */
        private final Set<StaffElement> lineStarts = new HashSet<>();

        /** The openings before the edit whose line start is lost or stopped. */
        private final List<Before.Opening> goneOpenings = new ArrayList<>();

        private final List<BarlineChange> barlineChanges = new ArrayList<>();
        private boolean lostLineStart = false;

        Settlement(List<R> runs, Before before, ElementSuccessors successors) {
            this.runs = runs;
            this.before = before;
            this.successors = successors;
        }

        Settled run() {
            before.openings.forEach(this::settleOpening);
            runs.forEach(this::keepOtherLineStarts);

            var opening = openingOf(runs);

            if (opening != null) {
                lineStarts.add(opening.element());
            }

            runs.forEach(this::writeLineStarts);

            // Judged with every line start in its final place.
            goneOpenings.forEach(gone -> removeBarline(gone, opening));
            addBarlines();

            return new Settled(barlineChanges, lostLineStart);
        }

        private void settleOpening(Before.Opening was) {
            var musicalStart = positionAfterEdit(was.musicalStart());
            var isStopped = musicalStart != null
                && musicalStart.element() instanceof DottableElement
                && !musicalStart.run().startsLineAt(musicalStart.index());

            if (before.isOpeningOfSong(was)) {
                if (musicalStart != null && !isStopped && canStayBehindNewOpening(musicalStart)) {
                    lineStarts.add(musicalStart.element());
                }

                return;
            }

            var newStart = isStopped ? null : newMusicalStart(was, musicalStart);

            if (newStart != null) {
                lineStarts.add(newStart);
                return;
            }

            goneOpenings.add(was);
            lostLineStart |= !isStopped;
        }

        private boolean canStayBehindNewOpening(LyricPosition<R> musicalStart) {
            var run = musicalStart.run();
            var index = musicalStart.index();

            return isFirstOrBehindBar(run, index) && canHoldLineStart(run, index);
        }

        /**
         * @param musicalStart where the musical start stands after the edit; {@code null} when it is gone
         * @return {@code null} when the line start is lost
         */
        private @Nullable StaffElement newMusicalStart(
            Before.Opening was, @Nullable LyricPosition<R> musicalStart) {

            var lyricStart = lyricStartAfterEdit(was);

            if (lyricStart == null || !keepsLineStart(was, lyricStart)) {
                return null;
            }

            var run = lyricStart.run();
            var lyricStartIndex = lyricStart.index();

            for (var index = firstCandidate(was, musicalStart, lyricStart); index <= lyricStartIndex; index++) {
                if (canHoldLineStart(run, index)) {
                    return run.getElement(index);
                }
            }

            return null;
        }

        /**
         * Whether the edit left the lyric start in its state: it begins a word, or it holds no lyric and
         * held none.
         */
        private boolean keepsLineStart(Before.Opening was, LyricPosition<R> lyricStart) {
            var run = lyricStart.run();
            var index = lyricStart.index();

            return holdsLyric(run, index) ? run.holdsWordStart(index) : !was.heldSyllable();
        }

        /**
         * @return {@code null} when the lyric start is deleted or no note; the grace note, when the edit
         *     made it the host of one, because the lyric of the pair is on the grace note
         */
        private @Nullable LyricPosition<R> lyricStartAfterEdit(Before.Opening was) {
            var lyricStart = was.lyricStart();
            var position = lyricStart == null ? null : positionAfterEdit(lyricStart);

            if (position == null || !(position.element() instanceof NoteElement)) {
                return null;
            }

            var run = position.run();
            var index = position.index();

            return run.isPairedGraceNoteTarget(index) ? LyricPosition.at(run, index - 1) : position;
        }

        /**
         * @return the index, on the run of {@code lyricStart}, of the first element that the line can
         *     begin at
         */
        private int firstCandidate(
            Before.Opening was, @Nullable LyricPosition<R> musicalStart, LyricPosition<R> lyricStart) {

            var run = lyricStart.run();
            var lyricStartIndex = lyricStart.index();

            if (musicalStart == null
                    || musicalStart.run() != run
                    || !(musicalStart.element() instanceof DottableElement)) {
                return firstOfOpening(was, run, lyricStartIndex);
            }

            var musicalStartIndex = musicalStart.index();

            return lyricStartReachedFrom(run, musicalStartIndex) != null
                ? firstOfOpening(was, run, musicalStartIndex)
                : indexBehindEntryIn(run, musicalStartIndex, lyricStartIndex);
        }

        /**
         * The first element of the stretch in front of {@code index} that the edit put there or that is
         * left of the opening, up to the nearest bar.
         */
        private int firstOfOpening(Before.Opening was, R run, int index) {
            var first = index;

            while (!isFirstOrBehindBar(run, first) && isInOrNewTo(was, run.getElement(first - 1))) {
                first--;
            }

            return first;
        }

        private boolean isInOrNewTo(Before.Opening was, StaffElement element) {
            return !before.held(element) || was.between().contains(element);
        }

        /**
         * Asked of an opening whose musical start no longer reaches a note.
         *
         * @return the index behind the last bar, key change or rest with a carrier between the two, or,
         *     when there is none, behind the last breath mark that the edit entered there; behind the
         *     musical start when there is no such breath mark either
         */
        private int indexBehindEntryIn(R run, int musicalStartIndex, int lyricStartIndex) {
            var lastBreathMark = musicalStartIndex;

            for (var index = lyricStartIndex - 1; index > musicalStartIndex; index--) {
                var element = run.getElement(index);
                var type = element.getType();

                if (type.isBar() || type.isKeyChange() || holdsLyric(run, index)) {
                    return index + 1;
                }

                if (type.isBreathMark() && !before.held(element)) {
                    lastBreathMark = Math.max(lastBreathMark, index);
                }
            }

            return lastBreathMark + 1;
        }

        /**
         * @param element an element that was in the song when the edit began
         * @return where it stands, or what the edit put in its place; {@code null} when it is deleted
         */
        private @Nullable LyricPosition<R> positionAfterEdit(StaffElement element) {
            var latest = successors.latest(element);

            for (var run : runs) {
                if (run.contains(latest)) {
                    return new LyricPosition<>(run, latest);
                }
            }

            return null;
        }

        /**
         * Keeps each line start that no opening before the edit accounts for: one that the user has just
         * set, and one that a file states.
         */
        private void keepOtherLineStarts(R run) {
            run.lineStartIndexes()
                .filter(index -> !isAccountedFor(run.getElement(index)) && canHoldLineStart(run, index))
                .forEach(index -> lineStarts.add(run.getElement(index)));
        }

        private boolean isAccountedFor(StaffElement lineStart) {
            return before.openings.stream()
                .anyMatch(opening -> successors.latest(opening.musicalStart()) == lineStart);
        }

        private void writeLineStarts(R run) {
            for (var index = 0; index < run.elementCount(); index++) {
                var isLineStart = lineStarts.contains(run.getElement(index));

                if (isLineStart != run.startsLineAt(index)) {
                    writeLinePlace(run, index, isLineStart ? LinePlace.LINE_START : LinePlace.IN_LINE);
                }
            }
        }

        /**
         * @param opening the opening of the settled song
         */
        private void removeBarline(Before.Opening gone, @Nullable LyricPosition<R> opening) {
            var elementInFront = gone.elementInFront();
            var position = elementInFront == null ? null : positionAfterEdit(elementInFront);

            if (position == null || beginsLaterLine(lyricStartAfterEdit(gone), opening)) {
                return;
            }

            var run = position.run();
            var index = position.index();

            if (run.isUnannotatedSingleBarlineAt(index) && !run.isFollowedByLineStart(index)) {
                run.deleteRange(run.effectiveRange(ElementRange.single(index)));
                recordChange(
                    BarlineChange.Kind.REMOVED, new Cursor(runs.indexOf(run), index), position.element());
            }
        }

        /**
         * Whether {@code lyricStart} is still the lyric start of a line other than the first, as when a
         * line start moves within its opening.
         */
        private boolean beginsLaterLine(
            @Nullable LyricPosition<R> lyricStart, @Nullable LyricPosition<R> opening) {

            if (lyricStart == null) {
                return false;
            }

            var run = lyricStart.run();
            var index = lyricStart.index();
            var musicalStart = run.startsLineAt(index) ? (Integer) index : lineStartLeadingTo(run, index);

            return musicalStart != null
                && (opening == null || run.getElement(musicalStart) != opening.element());
        }

        private void addBarlines() {
            for (var lineIndex = 0; lineIndex < runs.size(); lineIndex++) {
                var run = runs.get(lineIndex);

                for (var index = run.elementCount() - 1; index > 0; index--) {
                    if (run.owesLineStartBarline(index)) {
                        var barline = ElementType.SINGLE_BARLINE.newInstance();
                        run.insertRun(index, List.of(barline));
                        recordChange(BarlineChange.Kind.ADDED, new Cursor(lineIndex, index), barline);
                    }
                }
            }
        }

        private void recordChange(BarlineChange.Kind kind, Cursor place, StaffElement barline) {
            barlineChanges.add(new BarlineChange(kind, place, barline));
        }
    }
}
