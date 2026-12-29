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

package songscribe.message;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import net.engio.mbassy.listener.Handler;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests derived from the contract in the Javadoc of {@link MessageSubscription}. */
class MessageSubscriptionTest extends UnitTest {

    private static final int MAX_GC_ATTEMPTS = 50;

    /** Posted only by this test, so nothing else that posts on the class's bus reaches the listener. */
    private static final class ProbeMessage extends Message {}

    private static final class RecordingListener {
        private final List<ProbeMessage> received = new ArrayList<>();
        private final MessageSubscription subscription;

        RecordingListener(MessageCenter messageCenter) {
            subscription = new MessageSubscription(messageCenter, this);
        }

        @Handler
        void onProbe(ProbeMessage message) {
            received.add(message);
        }
    }

    @Test
    void testAListenerReceivesMessagesUntilItsSubscriptionIsDisposed() {
        var listener = new RecordingListener(messageCenter);
        var deliveredMessage = new ProbeMessage();

        try {
            messageCenter.post(deliveredMessage);
            assertThat(listener.received).containsExactly(deliveredMessage);
        } finally {
            listener.subscription.dispose();
        }

        messageCenter.post(new ProbeMessage());
        assertThat(listener.received).containsExactly(deliveredMessage);
    }

    /**
     * A process listener keeps receiving messages after its creator drops it.
     *
     * <p>The test depends on the JVM honoring {@code System.gc()}: it collects until a control
     * listener that nothing holds is gone. A failure of the control assertion means either that the
     * collector did not run within {@code MAX_GC_ATTEMPTS} attempts, or that the bus no longer
     * holds subscribers weakly; in both cases the rest of the test proves nothing.
     */
    @Test
    void testAProcessListenerReceivesMessagesAfterItsCreatorDropsIt() {
        var received = new ArrayList<ProbeMessage>();
        messageCenter.addProcessListener(new ProcessListener(received));
        var control = subscribeUnheldListener();

        for (var attempt = 0; attempt < MAX_GC_ATTEMPTS && control.get() != null; attempt++) {
            System.gc();
        }

        assertThat(control.get())
            .as("a listener nothing holds is collected: either the collector did not run within "
                + "MAX_GC_ATTEMPTS attempts, or the bus no longer holds subscribers weakly")
            .isNull();

        var message = new ProbeMessage();
        messageCenter.post(message);
        assertThat(received).containsExactly(message);
    }

    private WeakReference<RecordingListener> subscribeUnheldListener() {
        return new WeakReference<>(new RecordingListener(messageCenter));
    }

    private static final class ProcessListener {
        private final List<ProbeMessage> received;

        ProcessListener(List<ProbeMessage> received) {
            this.received = received;
        }

        @Handler
        void onProbe(ProbeMessage message) {
            received.add(message);
        }
    }
}
