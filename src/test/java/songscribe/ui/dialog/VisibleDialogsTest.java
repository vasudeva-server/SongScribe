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

package songscribe.ui.dialog;

import java.util.ArrayList;
import java.util.List;

import net.engio.mbassy.listener.Handler;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.DialogVisibilityDidChangeNotification;
import songscribe.message.notification.DialogVisibilityDidChangeNotification.Dialogs;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests derived from the contracts in the Javadoc of {@link VisibleDialogs}. */
class VisibleDialogsTest extends UnitTest {

    private static final class RecordingListener {
        private final List<Dialogs> received = new ArrayList<>();
        private final MessageSubscription subscription = new MessageSubscription(this);

        @Handler
        void onDialogVisibilityDidChange(DialogVisibilityDidChangeNotification notification) {
            received.add(notification.dialogs());
        }
    }

    @Test
    void testOnlyTheFirstDialogToAppearAndTheLastToGoArePosted() {
        var listener = new RecordingListener();
        var dialogs = new VisibleDialogs();

        try {
            assertThat(dialogs.any()).isFalse();

            dialogs.shown();
            dialogs.shown();
            assertThat(listener.received).containsExactly(Dialogs.ON_SCREEN);

            dialogs.hidden();
            assertThat(dialogs.any()).isTrue();
            assertThat(listener.received).containsExactly(Dialogs.ON_SCREEN);

            dialogs.hidden();
            assertThat(dialogs.any()).isFalse();
            assertThat(listener.received)
                .containsExactly(Dialogs.ON_SCREEN, Dialogs.NONE_ON_SCREEN);

            dialogs.shown();
            assertThat(listener.received)
                .containsExactly(Dialogs.ON_SCREEN, Dialogs.NONE_ON_SCREEN, Dialogs.ON_SCREEN);
        } finally {
            listener.subscription.dispose();
        }
    }
}
