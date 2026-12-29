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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import songscribe.dom.TupletGrade;
import songscribe.ui.Mode;
import songscribe.ui.ZoomStop;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * The commands of the main window.
 *
 * <h2>Lifecycle</h2>
 * An instance lives for the process and cannot be disposed.
 */
public final class Actions {

    public final ModeActions modeActions;
    public final CycleModeAction cycleModeAction;

    public final ActionGroup<ElementTypeAction> durationActionGroup;

    public final DotAction dotAction;
    public final ActionGroup<DotAction> dotActionGroup;

    public final RestModeAction restAction;

    public final AccidentalAction flatAction;
    public final AccidentalAction doubleFlatAction;
    public final AccidentalAction naturalAction;
    public final AccidentalAction sharpAction;

    public final ActionGroup<AccidentalAction> accidentalActionGroup;

    public final List<BarTypeAction> repeatActions;
    public final List<BarTypeAction> drawableBarlineActions;
    public final FinalDoubleBarlineAction finalDoubleBarlineAction;
    public final List<SelectableUIAction> barlineActions;

    public final BreathMarkAction breathMarkAction;

    public final FirstSecondEndingAction makeEndingAction;
    public final ArticulationAction accentAction;
    public final ArticulationAction staccatoAction;

    public final ToggleNotationAction toggleBeamAction;
    public final ToggleNotationAction toggleTieAction;
    public final ToggleNotationAction glissandoAction;
    public final ToggleNotationAction fallAction;

    public final List<TupletAction> tupletActions;

    public final StemDirectionAction flipStemDirectionAction;
    public final StemDirectionAction autoStemDirectionAction;
    public final EditLyricAction editLyricAction;
    public final TrillAction trillAction;

    public final HairpinAction hairpinCrescendoAction;
    public final HairpinAction hairpinDiminuendoAction;

    public final ActionGroup<DynamicMarkingAction> dynamicMarkingActionGroup;

    public final List<UIAction> staffAnnotationActions;
    public final FermataAction fermataAction;

    public final PreferencesOpenAction preferencesAction;
    public final SongSettingsOpenAction songSettingsAction;
    public final AboutOpenAction aboutAction;

    public final NewAction newAction;
    public final OpenAction openAction;
    public final QuitAction closeWindowAction;
    public final SaveAction saveAction;
    public final SaveAsAction saveAsAction;
    public final RevertToSavedAction revertToSavedAction;

    public final PrintAction printAction;
    public final ClearRecentsAction clearRecentsAction;

    public final UndoAction undoAction;
    public final RedoAction redoAction;

    public final CutAction cutAction;
    public final CopyAction copyAction;
    public final PasteAction pasteAction;
    public final DeleteAction deleteAction;
    public final SelectAllElementsAction selectAllElementsAction;
    public final DeselectAction deselectAction;

    public final InsertLineAction addLineAction;
    public final InsertLineAction insertLineBeforeAction;
    public final InsertLineAction insertLineAfterAction;

    public final ZoomAction zoomInAction;
    public final ZoomAction zoomOutAction;
    private final List<ZoomStopAction> zoomStopActions;

    public final MinimizeWindowAction minimizeWindowAction;
    public final ZoomWindowAction zoomWindowAction;
    public final FocusScoreAction focusScoreAction;
    public final ToggleMessagesAction toggleMessagesAction;

    private final List<UIAction> registeredActions = new ArrayList<>();

