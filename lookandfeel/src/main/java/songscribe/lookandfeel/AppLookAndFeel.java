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
package songscribe.lookandfeel;

import java.util.function.Supplier;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;
import com.formdev.flatlaf.util.SystemInfo;

/**
 * The look and feels that the app installs.
 *
 * <p>The app must install no other one: the build checks the custom theme properties against these
 * only, so a property that another one does not resolve would stop the app at runtime.
 */
public enum AppLookAndFeel {

    LIGHT(FlatLightLaf::new),
    DARK(FlatDarkLaf::new),
    MAC_LIGHT(FlatMacLightLaf::new),
    MAC_DARK(FlatMacDarkLaf::new);

    /** The package of the app that holds {@code FlatLaf.properties}. */
    private static final String CUSTOM_PROPERTIES_PACKAGE = "songscribe";

    static {
        FlatLaf.registerCustomDefaultsSource(CUSTOM_PROPERTIES_PACKAGE);
    }

    private final Supplier<FlatLaf> constructor;

    AppLookAndFeel(Supplier<FlatLaf> constructor) {
        this.constructor = constructor;
    }

    public static AppLookAndFeel forPlatform(Shade shade) {
        return switch (shade) {
            case LIGHT -> SystemInfo.isMacOS ? MAC_LIGHT : LIGHT;
            case DARK -> SystemInfo.isMacOS ? MAC_DARK : DARK;
        };
    }

    public static Shade installedShade() {
        return FlatLaf.isLafDark() ? Shade.DARK : Shade.LIGHT;
    }

    /** A window that already exists keeps its look until {@link FlatLaf#updateUI}. */
    public void install() {
        try {
            UIManager.setLookAndFeel(create());
        } catch (UnsupportedLookAndFeelException e) {
            throw new IllegalStateException("Cannot install the look and feel " + this, e);
        }
    }

    public FlatLaf create() {
        return constructor.get();
    }
}
