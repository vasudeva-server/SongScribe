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

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.extras.FlatAnimatedLafChange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.binding.Bindings;
import songscribe.binding.StoredProperty;
import songscribe.lookandfeel.AppLookAndFeel;
import songscribe.lookandfeel.Shade;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.util.SystemShadeDetector;

/**
 * Makes the app show the appearance that the user chose.
 *
 * <p>Call it on the event thread. Call {@link #init} once, before anything reads a
 * {@link FlatLafKey}. From then on, a write of {@link PrefsKey#APPEARANCE} changes the theme.
 */
public final class AppearanceManager {

    private static final Logger LOG = LoggerFactory.getLogger(AppearanceManager.class);

    private static final StoredProperty<Appearance> PREFERENCE =
        Prefs.choiceProperty(PrefsKey.APPEARANCE, Appearance.class);

    private static final Bindings PROCESS_BINDINGS = new Bindings();

    private static final Runnable SYSTEM_SHADE_LISTENER =
        () -> SwingUtilities.invokeLater(AppearanceManager::followPreference);

    private AppearanceManager() {
    }

    public static void init() {
        install(trackPreferredShade());
        PROCESS_BINDINGS.onNotify(PREFERENCE, AppearanceManager::followPreference);
    }

    private static void followPreference() {
        var shade = trackPreferredShade();
        var installedShade = FlatLaf.isLafDark() ? Shade.DARK : Shade.LIGHT;

        if (shade != installedShade) {
            applyShade(shade);
        }
    }

    private static Shade trackPreferredShade() {
        var preference = PREFERENCE.get();

        // Register before the read of the system's shade: a change between a read and a later
        // registration is never reported.
        if (preference == Appearance.SYSTEM) {
            SystemShadeDetector.registerListener(SYSTEM_SHADE_LISTENER);
        } else {
            SystemShadeDetector.removeListener(SYSTEM_SHADE_LISTENER);
        }

        return switch (preference) {
            case DARK -> Shade.DARK;
            case LIGHT -> Shade.LIGHT;
            case SYSTEM -> SystemShadeDetector.shade();
        };
    }

    private static void applyShade(Shade shade) {
        FlatAnimatedLafChange.showSnapshot();

        // The snapshot covers each window until it is hidden, also when the change fails.
        try {
            install(shade);
            FlatLaf.updateUI();
        } finally {
            FlatAnimatedLafChange.hideSnapshotWithAnimation();
        }
    }

    private static void install(Shade shade) {
        var lookAndFeel = AppLookAndFeel.forPlatform(shade);

        try {
            UIManager.setLookAndFeel(lookAndFeel.create());
        } catch (UnsupportedLookAndFeelException e) {
            throw new IllegalStateException("Cannot install the look and feel " + lookAndFeel, e);
        }

        LOG.info("Theme: {}", lookAndFeel);
    }
}
