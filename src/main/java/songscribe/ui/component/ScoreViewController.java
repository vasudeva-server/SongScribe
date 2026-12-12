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

package songscribe.ui.component;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.dom.EditOutcome;
import songscribe.dom.Hairpin;
import songscribe.dom.KeyChangeStranding;
import songscribe.dom.Line;
import songscribe.dom.LyricEdit;
import songscribe.dom.LyricWrite;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.SongStart;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun;
import songscribe.dom.StartingMark;
import songscribe.dom.Tempo;
import songscribe.dom.TieReach;
import songscribe.error.RuntimeError;
import songscribe.hit.HitTarget;
import songscribe.layout.AccidentalFitGate;
import songscribe.layout.InsertionSpacingCalculator;
import songscribe.message.Message;
import songscribe.message.MessageCenter;
import songscribe.message.MessageSubscription;
import songscribe.message.command.AddHairpinCommand;
import songscribe.message.command.AutoStemDirectionCommand;
import songscribe.message.command.DeselectCommand;
import songscribe.message.command.FirstSecondEndingCommand;
import songscribe.message.command.FlipStemDirectionCommand;
import songscribe.message.command.InsertLineCommand;
import songscribe.message.command.PasteboardOpCommand;
import songscribe.message.command.SelectAllElementsCommand;
import songscribe.message.command.ToggleBeamCommand;
import songscribe.message.command.ToggleBeamWithPreviousCommand;
import songscribe.message.command.ToggleFallCommand;
import songscribe.message.command.ToggleFallOnLastInsertionCommand;
import songscribe.message.command.ToggleGlissandoCommand;
import songscribe.message.command.ToggleGlissandoWithPreviousCommand;
import songscribe.message.command.ToggleTieCommand;
import songscribe.message.command.ToggleTieWithPreviousCommand;
import songscribe.message.command.ToggleTupletCommand;
import songscribe.message.command.UpdatePreviewElementCommand;
import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.FontChange;
import songscribe.message.mutation.LayoutChange;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineScopedMutation;
import songscribe.message.mutation.MetadataChange;
import songscribe.message.mutation.MetadataField;
import songscribe.message.mutation.Mutation;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.EditWasRefusedNotification;
import songscribe.message.notification.ElementTypeWasSelectedNotification;
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.PlaybackStateDidChangeNotification;
import songscribe.message.notification.PrefsDidChangeNotification;
import songscribe.message.notification.PreviewElementDidChangeNotification;
import songscribe.message.notification.RestModeDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.message.notification.TextEditingDidChangeNotification;
import songscribe.prefs.PrefsKey;
import songscribe.ui.EditResult;
import songscribe.ui.FitRefusals;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.Mode;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.OptionDialogs;
import songscribe.ui.SlideOperations;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.ui.clipboard.ClipboardManager;
import songscribe.ui.clipboard.Fragment;
import songscribe.ui.clipboard.FragmentPaste;
import songscribe.ui.component.score.MainPanel;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.component.score.StaffPanel;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.InsertionPointMode;
import songscribe.ui.edit.ScoreActions;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.playback.PlaybackState;
import songscribe.ui.selection.RangeQueries.HairpinResolution;
import songscribe.ui.selection.Selection;
import songscribe.ui.selection.SelectionCoordinator;
import songscribe.ui.selection.TupletToggleInfo;
import songscribe.undo.OpNames;
import songscribe.undo.UndoController;
import songscribe.util.Debounce;
import songscribe.util.UIUtils;

/**
 * Coordinates message handling for the ScoreView component.
 */
public final class ScoreViewController {

    private static final Logger LOG = LoggerFactory.getLogger(ScoreViewController.class);

    private static final int REPAINT_DEBOUNCE_DELAY_MS = 300;

    // Runs before all HIGH_PRIORITY subscribers so the tuplet info cache is warm
    // by the time TupletAction handlers (HIGH_PRIORITY) read it.
    static final int TUPLET_INFO_CACHE_PRIORITY = Message.HIGH_PRIORITY + 100;

    private final ScoreView score;
    private final ScoreActions scoreActions;
    private final MusicEditOperations operations;
    private final SelectionCoordinator selectionCoordinator;
    private final ClipboardManager clipboardManager;

    // Cached per-notification-dispatch result of canToggleTuplet(), populated by
    // a TUPLET_INFO_CACHE_PRIORITY handler before any TupletAction handler reads it.
    @Nullable
    private TupletToggleInfo cachedTupletToggleInfo = null;

    final Debounce repaintDebounce;

    public ScoreViewController(
        ScoreView score,
        MusicEditOperations operations,
        SelectionCoordinator selectionCoordinator,
        ClipboardManager clipboardManager
    ) {
        this.score = score;
        scoreActions = score;
        this.operations = operations;
        this.selectionCoordinator = selectionCoordinator;
        this.clipboardManager = clipboardManager;

        repaintDebounce = Debounce.rescheduling(REPAINT_DEBOUNCE_DELAY_MS, score::repaint);

        MessageSubscription.addProcessListener(this);
    }

    private void warmTupletCache() {
        cachedTupletToggleInfo = operations.canToggleTuplet();
    }

    @Handler
    public void elementTypeWasSelected(ElementTypeWasSelectedNotification message) {
        score.setPreviewElement(EditModeManager.makePreviewElement(message.getNoteType()));
    }

    @Handler
    public void restModeDidChange(RestModeDidChangeNotification message) {
        score.setPreviewElement(EditModeManager.makePreviewElement());
    }

