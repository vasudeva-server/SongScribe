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

package songscribe.util;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Calendar;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.util.SystemInfo;

public final class Utils {

    private static final int[] KEY_MASKS = new int[] {
        InputEvent.CTRL_DOWN_MASK,
        InputEvent.ALT_DOWN_MASK,
        InputEvent.META_DOWN_MASK,
        InputEvent.SHIFT_DOWN_MASK,
    };

    private Utils() {}

    public static int lineCount(String str) {
        if (str.isEmpty()) {
            return 0;
        }

        return str.trim().split("\n").length;
    }

    public static int getCurrentYear() {
        return Calendar.getInstance().get(Calendar.YEAR);
    }

    /** Missing trailing components count as 0, so "4" and "4.0" compare equal. */
    public static int compareVersions(String a, String b) {
        var aParts = a.split("\\.");
        var bParts = b.split("\\.");
        var count = Math.max(aParts.length, bParts.length);

        for (var i = 0; i < count; i++) {
            var aValue = (i < aParts.length) ? Integer.parseInt(aParts[i].trim()) : 0;
            var bValue = (i < bParts.length) ? Integer.parseInt(bParts[i].trim()) : 0;

            if (aValue != bValue) {
                return Integer.compare(aValue, bValue);
            }
        }

        return 0;
    }

    public static String getPlatformModifiersString(KeyStroke key) {
        var sb = new StringBuilder();
        var modifiers = key.getModifiers();
        var isMac = SystemInfo.isMacOS;

        for (var mask : KEY_MASKS) {
            if ((modifiers & mask) == 0) {
                continue;
            }

            switch (mask) {
                case InputEvent.CTRL_DOWN_MASK -> sb.append(
                    isMac ? '⌃' : "Ctrl+"
                );
                case InputEvent.ALT_DOWN_MASK -> sb.append(
                    isMac ? '⌥' : "Alt+"
                );
                case InputEvent.META_DOWN_MASK -> {
                    if (isMac) {
                        sb.append('⌘');
                    } else if (SystemInfo.isLinux) {
                        sb.append("Meta+");
                    } else {
                        sb.append("Win+");
                    }
                }
                case InputEvent.SHIFT_DOWN_MASK -> sb.append(
                    isMac ? '⇧' : "Shift+"
                );
            }
        }

        return sb.toString();
    }

    public static String getPlatformKeyString(KeyStroke key) {
        var sb = new StringBuilder();
        var keyCode = key.getKeyCode();

        switch (keyCode) {
            case KeyEvent.VK_ENTER -> sb.append("Enter");
            case KeyEvent.VK_BACK_SPACE -> sb.append('⌫');
            case KeyEvent.VK_DELETE -> sb.append('⌦');
            case KeyEvent.VK_ESCAPE -> sb.append("Esc");
            case KeyEvent.VK_TAB -> sb.append("Tab");
            case KeyEvent.VK_SPACE -> sb.append("Space");
            default -> {
                if (keyCode == 0) {
                    sb.append(key.getKeyChar());
                } else if (isCodeEqualToItsCharacter(keyCode)) {
                    sb.append((char) keyCode);
                } else {
                    sb.append(KeyEvent.getKeyText(keyCode));
                }
            }
        }

        return sb.toString();
    }

    private static boolean isCodeEqualToItsCharacter(int keyCode) {
        return switch (keyCode) {
            case KeyEvent.VK_COMMA,
                 KeyEvent.VK_MINUS,
                 KeyEvent.VK_PERIOD,
                 KeyEvent.VK_SLASH,
                 KeyEvent.VK_SEMICOLON,
                 KeyEvent.VK_EQUALS,
                 KeyEvent.VK_OPEN_BRACKET,
                 KeyEvent.VK_CLOSE_BRACKET,
                 KeyEvent.VK_BACK_SLASH -> true;
            default -> (keyCode >= KeyEvent.VK_0 && keyCode <= KeyEvent.VK_9)
                || (keyCode >= KeyEvent.VK_A && keyCode <= KeyEvent.VK_Z);
        };
    }
}
