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

import songscribe.Strings;
import songscribe.error.RuntimeError;

/**
 * A note, a grace note or a rest: an element with a note value. A note and a rest take augmentation
 * dots. A grace note always answers {@link Dots#NONE}, whatever is written to it.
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

    void setDots(Dots dots) {
        this.dots = dots;
    }

    /** The name in lower case, as {@link ElementType#label()} gives it, after the word for the dots. */
    public String label() {
        var typeLabel = getType().label();

        return switch (dots) {
            case NONE -> typeLabel;
            case ONE -> Strings.get(Strings.LABEL_ELEMENT_DOTTED) + ' ' + typeLabel;
            case TWO -> Strings.get(Strings.LABEL_ELEMENT_DOUBLE_DOTTED) + ' ' + typeLabel;
        };
    }

    public NoteValue noteValue() {
        var noteValue = getType().noteValue();

        if (noteValue == null) {
            throw RuntimeError.exit("a note or a rest has a type with no note value: " + getType());
        }

        return noteValue;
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
