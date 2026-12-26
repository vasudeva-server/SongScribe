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

package songscribe.ui.edit;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.error.RuntimeError;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.NotePreview;

/**
 * The edit mode of the score. Call {@link #init} before any other member.
 */
public final class EditModeManager {

    @Nullable
    private static EditModeManager INSTANCE = null;

    /** Call once. */
    public static void init(ScoreView scoreView) {
        INSTANCE = new EditModeManager(scoreView);
    }

    private static EditModeManager instance() {
        if (INSTANCE == null) {
            throw RuntimeError.exit("EditModeManager not initialized — call init() first");
        }

        return INSTANCE;
    }

    private final GraceEntry graceEntry;
    private final InsertionPointMode insertionPointMode;
    private final PastePlacement pastePlacement;

    private EditModeManager(ScoreView scoreView) {
        graceEntry = new GraceEntry(scoreView.getActionReflector());
        insertionPointMode = new InsertionPointMode(scoreView);
        pastePlacement = new PastePlacement(scoreView, insertionPointMode);
    }

    public static GraceEntry getGraceEntry() {
        return instance().graceEntry;
    }

    public static InsertionPointMode getInsertionPointMode() {
        return instance().insertionPointMode;
    }

    public static PastePlacement getPastePlacement() {
        return instance().pastePlacement;
    }

    /**
     * Call it while the song of a grace note that has no host yet is still the one that the score
     * shows, because the removal of the grace note changes that song.
     */
    public static void cancelGraceEntryAndPlacement() {
        getGraceEntry().cancel();
        getInsertionPointMode().cancel();
    }

    /**
     * For a placement that the edit in progress records. One that no edit records goes through
     * {@link #elementWasPlacedProvisionally}. The element becomes that of {@link LastInsertion#get}
     * when the edit commits. A refused edit leaves the preview element as it was.
     *
     * <p>The placed element was made from the preview element, which must still be set when the edit
     * commits, because the next preview is an element of the same type.
     *
     * @param elementIndex the index the placed element has now
     */
    public static void elementWasPlaced(Line line, int elementIndex) {
        var placedElement = line.getElement(elementIndex);

        line.getSong().whenAccepted(() -> {
            LastInsertion.arm(placedElement);
            PreviewElementManager.renewPreviewElement();
            playPlacedNote(placedElement);
        });
    }

    /**
     * For a placement that no edit records. The element does not become the last insertion. The
     * preview is not placed, because no song change follows: discard the layout of the line, then
     * place the preview.
     *
     * <p>The placed element was made from the preview element, which must still be set.
     *
     * @param elementIndex the index the placed element has now
     */
    public static void elementWasPlacedProvisionally(Line line, int elementIndex) {
        PreviewElementManager.renewPreviewElement();
        playPlacedNote(line.getElement(elementIndex));
    }

    private static void playPlacedNote(StaffElement placedElement) {
        if (placedElement instanceof NoteElement note && Prefs.get(PrefsKey.PLAY_INSERTED_NOTE)) {
            new NotePreview(note.getPitch(), MidiController.chosenProgram()).start();
        }
    }
}
