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
package songscribe.io;

/**
 * The name of an element or an attribute of a document. It is a type of its own so that a
 * refusal's message cannot swap the name with the raw text of the value beside it.
 */
public record TagName(String name) {

    public boolean is(String other) {
        return name.equals(other);
    }

    /**
     * The name itself, which is how a refusal's message states it.
     */
    @Override
    public String toString() {
        return name;
    }
}
