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
package songscribe.prefs;

import java.nio.file.Path;
import java.nio.file.Paths;

import com.formdev.flatlaf.util.SystemInfo;

/**
 * Every file the preferences store reads or writes.
 *
 * <p>When the system property {@value #PREFS_DIR_PROPERTY} names a directory, every file is
 * in that directory, so a run under it never reads, writes or deletes a per-user file, which the
 * tests rely on.
 *
 * @param directory the folder of the stored preferences, which may not exist yet
 * @param oldPropsFile the flat properties file of older versions, which is imported and then
 *     deleted
 */
record PrefsLocation(Path directory, Path oldPropsFile) {

    private static final String PREFS_DIR_PROPERTY = "songscribe.prefsDir";

    private static final String PREFS_FILE_NAME = "prefs.json";
    private static final String OLD_PROPS_FILE_NAME = "props";
    private static final String UNIX_DIR_NAME = ".songscribe";

    static PrefsLocation resolve() {
        var override = System.getProperty(PREFS_DIR_PROPERTY);

        if (override != null && !override.isBlank()) {
            var dir = Paths.get(override);

            return new PrefsLocation(dir, dir.resolve(OLD_PROPS_FILE_NAME));
        }

        var home = System.getProperty("user.home");
        Path dir;

        if (SystemInfo.isMacOS) {
            dir = Paths.get(home, "Library", "Preferences", "SongScribe");
        } else if (SystemInfo.isWindows) {
            dir = Paths.get(System.getenv("APPDATA"), "SongScribe");
        } else {
            dir = Paths.get(home, UNIX_DIR_NAME);
        }

        return new PrefsLocation(dir, Paths.get(home, UNIX_DIR_NAME, OLD_PROPS_FILE_NAME));
    }

    Path prefsFile() {
        return directory.resolve(PREFS_FILE_NAME);
    }
}
