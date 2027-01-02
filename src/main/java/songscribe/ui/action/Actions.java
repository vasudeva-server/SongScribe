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
import songscribe.message.MessageCenter;
import songscribe.ui.Mode;
import songscribe.ui.ZoomStop;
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
    public final LineStartAction lineStartAction;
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

    public final PageSetupOpenAction pageSetupAction;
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
    public final FitPageAction fitPageAction;

    public final ShowHideAction showHideMarginsAction;
    public final ShowHideAction showHideCopyrightAction;
    public final PreferenceToggleAction alwaysShowPageNumbersAction;

    public final MinimizeWindowAction minimizeWindowAction;
    public final ZoomWindowAction zoomWindowAction;
    public final FocusScoreAction focusScoreAction;
    public final ToggleMessagesAction toggleMessagesAction;

    private final List<UIAction> registeredActions = new ArrayList<>();

    /**
     * Called once per process. Requires {@code mainFrame} to hold its score view.
     */
    public Actions(MainFrame mainFrame, MessageCenter messageCenter) {
        var context = new ActionContext(mainFrame, messageCenter);
        modeActions = ModeActions.create(context);
        register(modeActions.of(Mode.SELECT));
        register(modeActions.of(Mode.EDIT));
        cycleModeAction = register(CycleModeAction.createAction(context, modeActions));

        var graceEighthNoteAction = register(GraceNoteAction.createAction(context));
        var thirtySecondNoteAction =
            register(DurationTypeAction.createThirtySecondNoteAction(context));
        var sixteenthNoteAction = register(DurationTypeAction.createSixteenthNoteAction(context));
        var eighthNoteAction = register(DurationTypeAction.createEighthNoteAction(context));
        var quarterNoteAction = register(DurationTypeAction.createQuarterNoteAction(context));
        var halfNoteAction = register(DurationTypeAction.createHalfNoteAction(context));
        var wholeNoteAction = register(DurationTypeAction.createWholeNoteAction(context));

        durationActionGroup = new ActionGroup<>(
            graceEighthNoteAction,
            thirtySecondNoteAction,
            sixteenthNoteAction,
            eighthNoteAction,
            quarterNoteAction,
            halfNoteAction,
            wholeNoteAction
        );

        dotAction = register(DotAction.createDotAction(context));
        var doubleDotAction = register(DotAction.createDoubleDotAction(context));
        dotActionGroup = new ActionGroup<>(dotAction, doubleDotAction);

        restAction = register(RestModeAction.createAction(context));

        flatAction = register(AccidentalAction.createFlatAction(context));
        doubleFlatAction = register(AccidentalAction.createDoubleFlatAction(context));
        naturalAction = register(AccidentalAction.createNaturalAction(context));
        sharpAction = register(AccidentalAction.createSharpAction(context));
        var doubleSharpAction = register(AccidentalAction.createDoubleSharpAction(context));
        accidentalActionGroup = new ActionGroup<>(
            doubleFlatAction,
            flatAction,
            naturalAction,
            sharpAction,
            doubleSharpAction
        );

        repeatActions = List.of(
            register(BarTypeAction.createLeftRepeatAction(context)),
            register(BarTypeAction.createRightRepeatAction(context)),
            register(BarTypeAction.createLeftRightRepeatAction(context))
        );
        finalDoubleBarlineAction = register(FinalDoubleBarlineAction.createAction(context));
        drawableBarlineActions = List.of(
            register(BarTypeAction.createDoubleBarlineAction(context)),
            register(BarTypeAction.createSingleBarlineAction(context))
        );
        barlineActions = Stream.<SelectableUIAction>concat(
            drawableBarlineActions.stream(), Stream.of(finalDoubleBarlineAction)).toList();
        breathMarkAction = register(BreathMarkAction.createAction(context));

        makeEndingAction = register(new FirstSecondEndingAction(context));
        accentAction = register(ArticulationAction.createAccentAction(context));
        staccatoAction = register(ArticulationAction.createStaccatoAction(context));

        toggleBeamAction = register(ToggleNotationAction.createBeamAction(context));
        toggleTieAction = register(ToggleNotationAction.createTieAction(context));
        glissandoAction = register(ToggleNotationAction.createGlissandoAction(context));
        fallAction = register(ToggleNotationAction.createFallAction(context));

        tupletActions = Arrays.stream(TupletGrade.values())
            .map(grade -> register(TupletAction.createAction(context, grade)))
            .toList();

        flipStemDirectionAction = register(StemDirectionAction.createFlipAction(context));
        autoStemDirectionAction = register(StemDirectionAction.createAutoAction(context));
        editLyricAction = register(EditLyricAction.createAction(context));
        lineStartAction = register(LineStartAction.createAction(context));
        trillAction = register(TrillAction.createAction(context));

        hairpinCrescendoAction = register(HairpinAction.createCrescendoAction(context));
        hairpinDiminuendoAction = register(HairpinAction.createDiminuendoAction(context));

        dynamicMarkingActionGroup = new ActionGroup<>(
            register(DynamicMarkingAction.createPianissimoAction(context)),
            register(DynamicMarkingAction.createPianoAction(context)),
            register(DynamicMarkingAction.createMezzoPianoAction(context)),
            register(DynamicMarkingAction.createMezzoForteAction(context)),
            register(DynamicMarkingAction.createForteAction(context)),
            register(DynamicMarkingAction.createFortissimoAction(context))
        );

        staffAnnotationActions = List.of(
            register(TempoChangeAction.createAction(context)),
            register(BeatChangeAction.createAction(context)),
            register(AnnotationAction.createAction(context)),
            register(KeyChangeAction.createAction(context))
        );

        fermataAction = register(FermataAction.createAction(context));
        preferencesAction = register(PreferencesOpenAction.createAction(context));
        songSettingsAction = register(SongSettingsOpenAction.createAction(context));
        aboutAction = register(AboutOpenAction.createAction(context));

        newAction = register(NewAction.createAction(context));
        openAction = register(OpenAction.createAction(context));
        closeWindowAction = register(QuitAction.createCloseWindowAction(context));
        saveAction = register(SaveAction.createAction(context));
        saveAsAction = register(SaveAsAction.createAction(context));
        revertToSavedAction = register(RevertToSavedAction.createAction(context));

        pageSetupAction = register(PageSetupOpenAction.createAction(context));
        printAction = register(PrintAction.createAction(context));
        clearRecentsAction = register(ClearRecentsAction.createAction(context));

        undoAction = register(UndoAction.createAction(context));
        redoAction = register(RedoAction.createAction(context));

        cutAction = register(CutAction.createAction(context));
        copyAction = register(CopyAction.createAction(context));
        pasteAction = register(PasteAction.createAction(context));
        deleteAction = register(DeleteAction.createAction(context));
        selectAllElementsAction = register(SelectAllElementsAction.createAction(context));
        deselectAction = register(DeselectAction.createAction(context));

        addLineAction = register(InsertLineAction.createAddLineAction(context));
        insertLineBeforeAction = register(InsertLineAction.createInsertLineBeforeAction(context));
        insertLineAfterAction = register(InsertLineAction.createInsertLineAfterAction(context));

        zoomInAction = register(ZoomAction.createZoomInAction(context));
        zoomOutAction = register(ZoomAction.createZoomOutAction(context));
        zoomStopActions = Arrays.stream(ZoomStop.values())
            .map(stop -> register(ZoomStopAction.createAction(context, stop)))
            .toList();
        fitPageAction = register(FitPageAction.createAction(context));

        showHideMarginsAction = register(ShowHideAction.createMarginsAction(context));
        showHideCopyrightAction = register(ShowHideAction.createCopyrightAction(context));
        alwaysShowPageNumbersAction =
            register(PreferenceToggleAction.createAlwaysShowPageNumbersAction(context));

        minimizeWindowAction = register(MinimizeWindowAction.createAction(context));
        zoomWindowAction = register(ZoomWindowAction.createAction(context));
        focusScoreAction = register(FocusScoreAction.createAction(context));
        toggleMessagesAction = register(ToggleMessagesAction.createAction(context));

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
