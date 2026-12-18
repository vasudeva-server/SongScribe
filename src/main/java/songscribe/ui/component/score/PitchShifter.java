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

package songscribe.ui.component.score;

import java.util.LinkedHashSet;
import java.util.List;

import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.ProvisionalPitchShift;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.playback.PlayThread;

/**
 * Shifts the pitch of a range of notes as a single recorded mutation, for the arrow-key press.
 * {@link ProvisionalPitchShift} is the one definition of moving a selection's pitch, shared with
 * the mouse drag ({@link NoteDragHandler}).
 * <p>
 * A moved note has no pitch of its own at its new staff position: it adopts whatever the song's
 * chain walk decides is in force there once the shift is committed. There is no prompt and no fit
 * gate, because a pitch shift changes no element's horizontal extent. The anchor note is played
 * only after that walk has run, since only then is its sounding pitch known.
 */
public final class PitchShifter {

    private PitchShifter() {
    }

    /**
     * A tie chain reaching {@code line}'s edge through a cross-line tie pulls the partner note in
     * the adjacent line into the group, so both endpoints move together. The whole move, across
     * both lines, is one modification bracket, so one undo restores every note it touched.
     */
    public static void shiftPitch(Line line, ElementRange range, int deltaSp) {
        var notes = buildPitchShiftGroup(line, range);

        if (notes.isEmpty()) {
            return;
        }

        var shift = ProvisionalPitchShift.of(notes);
        var clampedDelta = shift.clamp(deltaSp);

        if (clampedDelta == 0) {
            return;
        }

        // The first note in the range is the arrow-key analog of the grabbed note in a
        // drag: the group's anchor, the only note played as feedback.
        var anchor = notes.getFirst();

        shift.moveBy(clampedDelta);
        shift.commit();

        // Played only now, after the song's chain walk run by commit has decided what the moved
        // anchor sounds. A drag fires this on mouse release; an arrow press has no release, so
        // fire it here to let the played note ring for its standard duration.
        if (Prefs.getBoolean(PrefsKey.PLAY_SELECTED_NOTE)) {
            var anchorLine = anchor.requireParentLine();

            PlayThread.sendNoteOn(anchor.getPitch());
            scheduleAnchorNoteOff(anchorLine, anchorLine.getElementIndex(anchor));
        }
    }

    /**
     * Call once a move is finalized and its chain walk has run, because the note-on that sounded
     * the anchor's post-walk pitch is left sustaining.
     */
    static void scheduleAnchorNoteOff(Line line, int anchorIndex) {
        if (Prefs.getBoolean(PrefsKey.PLAY_SELECTED_NOTE)) {
            new PlayThread(line.noteAt(anchorIndex).getPitch(), false).start();
        }
    }

    /**
     * Every note in the range, grace notes included, comes with its whole tie chain
     * ({@link NoteElement#tieChain()}), so tied notes move together, across lines too.
     */
    static List<NoteElement> buildPitchShiftGroup(Line line, ElementRange range) {
        // Collected by note identity, not index arithmetic: a tie's two notes can sit in two
        // different lines, so an index only ever means something once it is paired with the
        // line it belongs to.
        var groupNotes = new LinkedHashSet<NoteElement>();

        for (var element : line.getElements(range)) {
            if (element instanceof NoteElement note && note.getType().isNote()) {
                groupNotes.addAll(note.tieChain());
            }
        }

        return List.copyOf(groupNotes);
    }
}
