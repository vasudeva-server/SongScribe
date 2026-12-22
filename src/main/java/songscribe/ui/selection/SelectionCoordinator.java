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

package songscribe.ui.selection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.dom.AttachmentKind;
import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.error.RuntimeError;
import songscribe.hit.HitTarget;
import songscribe.lifecycle.Disposable;
import songscribe.message.HandlerPriority;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.ui.Mode;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.ScoreView;

/**
 * Score-level coordinator that owns the score's one selection and the line it sits on.
 * <p>
 * The selection lives in one field and has two shapes (see {@link Selection}); assigning either
 * drops the other. Nothing hands out a mutable selection for a caller to change behind this
 * class's back.
 * <p>
 * The song's auto-maintained terminal is reachable by a click ({@link #selectSingleElement})
 * and by nothing else: every other assignment goes through {@link #setRange}, whose clamp keeps
 * it out of any multi-element range. {@link Selection.Range} does not enforce this, so code
 * that passes a new range to {@link #setSelection} without {@code setRange} re-opens the hole.
 * <p>
 * Each line that drew the old selection, and each line that draws the new one, is repainted by the
 * change itself. A tie across a line break is drawn by two lines.
 * <p>
 * The selection stays on its line when an edit, an undo or a redo moves that line to another place
 * in the song.
 *
 * <h2>Lifecycle</h2>
 * Constructing a coordinator puts two listeners on the message bus: itself and its
 * {@link ActionReflector}. The owner calls {@link #dispose()} when the {@link ScoreView} is
 * retired, which removes both; the coordinator must not be used afterwards.
 */
public final class SelectionCoordinator implements Disposable {

    private final ScoreView scoreView;

    /** Null if no line is active. */
    private @Nullable Line activeLine = null;

    /** On {@code activeLine}; null if nothing is selected. */
    @Nullable
    private Selection selected = null;

    private final SelectionDragTracker dragTracker = new SelectionDragTracker();

    private final ActionReflector actionReflector = new ActionReflector(this);

    private final SelectionCache<SelectionContent> contentCache = new SelectionCache<>();

    private final SelectionCache<Map<UIAction.Reflectable<?>, Boolean>> applicabilityCache =
        new SelectionCache<>();

    private final MessageSubscription subscription;

    public SelectionCoordinator(ScoreView scoreView) {
        this.scoreView = scoreView;
        subscription = new MessageSubscription(this);
    }

    /** Idempotent. The coordinator must not be used afterwards. */
    @Override
    public void dispose() {
        subscription.dispose();
        actionReflector.dispose();
    }

    /** Null if no line is active. */
    @Nullable
    public Line getActiveLine() {
        return activeLine;
    }

    /** Null if the selection is a target or there is none; a range is never empty. */
    public Selection.@Nullable Range getRange() {
        return (selected instanceof Selection.Range range) ? range : null;
    }

    /**
     * The caller must have a range selected.
     */
    public Selection.Range requireRange() {
        var range = getRange();

        if (range == null) {
            throw RuntimeError.exit("no range selected");
        }

        return range;
    }

    /**
     * Must accept a tie with a note that an edit has removed: such a note is in no line, and the
     * selection is cleared only after the edit.
     */
    private Set<Line> linesDrawingSelection() {
        if (getSelectedTarget() instanceof HitTarget.Tie(var tie)) {
            return Stream.of(tie.anchor(), tie.end())
                .flatMap(note -> Stream.ofNullable(note.getParentLine()))
                .collect(Collectors.toSet());
        }

        var line = selected == null ? null : activeLine;
        return line == null ? Set.of() : Set.of(line);
    }

    /**
     * No other code assigns {@link #activeLine} or {@link #selected}: a line that draws the
     * old or the new selection would keep the wrong color.
     */
    private void setSelection(@Nullable Line line, @Nullable Selection selection) {
        var affectedLines = new HashSet<>(linesDrawingSelection());

        activeLine = line;
        selected = selection;

        affectedLines.addAll(linesDrawingSelection());
        affectedLines.forEach(scoreView::repaintLine);
    }

