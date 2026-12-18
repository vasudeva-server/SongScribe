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

import java.util.ArrayList;
import java.util.List;

import net.engio.mbassy.bus.error.PublicationError;
import net.engio.mbassy.listener.Handler;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The delivery promises of {@link MessageCenter#post}: handlers run in {@link HandlerPriority}
 * order, a post from inside a handler completes before the outer post resumes, and a handler
 * that throws ends the process.
 */
class MessageCenterTest extends UnitTest {

    private static final class OuterMessage extends Message {}

    private static final class InnerMessage extends Message {}

    private static final class PrioritizedListener {
        private final List<String> order = new ArrayList<>();
        private final MessageSubscription subscription = new MessageSubscription(this);

        @Handler(priority = HandlerPriority.BELOW_LOW)
        void belowLow(OuterMessage message) {
            order.add("BELOW_LOW");
        }

        @Handler(priority = HandlerPriority.LOW)
        void low(OuterMessage message) {
            order.add("LOW");
        }

        @Handler(priority = HandlerPriority.MEDIUM)
        void medium(OuterMessage message) {
            order.add("MEDIUM");
        }

        @Handler(priority = HandlerPriority.HIGH)
        void high(OuterMessage message) {
            order.add("HIGH");
        }

        @Handler(priority = HandlerPriority.ABOVE_HIGH)
        void aboveHigh(OuterMessage message) {
            order.add("ABOVE_HIGH");
        }
    }

    private static final class NestingListener {
        private final List<String> order = new ArrayList<>();
        private final MessageSubscription subscription = new MessageSubscription(this);

        @Handler
        void onOuter(OuterMessage message) {
            order.add("outer begins");
            MessageCenter.post(new InnerMessage());
            order.add("outer ends");
        }

        @Handler
        void onInner(InnerMessage message) {
            order.add("inner");
        }
    }

    @Test
    void testHandlersRunFromHigherPriorityToLower() {
        var listener = new PrioritizedListener();

        MessageCenter.post(new OuterMessage());

        assertThat(listener.order)
            .containsExactly("ABOVE_HIGH", "HIGH", "MEDIUM", "LOW", "BELOW_LOW");
        listener.subscription.dispose();
    }

    @Test
    void testAPostFromInsideAHandlerCompletesBeforeTheOuterPostResumes() {
        var listener = new NestingListener();

        MessageCenter.post(new OuterMessage());

        assertThat(listener.order).containsExactly("outer begins", "inner", "outer ends");
        listener.subscription.dispose();
    }

    @Test
    void testAHandlerThatThrowsEndsTheProcess() throws NoSuchMethodException {
        var handler = ThrowingListener.class.getDeclaredMethod("onOuter", OuterMessage.class);
        var error = new PublicationError()
            .setCause(new IllegalStateException("boom"))
            .setListener(new ThrowingListener())
            .setHandler(handler)
            .setPublishedMessage(new OuterMessage());

        assertThatThrownBy(() -> MessageCenter.exitOnPublicationError(error))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("System.exit");
    }

    private static final class ThrowingListener {
        @Handler
        void onOuter(OuterMessage message) {
            throw new IllegalStateException("boom");
        }
    }
}
