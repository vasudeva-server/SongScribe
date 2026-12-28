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

import songscribe.dom.TupletGrade;
import songscribe.ui.Mode;
import songscribe.ui.ZoomStop;
import songscribe.ui.action.UIAction.AppMenuAction;
import songscribe.ui.component.MainFrame;
import songscribe.ui.edit.EditModeManager;

/**
 * The commands of the main window and their action groups.
 *
 * <h2>Lifecycle</h2>
 * The actions live for the process; nothing tears them down.
 */
public final class Actions {

    public final ModeActions modeActions;
    public final CycleModeAction cycleModeAction;

    public final GraceNoteAction graceEighthNoteAction;
    public final DurationTypeAction eighthNoteAction;
    public final DurationTypeAction quarterNoteAction;
    public final DurationTypeAction halfNoteAction;

    public final ActionGroup<ElementTypeAction> durationActionGroup;

    public final DotAction dotAction;
    public final DotAction doubleDotAction;
    public final ActionGroup<DotAction> dotActionGroup;

    public final RestModeAction restAction;

    public final AccidentalAction flatAction;
    public final AccidentalAction doubleFlatAction;
    public final AccidentalAction naturalAction;
    public final AccidentalAction sharpAction;

    public final ActionGroup<AccidentalAction> accidentalActionGroup;

    public final List<BarTypeAction> repeatActions;
    public final List<BarTypeAction> barlineActions;
    public final FinalDoubleBarlineAction finalDoubleBarlineAction;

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

    public final TempoChangeAction tempoChangeAction;
    public final BeatChangeAction beatChangeAction;
    public final AnnotationAction annotationAction;
    public final KeyChangeAction keyChangeAction;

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

    private final List<AppMenuAction> appMenuActions;

