/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.dom;

import java.util.Objects;

/**
 * An element that takes augmentation dots: a note or a rest.
 */
public abstract sealed class DottableElement extends StaffElement permits NoteElement, RestElement {

    private Dots dots = Dots.NONE;

    protected DottableElement(ElementType type) {
        super(type);
    }

    public static Dots dotsOf(StaffElement source) {
        return source instanceof DottableElement dottable ? dottable.dots() : Dots.NONE;
    }

    public Dots dots() {
        return dots;
    }

    /**
     * Written as given; a boundary converts a raw count through {@link Dots#of(int)} first.
     */
    void setDots(Dots dots) {
        this.dots = dots;
    }

    /**
     * Never absent: every note, grace note and rest has one.
     */
    public NoteValue noteValue() {
        return Objects.requireNonNull(getType().noteValue());
    }

    @Override
    protected void copySubtypeStateFrom(StaffElement source) {
        dots = ((DottableElement) source).dots();
    }

    @Override
    protected void applySubtypeConversionFrom(StaffElement source) {
        dots = dotsOf(source);
    }
}
