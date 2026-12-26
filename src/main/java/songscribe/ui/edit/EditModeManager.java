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

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.error.RuntimeError;
import songscribe.message.MessageCenter;
import songscribe.message.notification.PreviewElementDidChangeNotification;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.NoteEntrySelection;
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

    private final ScoreView scoreView;
    private final GraceModeManager graceModeManager;
    private final InsertionPointMode insertionPointMode;
    private final PasteModeManager pasteModeManager;

    private boolean previewElementIsVisible = false;

    @Nullable
    private StaffElement previewElement = null;

    private EditModeManager(ScoreView scoreView) {
        this.scoreView = scoreView;
        graceModeManager = new GraceModeManager(scoreView.getActionReflector());
        insertionPointMode = new InsertionPointMode(scoreView);
        pasteModeManager = new PasteModeManager(scoreView, insertionPointMode);
    }

    public static GraceModeManager getGraceModeManager() {
        return instance().graceModeManager;
    }

    public static InsertionPointMode getInsertionPointMode() {
        return instance().insertionPointMode;
    }

    public static PasteModeManager getPasteModeManager() {
        return instance().pasteModeManager;
    }

    public static boolean isPreviewElementVisible() {
        return instance().previewElementIsVisible;
    }

    /** Showing the preview reports no element to the status bar; {@link #previewElementDidMove} does. */
    public static void setPreviewElementVisible(boolean visible) {
        var manager = instance();

        if (manager.previewElementIsVisible == visible) {
            return;
        }

        manager.previewElementIsVisible = visible;

        if (!visible) {
            MessageCenter.post(new PreviewElementDidChangeNotification(null));
        }
    }

    /** Null if no preview element is set. */
    @Nullable
    public static StaffElement getPreviewElement() {
        return instance().previewElement;
    }

    /**
     * A new element takes the staff position of the preview note that it replaces. The preview is
     * not placed. Inside an edit, the change of the song then places it. Elsewhere, the preview
     * must be placed once the layout of the changed line is discarded.
     *
     * @param element null to clear it
     */
    public static void setPreviewElement(@Nullable StaffElement element) {
        var manager = instance();

        if (element != null && manager.previewElement instanceof NoteElement currentNote) {
            PreviewElementManager.moveToStaffPosition(element, currentNote.getStaffPosition());
        }

        manager.previewElement = element;
        MessageCenter.post(new PreviewElementDidChangeNotification(null));
    }

    /**
     * Call once the preview element is placed where the mouse hovers. A hidden preview is not
     * reported.
     */
    public static void previewElementDidMove() {
        var manager = instance();

        if (manager.previewElementIsVisible) {
            MessageCenter.post(new PreviewElementDidChangeNotification(manager.previewElement));
        }
    }

    public static boolean hasPreviewElement() {
        return instance().previewElement != null;
    }

    /**
     * Call it while the song of a waiting grace note is still the one that the score shows, because
     * the removal of the grace note changes that song.
     */
    public static void cancelWaitingElement() {
        getGraceModeManager().cancel();
        getInsertionPointMode().cancel();
    }

    /**
     * For a placement that the edit in progress records. One that no edit records goes through
     * {@link #elementWasPlacedProvisionally}. The element becomes that of {@link LastInsertion#get}
     * when the edit commits. A refused edit leaves the preview element as it was.
     *
     * @param elementIndex the index the placed element has now
     */
    public static void elementWasPlaced(Line line, int elementIndex) {
        var placedElement = line.getElement(elementIndex);

        line.getSong().whenAccepted(() -> {
            LastInsertion.arm(placedElement);
            renewPreviewElement();
            playPlacedNote(placedElement);
        });
    }

    /**
     * For a placement that no edit records. The element does not become the last insertion. The
     * preview is not placed, because no song change follows: discard the layout of the line, then
     * place the preview.
     *
     * @param elementIndex the index the placed element has now
     */
    public static void elementWasPlacedProvisionally(Line line, int elementIndex) {
        renewPreviewElement();
        playPlacedNote(line.getElement(elementIndex));
    }

    private static void renewPreviewElement() {
        var manager = instance();
        var placedFrom = Objects.requireNonNull(manager.previewElement);
        var renewed = NoteEntrySelection.newElement(placedFrom.getType());

        // This runs before the layout of the line is discarded, so nothing here may ask what is
        // under the pointer: the layout does not hold the placed element yet. After an edit, the
        // handler of the song change in PreviewElementManager places the preview. After a
        // provisional placement, the caller does, once it has discarded the layout.
        setPreviewElement(renewed);
        manager.scoreView.repaint();
    }

    private static void playPlacedNote(StaffElement placedElement) {
        if (placedElement instanceof NoteElement note && Prefs.get(PrefsKey.PLAY_INSERTED_NOTE)) {
            new NotePreview(note.getPitch(), MidiController.chosenProgram()).start();
        }
    }
}
