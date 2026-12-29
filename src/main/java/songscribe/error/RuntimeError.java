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

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Raises fatal errors: logs each one, then runs the reaction of the process.
 *
 * <p>Call each factory as {@code throw RuntimeError.exit(...)}, so that the compiler and NullAway
 * see the code after it as unreachable. A log message goes to the log alone. The user reads a
 * {@link UserMessage}: a fixed one where the factory takes none.
 *
 * <p>Do not raise off the event thread while holding a lock that the event thread can wait for,
 * because the reaction can wait for the event thread.
 *
 * <p>A fatal error asks the user nothing about unsaved changes, and runs no task of the quit
 * sequence but the ones that run at every exit.
 *
 * <p>Until {@link #setReaction} is called, a fatal error terminates the process with
 * {@link #EXIT_STATUS} and shows nothing.
 */
public final class RuntimeError {

    private static final Logger LOG = LoggerFactory.getLogger(RuntimeError.class);

    private static final UserMessage FATAL_USER_MESSAGE =
        new UserMessage("Sorry, but a fatal error has occurred and the application must quit.");
    private static final UserMessage MISSING_RESOURCE_USER_MESSAGE =
        new UserMessage("A required resource is missing. Please reinstall the application.");

    /** The exit status of a process that a fatal error terminates. */
    public static final int EXIT_STATUS = -1;

    private static FatalErrorReaction reaction = FatalErrorReaction.TERMINATE;

    /** The reaction holds for every later fatal error of the process. */
    public static void setReaction(FatalErrorReaction newReaction) {
        reaction = newReaction;
    }

    public static RuntimeException exit(String logMessage) {
        return logAndExit(logMessage, FATAL_USER_MESSAGE, null);
    }

    public static RuntimeException exit(String logMessage, Throwable cause) {
        return logAndExit(logMessage, FATAL_USER_MESSAGE, cause);
    }

    public static RuntimeException exit(String logMessage, UserMessage userMessage) {
        return logAndExit(logMessage, userMessage, null);
    }

    public static RuntimeException exit(String logMessage, Throwable cause, UserMessage userMessage) {
        return logAndExit(logMessage, userMessage, cause);
    }

    public static RuntimeException missingResource(String logMessage) {
        return logAndExit(logMessage, MISSING_RESOURCE_USER_MESSAGE, null);
    }

    public static RuntimeException missingResource(String logMessage, Throwable cause) {
        return logAndExit(logMessage, MISSING_RESOURCE_USER_MESSAGE, cause);
    }

    /** @param cause {@code null} when the caller has no exception to attribute the exit to */
    private static RuntimeException logAndExit(
        String logMessage,
        UserMessage userMessage,
        @Nullable Throwable cause
    ) {
        LOG.error(logMessage, cause);
        throw reaction.react(userMessage);
    }

    private RuntimeError() {}
}