    @Handler
    public void handleUpdatePreviewElement(UpdatePreviewElementCommand message) {
        switch (message.getScope()) {
            case DECORATIONS -> updatePreviewElement();
            case ELEMENT -> syncPreviewElementWithSelectedDuration();
        }
    }

    /**
     * {@link EditModeManager#makePreviewElement()} must fall back to a default type when neither
     * action group has a selection: a delete can leave both deselected, and edit mode would
     * have no preview element and no way to recreate one.
     */
    private void syncPreviewElementWithSelectedDuration() {
        score.setPreviewElement(EditModeManager.makePreviewElement());
    }

    private void updatePreviewElement() {
        var previewElement = EditModeManager.getPreviewElement();

        if (previewElement != null) {
            EditModeManager.decorateElement(previewElement);
            MessageCenter.post(new PreviewElementDidChangeNotification(previewElement));

            // Decorations (accidental, dots, articulations) change the ink the preview overlay
            // has cached, so it has to re-record rather than merely repaint.
            PreviewElementManager.previewElementDidChange();
            score.repaint();
        } else {
            score.setPreviewElement(EditModeManager.makePreviewElement());
        }
    }

    /**
     * For a caller already inside a precondition that guarantees a line is selected.
     */
    private int requireSelectedLine() {
        var selectedLine = selectionCoordinator.getSelectedLine();

        if (selectedLine == null) {
            throw RuntimeError.exit("no line selected");
        }

        return selectedLine;
    }

    @Handler
    public void handleInsertLine(InsertLineCommand message) {
        var song = score.getSong();

        // The two relative variants are disabled without a line selection,
        // so requireSelectedLine() is only called where it is known to be valid.
        switch (message.getType()) {
            case ADD_AT_END -> song.insertEmptyLine(song.lineCount());
            case INSERT_BEFORE -> song.insertEmptyLine(requireSelectedLine());
            case INSERT_AFTER -> song.insertEmptyLine(requireSelectedLine() + 1);
        }

        score.deselect();
    }

    @Handler
    public void handleToggleBeam(ToggleBeamCommand message) {
        if (selectionCoordinator.getRange() == null) {
            return;
        }

        operations.toggleBeaming();
    }

    /**
     * {@code MODIFIED} re-points the key at the element just acted on, so a second press toggles
     * the same pair back off; {@code REFUSED} beeps; {@code REPORTED} is silent because an error
     * dialog is already on screen.
     *
     * <p>{@code targetAction} supplies the undo label, because these key bindings bypass
     * {@code UIAction} and would otherwise label the edit differently from the menu action that
     * also performs it.
     */
    private void handleLastInsertionCommand(
        UIAction targetAction,
        Function<EditModeManager.Insertion, EditResult> operation
    ) {
        // Stands in for the DISABLE_WHEN_PLAYING flag the toggle-beam action carries;
        // this command arrives from a key binding that no action's enabled state gates.
        if (PlaybackController.isPlaying()) {
            UIUtils.beep();
            return;
        }

        var insertion = EditModeManager.getLastInsertion();

        if (insertion == null) {
            UIUtils.beep();
            return;
        }

        var result = UndoController.withPendingOpNameResult(
            targetAction.getUndoOpName(), () -> operation.apply(insertion));

        switch (result) {
            case MODIFIED -> EditModeManager.setLastInsertion(insertion.line(), insertion.elementIndex());
            case REFUSED -> UIUtils.beep();
            case REPORTED -> { }
        }
    }

    @Handler
    public void handleToggleBeamWithPrevious(ToggleBeamWithPreviousCommand message) {
        handleLastInsertionCommand(
            Actions.TOGGLE_BEAM_ACTION,
            insertion -> EditResult.of(
                MusicEditOperations.toggleBeamWithPredecessor(insertion.line(), insertion.elementIndex())));
    }

    @Handler
    public void handleToggleTieWithPrevious(ToggleTieWithPreviousCommand message) {
        handleLastInsertionCommand(
            Actions.TOGGLE_TIE_ACTION,
            insertion -> EditResult.of(
                MusicEditOperations.toggleTieWithPredecessor(insertion.line(), insertion.elementIndex())));
    }

    @Handler
    public void handleToggleGlissando(ToggleGlissandoCommand message) {
        if (selectionCoordinator.getRange() == null) {
            return;
        }

        operations.toggleGlissando(score.getLyricRenderMetrics());
    }

    @Handler
    public void handleToggleFall(ToggleFallCommand message) {
        if (selectionCoordinator.getRange() == null) {
            return;
        }

        operations.toggleFall(score.getLyricRenderMetrics());
    }

    @Handler
    public void handleToggleGlissandoWithPrevious(ToggleGlissandoWithPreviousCommand message) {
        handleLastInsertionCommand(
            Actions.GLISSANDO_ACTION,
            insertion -> SlideOperations.toggleGlissandoWithPredecessor(
                insertion.line(), insertion.elementIndex(), score.getLyricRenderMetrics()));
    }

    @Handler
    public void handleToggleFallOnLastInsertion(ToggleFallOnLastInsertionCommand message) {
        handleLastInsertionCommand(
            Actions.FALL_ACTION,
            insertion -> SlideOperations.toggleFallOnLastInsertion(
                insertion.line(), insertion.elementIndex(), score.getLyricRenderMetrics()));
    }

    @Handler
    public void handleToggleTie(ToggleTieCommand message) {
        operations.toggleTie();
    }

