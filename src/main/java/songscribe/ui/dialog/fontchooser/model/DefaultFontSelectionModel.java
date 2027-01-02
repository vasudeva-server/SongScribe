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
package songscribe.ui.dialog.fontchooser.model;

import java.util.Objects;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.EventListenerList;

import org.jspecify.annotations.Nullable;

import songscribe.font.DocumentFont;

/**
 * @author Christos Bohoris
 */
public class DefaultFontSelectionModel implements FontSelectionModel {

    private final EventListenerList listenerList = new EventListenerList();

    private transient @Nullable ChangeEvent changeEvent = null;

    private DocumentFont selectedFont;

    public DefaultFontSelectionModel(DocumentFont font) {
        selectedFont = font;
    }

    @Override
    public DocumentFont getSelectedFont() {
        return selectedFont;
    }

    @Override
    public String getSelectedFontFamily() {
        return selectedFont.resolve().getFamily();
    }

    /**
     * Fires a state changed event only if the font differs from the current one.
     */
    @Override
    public void setSelectedFont(DocumentFont font) {
        if (!selectedFont.equals(font)) {
            selectedFont = font;
            fireStateChanged();
        }
    }

    @Override
    public void addChangeListener(ChangeListener listener) {
        listenerList.add(ChangeListener.class, listener);
    }

    @Override
    public void removeChangeListener(ChangeListener listener) {
        listenerList.remove(ChangeListener.class, listener);
    }

    private void fireStateChanged() {
        var listeners = listenerList.getListenerList();

        for (var i = listeners.length - 2; i >= 0; i -= 2) {
            if (Objects.equals(listeners[i], ChangeListener.class)) {
                if (changeEvent == null) {
                    changeEvent = new ChangeEvent(this);
                }

                ((ChangeListener) listeners[i + 1]).stateChanged(changeEvent);
            }
        }
    }
}
