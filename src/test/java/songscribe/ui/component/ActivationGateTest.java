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

package songscribe.ui.component;

import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.JRootPane;

import net.engio.mbassy.listener.Handler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.ApplicationDidEnterBackgroundNotification;
import songscribe.message.notification.MouseInputDidBecomeAvailableNotification;
import songscribe.message.notification.MouseInputDidBecomeAvailableNotification.Cause;

import static org.assertj.core.api.Assertions.assertThat;

class ActivationGateTest extends UnitTest {

    private enum Step {
        BACKGROUND,
        ARM,
        DISARM,
        PRESS
    }

    private sealed interface Posted {

        record EnteredBackground() implements Posted {
        }

        record MouseInputAvailable(Cause cause) implements Posted {
        }
    }

    private static final class Recorder {

        private final List<Posted> posted = new ArrayList<>();

        @Handler
        public void applicationDidEnterBackground(ApplicationDidEnterBackgroundNotification message) {
            posted.add(ENTERED);
        }

        @Handler
        public void mouseInputDidBecomeAvailable(MouseInputDidBecomeAvailableNotification message) {
            posted.add(new Posted.MouseInputAvailable(message.getCause()));
        }
    }

    /**
     * @param description the row's condition and promised outcome
     * @param steps       what happens to a new gate, in order
     * @param takesPress  whether the glass pane takes presses afterwards
     * @param posted      the notifications that the steps post, in order
     */
    private record Case(String description, List<Step> steps, boolean takesPress, List<Posted> posted) {
        @Override
        public String toString() {
            return description;
        }
    }

    private static final Posted ENTERED = new Posted.EnteredBackground();
    private static final Posted AVAILABLE_AFTER_OVERLAY = new Posted.MouseInputAvailable(Cause.OVERLAY_CLOSED);
    private static final Posted AVAILABLE_AFTER_RETURN = new Posted.MouseInputAvailable(Cause.APPLICATION_RETURNED);

    static Stream<Case> cases() {
        return Stream.of(
            new Case("a new gate takes no press and posts nothing", List.of(), false, List.of()),
            new Case(
                "in the background, the gate takes presses and posts that the application is there",
                List.of(Step.BACKGROUND), true, List.of(ENTERED)),
            new Case(
                "armed for an overlay, the gate takes presses and posts nothing",
                List.of(Step.ARM), true, List.of()),
            new Case(
                "disarmed again, the gate takes no press and posts that mouse input is available",
                List.of(Step.ARM, Step.DISARM), false, List.of(AVAILABLE_AFTER_OVERLAY)),
            new Case(
                "a press after disarming posts nothing more",
                List.of(Step.ARM, Step.DISARM, Step.PRESS), false, List.of(AVAILABLE_AFTER_OVERLAY)),
            new Case(
                "armed and disarmed in the background, the gate still takes presses and posts nothing more",
                List.of(Step.BACKGROUND, Step.ARM, Step.DISARM), true, List.of(ENTERED)),
            new Case(
                "a press in the background posts that mouse input is available, and the gate takes no more presses",
                List.of(Step.BACKGROUND, Step.PRESS), false, List.of(ENTERED, AVAILABLE_AFTER_RETURN)),
            new Case(
                "a press while armed posts nothing, and the gate still takes presses",
                List.of(Step.ARM, Step.PRESS), true, List.of()),
            new Case(
                "a press while armed in the background does not post that mouse input is available",
                List.of(Step.BACKGROUND, Step.ARM, Step.PRESS), true, List.of(ENTERED)),
            new Case(
                "disarmed after a press ended the background state, the gate takes no press and posts that mouse input"
                    + " is available",
                List.of(Step.ARM, Step.BACKGROUND, Step.PRESS, Step.DISARM), false,
                List.of(ENTERED, AVAILABLE_AFTER_OVERLAY)),
            new Case(
                "a press after disarming in the background posts that mouse input is available",
                List.of(Step.BACKGROUND, Step.ARM, Step.DISARM, Step.PRESS), false,
                List.of(ENTERED, AVAILABLE_AFTER_RETURN))
        );
    }

    /** No press reaches a pane that no root pane holds. */
    static Stream<Case> casesBeforeInstall() {
        return cases().filter(testCase -> !testCase.steps().contains(Step.PRESS));
    }

    private final Recorder recorder = new Recorder();
    private MessageSubscription subscription;

    @BeforeEach
    void subscribe() {
        recorder.posted.clear();
        subscription = new MessageSubscription(messageCenter, recorder);
    }

    @AfterEach
    void unsubscribe() {
        subscription.dispose();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void testInstalledGateTakesPressesWhileInTheBackgroundOrArmed(Case testCase) {
        var gate = new ActivationGate(messageCenter);
        var rootPane = new JRootPane();
        gate.install(rootPane);

        testCase.steps().forEach(step -> apply(gate, rootPane, step));

        assertOutcome(testCase, rootPane);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casesBeforeInstall")
    void testInstallShowsWhatHappenedBeforeIt(Case testCase) {
        var gate = new ActivationGate(messageCenter);
        var rootPane = new JRootPane();

        testCase.steps().forEach(step -> apply(gate, rootPane, step));
        gate.install(rootPane);

        assertOutcome(testCase, rootPane);
    }

    private void assertOutcome(Case testCase, JRootPane rootPane) {
        assertThat(rootPane.getGlassPane().isVisible())
            .as("the pane takes presses")
            .isEqualTo(testCase.takesPress());
        assertThat(recorder.posted).containsExactlyElementsOf(testCase.posted());
    }

    private static void apply(ActivationGate gate, JRootPane rootPane, Step step) {
        switch (step) {
            case BACKGROUND -> gate.appMovedToBackground();
            case ARM -> gate.armForOverlay();
            case DISARM -> gate.disarmForOverlay();
            case PRESS -> {
                var target = rootPane.getGlassPane();
                target.dispatchEvent(
                    new MouseEvent(target, MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, 1, false, MouseEvent.BUTTON1));
            }
        }
    }
}
