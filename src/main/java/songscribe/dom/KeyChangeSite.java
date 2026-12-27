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

/**
 * A place in a line where a key change is being made, and the key already in effect there.
 */
public sealed interface KeyChangeSite {

    Line line();

    /**
     * The key sounding here as the document now stands, which is the key a change writing the same
     * value would leave unchanged.
     */
    Key keyInEffect();

    /**
     * True when a key is already established at this site itself. A line that inherits its key
     * answers false. The answer changes when a {@link KeyEdit} at this site is applied.
     */
    boolean holdsOwnKey();

    /**
     * @return false for the key already in effect here, which for a line that inherits its key is the
     *     key it inherits; no {@link KeyEdit} may then be made
     */
    default boolean wouldChangeAnything(Key key) {
        return key != keyInEffect();
    }

    /** The start of a line. */
    record LineKey(Line line) implements KeyChangeSite {

        @Override
        public Key keyInEffect() {
            return line.getRunningKey();
        }

        @Override
        public boolean holdsOwnKey() {
            return line.getKey() != null;
        }
    }

    /**
     * @param keyChange is on a line
     */
    record ExistingKeyChange(KeyChangeElement keyChange) implements KeyChangeSite {

        @Override
        public Line line() {
            return keyChange.requireParentLine();
        }

        @Override
        public Key keyInEffect() {
            return keyChange.getKey();
        }

        @Override
        public boolean holdsOwnKey() {
            return true;
        }
    }

    /**
     * @param index an index that {@link Line#canInsertKeyChangeAt} accepts
     */
    record NewPosition(Line line, int index) implements KeyChangeSite {

        @Override
        public Key keyInEffect() {
            return line.keyBefore(index);
        }

        @Override
        public boolean holdsOwnKey() {
            return false;
        }
    }
}
