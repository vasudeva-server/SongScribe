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
package songscribe.ui.playback;

import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;

/**
 * The sound with which the app answers an act of the user on a note. The user can turn it off for
 * each kind of act.
 */
public enum NoteFeedback {

    SELECTED(PrefsKey.PLAY_SELECTED_NOTE),
    INSERTED(PrefsKey.PLAY_INSERTED_NOTE);

    private final PrefsKey<Boolean> preference;

    NoteFeedback(PrefsKey<Boolean> preference) {
        this.preference = preference;
    }

    /**
     * Silent when the user turned this feedback off, for an element that is not a note, and while no
     * instruments are loaded. After an edit, call it when the edit has closed, because only then has
     * the song decided what the note sounds.
     */
    public void play(StaffElement element) {
        if (element instanceof NoteElement note
                && Prefs.get(preference)
                && MidiController.instruments().get() instanceof MidiController.InstrumentState.Loaded loaded) {
            loaded.preview().play(note.getPitch(), MidiController.chosenProgram());
        }
    }
}