    /**
     * Called once per process. Requires {@code mainFrame} to hold its score view.
     */
    public Actions(MainFrame mainFrame, MessageCenter messageCenter) {
        modeActions = ModeActions.create(mainFrame, messageCenter);
        register(modeActions.of(Mode.SELECT));
        register(modeActions.of(Mode.EDIT));
        cycleModeAction = register(CycleModeAction.createAction(mainFrame, messageCenter, modeActions));

        var graceEighthNoteAction = register(GraceNoteAction.createAction(mainFrame, messageCenter));
        var thirtySecondNoteAction =
            register(DurationTypeAction.createThirtySecondNoteAction(mainFrame, messageCenter));
        var sixteenthNoteAction = register(DurationTypeAction.createSixteenthNoteAction(mainFrame, messageCenter));
        var eighthNoteAction = register(DurationTypeAction.createEighthNoteAction(mainFrame, messageCenter));
        var quarterNoteAction = register(DurationTypeAction.createQuarterNoteAction(mainFrame, messageCenter));
        var halfNoteAction = register(DurationTypeAction.createHalfNoteAction(mainFrame, messageCenter));
        var wholeNoteAction = register(DurationTypeAction.createWholeNoteAction(mainFrame, messageCenter));

        durationActionGroup = new ActionGroup<>(
            graceEighthNoteAction,
            thirtySecondNoteAction,
            sixteenthNoteAction,
            eighthNoteAction,
            quarterNoteAction,
            halfNoteAction,
            wholeNoteAction
        );

        dotAction = register(DotAction.createDotAction(mainFrame, messageCenter));
        var doubleDotAction = register(DotAction.createDoubleDotAction(mainFrame, messageCenter));
        dotActionGroup = new ActionGroup<>(dotAction, doubleDotAction);

        restAction = register(RestModeAction.createAction(mainFrame, messageCenter));

        flatAction = register(AccidentalAction.createFlatAction(mainFrame, messageCenter));
        doubleFlatAction = register(AccidentalAction.createDoubleFlatAction(mainFrame, messageCenter));
        naturalAction = register(AccidentalAction.createNaturalAction(mainFrame, messageCenter));
        sharpAction = register(AccidentalAction.createSharpAction(mainFrame, messageCenter));
        var doubleSharpAction = register(AccidentalAction.createDoubleSharpAction(mainFrame, messageCenter));
        accidentalActionGroup = new ActionGroup<>(
            doubleFlatAction,
            flatAction,
            naturalAction,
            sharpAction,
            doubleSharpAction
        );

        repeatActions = List.of(
            register(BarTypeAction.createLeftRepeatAction(mainFrame, messageCenter)),
            register(BarTypeAction.createRightRepeatAction(mainFrame, messageCenter)),
            register(BarTypeAction.createLeftRightRepeatAction(mainFrame, messageCenter))
        );
        finalDoubleBarlineAction = register(FinalDoubleBarlineAction.createAction(mainFrame, messageCenter));
        drawableBarlineActions = List.of(
            register(BarTypeAction.createDoubleBarlineAction(mainFrame, messageCenter)),
            register(BarTypeAction.createSingleBarlineAction(mainFrame, messageCenter))
        );
        barlineActions = Stream.<SelectableUIAction>concat(
            drawableBarlineActions.stream(), Stream.of(finalDoubleBarlineAction)).toList();
        breathMarkAction = register(BreathMarkAction.createAction(mainFrame, messageCenter));

        makeEndingAction = register(new FirstSecondEndingAction(mainFrame, messageCenter));
        accentAction = register(ArticulationAction.createAccentAction(mainFrame, messageCenter));
        staccatoAction = register(ArticulationAction.createStaccatoAction(mainFrame, messageCenter));

        toggleBeamAction = register(ToggleNotationAction.createBeamAction(mainFrame, messageCenter));
        toggleTieAction = register(ToggleNotationAction.createTieAction(mainFrame, messageCenter));
        glissandoAction = register(ToggleNotationAction.createGlissandoAction(mainFrame, messageCenter));
        fallAction = register(ToggleNotationAction.createFallAction(mainFrame, messageCenter));

        tupletActions = Arrays.stream(TupletGrade.values())
            .map(grade -> register(TupletAction.createAction(mainFrame, messageCenter, grade)))
            .toList();

        flipStemDirectionAction = register(StemDirectionAction.createFlipAction(mainFrame, messageCenter));
        autoStemDirectionAction = register(StemDirectionAction.createAutoAction(mainFrame, messageCenter));
        editLyricAction = register(EditLyricAction.createAction(mainFrame, messageCenter));
        trillAction = register(TrillAction.createAction(mainFrame, messageCenter));

        hairpinCrescendoAction = register(HairpinAction.createCrescendoAction(mainFrame, messageCenter));
        hairpinDiminuendoAction = register(HairpinAction.createDiminuendoAction(mainFrame, messageCenter));

        dynamicMarkingActionGroup = new ActionGroup<>(
            register(DynamicMarkingAction.createPianissimoAction(mainFrame, messageCenter)),
            register(DynamicMarkingAction.createPianoAction(mainFrame, messageCenter)),
            register(DynamicMarkingAction.createMezzoPianoAction(mainFrame, messageCenter)),
            register(DynamicMarkingAction.createMezzoForteAction(mainFrame, messageCenter)),
            register(DynamicMarkingAction.createForteAction(mainFrame, messageCenter)),
            register(DynamicMarkingAction.createFortissimoAction(mainFrame, messageCenter))
        );

        staffAnnotationActions = List.of(
            register(TempoChangeAction.createAction(mainFrame, messageCenter)),
            register(BeatChangeAction.createAction(mainFrame, messageCenter)),
            register(AnnotationAction.createAction(mainFrame, messageCenter)),
            register(KeyChangeAction.createAction(mainFrame, messageCenter))
        );

        fermataAction = register(FermataAction.createAction(mainFrame, messageCenter));
        preferencesAction = register(PreferencesOpenAction.createAction(mainFrame, messageCenter));
        songSettingsAction = register(SongSettingsOpenAction.createAction(mainFrame, messageCenter));
        aboutAction = register(AboutOpenAction.createAction(mainFrame, messageCenter));

        newAction = register(NewAction.createAction(mainFrame, messageCenter));
        openAction = register(OpenAction.createAction(mainFrame, messageCenter));
        closeWindowAction = register(QuitAction.createCloseWindowAction(mainFrame, messageCenter));
        saveAction = register(SaveAction.createAction(mainFrame, messageCenter));
        saveAsAction = register(SaveAsAction.createAction(mainFrame, messageCenter));
        revertToSavedAction = register(RevertToSavedAction.createAction(mainFrame, messageCenter));

        printAction = register(PrintAction.createAction(mainFrame, messageCenter));
        clearRecentsAction = register(ClearRecentsAction.createAction(mainFrame, messageCenter));

        undoAction = register(UndoAction.createAction(mainFrame, messageCenter));
        redoAction = register(RedoAction.createAction(mainFrame, messageCenter));

        cutAction = register(CutAction.createAction(mainFrame, messageCenter));
        copyAction = register(CopyAction.createAction(mainFrame, messageCenter));
        pasteAction = register(PasteAction.createAction(mainFrame, messageCenter));
        deleteAction = register(DeleteAction.createAction(mainFrame, messageCenter));
        selectAllElementsAction = register(SelectAllElementsAction.createAction(mainFrame, messageCenter));
        deselectAction = register(DeselectAction.createAction(mainFrame, messageCenter));

        addLineAction = register(InsertLineAction.createAddLineAction(mainFrame, messageCenter));
        insertLineBeforeAction = register(InsertLineAction.createInsertLineBeforeAction(mainFrame, messageCenter));
        insertLineAfterAction = register(InsertLineAction.createInsertLineAfterAction(mainFrame, messageCenter));

        zoomInAction = register(ZoomAction.createZoomInAction(mainFrame, messageCenter));
        zoomOutAction = register(ZoomAction.createZoomOutAction(mainFrame, messageCenter));
        zoomStopActions = Arrays.stream(ZoomStop.values())
            .map(stop -> register(ZoomStopAction.createAction(mainFrame, messageCenter, stop)))
            .toList();

        minimizeWindowAction = register(MinimizeWindowAction.createAction(mainFrame, messageCenter));
        zoomWindowAction = register(ZoomWindowAction.createAction(mainFrame, messageCenter));
        focusScoreAction = register(FocusScoreAction.createAction(mainFrame, messageCenter));
        toggleMessagesAction = register(ToggleMessagesAction.createAction(mainFrame, messageCenter));

        mainFrame.getScoreView().getActionReflector().setActions(Collections.unmodifiableList(registeredActions));
    }

    private <A extends UIAction> A register(A action) {
        action.updateEnabledState();
        registeredActions.add(action);
        return action;
    }

    public ZoomStopAction zoomStopAction(ZoomStop stop) {
        return zoomStopActions.get(stop.ordinal());
    }

    public TupletAction tupletAction(TupletGrade grade) {
        return tupletActions.get(grade.ordinal());
    }
}
