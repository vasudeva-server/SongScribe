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

import net.engio.mbassy.bus.error.PublicationError;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * A JUnit extension that holds a {@link MessageCenter} for one test class, and fails a test when a
 * {@code @Handler} on it threw during the test or during its {@code @AfterEach} methods.
 *
 * <p>MBassador swallows an exception that a {@code @Handler} throws and skips the later handlers of
 * that post, so without this extension the test would continue and could pass. The test in which the
 * handler threw fails, and the class's later tests are not affected.
 */
public final class MessageCenterTestHelper implements AfterEachCallback {

    // Synchronized because handlers may publish from non-test threads.
    private final List<PublicationError> publicationErrors =
        Collections.synchronizedList(new ArrayList<>());

    private final MessageCenter messageCenter = new MessageCenter(publicationErrors::add);

    public MessageCenter messageCenter() {
        return messageCenter;
    }

    /**
     * JUnit runs a class's {@code @AfterEach} methods before this, so a post from a test's own
     * teardown is checked too.
     */
    @Override
    public void afterEach(ExtensionContext context) {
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
}
