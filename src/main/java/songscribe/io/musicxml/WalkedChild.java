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
package songscribe.io.musicxml;

import org.audiveris.proxymusic.Barline;
import org.audiveris.proxymusic.Direction;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementInLine;
import songscribe.dom.Line;

/**
 * One child of one measure, with what the walk of the measures built from it.
 */
sealed interface WalkedChild {

    int measureIndex();

    /**
     * @return {@code null} when the child appended no element
     */
    default @Nullable ElementInLine lastElement() {
        return null;
    }

    /**
     * @return the element that an annotation stated before this child binds to; {@code null}
     *     when the child binds none
     */
    default @Nullable ElementInLine annotationHost() {
        return null;
    }

    /**
     * @param lastElement the note's element, or the breath mark appended after it
     */
    record NoteChild(int measureIndex, NoteSite note, ElementInLine lastElement) implements WalkedChild {

        @Override
        public ElementInLine annotationHost() {
            return note.placed();
        }
    }

    record BarlineChild(int measureIndex, Barline barline, Line line, BarlineRole role)
        implements WalkedChild {

        @Override
        public @Nullable ElementInLine lastElement() {
            return role.placed();
        }

        @Override
        public @Nullable ElementInLine annotationHost() {
            return role.annotationHost();
        }

        @Nullable
        ElementInLine endingHost() {
            return role.endingHost();
        }

        BarlineChild withRole(BarlineRole newRole) {
            return new BarlineChild(measureIndex, barline, line, newRole);
        }
    }

    record DirectionChild(int measureIndex, Direction direction, Line line) implements WalkedChild {}

    /**
     * A {@code <direction>} before the first line, where the writer puts the song's own tempo and
     * nothing else.
     */
    record LeadingDirection(int measureIndex, Direction direction) implements WalkedChild {}

    /**
     * A child that no pass after the walk reads but for its measure.
     */
    record OtherChild(int measureIndex) implements WalkedChild {}

    /**
     * What a barline became in its line.
     */
    sealed interface BarlineRole {

        /**
         * @return {@code null} when the barline appended no element
         */
        @Nullable
        ElementInLine placed();

        /**
         * @return the element its {@code <ending>} marker binds to; {@code null} when the marker
         *     binds to the next note
         */
        @Nullable
        ElementInLine endingHost();

        /**
         * @return the element that an annotation stated before the barline binds to; {@code null}
         *     when it binds to a later child
         */
        @Nullable
        ElementInLine annotationHost();

        /**
         * A barline with no element. Its {@code <ending>} marker binds to the next note.
         */
        record Invisible() implements BarlineRole {

            @Override
            public @Nullable ElementInLine placed() {
                return null;
            }

            @Override
            public @Nullable ElementInLine endingHost() {
                return null;
            }

            @Override
            public @Nullable ElementInLine annotationHost() {
                return null;
            }
        }

        record Own(ElementInLine element) implements BarlineRole {

            @Override
            public ElementInLine placed() {
                return element;
            }

            @Override
            public ElementInLine endingHost() {
                return element;
            }

            @Override
            public ElementInLine annotationHost() {
                return element;
            }
        }

        /**
         * The forward half of a repeat whose backward half comes just before it: it appends the
         * element of the two. The annotation slot belongs to the backward half alone, so a
         * direction between the two halves binds past the merged element.
         */
        record ForwardHalf(ElementInLine merged) implements BarlineRole {

            @Override
            public ElementInLine placed() {
                return merged;
            }

            @Override
            public ElementInLine endingHost() {
                return merged;
            }

            @Override
            public @Nullable ElementInLine annotationHost() {
                return null;
            }
        }

        /**
         * The backward half of a merged repeat. It appends nothing; its {@code <ending>} marker
         * and the annotation before it bind to the element of the two, which the ending pass then
         * reads before the forward half's marker.
         */
        record BackwardHalf(ElementInLine merged) implements BarlineRole {

            @Override
            public @Nullable ElementInLine placed() {
                return null;
            }

            @Override
            public ElementInLine endingHost() {
                return merged;
            }

            @Override
            public ElementInLine annotationHost() {
                return merged;
            }
        }
    }
}
