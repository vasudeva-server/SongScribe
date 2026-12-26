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
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.error.RuntimeError;
import songscribe.hit.HitTarget;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.ScoreView;

/**
 * Score-level coordinator that owns the score's one selection and the line it sits on.
 * <p>
 * The selection has one of three shapes (see {@link Selection}); assigning one drops another.
 * <p>
 * Only {@link #revalidate} announces the change that it makes. A caller of any other method that
 * changes the selection calls {@link ScoreView#selectionChanged()} when its change is complete,
 * or the actions keep the states of the old selection.
 * <p>
 * Each line that drew the old selection, and each line that draws the new one, is repainted by the
 * change itself. A tie across a line break is drawn by two lines.
 * <p>
 * The selection stays on its line when an edit, an undo or a redo moves that line to another place
 * in the song.
 */
public final class SelectionCoordinator {

    private sealed interface State { }

    private record NoLine() implements State { }

    /** A line with nothing selected on it. */
    private record ActiveLine(Line line) implements State { }

    private record Selected(Selection selection) implements State { }

    private final ScoreView scoreView;

    private State state = new NoLine();

    private final SelectionCache<SelectionContent> contentCache = new SelectionCache<>();

    private final SelectionCache<Map<UIAction.Reflectable<?>, Boolean>> applicabilityCache =
        new SelectionCache<>();

    private final SelectionCache<TupletMenuState> tupletMenuStateCache = new SelectionCache<>();

    public SelectionCoordinator(ScoreView scoreView) {
        this.scoreView = scoreView;
    }

    /** Null if no line is active. */
    @Nullable
    public Line getActiveLine() {
        return switch (state) {
            case NoLine _ -> null;
            case ActiveLine(var line) -> line;
            case Selected(var selection) -> selection.line();
        };
    }

    /** Null if nothing is selected. */
    public @Nullable Selection selection() {
        return (state instanceof Selected(var selection)) ? selection : null;
    }

    public boolean hasSelection() {
        return selection() != null;
    }