    /**
     * Called once per process. Requires {@code mainFrame} to hold its score view, and
     * {@link EditModeManager#init} to have run.
     */
    public Actions(MainFrame mainFrame) {
        modeActions = ModeActions.create(mainFrame);
        register(modeActions.of(Mode.SELECT));
        register(modeActions.of(Mode.EDIT));
        cycleModeAction = register(CycleModeAction.createAction(mainFrame, modeActions));

        graceEighthNoteAction = register(GraceNoteAction.createAction(mainFrame));
        var thirtySecondNoteAction = register(DurationTypeAction.createThirtySecondNoteAction(mainFrame));
        var sixteenthNoteAction = register(DurationTypeAction.createSixteenthNoteAction(mainFrame));
        eighthNoteAction = register(DurationTypeAction.createEighthNoteAction(mainFrame));
        quarterNoteAction = register(DurationTypeAction.createQuarterNoteAction(mainFrame));
        halfNoteAction = register(DurationTypeAction.createHalfNoteAction(mainFrame));
        var wholeNoteAction = register(DurationTypeAction.createWholeNoteAction(mainFrame));

        durationActionGroup = new ActionGroup<>(
            graceEighthNoteAction,
            thirtySecondNoteAction,
            sixteenthNoteAction,
            eighthNoteAction,
            quarterNoteAction,
            halfNoteAction,
            wholeNoteAction
        );

        dotAction = register(DotAction.createDotAction(mainFrame));
        doubleDotAction = register(DotAction.createDoubleDotAction(mainFrame));
        dotActionGroup = new ActionGroup<>(dotAction, doubleDotAction);

        restAction = register(RestModeAction.createAction(mainFrame));

        flatAction = register(AccidentalAction.createFlatAction(mainFrame));
        doubleFlatAction = register(AccidentalAction.createDoubleFlatAction(mainFrame));
        naturalAction = register(AccidentalAction.createNaturalAction(mainFrame));
        sharpAction = register(AccidentalAction.createSharpAction(mainFrame));
        var doubleSharpAction = register(AccidentalAction.createDoubleSharpAction(mainFrame));
        accidentalActionGroup = new ActionGroup<>(
            doubleFlatAction,
            flatAction,
            naturalAction,
            sharpAction,
            doubleSharpAction
        );

        repeatActions = List.of(
            register(BarTypeAction.createLeftRepeatAction(mainFrame)),
            register(BarTypeAction.createRightRepeatAction(mainFrame)),
            register(BarTypeAction.createLeftRightRepeatAction(mainFrame))
        );
        finalDoubleBarlineAction = register(FinalDoubleBarlineAction.createAction(mainFrame));
        barlineActions = List.of(
            register(BarTypeAction.createDoubleBarlineAction(mainFrame)),
            register(BarTypeAction.createSingleBarlineAction(mainFrame))
        );
        breathMarkAction = register(BreathMarkAction.createAction(mainFrame));

        makeEndingAction = register(new FirstSecondEndingAction(mainFrame));
        accentAction = register(ArticulationAction.createAccentAction(mainFrame));
        staccatoAction = register(ArticulationAction.createStaccatoAction(mainFrame));

        toggleBeamAction = register(ToggleNotationAction.createBeamAction(mainFrame));
        toggleTieAction = register(ToggleNotationAction.createTieAction(mainFrame));
        glissandoAction = register(ToggleNotationAction.createGlissandoAction(mainFrame));
        fallAction = register(ToggleNotationAction.createFallAction(mainFrame));

        tupletActions = Arrays.stream(TupletGrade.values())
            .map(grade -> register(TupletAction.createAction(mainFrame, grade)))
            .toList();

        flipStemDirectionAction = register(StemDirectionAction.createFlipAction(mainFrame));
        autoStemDirectionAction = register(StemDirectionAction.createAutoAction(mainFrame));
        editLyricAction = register(EditLyricAction.createAction(mainFrame));
        trillAction = register(TrillAction.createAction(mainFrame));

        hairpinCrescendoAction = register(HairpinAction.createCrescendoAction(mainFrame));
        hairpinDiminuendoAction = register(HairpinAction.createDiminuendoAction(mainFrame));

        dynamicMarkingActionGroup = new ActionGroup<>(
            register(DynamicMarkingAction.createPianissimoAction(mainFrame)),
            register(DynamicMarkingAction.createPianoAction(mainFrame)),
            register(DynamicMarkingAction.createMezzoPianoAction(mainFrame)),
            register(DynamicMarkingAction.createMezzoForteAction(mainFrame)),
            register(DynamicMarkingAction.createForteAction(mainFrame)),
            register(DynamicMarkingAction.createFortissimoAction(mainFrame))
        );

        tempoChangeAction = register(TempoChangeAction.createAction(mainFrame));
        beatChangeAction = register(BeatChangeAction.createAction(mainFrame));
        annotationAction = register(AnnotationAction.createAction(mainFrame));
        keyChangeAction = register(KeyChangeAction.createAction(mainFrame));
        staffAnnotationActions = List.of(
            tempoChangeAction,
            beatChangeAction,
            annotationAction,
            keyChangeAction
        );

        fermataAction = register(FermataAction.createAction(mainFrame));
        preferencesAction = register(PreferencesOpenAction.createAction(mainFrame));
        songSettingsAction = register(SongSettingsOpenAction.createAction(mainFrame));
        aboutAction = register(AboutOpenAction.createAction(mainFrame));

        newAction = register(NewAction.createAction(mainFrame));
        openAction = register(OpenAction.createAction(mainFrame));
        closeWindowAction = register(QuitAction.createCloseWindowAction(mainFrame));
        saveAction = register(SaveAction.createAction(mainFrame));
        saveAsAction = register(SaveAsAction.createAction(mainFrame));
        revertToSavedAction = register(RevertToSavedAction.createAction(mainFrame));

        printAction = register(PrintAction.createAction(mainFrame));
        clearRecentsAction = register(ClearRecentsAction.createAction(mainFrame));

        undoAction = register(UndoAction.createAction(mainFrame));
        redoAction = register(RedoAction.createAction(mainFrame));

        cutAction = register(CutAction.createAction(mainFrame));
        copyAction = register(CopyAction.createAction(mainFrame));
        pasteAction = register(PasteAction.createAction(mainFrame));
        deleteAction = register(DeleteAction.createAction(mainFrame));
        selectAllElementsAction = register(SelectAllElementsAction.createAction(mainFrame));
        deselectAction = register(DeselectAction.createAction(mainFrame));

        addLineAction = register(InsertLineAction.createAddLineAction(mainFrame));
        insertLineBeforeAction = register(InsertLineAction.createInsertLineBeforeAction(mainFrame));
        insertLineAfterAction = register(InsertLineAction.createInsertLineAfterAction(mainFrame));

        zoomInAction = register(ZoomAction.createZoomInAction(mainFrame));
        zoomOutAction = register(ZoomAction.createZoomOutAction(mainFrame));
        zoomStopActions = Arrays.stream(ZoomStop.values())
            .map(stop -> register(ZoomStopAction.createAction(mainFrame, stop)))
            .toList();

        minimizeWindowAction = register(MinimizeWindowAction.createAction(mainFrame));
        zoomWindowAction = register(ZoomWindowAction.createAction(mainFrame));
        focusScoreAction = register(FocusScoreAction.createAction(mainFrame));
        toggleMessagesAction = register(ToggleMessagesAction.createAction(mainFrame));

        appMenuActions = registeredActions.stream()
            .filter(AppMenuAction.class::isInstance)
            .map(AppMenuAction.class::cast)
            .toList();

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

    public List<AppMenuAction> getAppMenuActions() {
        return appMenuActions;
    }
}