    @Handler
    public void handleToggleTuplet(ToggleTupletCommand message) {
        operations.toggleTuplet(message.getGrade());
        score.selectionChanged();
    }

    @Handler
    public void handleAddHairpin(AddHairpinCommand message) {
        operations.addHairpinToSelection(message.kind());
    }

    @Handler
    public void handleFirstSecondEnding(FirstSecondEndingCommand message) {
        if (operations.makeFirstSecondEnding()) {
            MessageCenter.post(new DeselectCommand());
        }
    }

    @Handler
    public void handleFlipStemDirection(FlipStemDirectionCommand message) {
        operations.flipStemDirection();
    }

    @Handler
    public void handleAutoStemDirection(AutoStemDirectionCommand message) {
        operations.autoStemDirection();
    }

    public boolean canToggleBeaming() {
        return operations.canToggleBeaming();
    }

    public boolean canToggleTie() {
        return operations.canToggleTie();
    }

    public boolean canToggleGlissando() {
        return operations.canToggleGlissando();
    }

    public boolean canToggleFall() {
        return operations.canToggleFall();
    }

    public TupletToggleInfo canToggleTuplet() {
        var cached = cachedTupletToggleInfo;

        if (cached != null) {
            return cached;
        }

        return operations.canToggleTuplet();
    }

    public HairpinResolution resolveHairpinAction(Hairpin.Kind kind) {
        return operations.resolveHairpinAction(kind);
    }

    public boolean canMakeFirstSecondEnding() {
        return operations.canMakeFirstSecondEnding();
    }

    public boolean canChangeTempo() {
        return operations.canChangeTempo();
    }

    public boolean canChangeBeat() {
        return operations.canChangeBeat();
    }

    public boolean canModifyStemDirection() {
        return operations.canModifyStemDirection();
    }

    @Handler(priority = TUPLET_INFO_CACHE_PRIORITY)
    public void musicSelectionDidChangeCacheTupletInfo(MusicSelectionDidChangeNotification message) {
        warmTupletCache();
    }

    @Handler(priority = TUPLET_INFO_CACHE_PRIORITY)
    public void documentDidLoadCacheTupletInfo(DocumentDidLoadNotification message) {
        warmTupletCache();
    }

    @Handler
    public void prefsDidChange(PrefsDidChangeNotification message) {
        // PrefsKey.ALL fires on resetAll() and is the only signal that any
        // specific key may have changed — handle it for every affected effect.
        var key = message.getKey();
        var all = key == PrefsKey.ALL;

        if (all || ScoreActions.PLAYBACK_SYNC_PREFS_KEYS.contains(key)) {
            scoreActions.syncPlaybackPrefs();
        }

        if (all || key == PrefsKey.PAGE_SIZE) {
            scoreActions.updatePageLayout(score.getSong().getLineWidthSs());
        }
    }

    @Handler
    public void textEditingDidChange(TextEditingDidChangeNotification message) {
        scoreActions.setKeyBindingsEnabled(!message.isEditing());
    }

    @Handler(priority = TUPLET_INFO_CACHE_PRIORITY)
    public void songDidChange(SongDidChangeNotification message) {
        // The selected range is spliced through this batch of mutations here, before any
        // other reader of the range sees it — in particular ahead of warmTupletCache, the
        // first such reader below. That ordering is expressed as program order within this
        // one method rather than as a second priority constant that could drift out of step
        // with TUPLET_INFO_CACHE_PRIORITY.
        selectionCoordinator.revalidate(message);

        warmTupletCache();

        var mainPanel = score.getMainPanel();

        // Three mutually exclusive cases for the staff, checked widest first: a line insert or
        // delete rebuilds the LinePanel list; a change that reaches every line invalidates every
        // LinePanel's layout; and a line-scoped change invalidates only the LinePanels the change
        // affects: every line a mutation writes, which a lyric chain repair can carry onto the
        // line before or after the edited one, every line a tie crossing a line break reaches,
        // and every line a key move reaches.
        //
        // The rebuild is tested ahead of the every-line case because it subsumes it — it
        // recreates every LinePanel, layout and all — while the reverse is not true, and a batch
        // that changes fonts and inserts a line carries both.
        if (message.hasMutationOf(LineInsertion.class) || message.hasMutationOf(LineDeletion.class)) {
            // StaffPanel.rebuildLayout() is the only add/remove primitive for LinePanels;
            // per-panel invalidation cannot add a panel for an inserted line or remove one
            // for a deleted line. Coarse (recreates every LinePanel) but correct for both
            // forward edits and undo/redo replay, which funnel through this same handler.
            mainPanel.getStaffPanel().rebuildLayout();
            score.retargetOverlays();
        } else if (invalidatesEveryLine(message)) {
            invalidateEveryLine(mainPanel.getStaffPanel());
        } else if (hasLineLayoutMutation(message)) {
            var staffPanel = mainPanel.getStaffPanel();
            var touched = linesReached(message, ScoreViewController::lineTouchedBy);

            if (touched.isEmpty()) {
                invalidateEveryLine(staffPanel);
            } else {
                var reach = Collections.<Line>newSetFromMap(new IdentityHashMap<>());
                reach.addAll(touched);
                reach.addAll(linesReached(message, TieReach::reach));
                reach.addAll(keyMoveReach(message));
                var invalidated = 0;

                for (var linePanel : staffPanel.getLinePanels()) {
                    if (reach.contains(linePanel.getLine())) {
                        linePanel.getLineComponent().invalidateLayout();
                        invalidated++;

                        // Every line the change reaches has been invalidated, so the panels
                        // after this one have nothing left to be checked against.
                        if (invalidated == reach.size()) {
                            break;
                        }
                    }
                }
            }
        }

        // Additive, not a fourth case in the chain: a Song Settings commit carries metadata
        // alongside fonts and tempo and can arrive in the same batch as a line-scoped mutation
        // elsewhere in the song, where the chain above would invalidate that line and leave
        // line 0 — which lays out the attribution and the tempo mark — holding its stale layout.
        invalidateMetadataViews(message, mainPanel);

        // Nothing re-fits the page here. Every branch above ends in a revalidate on the component
        // whose size changed, and ScoreView.getPreferredSize derives the page height from its
        // content, so the page follows on its own. A test of which mutations "move the page"
        // would have to name every mutation that can change a line's height — which is all of
        // them, as a key change that lifts an ending above a new accidental showed.

        repaintDebounce.trigger();
    }

