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

import java.util.ArrayList;
import java.util.List;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.dom.StaffElement;
import songscribe.error.RuntimeError;
import songscribe.message.MessageCenter;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.message.notification.PreviewElementDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.Actions;
import songscribe.ui.component.ScoreView;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.NotePreview;

/**
 * Manages edit mode state for the ScoreView.
 */
public final class EditModeManager {

    /** A placed element that is in a line. */
    public record Insertion(StaffElement element) {

        public Line line() {
            return element.requireParentLine();
        }

        public int elementIndex() {
            return line().getElementIndex(element);
        }
    }

    @Nullable
    private static EditModeManager INSTANCE = null;

    /** Must be called exactly once, during ScoreView construction. */
    public static void init(ScoreActions scoreActions, ScoreView scoreView) {
        INSTANCE = new EditModeManager(scoreActions, scoreView);
    }

    private static EditModeManager instance() {
        if (INSTANCE == null) {
            throw RuntimeError.exit("EditModeManager not initialized — call init() first");
        }

        return INSTANCE;
    }

    private final ScoreActions scoreActions;
    private final GraceModeManager graceModeManager;
    private final InsertionPointMode insertionPointMode;
    private final PasteModeManager pasteModeManager;

    private boolean previewElementIsVisible = false;

    @Nullable
    private StaffElement previewElement = null;

    // The insertion armed by the placement code, still inside the modification bracket.
    // It is promoted to lastInsertion when the bracket closes and the song change arrives.
    @Nullable
    private Insertion pendingInsertion = null;

    // The most recent song change that was a placement, or null if the most recent
    // song change was anything else.
    @Nullable
    private Insertion lastInsertion = null;

