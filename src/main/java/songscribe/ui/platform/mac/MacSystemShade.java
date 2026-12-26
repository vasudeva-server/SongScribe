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

package songscribe.ui.platform.mac;

import java.util.regex.Pattern;

import songscribe.lookandfeel.Shade;

/**
 * The shade that macOS shows. Safe to call from any thread.
 * <p>
 * <b>macOS only.</b> {@link ObjC}'s static initializer loads native macOS libraries, so callers
 * must guard with {@code SystemInfo.isMacOS}.
 */
public final class MacSystemShade {

    private static final String APPLE_INTERFACE_STYLE_KEY = "AppleInterfaceStyle";
    private static final Pattern DARK_PATTERN = Pattern.compile("dark", Pattern.CASE_INSENSITIVE);

    private MacSystemShade() {
    }

    public static Shade read() {
        return ObjC.withAutoreleasePool(() -> {
            var userDefaults = ObjC.msgSend(ObjC.objcClass("NSUserDefaults"), ObjC.selector("standardUserDefaults"));
            var key = ObjC.javaToNsString(APPLE_INTERFACE_STYLE_KEY);
            var value = ObjC.msgSend(userDefaults, ObjC.selector("stringForKey:"), key);
            var style = ObjC.nsStringToJava(value);
            return style != null && DARK_PATTERN.matcher(style).find() ? Shade.DARK : Shade.LIGHT;
        });
    }
}
