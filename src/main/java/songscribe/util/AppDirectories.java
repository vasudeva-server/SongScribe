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

package songscribe.util;

import java.nio.file.Path;

import com.formdev.flatlaf.util.SystemInfo;

/**
 * The per-user folders of the application on this platform. A folder that is answered may not
 * exist yet.
 *
 * <p>This class must start no logger, because the log folder is asked for before logging is
 * configured.
 */
public final class AppDirectories {

    private static final String APP_DIR_NAME = "SongScribe";
    private static final String DOT_DIR_NAME = ".songscribe";

    private AppDirectories() {}

    public static Path settingsFolder() {
        if (SystemInfo.isMacOS) {
            return Path.of(userHome(), "Library", "Preferences", APP_DIR_NAME);
        }

        if (SystemInfo.isWindows) {
            return windowsAppFolder();
        }

        return homeDotFolder();
    }

    public static Path logFolder() {
        if (SystemInfo.isMacOS) {
            return Path.of(userHome(), "Library", "Logs", APP_DIR_NAME);
        }

        if (SystemInfo.isWindows) {
            return windowsAppFolder().resolve("Logs");
        }

        return homeDotFolder().resolve("logs");
    }

    /**
     * The {@code .songscribe} folder of the home folder. Do not move it: the old preferences file
     * is read from it on every platform.
     */
    public static Path homeDotFolder() {
        return Path.of(userHome(), DOT_DIR_NAME);
    }

    private static Path windowsAppFolder() {
        var appData = System.getenv("APPDATA");

        return Path.of(appData != null ? appData : userHome(), APP_DIR_NAME);
    }

    private static String userHome() {
        return System.getProperty("user.home");
    }
}
