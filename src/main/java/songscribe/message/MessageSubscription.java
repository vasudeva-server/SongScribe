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
package songscribe.message;

import songscribe.lifecycle.Disposable;

/**
 * A listener's registration with the message bus, ended by disposing it.
 *
 * <p>The bus holds subscribers weakly and this subscription is a field of the listener, so it
 * does not keep the listener alive; the listener must stay reachable for as long as it should
 * receive messages.
 *
 * <p>Registering and disposing are safe from any thread. A delivery already running on another
 * thread when {@link #dispose} is called completes.
 */
public final class MessageSubscription implements Disposable {

    private final Object listener;

    /**
     * Registers {@code listener}'s {@code @Handler} methods with the bus.
     *
     * @effects the listener begins receiving messages
     */
    public MessageSubscription(Object listener) {
        this.listener = listener;
        MessageCenter.subscribe(listener);
    }

    /**
     * Registers {@code listener}'s {@code @Handler} methods with the bus for the life of the
     * process. The registration cannot be ended, so pass only a listener that must receive
     * messages until the process exits.
     *
     * @effects the listener begins receiving messages
     * @effects the listener stays reachable and registered for the life of the process, though
     *          nothing else holds it
     */
    public static void addProcessListener(Object listener) {
        MessageCenter.subscribeForProcess(listener);
    }

    /** @effects the listener stops receiving messages */
    @Override
    public void dispose() {
        MessageCenter.unsubscribe(listener);
    }
}
