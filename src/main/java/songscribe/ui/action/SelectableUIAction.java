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

package songscribe.ui.action;

import java.awt.event.ActionEvent;

import org.jspecify.annotations.Nullable;

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.component.MainFrame;

/**
 * Base for actions with a toggle selected state.
 */
@SuppressWarnings("NonStaticInitializer")
public abstract class SelectableUIAction extends UIAction
    implements UIAction.Selectable {

    private @Nullable PrefsKey prefsKey = null;

    { putValue(SELECTED_KEY, false); }

    protected SelectableUIAction(MainFrame mainFrame, String name, String actionCommand, Flag... flags) {
        super(mainFrame, name, actionCommand, flags);
    }

    protected SelectableUIAction(
        MainFrame mainFrame,
        String name,
        String actionCommand,
        int virtualKey,
        int modifiers,
        Flag... flags
    ) {
        super(mainFrame, name, actionCommand, virtualKey, modifiers, flags);
    }

    protected SelectableUIAction(
        MainFrame mainFrame,
        @Nullable String name,
        @Nullable String icon,
        int size,
        String actionCommand,
        @Nullable String tooltip,
        Flag... flags
    ) {
        this(mainFrame, name, icon, size, actionCommand, tooltip, null, flags);
    }

    protected SelectableUIAction(
        MainFrame mainFrame,
        @Nullable String name,
        @Nullable String icon,
        int size,
        String actionCommand,
        @Nullable String tooltip,
        @Nullable PrefsKey prefsKey,
        Flag... flags
    ) {
        super(mainFrame, name, icon, size, actionCommand, tooltip, flags);
        this.prefsKey = prefsKey;

        if (prefsKey != null) {
            setSelected(Prefs.getBoolean(prefsKey));
        }
    }

    protected SelectableUIAction(
        MainFrame mainFrame,
        @Nullable String name,
        @Nullable String icon,
        int size,
        String actionCommand,
        @Nullable String tooltip,
        int virtualKey,
        int modifiers,
        Flag... flags
    ) {
        super(mainFrame, name, icon, size, actionCommand, tooltip, virtualKey, modifiers, flags);
    }

    /**
     * A subclass that overrides this must call {@code super.performAction(e)}, or its
     * preference is never written.
     */
    @Override
    protected void performAction(ActionEvent e) {
        if (prefsKey != null) {
            Prefs.put(prefsKey, isSelected());
        }
    }

    @Override
    public boolean isSelected() {
        var value = getValue(SELECTED_KEY);
        return value instanceof Boolean b && b;
    }

    @Override
    public void setSelected(boolean selected) {
        putValue(SELECTED_KEY, selected);
    }

    public void reset() {
        setSelected(false);
    }
}
