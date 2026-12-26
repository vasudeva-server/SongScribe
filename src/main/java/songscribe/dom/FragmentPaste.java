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

package songscribe.dom;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.LeadingBars;

/**
 * A {@link Fragment} made ready to land at one place of one line.
 *
 * <p>What lands can be less than the fragment holds. No key change lands that restates the key
 * running where it arrives, no breath mark leads where the line cannot take one, and no barline
 * stands first in the song.
 *
 * <p>A paste holds for the line as it was when the paste was prepared, and {@link #land} is run
 * at most once.
 */
public final class FragmentPaste {

    /**
     * What preparing a paste gives.
     */
    public sealed interface Outcome {

        record Ready(FragmentPaste paste) implements Outcome {}

        /**
         * The fragment starts with a breath mark that the line cannot take there.
         *
         * @param withoutBreathMark the paste that leaves the breath mark out; it is for when the
         *     user agrees to that
         */
        record NeedsBreathMarkRemoval(FragmentPaste withoutBreathMark) implements Outcome {}

        /** The only thing that would land is a breath mark that the line cannot take there. */
        record LoneBreathMark() implements Outcome {}
    }

    private final Line line;
    private final StaffElementRun.InsertionTarget target;
    private final List<StaffElement> elements;
    private final List<Span<?>> spans;

    // Left out because an endpoint does not land; never added to any line.
    private final List<Span<?>> strandedSpans;
    private final @Nullable LeadingBars droppedLeadingBars;

    private FragmentPaste(
        Line line,
        StaffElementRun.InsertionTarget target,
        List<StaffElement> elements,
        List<Span<?>> spans,
        List<Span<?>> strandedSpans,
        @Nullable LeadingBars droppedLeadingBars
    ) {
        this.line = line;
        this.target = target;
        this.elements = List.copyOf(elements);
        this.spans = List.copyOf(spans);
        this.strandedSpans = List.copyOf(strandedSpans);
        this.droppedLeadingBars = droppedLeadingBars;
    }

    static Outcome prepare(Fragment content, Line line, StaffElementRun.InsertionTarget target) {
        var run = Fragment.ClonedRun.of(content.elements(), content.spans(), StaffElement::clone);
        var insertIndex = target.insertIndex();
        var paste = new FragmentPaste(line, target, run.elements(), run.spans(), List.of(), null)
            .withoutRedundantKeyChanges();
        var landing = paste.elements;

        // A paste-replace deletes from insertIndex, so the predecessor this reads is the same
        // before and after the deletion.
        if (!landing.isEmpty()
                && landing.getFirst().getType().isBreathMark()
                && !line.canLeadRunAt(insertIndex)) {

            if (landing.size() == 1) {
                return new Outcome.LoneBreathMark();
            }

            return new Outcome.NeedsBreathMarkRemoval(
                paste.withoutLeadingElement().withoutBarsAtSongStart());
        }

        // Follows the breath mark, because a barline can stand behind it.
        return new Outcome.Ready(paste.withoutBarsAtSongStart());
    }

    /**
     * The line as the paste will leave it: starting in the key a dropped key change moves onto it,
     * and without the key changes that the fragment's key makes restate the key in effect.
     */
    public ProjectedEdit projectedEdit() {
        var deleteRange = target.deleteRange();
        var splice = (deleteRange == null)
            ? ProjectedEdit.inserting(line, target.insertIndex(), elements)
            : ProjectedEdit.replacing(line, deleteRange.range(), elements);
        var movedKey = (droppedLeadingBars == null) ? null : droppedLeadingBars.movedKey();
        var landed = (movedKey == null) ? splice : splice.movingLineKeyTo(movedKey);

        return landed.withoutRestatedKeyChanges();
    }

