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
package songscribe.binding;

import java.util.ArrayList;
import java.util.List;

/** The observers of one value, or of several values that notify as one. */
final class Observers {

    private final List<Registration> registrations = new ArrayList<>();

    /** The same {@code Runnable} may be registered more than once, and each registration is cancelled on its own. */
    Subscription add(Runnable onNotify) {
        var registration = new Registration(onNotify);
        registrations.add(registration);

        return registration;
    }

    /**
     * An action registered during a pass is not run by that pass, and one cancelled during a
     * pass is not run after its cancellation.
     */
    void notifyObservers() {
        for (var registration : List.copyOf(registrations)) {
            if (!registration.cancelled) {
                registration.onNotify.run();
            }
        }
    }

    /** One registration of an action. Not a record, because two of the same action must not be equal. */
    private final class Registration implements Subscription {

        private final Runnable onNotify;

        private boolean cancelled = false;

        Registration(Runnable onNotify) {
            this.onNotify = onNotify;
        }

        @Override
        public void cancel() {
            cancelled = true;
            registrations.remove(this);
        }
    }
}
