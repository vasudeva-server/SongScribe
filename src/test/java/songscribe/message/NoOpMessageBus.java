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

import net.engio.mbassy.bus.IMessagePublication;
import net.engio.mbassy.bus.MBassador;
import net.engio.mbassy.bus.error.PublicationError;

/**
 * A bus that delivers nothing. {@link MessageCenterTestHelper} puts one in force between test
 * classes, so a post from something a finished class leaked — queued EDT work, a background
 * thread — reaches no listener instead of the listeners of whichever bus happens to be in force.
 * <p>
 * Only synchronous publication is overridden, because {@link MessageCenter#post} is synchronous
 * and is the only way anything in the codebase posts.
 */
final class NoOpMessageBus extends MBassador<Message> {

    NoOpMessageBus() {
        super(NoOpMessageBus::rejectPublicationError);
    }

    /**
     * MBassador catches what this throws and prints its stack trace
     * ({@code AbstractPubSubSupport.handlePublicationError}), so the failure shows in the test
     * output rather than failing the test.
     */
    private static void rejectPublicationError(PublicationError error) {
        throw new AssertionError(
            "NoOpMessageBus runs no handler, so it cannot report a publication error: " + error,
            error.getCause());
    }

    /**
     * @return the publication MBassador would have executed, unexecuted
     * @effects nothing: no handler runs
     */
    @Override
    public IMessagePublication publish(Message message) {
        return createMessagePublication(message);
    }
}
