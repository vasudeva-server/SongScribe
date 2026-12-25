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
package songscribe.ui;

import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.extras.FlatAnimatedLafChange;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.lookandfeel.AppLookAndFeel;
import songscribe.lookandfeel.Shade;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.util.SystemThemeDetector;

/**
 * Manages application appearance (light/dark theme) based on user preference
 * and OS theme changes.
 */
public final class AppearanceManager {

    private static final Logger LOG = LoggerFactory.getLogger(AppearanceManager.class);

    /** Non-null exactly while the listener is registered with {@link SystemThemeDetector}. */
    private static @Nullable Consumer<Shade> osThemeListener = null;

    private AppearanceManager() {
    }

    public static void init() {
        var preference = getPreference();
        var lookAndFeel = AppLookAndFeel.forPlatform(resolveShade(preference));

        try {
            UIManager.setLookAndFeel(lookAndFeel.create());
        } catch (UnsupportedLookAndFeelException | RuntimeException e) {
            throw new IllegalStateException("Failed to install initial look and feel: " + e.getMessage(), e);
        }

        LOG.info("Theme: {}", lookAndFeel);

        if (preference == Appearance.SYSTEM) {
            registerOsListener();
        }
    }

    /** When the look and feel cannot be installed, the stored preference stays as it was. */
    public static void switchTheme(Appearance preference) {
        var currentPreference = getPreference();

        if (preference == currentPreference) {
            return;
        }

        Prefs.put(PrefsKey.APPEARANCE, preference.storedValue());

        if (!applyTheme(resolveShade(preference))) {
            Prefs.put(PrefsKey.APPEARANCE, currentPreference.storedValue());
            return;
        }

        LOG.info("Theme switched to: {}", preference.storedValue());

        if (preference == Appearance.SYSTEM) {
            registerOsListener();
        } else {
            unregisterOsListener();
        }
    }

    private static Appearance getPreference() {
        return Prefs.getChoice(PrefsKey.APPEARANCE, Appearance.class);
    }

    private static Shade resolveShade(Appearance preference) {
        return switch (preference) {
            case DARK -> Shade.DARK;
            case LIGHT -> Shade.LIGHT;
            case SYSTEM -> SystemThemeDetector.shade();
        };
    }

    private static boolean applyTheme(Shade shade) {
        var lookAndFeel = AppLookAndFeel.forPlatform(shade).create();

        try {
            FlatAnimatedLafChange.showSnapshot();

            // The snapshot covers each window until it is hidden, also when the change fails.
            try {
                UIManager.setLookAndFeel(lookAndFeel);
                FlatLaf.updateUI();
            } finally {
                FlatAnimatedLafChange.hideSnapshotWithAnimation();
            }

            return true;
        } catch (UnsupportedLookAndFeelException | RuntimeException e) {
            LOG.warn("Failed to switch theme: {}", e.getMessage());
            return false;
        }
    }

    private static void registerOsListener() {
        if (osThemeListener != null) {
            return;
        }

        try {
            Consumer<Shade> listener = shade -> SwingUtilities.invokeLater(() -> applyTheme(shade));
            SystemThemeDetector.registerListener(listener);
            osThemeListener = listener;
        } catch (RuntimeException e) {
            LOG.warn("Failed to register OS theme listener: {}", e.getMessage());
        }
    }

    private static void unregisterOsListener() {
        var listener = osThemeListener;

        if (listener == null) {
            return;
        }

        try {
            SystemThemeDetector.removeListener(listener);
            osThemeListener = null;
        } catch (RuntimeException e) {
            LOG.warn("Failed to unregister OS theme listener: {}", e.getMessage());
        }
    }
}