    /** Each caller handles its own notification. */
    public void selectSingleElement(Line line, int elementIndex) {
        setSelection(line, Selection.Range.single(line, elementIndex));
    }

    /** Clears the selection even when the line is already active. */
    public void activateLine(Line line) {
        setSelection(line, null);
    }

    public void clearSelection() {
        setSelection(null, null);
    }

    /** Leaves its line active, so the next selection lands on it without being reactivated. */
    public void clearActiveSelection() {
        setSelection(activeLine, null);
    }

    /** The caller has activated the target's line first. */
    public void select(HitTarget.Selectable target) {
        setSelection(activeLine, new Selection.Target(target));
    }

    /** Clamped so a multi-element range never reaches the song's auto-maintained terminal. */
    private void setRange(Line line, ElementRange range, int anchor) {
        var clamped = range;

        if (range.size() > 1) {
            clamped = new ElementRange(range.begin(), Math.min(range.end(), line.effectiveElementCount() - 1));
            anchor = Math.min(anchor, clamped.end());
        }

        setSelection(line, new Selection.Range(line, clamped, anchor));
    }

    public void selectRange(ElementRange range) {
        var line = getActiveLine();

        if (line == null) {
            return;
        }

        setRange(line, range, range.begin());
    }

    public void extendSelectionTo(int elementIndex) {
        var range = getRange();

        if (range == null) {
            return;
        }

        var anchor = range.anchor();
        setRange(
            range.line(),
            new ElementRange(Math.min(anchor, elementIndex), Math.max(anchor, elementIndex)),
            anchor);
    }

    /** {@link #canSelectAll()} must be true. */
    public void selectAll() {
        var allElements = allSelectableElementsOfActiveLine();

        if (allElements == null) {
            throw RuntimeError.exit("no selectable element on the active line");
        }

        setRange(allElements.line(), allElements.range(), 0);
    }

    /** Activates the lyric's line itself; the caller need not. */
    public void selectLyric(StaffElement element, Script script) {
        setSelection(element.requireParentLine(), new Selection.Target(new HitTarget.Lyric(element, script)));
    }

    public boolean isInSelectMode() {
        return scoreView.getMode() == Mode.SELECT;
    }

    @SuppressWarnings("ObjectEquality")
    public boolean isElementSelected(int elementIndex, Line line) {
        var range = getRange();
        return range != null && range.line() == line && range.contains(elementIndex);
    }

    public boolean isLineSelected() {
        return selected instanceof Selection.Target(HitTarget.StaffLine _);
    }

    /**
     * Null if the selection is an index range or there is none. A whole-line selection reads as
     * {@link HitTarget.StaffLine}, not null.
     */
    public HitTarget.@Nullable Selectable getSelectedTarget() {
        return (selected instanceof Selection.Target(var target)) ? target : null;
    }

    /**
     * A selected tie across a line break is selected on each of the two lines that draw it. The
     * switch is exhaustive on purpose: a new {@link HitTarget} kind must be decided here.
     */
    public boolean isSelected(HitTarget target, Line line) {
        if (!linesDrawingSelection().contains(line)) {
            return false;
        }

        return switch (target) {
            case HitTarget.Element(var element) -> {
                var range = getRange();

                // The index has to be derived here because the caller supplied only the element.
                // Callers that already hold the index use isElementSelected directly, which
                // skips this scan. A clicked element can be on a different line than the range's.
                yield range != null
                    && range.line().contains(element)
                    && range.contains(range.line().getElementIndex(element));
            }

            // A grace-note glissando is refused with an explanation, and the "?" of a missing lyric,
            // the attribution and the song's tempo are double-click targets only, so none can be
            // what a Selection.Target holds.
            case HitTarget.GraceGlissando _, HitTarget.MissingLyric _,
                HitTarget.Attribution _, HitTarget.SongTempo _ -> false;

            case HitTarget.Selectable _ -> target.equals(getSelectedTarget());
        };
    }

