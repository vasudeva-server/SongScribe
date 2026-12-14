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
import java.util.HashMap;
import java.util.List;

import songscribe.Strings;
import songscribe.dom.Line;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.layout.AccidentalFitGate;
import songscribe.layout.InsertionSpacingCalculator;
import songscribe.ui.FitRefusals;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.ScoreView;

/**
 * Applies one {@link UIAction.SelectionApplicable} to every element of a selection, in one undo
 * step.
 */
public final class SelectionActionApplier {

    private SelectionActionApplier() {}

    /** @param standIn detached from the line, so the fit gate can measure it before any mutation */
    public record PendingChange(int index, StaffElement standIn) {}

    public enum Refusal {
        INSERTION,
        REMOVAL
    }

    /**
     * What an action will do to a selection, decided before anything is mutated.
     *
     * @param changes in index order
     */
    public record Plan(
        List<PendingChange> changes,
        Runnable mutation,
        boolean widensColumn,
        Refusal refusal) {

        public Plan {
            if (changes.isEmpty()) {
                throw new IllegalArgumentException("A plan changes at least one element");
            }

            changes = List.copyOf(changes);
        }
    }

    /**
     * The undo step's op-name is the pending one the action set. A refusal leaves the score
     * untouched and creates no undo step.
     */
    public static void apply(
        ScoreView score,
        ElementSelection selection,
        UIAction.SelectionApplicable<?> action,
        UIAction.Toggle toggle) {

        var plan = action.plan(selection, toggle);

        if (plan == null) {
            return;
        }

        var line = selection.line();

        if (plan.widensColumn()) {
            var verdict = judgeWithChainsWalked(line, plan.changes(), score);

            if (!FitRefusals.accepts(verdict, score, () -> refuse(plan, score))) {
                return;
            }
        }

        var song = line.getSong();

        song.withModification(() -> {
            plan.mutation().run();
            song.whenAccepted(score.getSelectionCoordinator()::invalidateSelectionCaches);
        });
    }

    private static void refuse(Plan plan, ScoreView score) {
        switch (plan.refusal()) {
            case INSERTION -> FitRefusals.tellElementDoesNotFit(
                score, plan.changes().getFirst().standIn().getType().kind()
            );
            case REMOVAL -> OptionDialogs.showErrorMessage(
                score,
                Strings.ALERT_TITLE_LINE_TOO_FULL,
                new LocalizedMessage(Strings.ERROR_LINE_FULL_REMOVAL)
            );
        }
    }

    /**
     * Mutates no live note: a refusal leaves every live element as it was.
     *
     * @param changes non-empty and in index order
     */
    private static AccidentalFitGate.Verdict judgeWithChainsWalked(
        Line line, List<PendingChange> changes, ScoreView score) {

        var changed = new ElementRange(changes.getFirst().index(), changes.getLast().index());
        var begin = changed.begin();
        var inserted = new ArrayList<StaffElement>(line.getElements(changed));

        for (var change : changes) {
            inserted.set(change.index() - begin, change.standIn());
        }

        var restamps = ProjectedEdit.replacing(line, changed, inserted).walk();

        var standIns = new HashMap<Integer, StaffElement>();

        for (var change : changes) {
            standIns.put(change.index(), change.standIn());
        }

        var lyricMeasurement = score.getLyricMeasurement();

        return AccidentalFitGate.judge(
            new AccidentalFitGate.Edit(List.of(line), restamps, List.copyOf(standIns.values())), lyricMeasurement,
            () -> InsertionSpacingCalculator.fitsInPlace(line, standIns, lyricMeasurement));
    }
}