    private static Set<Line> linesReached(
        SongDidChangeNotification message, Function<Mutation, List<Line>> reachedBy) {
        Set<Line> reach = null;

        for (var mutation : message.getMutations()) {
            var lines = reachedBy.apply(mutation);

            if (!lines.isEmpty()) {
                if (reach == null) {
                    reach = Collections.newSetFromMap(new IdentityHashMap<>());
                }

                reach.addAll(lines);
            }
        }

        return reach == null ? Set.of() : reach;
    }

    private static void invalidateEveryLine(StaffPanel staffPanel) {
        for (var linePanel : staffPanel.getLinePanels()) {
            linePanel.getLineComponent().invalidateLayout();
        }
    }

    private static List<Line> lineTouchedBy(Mutation mutation) {
        return mutation instanceof LineScopedMutation lineScoped ? List.of(lineScoped.getLine()) : List.of();
    }

    /**
     * A key move's layout effect reaches forward through every line inheriting the moved key and
     * back one line, whose trailing space is solved from the cautionary it leads into; without
     * those, such lines keep stale spacing or the old key.
     */
    private static Set<Line> keyMoveReach(SongDidChangeNotification message) {
        return linesReached(message, message.getSong().keyInheritance()::keyMoveReach);
    }

    /**
     * Song-wide {@code LyricsChange} mutations target legacy text fields and do not affect
     * rendered layout.
     */
    private static boolean hasLineLayoutMutation(SongDidChangeNotification message) {
        for (var mutation : message.getMutations()) {
            if (mutation instanceof LineScopedMutation
                || mutation instanceof LineInsertion
                || mutation instanceof LineDeletion) {
                return true;
            }
        }

        return false;
    }

    /**
     * A metadata change reaches every line only when it redefined the song's beat; the rest is
     * drawn outside the staves or on line 0 alone (see {@link #invalidateMetadataViews}).
     */
    private static boolean invalidatesEveryLine(SongDidChangeNotification message) {
        for (var mutation : message.getMutations()) {
            if (mutation instanceof FontChange || mutation instanceof LayoutChange) {
                return true;
            }

            if (mutation instanceof MetadataChange metadataChange && redefinesBeat(metadataChange)) {
                return true;
            }
        }

        return false;
    }

    /**
     * {@link MetadataField#TEMPO} covers both the beat and its display, so the recorded values
     * decide. A tempo change always records a {@link Tempo} on both sides.
     */
    private static boolean redefinesBeat(MetadataChange change) {
        if (change.field() != MetadataField.TEMPO) {
            return false;
        }

        if (change.oldValue() instanceof Tempo oldTempo && change.newValue() instanceof Tempo newTempo) {
            return oldTempo.beat() != newTempo.beat();
        }

        throw new IllegalStateException("A tempo change must record a Tempo on both sides: " + change);
    }

    /**
     * Runs whatever the staff branch decided, since a batch can carry a metadata change beside a
     * line-scoped one.
     */
    private static void invalidateMetadataViews(SongDidChangeNotification message, MainPanel mainPanel) {
        var firstLineAffected = false;

        for (var mutation : message.getMutations()) {
            if (!(mutation instanceof MetadataChange metadataChange)) {
                continue;
            }

            switch (metadataChange.field()) {
                case ATTRIBUTION -> {
                    firstLineAffected = true;
                    invalidate(mainPanel.getTitleComponent());
                    invalidate(mainPanel.getSubtitleComponent());
                }

                // Reached only for a tempo edit that left the beat alone; one that redefined it
                // was answered by invalidatesEveryLine. Either way the marking is line 0's, so
                // invalidating that line is all the marking itself needs.
                case TEMPO -> firstLineAffected = true;

                case FOOTNOTES -> invalidate(mainPanel.getFootnotesComponent());
            }
        }

        if (firstLineAffected) {
            var linePanels = mainPanel.getStaffPanel().getLinePanels();

            // Empty while a document is being torn down or before its lines exist.
            if (!linePanels.isEmpty()) {
                linePanels.getFirst().getLineComponent().invalidateLayout();
            }
        }
    }

    private static void invalidate(JComponent component) {
        component.invalidate();
        component.repaint();
    }

    /**
     * Every line is laid out again, because the song holds new attachment objects after it reverses
     * an edit, and a grace note that the edit paired is no longer on its line.
     *
     * <p>The alert waits for the command that made the edit to finish, because a modal alert runs the
     * event loop, and the command has not yet put its own state back.
     */
    @Handler
    public void editWasRefused(EditWasRefusedNotification message) {
        invalidateEveryLine(score.getMainPanel().getStaffPanel());

        SwingUtilities.invokeLater(() -> OptionDialogs.showErrorMessage(
            null,
            Strings.ALERT_TITLE_SPEED_OUT_OF_RANGE,
            new LocalizedMessage(Strings.ERROR_EDIT_SPEED_OUT_OF_RANGE)));
    }

