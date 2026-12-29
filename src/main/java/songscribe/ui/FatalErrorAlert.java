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

package songscribe.ui;

import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.SwingUtilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.error.FatalErrorReaction;
import songscribe.error.RuntimeError;
import songscribe.error.UserMessage;

/**
 * The reaction of the application to a fatal error, and to a throwable that no thread catches:
 * one alert, then exit.
 */
public final class FatalErrorAlert implements FatalErrorReaction {

    private static final Logger LOG = LoggerFactory.getLogger(FatalErrorAlert.class);

    private final AtomicBoolean alertShown = new AtomicBoolean(false);

    private FatalErrorAlert() {}

    /** Makes this the reaction of the process and its default uncaught-exception handler. */
    public static void install() {
        RuntimeError.setReaction(new FatalErrorAlert());
        Thread.setDefaultUncaughtExceptionHandler(FatalErrorAlert::handleUncaught);
    }

    @Override
    public Error react(UserMessage userMessage) {
        // The alert runs a nested event loop, in which a further fatal error can be raised.
        if (!alertShown.compareAndSet(false, true)) {
            return new ExitInProgressError();
        }

        try {
            showAlert(userMessage);
        } catch (InterruptedException ignored) {
            // The process exits next, so nothing is left to see the interrupt.
        } catch (Throwable e) {
            // The exit must follow: every later fatal error is discarded from here on.
            LOG.error("Could not show the fatal error alert", e);
        }

        return FatalErrorReaction.TERMINATE.react(userMessage);
    }

    private static void showAlert(UserMessage userMessage)
        throws InterruptedException, InvocationTargetException {
        if (SwingUtilities.isEventDispatchThread()) {
            OptionDialogs.showFatalErrorMessage(userMessage);
        } else {
            SwingUtilities.invokeAndWait(() -> OptionDialogs.showFatalErrorMessage(userMessage));
        }
    }

    private static void handleUncaught(Thread thread, Throwable throwable) {
        // The alert is already showing: the event thread must stay free to process it.
        if (throwable instanceof ExitInProgressError) {
            return;
        }

        try {
            throw RuntimeError.exit("Uncaught exception in thread: " + thread.getName(), throwable);
        } catch (ExitInProgressError ignored) {
            // The error must not escape into the AWT nested event loop, which would end
            // the loop of the alert.
        }
    }

    private static final class ExitInProgressError extends Error {

        private ExitInProgressError() {
            super("exit already in progress", null, true, false);
        }
    }
}