    /**
     * Excludes {@link HitTarget.StaffLine} (Delete removes the whole line, not one notation) and
     * {@link HitTarget.Lyric} (Delete reaches it through its own branch).
     */
    public boolean hasDecorationSelection() {
        var target = getSelectedTarget();

        return target != null
            && !(target instanceof HitTarget.StaffLine)
            && !(target instanceof HitTarget.Lyric);
    }

    /**
     * Must run ahead of every other reader of the selection for the notification: a
     * subscriber that outranks it and reads the range sees positions that no longer exist.
     *
     * @effects when the notification deletes the active line, nothing is selected afterwards
     * @effects otherwise the selection stays on its line, wherever the line now stands
     * @effects otherwise the element range reflects the notification's mutations
     * @effects afterwards a selected target is live on the active line, and the line stays active
     *     when only its target went stale
     * @effects afterwards, if the selection changed, the change has been announced, as for any
     *     change of the selection
     */
    public void revalidate(SongDidChangeNotification notification) {
        var found = selected;
        repairSelection(notification);

        if (!Objects.equals(selected, found)) {
            scoreView.selectionChanged();
        }
    }

    private void repairSelection(SongDidChangeNotification notification) {
        var line = getActiveLine();
        var target = getSelectedTarget();

        // The elements of a deleted line still name it as their parent, so a liveness test
        // against it answers true. The deletion is therefore tested first.
        if (line != null && notification.getBatch().deletes(line)) {
            clearSelection();
            return;
        }

        spliceElementRange(notification);

        if (line == null || target == null || target.isLiveOn(line)) {
            return;
        }

        clearActiveSelection();
    }

    /**
     * Mutations are folded front-to-back: each record's indices are relative to the state the
     * previous record left behind. The final end-of-range check is a backstop for structural
     * changes that never reached the mutation record; do not remove it as unreachable.
     */
    private void spliceElementRange(SongDidChangeNotification notification) {
        var range = getRange();

        if (range == null) {
            return;
        }

        for (var mutation : notification.getBatch().mutations()) {
            range = range.splicedFor(mutation);

            if (range == null) {
                clearActiveSelection();
                return;
            }
        }

        if (range.range().end() >= range.line().elementCount()) {
            clearActiveSelection();
            return;
        }

        setSelection(range.line(), range);
    }

    /** Deleting the sole remaining line is allowed. */
    public boolean canDeleteLine() {
        return getSelectedLine() != null;
    }

    public boolean canChangeTempo() {
        return isSingleElementWhere(Line::takesTempoChangeAt);
    }

    public boolean canChangeBeat() {
        return isSingleElementWhere(Line::takesBeatChangeAt);
    }

    private boolean isSingleElementWhere(BiPredicate<Line, Integer> lineAllowsAt) {
        var selection = getRange();

        return selection != null
            && selection.singleElement() != null
            && lineAllowsAt.test(selection.line(), selection.range().begin());
    }

    public int getSelectionSize() {
        var range = getRange();
        return (range != null) ? range.range().size() : 0;
    }

    /**
     * Null if nothing spanning is selected. A whole-line selection is reported as a span over
     * every element on the line; an empty line reads as no selection.
     */
    @Nullable
    public ElementSelection getSelection() {
        if (isLineSelected()) {
            return allSelectableElementsOfActiveLine();
        }

        var range = getRange();
        return (range != null) ? range.toElementSelection() : null;
    }

    @Nullable
    private ElementSelection allSelectableElementsOfActiveLine() {
        var line = getActiveLine();

        if (line == null) {
            return null;
        }

        var elementCount = line.effectiveElementCount();

        if (elementCount == 0) {
            return null;
        }

        return new ElementSelection(line, new ElementRange(0, elementCount - 1));
    }

    public boolean canSelectAll() {
        return allSelectableElementsOfActiveLine() != null;
    }