    @Handler(priority = Message.HIGH_PRIORITY)
    public void modeDidChange(ModeDidChangeNotification message) {
        var mode = message.getMode();
        score.setMode(mode);

        // Entering edit mode drops any selection and syncs the preview element with the
        // currently selected duration button. Reflection may have changed the selected
        // button while in select mode without posting a DurationSelectedMessage.
        if (mode == Mode.EDIT) {
            score.clearSelection();
            syncPreviewElementWithSelectedDuration();
        }

        score.repaint();
    }

    @Handler
    public void playbackStateDidChange(
        PlaybackStateDidChangeNotification message
    ) {
        var state = message.getState();

        if (state == PlaybackState.PLAYING) {
            return;
        }

        // A rewind goes back to the top of the song, so the selection that would otherwise
        // anchor the next Play is dropped. The score owns its selection, so it drops it
        // here rather than being reached into from the playback controller. Guarded because
        // clearSelection() posts a MusicSelectionDidChangeNotification even when there was
        // nothing selected.
        if (state == PlaybackState.REWOUND && score.getSelection() != null) {
            score.clearSelection();
        }

        score.repaint();
    }

    @Handler
    public void musicSelectionDidChangeCancelRewind(MusicSelectionDidChangeNotification message) {
        // Selecting music after a rewind means the next Play should start at that selection
        // rather than at the top of the song. Ignore the cleared case, which is the rewind
        // itself reaching this handler via clearSelection() above.
        if (score.getSelection() != null) {
            PlaybackController.selectionDidChange();
        }
    }

    @Handler
    public void handlePasteboardOp(PasteboardOpCommand message) {
        // Belt-and-braces: while a placement is pending all pasteboard operations are
        // ignored. The action layer is already disabled via enableFromInsertionPointMode;
        // this covers any non-action dispatch path.
        if (InsertionPointMode.isActive()) {
            return;
        }

        if (!score.isFocusOwner()) {
            return;
        }

        switch (message.getOperation()) {
            case CUT -> handleCut();
            case COPY -> handleCopy();
            case DELETE -> handleDelete();
            case PASTE -> handlePaste();
        }
    }

    private void handleCut() {
        var range = selectionCoordinator.getRange();

        if (range == null) {
            return;
        }

        var fragment = Fragment.capture(range.line(), range.range());

        // No label: the Cut action's op-name (Tier A) names this outermost step.
        deleteSelectedRange(null, range, () -> clipboardManager.setFragment(fragment));
    }

    /**
     * Changes nothing when the user cancels the question about the starting tempo.
     *
     * @param label        as in {@link #editSelection}
     * @param whenAccepted a change to state outside the song that belongs to the deletion
     */
    private void deleteSelectedRange(@Nullable String label, Selection.Range selected, Runnable whenAccepted) {
        var line = selected.line();

        // Widened once here and passed to each prediction and to the deletion, so the range they
        // are computed against is the range that goes.
        var bounds = line.effectiveRange(selected.range());
        var stranding = deletionStranding(line, bounds);
        var startingMarkStep = StartingMarkPrompt.ask(
            StartingMark.ofEdit(ProjectedEdit.replacing(line, bounds.range(), List.of())));

        if (startingMarkStep == null) {
            return;
        }

        // Not fit-gated: the range freed the head and accidental of the note after it, so the line
        // can never get wider.
        editSelection(label, () -> {
            // The stranded ranges name pre-removal indices, so they go before the range does.
            stranding.sweep();
            line.deleteRange(bounds);
            startingMarkStep.run();
            line.getSong().whenAccepted(whenAccepted);
        });
    }

    /**
     * The selection is cleared before the handlers of
     * {@link songscribe.message.notification.SongDidChangeNotification} run, because they would
     * otherwise query selection indices that no longer exist on the changed line. When the song
     * refuses the edit, the selection stays.
     *
     * @param label the undo step's op-name, or {@code null} to keep the op-name of the action
     *              that runs
     * @param edit  always completes the gesture, so the selection goes
     */
    private void editSelection(@Nullable String label, Runnable edit) {
        var song = score.getSong();

        var outcome = song.edit(label, () -> {
            edit.run();
            song.whenAccepted(selectionCoordinator::clearSelection);
        });

        if (outcome == EditOutcome.ACCEPTED) {
            endSelectionEdit();
        }
    }

    /**
     * The saved selected action states are the user's choice and survive the edit: to discard
     * them would latch both duration action groups empty.
     */
    private void endSelectionEdit() {
        selectionCoordinator.getActionReflector().restoreSelectedActionStates();
        score.deselect();
    }

    void handleCopy() {
        var range = selectionCoordinator.getRange();

        if (range != null) {
            clipboardManager.setFragment(
                Fragment.capture(range.line(), range.range())
            );
            score.deselect();
        }
    }

