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

import songscribe.dom.Line;
import songscribe.ui.action.ActionReflector;
import songscribe.message.MessageCenter;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.playback.NoteFeedback;

/**
 * The edit mode of one score view. An instance lives for the process and cannot be disposed.
 */
public final class EditModeManager {

    private final EntryState entryState;
    private final GraceEntry graceEntry;
    private final InsertionPointMode insertionPointMode;
    private final PastePlacement pastePlacement;
    private final LastInsertion lastInsertion;

    private final PreviewElementManager previewManager;

    /**
     * @param entryState the one that {@code actionReflector} holds
     */
    public EditModeManager(
        ScoreView scoreView,
        EntryState entryState,
        ActionReflector actionReflector,
        PreviewElementManager previewManager,
        MessageCenter messageCenter
    ) {
        this.entryState = entryState;
        this.previewManager = previewManager;
        lastInsertion = new LastInsertion(messageCenter);
        graceEntry = new GraceEntry(actionReflector, previewManager, entryState, messageCenter);
        insertionPointMode = new InsertionPointMode(scoreView, messageCenter);
        pastePlacement = new PastePlacement(scoreView, insertionPointMode);
    }

    public EntryState getEntryState() {
        return entryState;
    }

    public GraceEntry getGraceEntry() {
        return graceEntry;
    }

    public InsertionPointMode getInsertionPointMode() {
        return insertionPointMode;
    }

    public PastePlacement getPastePlacement() {
        return pastePlacement;
    }

    public LastInsertion getLastInsertion() {
        return lastInsertion;
    }

    public boolean isGraceEntryOrPlacementInProgress() {
        return graceEntry.isInProgress() || insertionPointMode.isInProgress();
    }

    /**
     * Call it while the song of a grace note that has no host yet is still the one that the score
     * shows, because the removal of the grace note changes that song.
     */
    public void cancelGraceEntryAndPlacement() {
        getGraceEntry().cancel();
        getInsertionPointMode().cancel();
    }

    /**
     * For a placement that the edit in progress records. One that no edit records goes through
     * {@link #elementWasPlacedProvisionally}. The element becomes that of {@link LastInsertion#get}
     * when the edit commits. A refused edit leaves the preview element as it was.
     *
     * <p>The placed element was made from the preview element, which must still be set when the edit
     * commits, because the next preview takes its staff position.
     *
     * @param elementIndex the index the placed element has now
     */
    public void elementWasPlaced(Line line, int elementIndex) {
        var placedElement = line.getElement(elementIndex);

        line.getSong().whenAccepted(() -> {
            lastInsertion.arm(placedElement);
            previewManager.renewPreviewElement();
            NoteFeedback.INSERTED.play(placedElement);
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
    public void elementWasPlacedProvisionally(Line line, int elementIndex) {
        previewManager.renewPreviewElement();
        NoteFeedback.INSERTED.play(line.getElement(elementIndex));
    }
}
