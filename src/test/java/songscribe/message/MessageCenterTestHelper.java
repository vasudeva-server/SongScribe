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
import java.util.Collections;
import java.util.List;

import net.engio.mbassy.bus.MBassador;
import net.engio.mbassy.bus.error.PublicationError;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.TestInstanceFactoryContext;
import org.junit.jupiter.api.extension.TestInstancePreConstructCallback;

/**
 * A JUnit extension that gives each test class a message bus of its own, and fails a test when a
 * {@code @Handler} on that bus threw during the test or during its {@code @AfterEach} methods.
 *
 * <p>A bus per class is what keeps one class's listeners out of the next: a listener a test
 * builds and never disposes stays registered on the bus it joined, and that bus is discarded
 * with the class. The bus is put in force before the class's test instance is constructed, so a
 * listener a field initializer subscribes joins the class's bus. Before the first class and
 * between classes a {@link NoOpMessageBus} is in force, so a post from a static initializer or
 * from something a finished class leaked reaches nobody.
 *
 * <p>MBassador wraps its error handler in {@code catch(Throwable)}, so a {@code @Handler} that
 * throws during a post silently aborts delivery to every lower-priority subscriber of that post
 * and the test keeps running. The class's bus records each such error in a list of its own, and
 * the test fails after it ends, with the recorded errors and the first one's cause. The list is
 * cleared then, so the failure does not carry into the class's later tests.
 */
public final class MessageCenterTestHelper
    implements TestInstancePreConstructCallback, AfterEachCallback {

    private static final Namespace NAMESPACE = Namespace.create(MessageCenterTestHelper.class);

    // One instance for the whole run: every MBassador bus starts dispatcher threads that run
    // until it is shut down, so a new one each time would leak a set of threads per test class.
    // Declared above the static block, which reads it.
    private static final NoOpMessageBus QUIET_BUS = new NoOpMessageBus();

    // JUnit registers the extension before it constructs the first test instance, so this runs
    // before any test class initializes. It cannot live in UnitTest's static initializer: that
    // runs during construction, after the class's bus is already in force, and would replace it.
    static {
        installQuietBus();
    }

    /**
     * The bus of one test class, and the errors its handlers threw. The class's store closes it
     * when the class ends, whether or not the class's setup succeeded.
     */
    private static final class ClassBus implements ExtensionContext.Store.CloseableResource {

        // Synchronized because handlers may publish from non-test threads.
        private final List<PublicationError> publicationErrors =
            Collections.synchronizedList(new ArrayList<>());

        private final MBassador<Message> bus = new MBassador<>(publicationErrors::add);

        ClassBus() {
            MessageCenter.setBus(bus);
        }

        /**
         * Fails if a handler threw since the last call. The errors are cleared before the
         * failure, so one failure does not cascade into later tests of the class.
         */
        void assertNoPublicationErrors() {
            List<PublicationError> recorded;

            synchronized (publicationErrors) {
                recorded = List.copyOf(publicationErrors);
                publicationErrors.clear();
            }

            if (recorded.isEmpty()) {
                return;
            }

            var details = recorded.stream().map(PublicationError::toString).toList();
            throw new AssertionError(
                "A @Handler threw during MessageCenter.post — MBassador swallowed the error and "
                    + "aborted delivery to all lower-priority subscribers of that post:\n\n"
                    + String.join("\n\n", details), recorded.getFirst().getCause());
        }

        @Override
        public void close() {
            installQuietBus();
            bus.shutdown();
        }
    }

    /**
     * JUnit builds the test instance of a {@code PER_CLASS} class before it runs
     * {@code BeforeAllCallback}s, so the bus is made here, before the constructor. The class's
     * own store makes a second call for the same class a no-op.
     */
    @Override
    public void preConstructTestInstance(
        TestInstanceFactoryContext factoryContext, ExtensionContext context) {
        context.getStore(NAMESPACE).getOrComputeIfAbsent(ClassBus.class, key -> new ClassBus());
    }

    /**
     * Puts the {@link NoOpMessageBus} in force, so a post reaches no listener, and nothing reaches
     * the production bus, whose error handler exits the process.
     */
    private static void installQuietBus() {
        MessageCenter.setBus(QUIET_BUS);
    }

    /**
     * JUnit runs a class's {@code @AfterEach} methods before this, so a post from a test's own
     * teardown is checked too.
     */
    @Override
    public void afterEach(ExtensionContext context) {
        // The context is the test method's; a store lookup falls back to the class's store,
        // which holds the ClassBus (JUnit's ExtensionContext.Store).
        context.getStore(NAMESPACE).get(ClassBus.class, ClassBus.class).assertNoPublicationErrors();
    }
}
