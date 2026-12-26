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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import org.jspecify.annotations.Nullable;

/**
 * The content of a clipboard: an immutable, self-contained copy of a run of
 * {@link StaffElement}s and of the {@link Span}s fully contained within it, independent of the
 * {@link Line} it was captured from.
 *
 * <p>The elements of a {@code Fragment} are never on a line: each paste lands fresh clones of
 * them, so repeated pastes are independent.
 */
public final class Fragment {

    private final List<StaffElement> elements;
    private final List<Span<?>> spans;

    private Fragment(List<StaffElement> elements, List<Span<?>> spans) {
        this.elements = List.copyOf(elements);
        this.spans = List.copyOf(spans);
    }

    List<StaffElement> elements() {
        return elements;
    }

    List<Span<?>> spans() {
        return spans;
    }

    /**
     * Copies the elements that {@code range} names in {@code line}. The copy is wider than the
     * range where the range alone could not stand where it is pasted: it takes a trailing breath
     * mark or a key change that stands behind a barline ({@link Line#effectiveEnd}), and the
     * barline in front of a key change ({@link Line#beginIncludingKeyChangeBarline}). It is
     * narrower where the range ends on a paired grace note, which is not copied without its note.
     *
     * @param range as selected, not widened
     * @return {@code null} when nothing is left to copy, which is so when the whole range is one
     *     paired grace note
     * @invariant a copied {@code FINAL_DOUBLE_BARLINE} is a {@code DOUBLE_BARLINE}, because only
     *     the last line ends the song
     * @invariant repeats are copied as they are, balanced or not
     * @invariant a span is copied only when both of its ends are copied
     * @invariant a copied note keeps its tie or its glissando only when the note that it leads to
     *     is copied too, so a paste never ties or slides into what it lands in front of
     * @invariant no hyphenated word and no melisma reaches past either end of the copy, so a
     *     paste never joins the copied syllables to what they land next to
     * @effects none; {@code line} is unchanged
     */
    public static @Nullable Fragment capture(Line line, StaffElementRun.ElementRange range) {
        // Not effectiveRange: that also reaches back over a paired grace note, which a copy must
        // not do. A grace note cannot outlive its host, so a capture starting at a host leaves it
        // behind; a key change cannot exist without its barline, so a capture starting at one
        // takes the barline too.
        var effectiveBegin = line.beginIncludingKeyChangeBarline(range.begin());
        var effectiveEnd = line.effectiveEnd(range.end());

        // The host of a paired grace note sits at the very next index, which lies
        // outside the captured range when the grace note is the last included
        // element. Dropping the orphan grace note here also excludes every span
        // touching it, since neither of that span's endpoints can be a clone-map key.
        if (line.isPairedGraceNote(effectiveEnd)) {
            effectiveEnd--;
        }

        if (effectiveEnd < effectiveBegin) {
            return null;
        }

        var run = ClonedRun.of(
            line.getElements().subList(effectiveBegin, effectiveEnd + 1),
            line.spanRegistry().getSpans(),
            Fragment::cloneForCapture);

        untieClippedTies(run.originalToClone());

        var clones = new DetachedRun(run.elements());

        clones.removeGlissandoOutOfEnd();

        // A lyric chain says "the syllable next to me continues this word" by position, so a
        // chain crossing either end of the capture would, once pasted, say it about whatever
        // element sits there. The clones are a run of their own, and this ends every
        // chain inside it — the same repair an edit runs, applied to the same lyrics.
        clones.endDanglingChains();

        return new Fragment(run.elements(), run.spans());
    }

    /**
     * Prepares a paste of this fragment at {@code target}. What would land is what is left after
     * the reductions that {@link FragmentPaste} states.
     *
     * @param line   one of its song's lines
     * @param target where the fragment lands, and the range a paste-replace deletes first;
     *               indices of {@code line} as it stands when this is called
     * @invariant the result is {@link FragmentPaste.Outcome.LoneBreathMark} when all that is left
     *     is a breath mark that the line cannot take there
     * @invariant the result is {@link FragmentPaste.Outcome.NeedsBreathMarkRemoval} when such a
     *     breath mark has other elements behind it
     * @invariant the result is {@link FragmentPaste.Outcome.Ready} in every other case, the one
     *     where nothing is left to land included
     * @effects none; the line and this fragment are unchanged
     */
    public FragmentPaste.Outcome pasteAt(Line line, StaffElementRun.InsertionTarget target) {
        return FragmentPaste.prepare(this, line, target);
    }

    private static StaffElement cloneForCapture(StaffElement original) {
        if (original.getType() == ElementType.FINAL_DOUBLE_BARLINE) {
            return ElementType.DOUBLE_BARLINE.newInstance();
        }

        return original.clone();
    }

    private static void untieClippedTies(Map<StaffElement, StaffElement> originalToClone) {
        for (var entry : originalToClone.entrySet()) {
            if (!(entry.getKey() instanceof NoteElement original)
                || !(entry.getValue() instanceof NoteElement clone)
                || !clone.isTiedToNext()) {
                continue;
            }

            var tie = original.tie();

            if (tie == null || !originalToClone.containsKey(tie.end())) {
                clone.untieDetached();
            }
        }
    }

    /**
     * A run of elements copied together with its spans.
     *
     * @param elements        the clones, in the order of the originals
     * @param spans           the spans of the source with both endpoints among the originals,
     *     re-anchored on the clones, in the order of the source
     * @param originalToClone by identity
     */
    record ClonedRun(
        List<StaffElement> elements,
        List<Span<?>> spans,
        Map<StaffElement, StaffElement> originalToClone
    ) {

        static ClonedRun of(
            List<StaffElement> originals, List<Span<?>> source, UnaryOperator<StaffElement> cloner) {
            var originalToClone = new IdentityHashMap<StaffElement, StaffElement>();
            var elements = new ArrayList<StaffElement>(originals.size());

            for (var original : originals) {
                var clone = cloner.apply(original);

                originalToClone.put(original, clone);
                elements.add(clone);
            }

            var spans = new ArrayList<Span<?>>();

            for (var span : source) {
                var clone = span.copyOnto(originalToClone);

                if (clone != null) {
                    spans.add(clone);
                }
            }

            return new ClonedRun(elements, spans, originalToClone);
        }
    }
}
