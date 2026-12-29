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

package songscribe.ui.component;

import java.awt.Toolkit;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.error.UserMessage;
import songscribe.ui.LocalizedMessage;

import static org.assertj.core.api.Assertions.assertThat;

class StartupErrorQueueTest extends UnitTest {

    private static final StartupError FATAL = new StartupError.Fatal(new UserMessage("fatal"));
    private static final StartupError FIRST_WARNING = warning(Strings.ALERT_TITLE_SOUND);
    private static final StartupError SECOND_WARNING = warning(Strings.ALERT_TITLE_INITIALIZATION_ERROR);
    private static final StartupError THIRD_WARNING = warning(Strings.ALERT_TITLE_FILE_ERROR);

    private static StartupError warning(Strings.PlainKey titleKey) {
        return new StartupError.Warning(titleKey, LocalizedMessage.of(Strings.ALERT_SOUND_INIT_FAILED));
    }

    @Test
    void testErrorIsHeldUntilRevealAndLaterErrorIsShownAtOnce() throws Exception {
        List<StartupError> shown = new CopyOnWriteArrayList<>();
        var queue = new StartupErrorQueue(shown::add);

        queue.report(FIRST_WARNING);
        finishQueuedEvents();
        assertThat(shown).isEmpty();

        SwingUtilities.invokeAndWait(queue::reveal);
        assertThat(shown).containsExactly(FIRST_WARNING);

        queue.report(SECOND_WARNING);
        finishQueuedEvents();
        assertThat(shown).containsExactly(FIRST_WARNING, SECOND_WARNING);
    }

    @Test
    void testHeldFatalErrorIsShownBeforeHeldWarning() throws Exception {
        List<StartupError> shown = new CopyOnWriteArrayList<>();
        var queue = new StartupErrorQueue(shown::add);

        queue.report(FIRST_WARNING);
        queue.report(FATAL);
        SwingUtilities.invokeAndWait(queue::reveal);

        assertThat(shown).first().isEqualTo(FATAL);
    }

    @Test
    void testErrorReportedWhileAnotherIsShownIsShownOnce() throws Exception {
        var operation = new ReportingOperation();
        var queue = new StartupErrorQueue(operation);
        operation.reportWhileFirstIsShown = () -> queue.report(THIRD_WARNING);

        queue.report(FIRST_WARNING);
        queue.report(SECOND_WARNING);
        SwingUtilities.invokeAndWait(queue::reveal);
        finishQueuedEvents();

        assertThat(operation.shown)
            .containsExactlyInAnyOrder(FIRST_WARNING, SECOND_WARNING, THIRD_WARNING);
    }

    private static void finishQueuedEvents() throws Exception {
        SwingUtilities.invokeAndWait(() -> {});
    }

    /** Runs the event loop while it shows the first error, as a modal alert does. */
    private static final class ReportingOperation implements Consumer<StartupError> {

        private final List<StartupError> shown = new CopyOnWriteArrayList<>();
        private Runnable reportWhileFirstIsShown = () -> {};

        @Override
        public void accept(StartupError error) {
            shown.add(error);

            if (shown.size() == 1) {
                reportWhileFirstIsShown.run();
                var alertLoop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
                SwingUtilities.invokeLater(alertLoop::exit);
                alertLoop.enter();
            }
        }
    }
}
