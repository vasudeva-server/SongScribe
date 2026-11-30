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

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.message.mutation.ElementField;

/**
 * A run over a bare list of elements that belongs to no {@link Line}, which has no neighbors and
 * records nothing — the form a clipboard {@link songscribe.ui.clipboard.Fragment} takes.
 *
 * <p>The list is used live, not copied: every repair is applied to the caller's elements.
 * Nothing here inserts or removes an element, so the list may be immutable.
 */
public record DetachedRun(List<StaffElement> elements) implements LyricRun<DetachedRun> {

    @Override
    public StaffElement getElement(int index) {
        return elements.get(index);
    }

    @Override
    public int elementCount() {
        return elements.size();
    }

    /**
     * A terminal barline is a line's to maintain.
     */
    @Override
    public int effectiveElementCount() {
        return elements.size();
    }

    @Override
    public boolean isSongStartAt(int index) {
        return false;
    }

    /**
     * Records nothing: there is no modification bracket, and no undo entry could point at these
     * clones.
     */
    @Override
    public void modifyElement(int index, ElementField field, Runnable mutator) {
        mutator.run();
    }

    /**
     * A run that belongs to no line has no neighbors.
     */
    @Override
    public @Nullable DetachedRun previousRun() {
        return null;
    }

    /**
     * A run that belongs to no line has no neighbors.
     */
    @Override
    public @Nullable DetachedRun nextRun() {
        return null;
    }

    /**
     * By identity: {@link StaffElement} does not override {@code equals}.
     */
    @Override
    public int indexOf(StaffElement element) {
        for (var i = 0; i < elements.size(); i++) {
            if (elements.get(i) == element) {
                return i;
            }
        }

        throw new IllegalArgumentException("element is not in this run");
    }

    @Override
    public LyricChain<DetachedRun> lyricChain(Song.Script script) {
        return new LyricChain<>(this, script);
    }
}
