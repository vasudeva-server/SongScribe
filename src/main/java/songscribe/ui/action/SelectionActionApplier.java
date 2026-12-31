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

package songscribe.ui.action;

import java.util.Collections;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.ElementChange;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.StaffElement;
import songscribe.layout.EditFitGate;
import songscribe.ui.FitRefusals;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.component.ScoreView;

/**
 * Applies one {@link UIAction.SelectionApplicable} to every element of a selection, in one undo
 * step.
 */
public final class SelectionActionApplier {

    private SelectionActionApplier() {}

    /**
     * What an action on the selection did.
     */
    public enum Outcome {

        CHANGED,

        NOTHING_TO_CHANGE,

        /** The user has already been told why. */
        REFUSED,

        NO_ELEMENTS_SELECTED
    }

    /**
     * What an action will do to a selection, decided before anything is mutated.
     */
    public sealed interface Plan {

        /**
         * @return each changed index of the line, mapped to the element that stands in for it,
         *     detached from the line so the fit gate can measure it before any mutation; never
         *     empty
         */
        SortedMap<Integer, StaffElement> standIns();

        /** Requires that an edit is open. */
        void run();

        /**
         * One write to make to one element of the line.
         */
        record PlannedWrite<E extends StaffElement>(E element, int index, ElementWrite<? super E> write) {

            private StaffElement standIn() {
                return write.applied(element);
            }

            private void writeTo(Line line) {
                line.write(element, write);
            }
        }

        /** A change that writes to elements that stay on the line. */
        final class Writing implements Plan {

            private final Line line;
            private final List<PlannedWrite<?>> writes;

            private Writing(Line line, List<PlannedWrite<?>> writes) {
                this.line = line;
                this.writes = writes;
            }

            /**
             * @param writes writes to elements of {@code line}, at most one for each element
             * @return {@code null} when {@code writes} is empty
             */
            public static @Nullable Writing of(Line line, List<PlannedWrite<?>> writes) {
                return writes.isEmpty() ? null : new Writing(line, List.copyOf(writes));
            }

            @Override
            public SortedMap<Integer, StaffElement> standIns() {
                var standInsByIndex = new TreeMap<Integer, StaffElement>();

                for (var write : writes) {
                    standInsByIndex.put(write.index(), write.standIn());
                }

                return Collections.unmodifiableSortedMap(standInsByIndex);
            }

            @Override
            public void run() {
                writes.forEach(write -> write.writeTo(line));
            }
        }

        /**
         * A change that puts new elements in the places of old ones.
         *
         * @param replacement built against {@code line}
         */
        record Replacing(Line line, ElementChange.Replacement replacement) implements Plan {

            @Override
            public SortedMap<Integer, StaffElement> standIns() {
                return replacement.newElements();
            }

            @Override
            public void run() {
                line.replace(replacement);
            }
        }
    }

    /**
     * An action that is not checked removes what it gives. The caller has set the pending undo name,
     * and no edit is open. A refusal changes nothing, makes no undo step, and has already told the
     * user. With no element selected, an action that is a {@link UIAction.EntryChooser} chooses
     * what the next click enters.
     */
    static Outcome applyToSelectionOrChoose(ScoreView score, UIAction.SelectionApplicable<?> action) {
        var elementRange = score.getSelectionCoordinator().getSelectedElementRange();

        if (elementRange == null) {
            if (action instanceof UIAction.EntryChooser<?> chooser) {
                chooser.choose();
            }

            return Outcome.NO_ELEMENTS_SELECTED;
        }

        return apply(score, elementRange, action, UIAction.Toggle.of(action.isSelected()));
    }

    private static Outcome apply(
        ScoreView score,
        ElementRangeInLine elementRange,
        UIAction.SelectionApplicable<?> action,
        UIAction.Toggle toggle) {

        var plan = action.plan(elementRange, toggle);

        if (plan == null) {
            return Outcome.NOTHING_TO_CHANGE;
        }

        var line = elementRange.line();

        if (action.widensColumn()) {
            var standIns = plan.standIns();
            var edit = ProjectedEdit.substituting(line, standIns).settled();
            var verdict = EditFitGate.judge(edit, score.getLyricMeasurement());

            if (!FitRefusals.fitsOrTellsUser(verdict, score, editedLineFullAlert(standIns, toggle))) {
                return Outcome.REFUSED;
            }
        }

        return switch (line.getSong().edit(null, plan::run)) {
            case ACCEPTED -> Outcome.CHANGED;
            case REFUSED -> Outcome.REFUSED;
        };
    }

    private static FitRefusals.EditedLineFullAlert editedLineFullAlert(
        SortedMap<Integer, StaffElement> standIns,
        UIAction.Toggle toggle) {

        return switch (toggle) {
            case APPLY -> FitRefusals.elementDoesNotFitAlert(
                standIns.sequencedValues().getFirst().getType().kind()
            );
            case REMOVE -> new FitRefusals.EditedLineFullAlert(
                Strings.ALERT_TITLE_LINE_TOO_FULL,
                LocalizedMessage.of(Strings.ERROR_LINE_FULL_REMOVAL)
            );
        };
    }
}