    /** Null unless exactly one element is selected. */
    @Nullable
    public StaffElement getSingleSelectedElement() {
        var range = getRange();
        return (range != null) ? range.singleElement() : null;
    }

    /** Null if no line is selected. */
    public @Nullable Line getSelectedLine() {
        return isLineSelected() ? activeLine : null;
    }

    /**
     * The caller must have a whole line selected.
     */
    public Line requireSelectedLine() {
        var selectedLine = getSelectedLine();

        if (selectedLine == null) {
            throw RuntimeError.exit("no line selected");
        }

        return selectedLine;
    }

    public boolean hasLineSelection() {
        return getSelectedLine() != null;
    }

    public List<StaffElement> getSelectedElements() {
        var selection = getSelection();

        if (selection == null) {
            return List.of();
        }

        return new ArrayList<>(selection.line().getElements(selection.range()));
    }

    public boolean hasActiveSelection() {
        return getSelection() != null;
    }

    public boolean isTerminalSelected() {
        var element = getSingleSelectedElement();
        return element != null && element.isSongTerminal();
    }

    public boolean selectionHasDurations() {
        var content = selectionContent();
        return content != null && content.hasDurations();
    }

    public boolean selectionHasRests() {
        var content = selectionContent();
        return content != null && content.hasRests();
    }

    private @Nullable SelectionContent selectionContent() {
        if (!hasActiveSelection()) {
            return null;
        }

        var selection = getSelection();
        return selection == null ? null : contentCache.get(selection, SelectionContent::from);
    }

    private record SelectionContent(boolean hasDurations, boolean hasRests) {

        static SelectionContent from(ElementSelection selection) {
            var hasDurations = false;

            for (var element : selection.line().getElements(selection.range())) {
                var elementType = element.getType();

                if (elementType.isRest()) {
                    return new SelectionContent(true, true);
                }

                if (elementType.isDuration() || elementType.isGraceNote()) {
                    hasDurations = true;
                }
            }

            return new SelectionContent(hasDurations, false);
        }
    }

    /** True when any selected element can, as in {@link #isApplicableToSelection}. */
    public boolean selectionCanCarryAnnotation() {
        var selection = getSelection();

        if (selection == null) {
            return false;
        }

        return selection.line().getElements(selection.range()).stream()
            .anyMatch(element -> element.getType().canHold(AttachmentKind.ANNOTATION));
    }

    /**
     * Applicable when the action admits at least one selected element and
     * {@link UIAction.Reflectable#canToggle} holds for every element it admits.
     */
    public <E extends StaffElement> boolean isApplicableToSelection(UIAction.Reflectable<E> action) {
        var selection = getSelection();

        if (selection == null) {
            return false;
        }

        var applicability = applicabilityCache.get(selection, ignored -> new IdentityHashMap<>());

        return applicability.computeIfAbsent(action, ignored -> {
            var line = selection.line();
            var bounds = selection.range();
            var applicable = false;

            for (var i = bounds.begin(); i <= bounds.end(); i++) {
                if (action.admit(line.getElement(i)) == null) {
                    continue;
                }

                if (!action.canToggle(line, i)) {
                    return false;
                }

                applicable = true;
            }

            return applicable;
        });
    }

    public ActionReflector getActionReflector() {
        return actionReflector;
    }

    public SelectionDragTracker getDragTracker() {
        return dragTracker;
    }

    /**
     * The caches are keyed by line and index range, and an index names a different element
     * once a mutation shifts or removes what was there. Runs ahead of
     * {@link UIAction#songDidChange}, which re-derives each action's enabled state from them.
     */
    @Handler(priority = HandlerPriority.HIGH)
    public void songDidChangeInvalidateCaches(SongDidChangeNotification message) {
        invalidateSelectionCaches();
    }

    /** Package-private so {@link SelectionActionApplier} can call it inside its modification bracket. */
    void invalidateSelectionCaches() {
        contentCache.invalidate();
        applicabilityCache.invalidate();
        actionReflector.invalidateReflectionGuard();
    }
}