    private EditModeManager(ScoreActions scoreActions, ScoreView scoreView) {
        this.scoreActions = scoreActions;
        graceModeManager = new GraceModeManager(scoreView.getActionReflector());
        insertionPointMode = new InsertionPointMode(scoreView);
        pasteModeManager = new PasteModeManager(scoreView, insertionPointMode);
        MessageSubscription.addProcessListener(this);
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

    public static void setPreviewElementVisible(boolean visible) {
        var manager = instance();

        if (manager.previewElementIsVisible == visible) {
            return;
        }

        manager.previewElementIsVisible = visible;
        MessageCenter.post(new PreviewElementDidChangeNotification(visible ? manager.previewElement : null));
    }

    /** Null if no preview element is set. */
    @Nullable
    public static StaffElement getPreviewElement() {
        return instance().previewElement;
    }

    /** @param previewElement null to clear it */
    public static void setPreviewElement(@Nullable StaffElement previewElement) {
        instance().previewElement = previewElement;
        MessageCenter.post(new PreviewElementDidChangeNotification(previewElement));
    }

    /**
     * For the preview element moved to the place the mouse hovers. Only a visible preview is
     * reported, with its place; a hidden one leaves the status bar as
     * {@link #setPreviewElementVisible} left it.
     *
     * @param index the insertion index the mouse hovers on {@code line}
     */
    public static void previewElementDidMove(Line line, int index) {
        var manager = instance();
        var previewElement = manager.previewElement;

        if (previewElement != null && manager.previewElementIsVisible) {
            MessageCenter.post(new PreviewElementDidChangeNotification(previewElement, line, index));
        }
    }

    public static boolean hasPreviewElement() {
        return instance().previewElement != null;
    }

    /** Null if the most recent song change was not a placement. */
    @Nullable
    public static Insertion getLastInsertion() {
        return instance().lastInsertion;
    }

    /**
     * For a caller that has already watched an edit commit, so the notification that cleared
     * the slot has been delivered. Placement goes through {@link #elementWasPlaced} instead,
     * because it has to name its target from inside the bracket.
     */
    public static void setLastInsertion(Insertion insertion) {
        instance().lastInsertion = insertion;
    }

    /**
     * Only call this on a path that is certain to commit: the next song change of any kind
     * promotes an unclaimed pending insertion, which would then resurface as a stale target.
     */
    private static void armInsertion(StaffElement element) {
        instance().pendingInsertion = new Insertion(element);
    }

    void resetInsertions() {
        pendingInsertion = null;
        lastInsertion = null;
    }

    /**
     * Falls back to a default type when neither action group has a selection, because a delete
     * can leave both deselected, and edit mode would then have no preview element and no way to
     * recreate one.
     */
    public static StaffElement makePreviewElement() {
        var elementType = ElementType.CROTCHET;
        var durationAction = Actions.DURATION_ACTION_GROUP.getSelected();

        if (durationAction != null) {
            elementType = durationAction.getType();
        } else {
            var barAction = Actions.NON_DURATION_ACTION_GROUP.getSelected();

            if (barAction != null) {
                elementType = barAction.getType();
            }
        }

        return makePreviewElement(elementType);
    }

    public static StaffElement makePreviewElement(ElementType elementType) {
        var type = elementType;

        if (Actions.REST_ACTION.isSelected() && elementType.isPitchedNote()) {
            type = elementType.toRest();
        }

        var previewElement = type.newInstance();
        decorate(previewElement);
        return previewElement;
    }

    /**
     * Only a note and a rest can be decorated; a barline, a repeat, a breath mark and a key
     * change carry no dots, accidentals or articulations, and are left as they are.
     *
     * @param element on no line
     */
    public static void decorate(StaffElement element) {
        var dotAction = Actions.DOT_ACTION_GROUP.getSelected();
        var dots = dotAction != null ? dotAction.dots() : Dots.NONE;

        switch (element) {
            case NoteElement note -> ElementWrite.writeDetached(note, selectedNoteDecorations(dots));
            case RestElement rest -> ElementWrite.writeDetached(rest, new ElementWrite.SetDots<>(dots));
            default -> {
            }
        }
    }

    private static List<ElementWrite<NoteElement>> selectedNoteDecorations(Dots dots) {
        var writes = new ArrayList<ElementWrite<NoteElement>>();
        writes.add(new ElementWrite.SetDots<>(dots));
        var accidentalAction = Actions.ACCIDENTAL_ACTION_GROUP.getSelected();

        if (accidentalAction != null) {
            writes.add(new ElementWrite.Choose(accidentalAction.getAccidental()));
        } else {
            writes.add(new ElementWrite.Adopt());
        }

        writes.add(new ElementWrite.ClearArticulations());

        if (Actions.ACCENT_ACTION.isSelected()) {
            writes.add(new ElementWrite.PutArticulation(new Articulation(ArticulationType.ACCENT)));
        }

        if (Actions.STACCATO_ACTION.isSelected()) {
            writes.add(new ElementWrite.PutArticulation(new Articulation(ArticulationType.STACCATO)));
        }

        return writes;
    }

    /**
     * For a placement that the edit in progress records. One that no edit records goes through
     * {@link #elementWasPlacedProvisionally}. A refused edit leaves the preview element as it was.
     *
     * @param elementIndex the index the placed element has now
     */
    public static void elementWasPlaced(Line line, int elementIndex) {
        var placedElement = line.getElement(elementIndex);

        line.getSong().whenAccepted(() -> {
            armInsertion(placedElement);
            renewPreviewElement(placedElement);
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
        renewPreviewElement(line.getElement(elementIndex));
    }

    private static void renewPreviewElement(StaffElement placedElement) {
        var inst = instance();

        if (inst.previewElement == null) {
            return;
        }

        var playedNote = placedElement instanceof NoteElement note && Prefs.getBoolean(PrefsKey.PLAY_INSERTED_NOTE)
            ? note
            : null;

        var renewed = inst.previewElement.getType().newInstance();
        decorate(renewed);

        // This runs before the layout of the line is discarded, so nothing here may ask what is
        // under the pointer: the layout does not hold the placed element yet. After an edit, the
        // handler of the song change in PreviewElementManager places the preview. After a
        // provisional placement, the caller does, once it has discarded the layout.
        inst.scoreActions.replacePreviewElement(renewed);
        inst.scoreActions.repaint();

        if (playedNote != null) {
            new NotePreview(playedNote.getPitch(), MidiController.chosenProgram()).start();
        }
    }

    // The message handlers must operate on `this` and never call instance(): a message can
    // arrive before init() has assigned INSTANCE, which would abort the application.

    @Handler
    public void songDidChange(SongDidChangeNotification message) {
        var pending = pendingInsertion;
        pendingInsertion = null;

        // A rule that ran as the edit closed can have deleted the placed element.
        lastInsertion = pending != null && pending.element().getParentLine() != null ? pending : null;
    }

    @Handler
    public void modeDidChange(ModeDidChangeNotification message) {
        resetInsertions();
    }

    @Handler
    public void documentDidLoad(DocumentDidLoadNotification message) {
        resetInsertions();
    }

}
