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

import songscribe.message.mutation.ElementField;

/**
 * One element of a {@link LyricRun}, as a place a walk along the lyrics stands on and steps from,
 * so that a word or a melisma can be followed across a line break into the neighboring run. A
 * position names its element rather than an index, so an insertion or a removal of another element
 * on the run does not move it.
 */
public record LyricPosition<R extends LyricRun<R>>(R run, StaffElement element) {

    public LyricPosition {
        run.indexOf(element);
    }

    public static <R extends LyricRun<R>> LyricPosition<R> at(R run, int index) {
        return new LyricPosition<>(run, run.getElement(index));
    }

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

    public static <R extends LyricRun<R>> @Nullable LyricPosition<R> beforeGap(R run, int gapIndex) {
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

    public @Nullable LyricPosition<R> next() {
        return atOrAfterGap(run, index() + 1);
    }

    public @Nullable LyricPosition<R> previous() {
        return beforeGap(run, index());
    }

    public boolean carriesChain() {
        return element.getType().bearsLyricChain();
    }

    /**
     * {@code null} when the element reached is a repeat, which ends every chain, when this
     * position itself is a repeat, and past the end of the song.
     */
    public @Nullable LyricPosition<R> nextInChain() {
        return inChain(carriesChain() ? next() : null);
    }

    /**
     * {@code null} when the element reached is a repeat, which ends every chain, when this
     * position itself is a repeat, and before the start of the song.
     */
    public @Nullable LyricPosition<R> previousInChain() {
        return inChain(carriesChain() ? previous() : null);
    }

    public boolean canBearSyllable() {
        return run.canBearSyllableAt(index());
    }

    public boolean isPairedGraceNote() {
        return run.isPairedGraceNote(index());
    }

    /**
     * Where a melisma that reaches this position stops: on the host of a paired grace note, because
     * a melisma never ends under a grace note that slides into its host.
     */
    public LyricPosition<R> melismaStop() {
        var hostIndex = index() + 1;

        return isPairedGraceNote() && hostIndex < run.elementCount()
            ? at(run, hostIndex)
            : this;
    }

    /**
     * The first position after this one, on whatever line that is, that
     * {@linkplain #canBearSyllable() can bear a syllable}.
     *
     * @return {@code null} when the steps run out first
     */
    public @Nullable LyricPosition<R> nextSyllableSlot(AtRepeat atRepeat) {
        return syllableSlot(Direction.FORWARD, atRepeat);
    }

    /**
     * The first position before this one, on whatever line that is, that
     * {@linkplain #canBearSyllable() can bear a syllable}.
     *
     * @return {@code null} when the steps run out first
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

    private @Nullable LyricPosition<R> step(Direction direction, AtRepeat atRepeat) {
        return switch (atRepeat) {
            case STOP -> direction == Direction.FORWARD ? nextInChain() : previousInChain();
            case CROSS -> direction == Direction.FORWARD ? next() : previous();
        };
    }

    private static <T extends LyricRun<T>> @Nullable LyricPosition<T> inChain(
            @Nullable LyricPosition<T> position) {
        return position != null && position.carriesChain() ? position : null;
    }

    private enum Direction {
        FORWARD,
        BACKWARD
    }

    public void modifyElement(ElementField field, Runnable mutator) {
        run.modifyElement(index(), field, mutator);
    }
}
