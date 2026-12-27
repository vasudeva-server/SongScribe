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

import java.awt.Component;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import javax.swing.JFrame;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import songscribe.UnitTest;
import songscribe.message.Message;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.ApplicationDidBecomeActiveNotification;
import songscribe.message.notification.ApplicationDidEnterBackgroundNotification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ActivationGateTest extends UnitTest {

    private enum Step {
        BACKGROUND,
        ARM,
        DISARM,
        PRESS
    }

    private static final class Recorder {

        private final List<Class<? extends Message>> posted = new ArrayList<>();

        @Handler
        public void applicationDidEnterBackground(ApplicationDidEnterBackgroundNotification message) {
            posted.add(message.getClass());
        }

        @Handler
        public void applicationDidBecomeActive(ApplicationDidBecomeActiveNotification message) {
            posted.add(message.getClass());
        }
    }

    /**
     * @param description the row's condition and promised outcome
     * @param steps       what happens to a new gate, in order
     * @param takesPress  whether the glass pane takes presses afterwards
     * @param posted      the notifications that the steps post, in order
     */
    private record Case(
        String description, List<Step> steps, boolean takesPress, List<Class<? extends Message>> posted
    ) {
        @Override
        public String toString() {
            return description;
        }
    }

    private static final Class<ApplicationDidEnterBackgroundNotification> ENTERED =
        ApplicationDidEnterBackgroundNotification.class;
    private static final Class<ApplicationDidBecomeActiveNotification> RETURNED =
        ApplicationDidBecomeActiveNotification.class;

    static Stream<Case> cases() {
        return Stream.of(
            new Case("a new gate takes no press and posts nothing", List.of(), false, List.of()),
            new Case(
                "in the background, the gate takes presses",
                List.of(Step.BACKGROUND), true, List.of(ENTERED)),
            new Case("armed for an overlay, the gate takes presses", List.of(Step.ARM), true, List.of()),
            new Case(
                "disarmed again, the gate takes no press",
                List.of(Step.ARM, Step.DISARM), false, List.of()),
            new Case(
                "disarmed in the background, the gate still takes presses",
                List.of(Step.BACKGROUND, Step.ARM, Step.DISARM), true, List.of(ENTERED)),
            new Case(
                "a press in the background posts the return, and the gate takes no more presses",
                List.of(Step.BACKGROUND, Step.PRESS), false, List.of(ENTERED, RETURNED)),
            new Case(
                "a press while armed posts nothing, and the gate still takes presses",
                List.of(Step.ARM, Step.PRESS), true, List.of()),
            new Case(
                "a press while armed in the background posts no return",
                List.of(Step.BACKGROUND, Step.ARM, Step.PRESS), true, List.of(ENTERED)),
            new Case(
                "a move to the background while armed outlasts a press and the disarming",
                List.of(Step.ARM, Step.BACKGROUND, Step.PRESS, Step.DISARM), true, List.of(ENTERED)),
            new Case(
                "a press after disarming in the background posts the return",
                List.of(Step.BACKGROUND, Step.ARM, Step.DISARM, Step.PRESS), false, List.of(ENTERED, RETURNED))
        );
    }

    /** No press reaches a pane that no frame holds. */
    static Stream<Case> casesBeforeInstall() {
        return cases().filter(testCase -> !testCase.steps().contains(Step.PRESS));
    }

    private final Recorder recorder = new Recorder();
    private MessageSubscription subscription;

    @BeforeEach
    void subscribe() {
        recorder.posted.clear();
        subscription = new MessageSubscription(recorder);
    }

    @AfterEach
    void unsubscribe() {
        subscription.dispose();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void testInstalledGateTakesPressesWhileInTheBackgroundOrArmed(Case testCase) {
        var gate = new ActivationGate();
        var pane = install(gate);

        testCase.steps().forEach(step -> apply(gate, pane, step));

        assertThat(pane.isVisible()).as("the pane takes presses").isEqualTo(testCase.takesPress());
        assertThat(recorder.posted).containsExactlyElementsOf(testCase.posted());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casesBeforeInstall")
    void testInstallShowsWhatHappenedBeforeIt(Case testCase) {
        var gate = new ActivationGate();

        testCase.steps().forEach(step -> apply(gate, null, step));
        var pane = install(gate);

        assertThat(pane.isVisible()).as("the pane takes presses").isEqualTo(testCase.takesPress());
        assertThat(recorder.posted).containsExactlyElementsOf(testCase.posted());
    }

    private static Component install(ActivationGate gate) {
        var frame = mock(JFrame.class);
        gate.install(frame);

        var pane = ArgumentCaptor.forClass(Component.class);
        verify(frame).setGlassPane(pane.capture());

        return pane.getValue();
    }

    private static void apply(ActivationGate gate, @Nullable Component pane, Step step) {
        switch (step) {
            case BACKGROUND -> gate.appMovedToBackground();
            case ARM -> gate.armForOverlay();
            case DISARM -> gate.disarmForOverlay();
            case PRESS -> {
                var target = Objects.requireNonNull(pane);
                target.dispatchEvent(
                    new MouseEvent(target, MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, 1, false, MouseEvent.BUTTON1));
            }
        }
    }
}
