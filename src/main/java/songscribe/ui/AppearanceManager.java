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

/**
 * Makes the app show the appearance that the user chose.
 *
 * <p>Call it on the event thread. Call {@link #init} once, before anything reads a
 * {@link FlatLafKey}.
 */
public final class AppearanceManager {

    private static final Logger LOG = LoggerFactory.getLogger(AppearanceManager.class);

    private static final StoredProperty<Appearance> PREFERENCE =
        Prefs.property(PrefsKey.APPEARANCE);

    private static final Bindings PROCESS_BINDINGS = new Bindings();

    private static final SystemShadeDetector SYSTEM_SHADE =
        new SystemShadeDetector(() -> SwingUtilities.invokeLater(AppearanceManager::followPreference));

    private AppearanceManager() {
    }

    /**
     * @effects the installed theme has the shade of the appearance that
     *          {@link PrefsKey#APPEARANCE} holds, at this call and after each later write of it
     * @effects while that appearance is {@link Appearance#SYSTEM}, the theme follows, after a
     *          delay, each change of the system's shade; a system other than macOS counts as
     *          {@link Shade#LIGHT}
     */
    public static void init() {
        install(trackPreferredShade());
        PROCESS_BINDINGS.onNotify(PREFERENCE, AppearanceManager::followPreference);
    }

    private static void followPreference() {
        var shade = trackPreferredShade();
        var installedShade = AppLookAndFeel.installedShade();

        if (shade != installedShade) {
            applyShade(shade);
        }
    }

    private static Shade trackPreferredShade() {
        var preference = PREFERENCE.get();

        // Start the watch before the read of the system's shade: a change between a read and a
        // later start is never reported.
        if (preference == Appearance.SYSTEM) {
            SYSTEM_SHADE.startWatching();
        } else {
            SYSTEM_SHADE.stopWatching();
        }

        return preference.shade(SYSTEM_SHADE::shade);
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

        lookAndFeel.install();
        LOG.info("Theme: {}", lookAndFeel);
    }
}
