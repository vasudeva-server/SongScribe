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

package songscribe.ui.component;

import java.io.File;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class OpenRequestsTest extends UnitTest {

    private static final List<File> FIRST_REQUEST = List.of(new File("first.musicxml"));
    private static final List<File> SECOND_REQUEST = List.of(new File("second.musicxml"));

    @Test
    void testRequestsAddedBeforeTheStartWaitAndOpenInTheirOrderInALaterEvent() throws Exception {
        List<List<File>> opened = new CopyOnWriteArrayList<>();
        var requests = new OpenRequests(opened::add);

        SwingUtilities.invokeAndWait(() -> {
            requests.add(FIRST_REQUEST);
            requests.add(SECOND_REQUEST);

            assertThat(opened).as("nothing opens before the start").isEmpty();
            assertThat(requests.isWaiting()).as("the requests wait").isTrue();

            requests.start();
            assertThat(requests.isWaiting()).as("the requests still wait in the event of the start").isTrue();
        });

        // The start queued its event before this one.
        SwingUtilities.invokeAndWait(() -> {
            assertThat(opened).as("both requests opened, in their order")
                .containsExactly(FIRST_REQUEST, SECOND_REQUEST);
            assertThat(requests.isWaiting()).as("no request waits").isFalse();
        });
    }
}
