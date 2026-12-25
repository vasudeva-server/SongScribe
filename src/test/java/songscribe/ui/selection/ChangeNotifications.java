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

package songscribe.ui.selection;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.engio.mbassy.listener.Handler;

import songscribe.dom.Line;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.SongDidChangeNotification;

import static org.assertj.core.api.Assertions.assertThat;

/** The notification that the application's bus delivers for one edit of a song. */
final class ChangeNotifications {

    private ChangeNotifications() {
    }

    private static final class Recorder {

        private final List<SongDidChangeNotification> notifications = new ArrayList<>();
        private final MessageSubscription subscription = new MessageSubscription(this);

        @Handler
        void songDidChange(SongDidChangeNotification notification) {
            notifications.add(notification);
        }
    }

    /** Makes {@code edit} to {@code line} in one modification of its song. */
    static SongDidChangeNotification changeOf(Line line, Consumer<Line> edit) {
        var recorder = new Recorder();

        try {
            line.getSong().withModification(() -> edit.accept(line));
        } finally {
            recorder.subscription.dispose();
        }

        assertThat(recorder.notifications).hasSize(1);
        return recorder.notifications.getFirst();
    }
}
