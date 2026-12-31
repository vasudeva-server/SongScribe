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

import java.util.LinkedHashSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * A run over a bare list of elements that belongs to no {@link Line}: it has no neighbors and
 * records no edit.
 *
 * <p>The list is used live, not copied: every repair is applied to the caller's elements.
 * Nothing here inserts or removes an element, so the list may be immutable.
 */
record DetachedRun(List<StaffElement> elements) implements LyricRun<DetachedRun> {

    public void endDanglingChains() {
        for (var script : scripts()) {
            lyricChain(script).endDanglingChains();
        }
    }

    public void clearLineStarts() {
        for (var element : elements) {
            if (element instanceof DottableElement dottable) {
                writeLinePlace(dottable, LinePlace.IN_LINE);
            }
        }
    }

    /**
     * Afterwards the last element has no glissando that leads to nothing, so a paste never makes
     * one into the element it lands in front of.
     */
    public void removeGlissandoOutOfEnd() {
        var last = elements.size() - 1;

        if (hasGlissandoWithoutSecondNote(last)) {
            removeSlide(last);
        }
    }

    private List<Script> scripts() {
        var scripts = new LinkedHashSet<Script>();

        for (var element : elements) {
            scripts.addAll(element.getLyrics().keySet());
        }

        return List.copyOf(scripts);
    }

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
     * This run knows no span, so only a glissando counts.
     */
    @Override
    public boolean breaksSpanWithBarlineAt(int index) {
        return hasGlissandoInto(index);
    }

    @Override
    public boolean isReachedByTie(int index) {
        var anchorIndex = lastNonTieSeparatorIndexBefore(index);

        return anchorIndex != null && Tie.holdsFrom(getElement(anchorIndex), getElement(index));
    }

    @Override
    public <E extends StaffElement> void write(E element, ElementWrite<? super E> write) {
        ElementWrite.writeDetached(element, write);
    }

    @Override
    public @Nullable DetachedRun previousRun() {
        return null;
    }

    @Override
    public @Nullable DetachedRun nextRun() {
        return null;
    }

    @Override
    public int indexOf(StaffElement element) {
        var index = positionOf(element);

        if (index < 0) {
            throw new IllegalArgumentException("element is not in this run");
        }

        return index;
    }

    @Override
    public boolean contains(StaffElement element) {
        return positionOf(element) >= 0;
    }

    /**
     * By identity: {@link StaffElement} does not override {@code equals}.
     *
     * @return {@code -1} when {@code element} is not in this run
     */
    private int positionOf(StaffElement element) {
        for (var i = 0; i < elements.size(); i++) {
            if (elements.get(i) == element) {
                return i;
            }
        }

        return -1;
    }

    @Override
    public LyricChain<DetachedRun> lyricChain(Script script) {
        return new LyricChain<>(this, script);
    }
}
