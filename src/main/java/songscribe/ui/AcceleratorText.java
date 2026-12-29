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
package songscribe.ui;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.util.SystemInfo;

/** The text that names a keyboard accelerator on this platform. */
public final class AcceleratorText {

    /** The modifiers a text names, in the order it names them. */
    private enum Modifier {
        CONTROL(InputEvent.CTRL_DOWN_MASK) {
            @Override
            String text() {
                return SystemInfo.isMacOS ? "⌃" : "Ctrl+";
            }
        },
        ALT(InputEvent.ALT_DOWN_MASK) {
            @Override
            String text() {
                return SystemInfo.isMacOS ? "⌥" : "Alt+";
            }
        },
        SHIFT(InputEvent.SHIFT_DOWN_MASK) {
            @Override
            String text() {
                return SystemInfo.isMacOS ? "⇧" : "Shift+";
            }
        },
        META(InputEvent.META_DOWN_MASK) {
            @Override
            String text() {
                if (SystemInfo.isMacOS) {
                    return "⌘";
                }

                return SystemInfo.isLinux ? "Meta+" : "Win+";
            }
        };

        private final int mask;

        Modifier(int mask) {
            this.mask = mask;
        }

        abstract String text();
    }

    private AcceleratorText() {}

    /**
     * On macOS the symbols of the modifiers are in the order of the menu bar: Control, Option,
     * Shift, Command.
     *
     * <p>A key whose character is not known from its code is written by its name or symbol, so F4
     * reads "F4" and never the character that has the same code.
     */
    public static String of(KeyStroke key) {
        return modifiers(key) + keyName(key);
    }

    private static String modifiers(KeyStroke key) {
        var text = new StringBuilder();

        for (var modifier : Modifier.values()) {
            if ((key.getModifiers() & modifier.mask) != 0) {
                text.append(modifier.text());
            }
        }

        return text.toString();
    }

    private static String keyName(KeyStroke key) {
        var keyCode = key.getKeyCode();

        return switch (keyCode) {
            case KeyEvent.VK_ENTER -> "Enter";
            case KeyEvent.VK_BACK_SPACE -> "⌫";
            case KeyEvent.VK_DELETE -> "⌦";
            case KeyEvent.VK_ESCAPE -> "Esc";
            case KeyEvent.VK_TAB -> "Tab";
            case KeyEvent.VK_SPACE -> "Space";
            case KeyEvent.VK_UNDEFINED -> String.valueOf(key.getKeyChar());
            default -> isCodeEqualToItsCharacter(keyCode)
                ? String.valueOf((char) keyCode)
                : KeyEvent.getKeyText(keyCode);
        };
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