    /**
     * The two branches that move a key — the element range and the line — compute what they
     * strand before opening a bracket and sweep it inside, so the stranded key changes and the
     * deletion are one undo step.
     */
    void handleDelete() {
        var song = score.getSong();

        if (selectionCoordinator.getSelectedTarget() instanceof HitTarget.Lyric(var element, var script)) {
            // The selection layer clears a selection that is no longer live, so a selected
            // lyric's element is in a line.
            var line = element.requireParentLine();
            var index = line.getElementIndex(element);

            song.withModification(Strings.get(Strings.ACTION_EDIT_OP_DELETE_LYRIC), () ->
                line.lyricChain(script).commit(index, new LyricEdit.Write(new LyricWrite.Erase())));

            selectionCoordinator.getActionReflector().restoreSelectedActionStates();
            selectionCoordinator.clearSelection();
            score.selectionChanged();
            score.repaint();
            return;
        }

        var range = selectionCoordinator.getRange();

        // hasDecorationSelection() rather than a null check on the target: a whole-line
        // selection is also a target now, and it is deleted by the canDeleteLine branch
        // below rather than by deleteSelectedTarget.
        var selectedTarget = selectionCoordinator.hasDecorationSelection()
            ? selectionCoordinator.getSelectedTarget()
            : null;
        var targetLine = selectionCoordinator.getActiveLine();

        if (range != null) {
            // Name the undo step from the categories of the user-selected elements
            // (computed before removal, while they are still present on the line).
            var selectedTypes = range.line().getElements(range.range()).stream()
                .map(StaffElement::getType)
                .toList();

            deleteSelectedRange(OpNames.deleteLabel(selectedTypes), range, () -> {
            });
            return;
        }

        var outcome = EditOutcome.ACCEPTED;

        if (selectedTarget != null && targetLine != null) {
            outcome = deleteSelectedTarget(targetLine, selectedTarget);
        } else if (score.canDeleteLine()) {
            var lineIndex = requireSelectedLine();
            var deletedLine = song.getLine(lineIndex);

            // Computed against the lines as they stand, before the bracket opens. The stranding
            // never names the deleted line itself: the line deletion takes it away whole.
            var stranding = KeyChangeStranding.ofLineDeletion(deletedLine);
            var startingMarkStep = StartingMarkPrompt.ask(StartingMark.ofLineDeletion(deletedLine));

            if (startingMarkStep == null) {
                return;
            }

            outcome = song.edit(OpNames.deleteLineLabel(), () -> {
                stranding.sweep();
                song.deleteLine(lineIndex);
                startingMarkStep.run();
            });
        }

        if (outcome == EditOutcome.ACCEPTED) {
            endSelectionEdit();
        }
    }

    /**
     * Each variant is deleted in its own modification bracket so the undo step is named after
     * what was deleted, through the tracked removal API that owns it, so Delete and the
     * object's toolbar toggle cannot disagree. The two remaining selectable kinds are
     * deliberately a no-op rather than falling through to the whole-line delete.
     *
     * @param target live on {@code line}
     */
    private EditOutcome deleteSelectedTarget(Line line, HitTarget.Selectable target) {
        return switch (target) {
            case HitTarget.Slide(var slideElement) -> {
                var elementIndex = line.getElementIndex(slideElement);
                var slide = slideElement.getSlide();

                if (slide == null) {
                    throw RuntimeError.exit("A selected slide's element has no slide");
                }

                yield line.getSong().edit(
                    OpNames.deleteSlideLabel(slide), () -> line.removeSlide(elementIndex)
                );
            }

            case HitTarget.Ending(var ending) ->
                line.getSong().edit(OpNames.deleteEndingLabel(), () -> ending.removeFrom());

            case HitTarget.Hairpin(var hairpin) ->
                line.getSong().edit(OpNames.deleteHairpinLabel(hairpin), () -> hairpin.removeFrom());

            // A cross-line tie's anchor sits on only the first of its two lines (see
            // HitTarget.Tie), which is not necessarily the line the hit was made against, so
            // the removal is recorded on the anchor's own line.
            case HitTarget.Tie(var tie) -> {
                var anchor = tie.anchor();
                var anchorLine = anchor.requireParentLine();

                yield anchorLine.getSong().edit(
                    OpNames.removeTieLabel(), () -> anchorLine.removeTie(anchor));
            }

            case HitTarget.Beam(var beam) ->
                line.getSong().edit(OpNames.removeBeamLabel(), () -> beam.removeFrom());

            case HitTarget.Tuplet(var tuplet) ->
                line.getSong().edit(OpNames.removeTupletLabel(), () -> tuplet.removeFrom());

            // The explicit label is not optional: the generic SpanRemoval's unlabeled fallback
            // op-name is the literal text "Ending", so an unlabeled trill removal would make
            // the undo menu read "Undo Ending".
            case HitTarget.Trill(var trill) ->
                line.getSong().edit(OpNames.removeTrillLabel(), () -> trill.removeFrom());

            case HitTarget.Articulation articulationTarget -> {
                var note = articulationTarget.note();
                var type = articulationTarget.type();
                var elementIndex = line.getElementIndex(note);

                yield line.getSong().edit(OpNames.removeArticulationLabel(type), () ->
                    line.modifyElement(elementIndex, ElementField.ARTICULATION,
                        () -> note.removeArticulation(type)));
            }

            case HitTarget.Attachment attachmentTarget -> deleteAttachment(line, attachmentTarget);

            // Nothing to delete. Listed one per kind rather than folded into a `default` arm so
            // that adding a selectable kind fails to compile here and forces the question of
            // what Delete should do with it. A `default` would answer "nothing" silently, which
            // is the failure mode SelectionCoordinator.isSelected avoids for the same reason.
            //
            // The staff line and a lyric are both selectable, and handleDelete owns each: it
            // deletes the whole line for the one and the syllable for the other before reaching
            // here. Every kind that is not selectable at all — a note head, which is selected as
            // an index range, a grace-note glissando and the attribution — is excluded by the
            // parameter type instead of by an arm.
            case HitTarget.StaffLine _, HitTarget.Lyric _ -> EditOutcome.ACCEPTED;
        };
    }

