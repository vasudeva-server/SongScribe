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

package songscribe.e2e;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Runs a class of e2e tests against the application's main window, with one instance for the class.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith({ResultTracker.class, OpenDialogGuard.class})
public abstract class E2ETest {

    protected final AppDriver app = new AppDriver();
    protected final ScoreDriver score = new ScoreDriver(app);

    @AfterAll
    void cleanUpApp() {
        app.cleanUp();
    }
}
