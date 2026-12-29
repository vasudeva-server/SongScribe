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

package songscribe.error;

/** What the process does once a fatal error has been raised through {@link RuntimeError}. */
@FunctionalInterface
public interface FatalErrorReaction {

    /** The exit status of a process that a fatal error terminates. */
    int EXIT_STATUS = -1;

    /** Ends the process with {@link #EXIT_STATUS} and shows nothing. */
    FatalErrorReaction TERMINATE = userMessage -> {
        System.exit(EXIT_STATUS);
        return new AssertionError("System.exit returned");
    };

    /**
     * Runs on the thread that raised the error, and can be called again while an earlier call
     * runs.
     *
     * @return what the raise throws, when the process is not yet ended
     */
    Error react(UserMessage userMessage);
}