    private EditOutcome deleteAttachment(Line line, HitTarget.Attachment target) {
        var element = target.element();
        var elementIndex = line.getElementIndex(element);
        var attachment = target.requireAttachment();

        var kind = target.kind();

        return line.getSong().edit(OpNames.removeAttachmentLabel(attachment), () ->
            line.modifyElement(elementIndex, kind.field(), () -> element.removeAttachment(kind)));
    }

    /**
     * Callers compute it <b>before</b> opening a modification bracket, and sweep it inside before
     * the range goes.
     */
    private static KeyChangeStranding deletionStranding(Line line, StaffElementRun.EffectiveRange bounds) {
        var range = bounds.range();

        // A deletion that takes a key change with it leaves the key that was running before the
        // range running past it, which can leave a later key change on this same line restating
        // it.
        var keyAfterRemoval = line.keyBefore(range.begin());
        var strandedAfter = line.redundantKeyChangeRanges(range.end() + 1, keyAfterRemoval);

        return KeyChangeStranding.ofMidLineEdit(
            line, strandedAfter, line.keyAtEndOfLineAfterRemoving(bounds));
    }

    /**
     * Why a paste does not go ahead. Nothing in the song changed.
     */
    public enum FragmentInsertOutcome {
        LINE_FULL,
        EMPTY,
        CANCELLED,
        /** The user may pick another point. */
        DECLINED_BY_ALERT
    }

    /**
     * A paste with every check made and every question answered, before any of it has landed.
     */
    public sealed interface PastePreparation {

        /**
         * @param landing makes the paste. Run it once, with the line as it was when the paste was
         *     prepared, as one edit of the song. It can change nothing: every key change in the
         *     fragment can restate the running key, or the fragment can hold only barlines at the
         *     start of the song. The gesture is spent then too
         */
        record Ready(Runnable landing) implements PastePreparation {
        }

        record Stopped(FragmentInsertOutcome reason) implements PastePreparation {
        }
    }

    private static final int REMOVE_AND_PASTE_OPTION = 0;

    private static boolean confirmRemoveLeadingBreathMark() {
        var choice = new OptionDialogs.Choice(
            Strings.CONFIRM_TITLE_PASTE,
            new LocalizedMessage(Strings.CONFIRM_PASTE_LEADING_BREATH_MARK),
            OptionDialogs.MessageType.WARNING,
            List.of(Strings.get(Strings.BUTTON_REMOVE_AND_PASTE), Strings.get(Strings.BUTTON_CANCEL)),
            REMOVE_AND_PASTE_OPTION
        );
        return OptionDialogs.showChoiceDialog(null, choice) == REMOVE_AND_PASTE_OPTION;
    }

    /**
     * Makes every check of a paste of the clipboard, and shows every alert and question it needs.
     * No modification bracket is open, so a paste that stops here leaves nothing to reverse.
     *
     * <p>A breath mark stands only immediately after a duration element, and no barline stands
     * first in the song ({@link SongStart}), so what lands can be less than the clipboard holds.
     *
     * <p>A line that a moved key leaves overflowing is <b>not</b> fit-gated.
     */
    public PastePreparation preparePaste(Line line, StaffElementRun.InsertionTarget target) {
        var fragment = clipboardManager.getFragment();

        if (fragment == null || fragment.elements().isEmpty()) {
            return new PastePreparation.Stopped(FragmentInsertOutcome.EMPTY);
        }

        var insertIndex = target.insertIndex();

        // A fragment carries the key it was copied under, so one of its own key changes can
        // arrive restating the key already running where it lands. It is dropped here rather
        // than deleted after the insertion, so the chain walk, the fit measurement and the
        // span reconciliation all see the run that actually lands.
        var reduction = fragment.instantiate().withoutRedundantKeyChanges(line.keyBefore(insertIndex));
        var elements = reduction.fragment().elements();

        // A paste-replace deletes from insertIndex, so the predecessor this reads is the same
        // before and after the deletion.
        if (!elements.isEmpty()
                && elements.getFirst().getType().isBreathMark()
                && !line.canLeadRunAt(insertIndex)) {

            if (elements.size() == 1) {
                OptionDialogs.showErrorMessage(
                    null, Strings.ALERT_TITLE_PASTE, new LocalizedMessage(Strings.ALERT_PASTE_BREATH_MARK_NOT_HERE));
                return new PastePreparation.Stopped(FragmentInsertOutcome.DECLINED_BY_ALERT);
            }

            if (!confirmRemoveLeadingBreathMark()) {
                return new PastePreparation.Stopped(FragmentInsertOutcome.CANCELLED);
            }

            // A breath mark anchors no span, so every fragment span survives.
            reduction = new Fragment.Reduction(
                new Fragment(elements.subList(1, elements.size()), reduction.fragment().spans()),
                reduction.strandedSpans());
        }

        // Follows the breath mark, because a barline can stand behind it. A key change dropped with
        // its barline set the key the rest of the fragment sounds in, so that key becomes the
        // line's own key when the paste lands.
        StaffElementRun.@Nullable LeadingBars droppedBars = null;

        if (line.isSongStartAt(insertIndex)) {
            var drop = reduction.withoutLeadingBars();

            if (drop != null) {
                reduction = drop.reduction();
                droppedBars = drop.dropped();
            }
        }

        var edit = projectedPaste(line, target, reduction.fragment().elements(), droppedBars);
        var refusal = refusalToLand(edit);

        if (refusal != null) {
            return new PastePreparation.Stopped(refusal);
        }

        var startingMarkStep = StartingMarkPrompt.ask(StartingMark.ofEdit(edit));

        if (startingMarkStep == null) {
            return new PastePreparation.Stopped(FragmentInsertOutcome.CANCELLED);
        }

        var landingReduction = reduction;
        var landingDroppedBars = droppedBars;

        return new PastePreparation.Ready(() -> {
            landFragment(line, target, landingReduction, landingDroppedBars);
            startingMarkStep.run();
        });
    }

