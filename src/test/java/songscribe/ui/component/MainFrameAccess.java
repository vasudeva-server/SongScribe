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

package songscribe.ui.component;

import java.io.File;
import java.util.List;

import songscribe.message.MessageCenter;
import songscribe.ui.playback.PlaybackActions;

/**
 * The route for the e2e tests, which are in another package, to the package members of
 * {@link MainFrame} and of {@link Startup}.
 */
public final class MainFrameAccess {

    private MainFrameAccess() {}

    /** Call once per process, on the event thread. */
    public static MainFrame buildMainWindow(MessageCenter messageCenter) {
        return Startup.buildMainWindow(Startup.initMinimalTheme(), messageCenter);
    }

    public static void showWindow(MainFrame mainFrame) {
        mainFrame.showWindow();
    }

    public static void performStartupAction(MainFrame mainFrame) {
        mainFrame.performStartupAction();
    }

    public static void openRequestedFiles(MainFrame mainFrame, List<File> files) {
        mainFrame.openRequestedFiles(files);
    }

    public static PlaybackActions playbackActions(MainFrame mainFrame) {
        return mainFrame.playbackActions();
    }
}