    /**
     * Pastes into the line, as one edit of the caller's open modification bracket, and reports
     * every span the paste removes or leaves out.
     *
     * <p>Every span the paste adds is the one its kind's factory built where the fragment
     * landed, carrying the fragment span's user state.
     *
     * <p>The paste is not fit-gated here; the caller has already decided that it fits.
     *
     * @throws IllegalStateException if the song has neither an open modification bracket nor
     *     suspended mutation tracking
     * @effects when barlines were dropped from the start of the fragment, the line's own key is
     *     the key that they moved, if they moved one, and the first entry of the report names them
     * @effects the stranded key changes are gone from every line the fragment's key reaches
     * @effects each destination span the paste straddles is removed
     * @effects the target's range, when it has one, is deleted, and the fragment's elements
     *     stand at the target's insert index
     * @effects the open bracket's change report holds one entry per fragment span that lost an
     *     endpoint to a dropped element, one per destination span removed, and one per other
     *     fragment span the paste leaves out
     * @effects every fragment span the paste keeps is on the line, as its kind's factory
     *     built it
     * @invariant the entry of a span that lost an endpoint names the line when some element it
     *     covered landed, and has no place when none did
     */
    public void land() {
        // The order of the steps is forced. The key of the dropped leading barlines becomes the
        // line's own key first, because every stranding is measured from the key the fragment's
        // elements sound in.
        if (droppedLeadingBars != null) {
            line.adoptKeyOfDroppedLeadingBars(droppedLeadingBars);
        }

        var insertIndex = target.insertIndex();
        var deleteRange = target.deleteRange();

        // The first index this paste leaves standing after itself, where the fragment's key
        // starts to strand key changes.
        var successorIndex = deleteRange == null ? insertIndex : deleteRange.range().end() + 1;
        var keyAfterFragment = run().keyAtEndUnder(line.keyBefore(insertIndex));
        var stranding = KeyChangeStranding.ofMidLineEdit(
            line,
            line.redundantKeyChangeRanges(successorIndex, keyAfterFragment),
            line.keyAtEndUnder(successorIndex, keyAfterFragment));

        if (elements.isEmpty()) {
            // The ranges name indices past the deleted range, which the deletion would move.
            stranding.sweep();

            if (deleteRange != null) {
                line.deleteRange(deleteRange);
            }

            reportStranded();
            return;
        }

        stranding.sweepExcept(line);

        // The straddle rule and the destination removals read indices of the line as it stood
        // before the paste, so they precede the deletion and the insertion.
        var reconciliation = PasteSpanReconciliation.reconcile(line, target, spans);

        for (var lost : reconciliation.targetSpansToRemove()) {
            lost.removeReported(ChangeReason.General.PASTE_STRADDLED);
        }

        if (deleteRange != null) {
            line.deleteRange(deleteRange);
        }

        // The addElement inside insertRun also drops the destination spans the inserted element
        // types invalidate, each by its own rule: the ending's barline/repeat-aware one, which is
        // more precise than the straddle test, so a destination ending is left to it. A tie is
        // not a span: it travels with the pasted notes, and the tie rule judges every tie the
        // paste touches when the caller's bracket closes.
        line.insertRun(insertIndex, elements);

        // The target rule and the report entries read the fragment's spans through their
        // anchors' line, so they follow the insertion.
        var settlement = reconciliation.settle();
        var song = line.getSong();

        reportStranded();

        for (var report : settlement.reports()) {
            song.report(report);
        }

        // Every element is in before the first span is added, because a span added while its
        // endpoints carry no line resolves its indices against nothing.
        for (var span : settlement.spansToAdd()) {
            span.addTo();
        }

        // Every range stranded on this line begins at or past the successor, so all of them moved
        // by exactly what the successor moved by.
        stranding.sweepDeferred(line, insertIndex + elements.size() - successorIndex);
    }

    private StaffElementRun run() {
        return new DetachedRun(elements);
    }

    /**
     * Removing these <em>before</em> the clones are inserted rather than after is what keeps a
     * paste one mutation: the chain walk, the fit measurement and the span reconciliation all
     * read the element list, and each of them must see the run that actually lands.
     */
    private FragmentPaste withoutRedundantKeyChanges() {
        var stranded = run().redundantKeyChangeRanges(line.keyBefore(target.insertIndex()));

        if (stranded.isEmpty()) {
            return this;
        }

        return without(stranded);
    }

    private FragmentPaste withoutBarsAtSongStart() {
        if (!line.isSongStartAt(target.insertIndex())) {
            return this;
        }

        var leadingBars = run().leadingBars();

        if (leadingBars == null) {
            return this;
        }

        var reduced = without(leadingBars.ranges());

        return new FragmentPaste(
            line, target, reduced.elements, reduced.spans, reduced.strandedSpans, leadingBars);
    }

    private FragmentPaste withoutLeadingElement() {
        // A breath mark anchors no span, so every fragment span survives.
        return new FragmentPaste(
            line, target, elements.subList(1, elements.size()), spans, strandedSpans, droppedLeadingBars);
    }

    /** @param removed pairwise disjoint */
    private FragmentPaste without(List<StaffElementRun.EffectiveRange> removed) {
        var removedIndices = new HashSet<Integer>();

        for (var effectiveRange : removed) {
            var range = effectiveRange.range();

            for (var index = range.begin(); index <= range.end(); index++) {
                removedIndices.add(index);
            }
        }

        var keptElements = new ArrayList<StaffElement>();

        for (var index = 0; index < elements.size(); index++) {
            if (!removedIndices.contains(index)) {
                keptElements.add(elements.get(index));
            }
        }

        var keptSpans = new ArrayList<Span<?>>();
        var allStrandedSpans = new ArrayList<>(strandedSpans);

        for (var span : spans) {
            // StaffElement overrides neither equals nor hashCode, so this compares by identity.
            var anchorIndex = elements.indexOf(span.getAnchorElement());
            var endIndex = elements.indexOf(span.getEndElement());

            if (removedIndices.contains(anchorIndex) || removedIndices.contains(endIndex)) {
                allStrandedSpans.add(span);
            } else {
                keptSpans.add(span);
            }
        }

        return new FragmentPaste(line, target, keptElements, keptSpans, allStrandedSpans, droppedLeadingBars);
    }

    private void reportStranded() {
        var song = line.getSong();

        for (var stranded : strandedSpans) {
            song.report(stranded.entryAt(ChangeReason.General.ENDPOINT_DELETED, ChangeLines.on(line)));
        }
    }
}