    /**
     * The line as the paste will leave it, starting in the key a dropped key change moves onto it.
     *
     * @param droppedBars as in {@link #landFragment}
     */
    private static ProjectedEdit projectedPaste(
        Line line, StaffElementRun.InsertionTarget target, List<StaffElement> clones,
        StaffElementRun.@Nullable LeadingBars droppedBars
    ) {
        var deleteRange = target.deleteRange();
        var splice = (deleteRange == null)
            ? ProjectedEdit.inserting(line, target.insertIndex(), clones)
            : ProjectedEdit.replacing(line, deleteRange.range(), clones);
        var movedKey = (droppedBars == null) ? null : droppedBars.movedKey();

        return (movedKey == null) ? splice : splice.movingLineKeyTo(movedKey);
    }

    /**
     * Shows the alert for the refusal it answers. The line is left as it was, and a paste that can
     * land has the accidentals of its own elements decided.
     *
     * @return {@code null} when the paste can land
     */
    private @Nullable FragmentInsertOutcome refusalToLand(ProjectedEdit edit) {
        var line = edit.line();
        var clones = edit.inserted();

        // What is left of the paste is the deletion a paste-replace owes, and the key a dropped
        // key change moves.
        if (clones.isEmpty()) {
            return null;
        }

        // Not asked of a paste-replace: its effective range takes a breath mark after the range into
        // the deletion, and a breath mark at the insert index is one that it deletes.
        if (edit.removed().isEmpty()
                && !line.canTrailRunAt(edit.index(), clones.getLast().getType())) {


            OptionDialogs.showErrorMessage(
                null, Strings.ALERT_TITLE_PASTE, new LocalizedMessage(Strings.ALERT_PASTE_NOT_BEFORE_BREATH_MARK));
            return FragmentInsertOutcome.DECLINED_BY_ALERT;
        }

        var lyricRenderMetrics = score.getLyricRenderMetrics();

        // The check runs inside the fit gate, with the walk's accidentals stamped so the projection
        // measures the right widths.
        var verdict = AccidentalFitGate.judge(
            line, edit.walk(), clones, lyricRenderMetrics,
            () -> InsertionSpacingCalculator.calculateFragmentInsertion(edit, lyricRenderMetrics)
                .fitsWithinLine(line.getSong().getLineWidthSs().value()));

        var fits = FitRefusals.accepts(
            verdict, null,
            () -> OptionDialogs.showErrorMessage(
                null, Strings.ALERT_TITLE_INSERT_ERROR, new LocalizedMessage(Strings.ERROR_LINE_FULL_PASTE)));

        return fits ? null : FragmentInsertOutcome.LINE_FULL;
    }

    /**
     * The key is set before the fragment lands, so the stranded key changes are measured against
     * the key the line now starts in.
     *
     * @param droppedBars the barlines dropped from the start of the fragment; {@code null} when
     *     the paste dropped none
     */
    private static void landFragment(
        Line line, StaffElementRun.InsertionTarget target, Fragment.Reduction reduction,
        StaffElementRun.@Nullable LeadingBars droppedBars
    ) {
        if (droppedBars != null) {
            var movedKey = droppedBars.movedKey();
            line.getSong().report(SongStart.removedEntry(line, movedKey));

            if (movedKey != null) {
                line.setKey(movedKey);
            }
        }

        FragmentPaste.paste(line, target, reduction);
    }

    private void handlePaste() {
        var fragment = clipboardManager.getFragment();

        if (fragment == null || fragment.elements().isEmpty()) {
            return;
        }

        var range = selectionCoordinator.getRange();

        if (range == null) {
            // No selection: enter paste mode to place the fragment by clicking an
            // insertion point. The score already has focus (handlePasteboardOp
            // requires it) and the fragment is already known non-empty above.
            EditModeManager.getPasteModeManager().enter();
            return;
        }

        var line = range.line();

        // The whole range the replace really removes, widened at both ends exactly as a plain
        // deletion is: the deletion this authorizes also takes the barline in front of a key
        // change at begin, which the raw begin would leave out of the spacing measurement.
        var effective = line.effectiveRange(range.range());

        var preparation = preparePaste(line, new StaffElementRun.InsertionTarget.Replacing(effective));

        // One bracket for the whole replace — delete + insert is a single undo step.
        if (preparation instanceof PastePreparation.Ready(var landing)) {
            editSelection(null, landing);
        }
    }

    @Handler
    public void handleDeselect(DeselectCommand message) {
        if (score.isFocusOwner()) {
            score.deselect();
        }
    }

    @Handler
    public void handleSelectAllElements(SelectAllElementsCommand message) {
        if (selectionCoordinator.getActiveLine() != null) {
            selectionCoordinator.selectAll();
            score.selectionChanged();
            score.repaint();
        }
    }
}