    /**
     * Null if the selection is a whole line or a target, or there is none; a range is never empty.
     */
    public Selection.@Nullable Range getRange() {
        return (selection() instanceof Selection.Range range) ? range : null;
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

    /** Null if the selection is a whole line or a target, or there is none. */
    public @Nullable ElementRangeInLine getRangeInLine() {
        var range = getRange();
        return (range != null) ? range.elementRange() : null;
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

        var selection = selection();
        return selection == null ? Set.of() : Set.of(selection.line());
    }

    /**
     * No other code assigns {@link #state}: a line that draws the old or the new selection
     * would keep the wrong color.
     */
    private void setSelection(State next) {
        var affectedLines = new HashSet<>(linesDrawingSelection());

        state = next;

        affectedLines.addAll(linesDrawingSelection());
        affectedLines.forEach(scoreView::repaintLine);
    }

    /**
     * @param elementIndex the index of an element of {@code line}, which can be the song's terminal
     */
    public void selectSingleElement(Line line, int elementIndex) {
        setSelection(new Selected(Selection.Range.single(line, elementIndex)));
    }

    /**
     * Moves the selection as {@link Selection#stepped} states.
     *
     * @return false if the selection stays as it is
     */
    public boolean moveSelection(Selection.Step step) {
        var selection = selection();
        var next = (selection != null) ? selection.stepped(step) : null;

        if (next == null) {
            return false;
        }

        setSelection(new Selected(next));
        return true;
    }

    /** Clears the selection even when the line is already active. */
    public void activateLine(Line line) {
        setSelection(new ActiveLine(line));
    }

    public void clearSelection() {
        setSelection(new NoLine());
    }

    public void select(Line line, HitTarget.Selectable target) {
        setSelection(new Selected(new Selection.Target(line, target)));
    }

    public void selectLine(Line line) {
        setSelection(new Selected(new Selection.WholeLine(line)));
    }

    /**
     * @param range each end is the index of an element of {@code line}, which can be the song's
     *              terminal
     */
    public void selectRange(Line line, ElementRange range) {
        setSelection(new Selected(new Selection.Range(line, range.begin(), range.end())));
    }

    /**
     * The caller must have a range selected.
     *
     * @param elementIndex the index of an element of the range's line, which can be the song's
     *                     terminal
     */
    public void extendSelectionTo(int elementIndex) {
        var range = requireRange();
        setSelection(new Selected(new Selection.Range(range.line(), range.anchor(), elementIndex)));
    }

    /** {@link #canSelectAll()} must be true. The anchor of the range is its first element. */
    public void selectAll() {
        var allElements = allSelectableElementsOfActiveLine();

        if (allElements == null) {
            throw RuntimeError.exit("no selectable element on the active line");
        }

        var lastIndex = allElements.range().end();
        setSelection(new Selected(new Selection.Range(allElements.line(), 0, lastIndex)));
    }

    /** Activates the lyric's line itself; the caller need not. */
    public void selectLyric(StaffElement element, Script script) {
        select(element.requireParentLine(), new HitTarget.Lyric(element, script));
    }

    /**
     * True also for an element paired with one that the range names, as
     * {@link Selection.Range#showsAsSelected} states.
     */
    @SuppressWarnings("ObjectEquality")
    public boolean isElementSelected(int elementIndex, Line line) {
        var range = getRange();
        return range != null && range.line() == line && range.showsAsSelected(elementIndex);
    }

    public boolean isLineSelected() {
        return selection() instanceof Selection.WholeLine;
    }

    /** Null if the selection is an index range or a whole line, or there is none. */
    public HitTarget.@Nullable Selectable getSelectedTarget() {
        return (selection() instanceof Selection.Target(_, var target)) ? target : null;
    }

    /** A selected tie across a line break is selected on each of the two lines that draw it. */
    public boolean isSelected(HitTarget target, Line line) {
        if (!linesDrawingSelection().contains(line)) {
            return false;
        }

        return switch (target) {
            case HitTarget.Element(var element) -> {
                var range = getRange();

                // The index has to be derived here because the caller supplied only the element.
                // Callers that already hold the index use isElementSelected directly, which
                // skips this scan. An insertion preview is in no line, and its index lookup would
                // throw.
                yield range != null
                    && range.line().contains(element)
                    && range.showsAsSelected(range.line().getElementIndex(element));
            }

            case HitTarget.StaffLine _ -> isLineSelected();

            // A grace-note glissando is refused with an explanation, and the "?" of a missing lyric,
            // the attribution and the song's tempo are double-click targets only, so none can be
            // what a Selection.Target holds.
            case HitTarget.GraceGlissando _, HitTarget.MissingLyric _,
                HitTarget.Attribution _, HitTarget.SongTempo _ -> false;

            case HitTarget.Selectable _ -> target.equals(getSelectedTarget());
        };
    }

    /**
     * Must run ahead of every other reader of the selection for the notification: a
     * subscriber that outranks it and reads the range sees positions that no longer exist.
     *
     * @effects when the notification deletes the active line, no line is active and nothing is
     *     selected
     * @effects otherwise the line stays active, wherever it now stands in the song
     * @effects otherwise what is selected is what {@link Selection#after} answers for the
     *     notification's mutations, and nothing where that answers null
     * @effects every answer about the selected elements is for the song as it now is
     * @effects if the selection changed, the change has been announced
     */
    public void revalidate(SongDidChangeNotification notification) {
        invalidateSelectionCaches();

        var found = selection();
        repairSelection(notification);

        if (!Objects.equals(selection(), found)) {
            scoreView.selectionChanged();
        }
    }

    private void repairSelection(SongDidChangeNotification notification) {
        var line = getActiveLine();
        var batch = notification.getBatch();

        // The elements of a deleted line still name it as their parent, so a liveness test
        // against it answers true. The deletion is therefore tested first.
        if (line != null && batch.deletes(line)) {
            clearSelection();
            return;
        }

        var selection = selection();

        if (selection == null) {
            return;
        }

        var survivor = selection.after(batch);
        setSelection(survivor == null ? new ActiveLine(selection.line()) : new Selected(survivor));
    }

    /** 0 when no range is selected, a selected line included. */
    public int getRangeSize() {
        var range = getRange();
        return (range != null) ? range.range().size() : 0;
    }

    /**
     * Null if no element is selected. A selected line counts as every element on it but the song's
     * terminal, so a line with no other element answers null.
     */
    @Nullable
    public ElementRangeInLine getSelectedElementRange() {
        var selection = selection();
        return (selection != null) ? selection.elementRange() : null;
    }

    @Nullable
    private ElementRangeInLine allSelectableElementsOfActiveLine() {
        var line = getActiveLine();
        return (line != null) ? ElementRangeInLine.allEffectiveElements(line) : null;
    }

    public boolean canSelectAll() {
        return allSelectableElementsOfActiveLine() != null;
    }

    /**
     * Null unless an index range of exactly one element is selected. A selected line answers null
     * even when it has only one element.
     */
    @Nullable
    public StaffElement getSingleSelectedElement() {
        var range = getRange();
        return (range != null) ? range.singleElement() : null;
    }

    /**
     * The element whose lyric the selection edits. For the host of a grace note, it is the grace
     * note.
     *
     * @return null unless a range of exactly one element is selected and that element has a
     *     syllable holder. A selected line answers null even when it has only one element.
     */
    public @Nullable StaffElement getSelectedSyllableHolder() {
        var range = getRange();

        if (range == null || range.singleElement() == null) {
            return null;
        }

        var line = range.line();
        var holderIndex = line.syllableHolderIndex(range.anchor());
        return (holderIndex != null) ? line.getElement(holderIndex) : null;
    }

    /**
     * The caller must have a whole line selected.
     */
    public Line requireSelectedLine() {
        if (selection() instanceof Selection.WholeLine(var line)) {
            return line;
        }

        throw RuntimeError.exit("no line selected");
    }

    public List<StaffElement> getSelectedElements() {
        var elementRange = getSelectedElementRange();
        return (elementRange != null) ? new ArrayList<>(elementRange.elements()) : List.of();
    }

    /** A selected line counts, as in {@link #getSelectedElementRange}. */
    public boolean hasSelectedElements() {
        return getSelectedElementRange() != null;
    }

    public boolean isTerminalSelected() {
        var element = getSingleSelectedElement();
        return element != null && element.isSongTerminal();
    }

    /** A rest and a grace note count as having a duration. */
    public boolean selectionHasDurations() {
        var content = selectionContent();
        return content != null && content.hasDurations();
    }

    public boolean selectionHasRests() {
        var content = selectionContent();
        return content != null && content.hasRests();
    }

    private @Nullable SelectionContent selectionContent() {
        var elementRange = getSelectedElementRange();
        return elementRange == null ? null : contentCache.get(elementRange, SelectionContent::from);
    }

    private record SelectionContent(boolean hasDurations, boolean hasRests) {

        static SelectionContent from(ElementRangeInLine elementRange) {
            var hasDurations = false;

            for (var element : elementRange.elements()) {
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

    /** True if at least one selected element can; the others need not. */
    public boolean selectionCanCarryAnnotation() {
        var elementRange = getSelectedElementRange();

        if (elementRange == null) {
            return false;
        }

        return elementRange.elements().stream()
            .anyMatch(element -> element.getType().canHold(AttachmentKind.ANNOTATION));
    }

    /**
     * Applicable when the action admits at least one selected element and
     * {@link UIAction.Reflectable#canToggle} holds for every element it admits.
     */
    public <E extends StaffElement> boolean isApplicableToSelection(UIAction.Reflectable<E> action) {
        var elementRange = getSelectedElementRange();

        if (elementRange == null) {
            return false;
        }

        var applicability = applicabilityCache.get(elementRange, ignored -> new IdentityHashMap<>());

        return applicability.computeIfAbsent(action, ignored -> {
            var line = elementRange.line();
            var bounds = elementRange.range();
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

    /**
     * @return {@link TupletMenuState#NONE} when the selection is a whole line or a target, or there
     *     is none
     */
    public TupletMenuState tupletMenuState() {
        var elementRange = getRangeInLine();

        return (elementRange != null)
            ? tupletMenuStateCache.get(elementRange, RangeQueries::tupletMenuState)
            : TupletMenuState.NONE;
    }

    /**
     * A caller that edits the selected elements calls this before it next asks about them:
     * the answers are kept by line and index range, which an edit can leave as they were.
     * {@link #revalidate} needs no such call.
     */
    void invalidateSelectionCaches() {
        contentCache.invalidate();
        applicabilityCache.invalidate();
        tupletMenuStateCache.invalidate();
    }
}
