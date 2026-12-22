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

import org.jspecify.annotations.Nullable;

/**
 * One element of a {@link LyricRun}, as a place a walk along the lyrics stands on and steps from,
 * so that a word or a melisma can be followed across a line break into the neighboring run.
 *
 * <p>{@code element} is on {@code run}.
 */
public record LyricPosition<R extends LyricRun<R>>(R run, StaffElement element) {

    public LyricPosition {
        if (!run.contains(element)) {
            throw new IllegalArgumentException("element is not on the run");
        }
    }

    public static <R extends LyricRun<R>> LyricPosition<R> at(R run, int index) {
        return new LyricPosition<>(run, run.getElement(index));
    }

    /**
     * @param gapIndex {@code 0..run.elementCount()}; gap {@code i} is the gap in front of element
     *     {@code i}
     * @return {@code null} when the end of the song comes before any element
     */
    public static <R extends LyricRun<R>> @Nullable LyricPosition<R> atOrAfterGap(R run, int gapIndex) {
        if (gapIndex < run.elementCount()) {
            return at(run, gapIndex);
        }

        for (var following = run.nextRun(); following != null; following = following.nextRun()) {
            if (following.elementCount() > 0) {
                return at(following, 0);
            }
        }

        return null;
    }

    /**
     * @param gapIndex {@code 0..run.elementCount()}; gap {@code i} is the gap in front of element
     *     {@code i}
     * @return {@code null} when the start of the song comes before any element
     */
    static <R extends LyricRun<R>> @Nullable LyricPosition<R> beforeGap(R run, int gapIndex) {
        if (gapIndex > 0) {
            return at(run, gapIndex - 1);
        }

        for (var preceding = run.previousRun(); preceding != null; preceding = preceding.previousRun()) {
            var count = preceding.elementCount();

            if (count > 0) {
                return at(preceding, count - 1);
            }
        }

        return null;
    }

    public int index() {
        return run.indexOf(element);
    }

    /**
     * {@code null} at the end of the song.
     */
    public @Nullable LyricPosition<R> next() {
        return atOrAfterGap(run, index() + 1);
    }

    /**
     * {@code null} at the start of the song.
     */
    @Nullable LyricPosition<R> previous() {
        return beforeGap(run, index());
    }

    boolean carriesChain() {
        return element.getType().bearsLyricChain();
    }

    /**
     * This position is not a repeat.
     *
     * @return {@code null} when the element reached is a repeat, and past the end of the song
     */
    @Nullable LyricPosition<R> nextInChain() {
        return inChain(next());
    }

    /**
     * This position is not a repeat.
     *
     * @return {@code null} when the element reached is a repeat, and before the start of the song
     */
    @Nullable LyricPosition<R> previousInChain() {
        return inChain(previous());
    }

    boolean canBearSyllable() {
        return run.canBearSyllableAt(index());
    }

    boolean isPairedGraceNote() {
        return run.isPairedGraceNote(index());
    }

    LyricPosition<R> melismaStop() {
        return isPairedGraceNote() ? at(run, index() + 1) : this;
    }

    /**
     * @return {@code null} when the end of the song comes first, or, with {@link AtRepeat#STOP},
     *     a repeat
     */
    public @Nullable LyricPosition<R> nextSyllableSlot(AtRepeat atRepeat) {
        return syllableSlot(Direction.FORWARD, atRepeat);
    }

    /**
     * @return {@code null} when the start of the song comes first, or, with {@link AtRepeat#STOP},
     *     a repeat
     */
    public @Nullable LyricPosition<R> previousSyllableSlot(AtRepeat atRepeat) {
        return syllableSlot(Direction.BACKWARD, atRepeat);
    }

    private @Nullable LyricPosition<R> syllableSlot(Direction direction, AtRepeat atRepeat) {
        for (var position = step(direction, atRepeat); position != null;
                position = position.step(direction, atRepeat)) {
            if (position.canBearSyllable()) {
                return position;
            }
        }

        return null;
    }

    @Nullable LyricPosition<R> step(Direction direction, AtRepeat atRepeat) {
        return switch (atRepeat) {
            case STOP -> direction == Direction.FORWARD ? nextInChain() : previousInChain();
            case CROSS -> direction == Direction.FORWARD ? next() : previous();
        };
    }

    /**
     * {@code null} when {@code position} is {@code null} or a repeat.
     */
    static <T extends LyricRun<T>> @Nullable LyricPosition<T> inChain(@Nullable LyricPosition<T> position) {
        return position != null && position.carriesChain() ? position : null;
    }

    enum Direction {
        FORWARD,
        BACKWARD
    }

    @Nullable Lyric lyric(Script script) {
        return run.lyricAt(index(), script);
    }

    void write(Script script, LyricWrite lyricWrite) {
        run.writeLyric(element, script, lyricWrite);
    }
}
