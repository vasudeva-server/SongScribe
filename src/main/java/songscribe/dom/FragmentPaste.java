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

        /**
         * The fragment starts with a breath mark that the line cannot take there, and without it
         * the paste would change nothing but the range it replaces.
         */
        record LoneBreathMark() implements Outcome {}

        /**
         * What would land does not end with a note or a rest, and a breath mark would stand
         * directly behind it.
         */
        record BeforeBreathMark() implements Outcome {}
    }

    /**
     * What is left of a fragment to land.
     *
     * @param droppedLeadingBars {@code null} when none were dropped
     * @param strandedSpans      left out because an endpoint does not land; never added to any line
     */
    private record Content(
        List<StaffElement> elements,
        List<Span<?>> spans,
        @Nullable LeadingBars droppedLeadingBars,
        List<Span<?>> strandedSpans
    ) {

        Content {
            elements = List.copyOf(elements);
            spans = List.copyOf(spans);
            strandedSpans = List.copyOf(strandedSpans);
        }

        static Content clonedFrom(Fragment fragment) {
            var run = Fragment.ClonedRun.of(fragment.elements(), fragment.spans());

            return new Content(run.elements(), run.spans(), null, List.of());
        }

        StaffElementRun run() {
            return new DetachedRun(elements);
        }

        boolean startsWithBreathMark() {
            return run().isBreathMarkAt(0);
        }

        /**
         * @return {@code null} when no dropped key change moves its key onto the line
         */
        @Nullable Key movedKey() {
            return droppedLeadingBars == null ? null : droppedLeadingBars.movedKey();
        }

        Content withoutRedundantKeyChanges(Key runningKey) {
            return without(run().redundantKeyChangeRanges(runningKey));
        }

        Content withoutLeadingBars() {
            var leadingBars = run().leadingBars();

            if (leadingBars == null) {
                return this;
            }

            var reduced = without(leadingBars.ranges());

            return new Content(reduced.elements, reduced.spans, leadingBars, reduced.strandedSpans);
        }

        Content withoutLeadingBreathMark() {
            // A breath mark anchors no span, so every fragment span survives.
            return new Content(elements.subList(1, elements.size()), spans, droppedLeadingBars, strandedSpans);
        }

        /** @param removed pairwise disjoint */
        private Content without(List<StaffElementRun.EffectiveRange> removed) {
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

            return new Content(keptElements, keptSpans, droppedLeadingBars, allStrandedSpans);
        }
    }

    private final Line line;
    private final StaffElementRun.InsertionTarget target;
    private final Content content;

    private FragmentPaste(Line line, StaffElementRun.InsertionTarget target, Content content) {
        this.line = line;
        this.target = target;
        this.content = content;
    }

    static Outcome prepare(Fragment fragment, Line line, StaffElementRun.InsertionTarget target) {
        var insertIndex = target.insertIndex();
        var content = Content.clonedFrom(fragment).withoutRedundantKeyChanges(line.keyBefore(insertIndex));
        var breathMarkRefused = content.startsWithBreathMark() && !line.canLeadRunAt(target);

        if (breathMarkRefused) {
            content = content.withoutLeadingBreathMark();
        }

        // Follows the breath mark, because a barline can stand behind it.
        if (line.isSongStartAt(insertIndex)) {
            content = content.withoutLeadingBars();
        }

        var landing = content.elements();

        if (breathMarkRefused && landing.isEmpty()) {
            var movedKey = content.movedKey();

            if (movedKey == null || movedKey == line.getRunningKey()) {
                return new Outcome.LoneBreathMark();
            }
        }

        if (!landing.isEmpty() && !line.canTrailRunAt(target, landing.getLast().getType())) {
            return new Outcome.BeforeBreathMark();
        }

        var paste = new FragmentPaste(line, target, content);

        return breathMarkRefused ? new Outcome.NeedsBreathMarkRemoval(paste) : new Outcome.Ready(paste);
    }

    /**
     * @invariant its inserted elements are exactly the elements that {@link #land} puts on the
     *     line, in order, and there are none when nothing is left to land
     * @invariant its predicted line has the elements and the starting key that the line has
     *     directly after {@link #land}, before the edit closes
     * @invariant its predicted line holds no beam that {@link #land} removes; a beam that
     *     {@link #land} adds is not known there
     */
    public ProjectedEdit projectedEdit() {
        var elements = content.elements();
        var deleteRange = target.deleteRange();
        var splice = (deleteRange == null)
            ? ProjectedEdit.inserting(line, target.insertIndex(), elements)
            : ProjectedEdit.replacing(line, deleteRange.range(), elements);
        var movedKey = content.movedKey();
        var landed = (movedKey == null) ? splice : splice.movingLineKeyTo(movedKey);

        return landed.withoutBeams(beamsRemovedByLanding()).withoutRestatedKeyChanges();
    }

    /**
     * The beams that {@link #land} removes because the paste lands inside them, not those that the
     * change to the elements removes.
     */
    private List<Beam> beamsRemovedByLanding() {
        // With no element to land, the paste is a deletion, which a beam can outlive.
        if (content.elements().isEmpty()) {
            return List.of();
        }

        return reconciliation().targetSpansToRemove().stream()
            .filter(Beam.class::isInstance)
            .map(Beam.class::cast)
            .toList();
    }

    private PasteSpanReconciliation reconciliation() {
        return PasteSpanReconciliation.reconcile(line, target, content.spans());
    }

    /**
     * An edit of the song is open, and the caller has decided that the paste fits.
     *
     * @throws IllegalStateException if the song has neither an open modification bracket nor
     *     suspended mutation tracking
     * @effects when barlines were dropped from the start of the fragment, the line's own key is
     *     the key that they moved, if they moved one, and the first entry of the report names them
     * @effects the stranded key changes are gone from every line the fragment's key reaches
     * @effects each span of the line that the paste lands inside of, and whose kind does not
     *     survive that, is off the line
     * @effects the target's range, when it has one, is deleted, and the fragment's elements
     *     stand at the target's insert index
     * @effects the open bracket's change report holds one entry per fragment span that lost an
     *     endpoint to a dropped element, one per destination span removed, and one per other
     *     fragment span the paste leaves out
     * @effects every fragment span the paste keeps is on the line, as the span that creating it
     *     by hand there would give, with the adjustments the user made to the copied span
     * @invariant the entry of a span that lost an endpoint names the line
     */
    public void land() {
        var elements = content.elements();
        var droppedLeadingBars = content.droppedLeadingBars();

        // The order of the steps is forced. The key of the dropped leading barlines becomes the
        // line's own key first, because every stranding is measured from the key the fragment's
        // elements sound in.
        if (droppedLeadingBars != null) {
            line.adoptKeyOfDroppedLeadingBars(droppedLeadingBars);
        }

        var insertIndex = target.insertIndex();
        var deleteRange = target.deleteRange();

        // The fragment's key starts to strand key changes here.
        var successorIndex = target.successorIndex();
        var keyAfterFragment = content.run().keyAtEndUnder(line.keyBefore(insertIndex));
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

        // The reconciliation and the destination removals read indices of the line as it stood
        // before the paste, so they precede the deletion and the insertion.
        var reconciliation = reconciliation();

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

        // The settlement and the report entries read the fragment's spans through their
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

    private void reportStranded() {
        var song = line.getSong();

        for (var stranded : content.strandedSpans()) {
            song.report(stranded.entryAt(ChangeReason.General.ENDPOINT_DELETED, ChangeLines.on(line)));
        }
    }
}
