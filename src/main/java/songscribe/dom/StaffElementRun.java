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
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

/**
 * A run of {@link StaffElement}s in order, and the rules that decide which of them mean nothing
 * apart.
 *
 * <p>Some elements cannot stand without a neighbor, so a range naming one of them really covers
 * both: a <b>paired grace note</b> goes with its host, a <b>key change</b> with the barline or
 * repeat in front of it ({@link KeyChangeElement}'s position invariant), a <b>breath mark</b>
 * with the element before it, and the <b>opening of a line of the lyric text</b> with the single
 * barline in front of it. The pairs are not symmetric. {@link #effectiveRange} is the one definition
 * of the pairing; a caller must not reimplement it.
 *
 * <p>A line of the lyric text has two starts. Its <b>musical start</b> is the note, grace note or rest
 * where it begins for the performer ({@link #startsLineAt}). Its <b>lyric start</b> is the first note
 * or grace note at or after the musical start ({@link #lyricStartOf}). For a line that begins on a
 * note, both are that note. The opening of the line is the two and what stands between them.
 */
public interface StaffElementRun {

    int FIRST_LEGAL_KEY_CHANGE_INDEX = 1;

    StaffElement getElement(int index);

    int elementCount();

    int effectiveElementCount();

    default boolean hasIndex(int index) {
        return index >= 0 && index < elementCount();
    }

    /**
     * @return always {@code false} for a run that belongs to no song
     */
    boolean isSongStartAt(int index);

    default NoteElement noteAt(int index) {
        var element = getElement(index);

        if (element instanceof NoteElement note) {
            return note;
        }

        throw new IllegalStateException("expected a note at index " + index + " but found " + element);
    }

    /**
     * Answers without checking that the following note is present, so that
     * {@link Fragment#capture} can recognize the orphan it has to trim.
     */
    default boolean isPairedGraceNote(int index) {
        return hasIndex(index) && getElement(index) instanceof NoteElement note && note.isPairedGraceNote();
    }

    default boolean isPairedGraceNoteTarget(int index) {
        return isPairedGraceNote(index - 1);
    }

    private boolean isKeyChangeBehindBarline(int index) {
        return isKeyChangeAt(index) && isBarAt(index - 1);
    }

    /**
     * @return whether a barline or a repeat stands directly before {@code index}, or a key change
     *     that itself stands behind one
     */
    default boolean isBehindBar(int index) {
        return isBarAt(index - 1) || isKeyChangeBehindBarline(index - 1);
    }

    /**
     * Whether the song must put a {@link ElementType#SINGLE_BARLINE} in front of the element, because
     * a line of the lyric text begins there and the element is neither first in this run nor behind
     * a bar.
     */
    default boolean owesLineStartBarline(int index) {
        return index > 0 && startsLineAt(index) && !isBehindBar(index);
    }

    default boolean isFollowedByLineStart(int index) {
        return hasIndex(index + 1) && startsLineAt(index + 1);
    }

    /**
     * A copy must take the barline in front of a key change, because without it the copy breaks the
     * position rule of {@link KeyChangeElement} wherever it lands.
     *
     * @return {@code begin - 1} when a key change at {@code begin} sits behind a barline,
     *     otherwise {@code begin}; never greater than {@code begin}
     */
    default int beginIncludingKeyChangeBarline(int begin) {
        return isKeyChangeBehindBarline(begin) ? begin - 1 : begin;
    }

    /**
     * The barline case is a decision, not a symmetry: a barline can outlive its key, but when the
     * user deletes a key change, the barline in front of it goes too, also one that the user
     * placed. The notator is not prompted, because {@code Selection.Range.contains} widens over the
     * same pairs and already shows both selected. An edit that removes a key change the user did
     * not select takes {@link #restatingKeyChangeRange} instead.
     *
     * <p>The barline of a line of the lyric text is not judged here but in {@link #effectiveRange},
     * because it depends on both ends of the range.
     *
     * @invariant no deletion of the range this begins leaves a key change at index 0
     */
    default int effectiveBegin(int begin) {
        return beginIncludingKeyChangeBarline(isPairedGraceNoteTarget(begin) ? begin - 1 : begin);
    }

    default int effectiveEnd(int end) {
        if (isBreathMarkAt(end + 1)) {
            return end + 1;
        }

        if (isKeyChangeBehindBarline(end + 1)) {
            return end + 1;
        }

        return end;
    }

    /**
     * The range a deletion or copy of {@code range} actually covers, widened at both ends by
     * {@link #effectiveBegin} and {@link #effectiveEnd}. Every query that asks about a deletion
     * must ask about this range, not the caller's raw selection.
     *
     * <p>The bar in front of a key change at the beginning of {@code range} stays when the element
     * directly behind the widened range starts a line of the lyric text, because the bar then
     * belongs to that line start too.
     *
     * <p>A {@link ElementType#SINGLE_BARLINE} without an annotation directly in front of the musical
     * start of a line of the lyric text goes with the line start, also one that the user placed: a
     * range that begins at the musical start and holds everything through the lyric start takes it.
     * Every other bar there stays, and so does the barline when the range leaves the lyric start,
     * because the line then begins at what is left of its opening ({@link LineStarts}).
     *
     * @param range the elements the caller named
     * @return the widened range, whose {@link EffectiveRange#range()} always contains
     *     {@code range}. Its removal can still take the bar of a line start behind it:
     *     {@link #leavesLineStartWithoutBar}
     */
    default EffectiveRange effectiveRange(ElementRange range) {
        var end = effectiveEnd(range.end());
        var leavesBarToLineStart = isKeyChangeAt(range.begin()) && isFollowedByLineStart(end);
        var begin = leavesBarToLineStart ? range.begin() : effectiveBegin(range.begin());
        var paired = new ElementRange(begin, end);
        var takesBarOfLineStart = isUnannotatedSingleBarlineAt(begin - 1) && beginsWithLineOpening(paired);

        return new EffectiveRange(takesBarOfLineStart ? new ElementRange(begin - 1, end) : paired);
    }

    private boolean beginsWithLineOpening(ElementRange range) {
        var begin = range.begin();

        return startsLineAt(begin)
            && lyricStartOf(begin) instanceof Integer lyricStart
            && range.contains(lyricStart);
    }

    /**
     * Whether the removal of {@code range} leaves a line of the lyric text that begins neither first in
     * this run nor behind a bar. The line of a musical start that {@code range} holds counts when its
     * lyric start stays.
     */
    default boolean leavesLineStartWithoutBar(EffectiveRange range) {
        var removed = range.range();

        return removed.begin() > 0
            && !isBehindBar(removed.begin())
            && (isFollowedByLineStart(removed.end()) || leavesLyricStartOfRemovedStart(removed));
    }

    private boolean leavesLyricStartOfRemovedStart(ElementRange removed) {
        return lineStartIndexes()
            .filter(removed::contains)
            .anyMatch(lineStart ->
                lyricStartOf(lineStart) instanceof Integer lyricStart && lyricStart > removed.end());
    }

    /**
     * The range that goes when an edit removes a key change because it restates the key in effect:
     * the key change, and the bar in front of it only when that is a
     * {@link ElementType#SINGLE_BARLINE} without an annotation.
     *
     * <p>The app adds such a barline where a new key change needs one, and it must not stay when
     * the key change goes. It never adds another type of bar or an annotation, so any other bar is
     * one that the user wrote, and an edit in another place must not remove it.
     *
     * <p>The bar stays, whatever its type, when the element directly behind the key change starts a
     * line of the lyric text, because the bar then belongs to that line start too.
     *
     * @param index the index of a key change
     */
    default EffectiveRange restatingKeyChangeRange(int index) {
        var keyChangeOnly = ElementRange.single(index);

        return isUnannotatedSingleBarlineAt(index - 1)
            ? effectiveRange(keyChangeOnly)
            : new EffectiveRange(keyChangeOnly);
    }

    /**
     * The song adds only a bar of this kind, for a key change or for a line start. Any other bar is one
     * that the user wrote, so the song must not remove it on its own.
     *
     * @param index can be -1, before the first element, and the answer is then false
     */
    default boolean isUnannotatedSingleBarlineAt(int index) {
        return isTypeAt(index, ElementType.SINGLE_BARLINE)
            && getElement(index).findAttachment(AttachmentKind.ANNOTATION) == null;
    }

    default @Nullable Integer precedingGraceNoteIndex(int index) {
        var candidateIndex = index - 1;

        if (candidateIndex < 0) {
            return null;
        }

        return getElement(candidateIndex).getType().isGraceNote() ? candidateIndex : null;
    }

    /**
     * Does not test the barline in front, so a key change that reached the line by any route
     * answers {@code true}.
     */
    default boolean isKeyChangeAt(int index) {
        return hasIndex(index) && getElement(index).getType().isKeyChange();
    }

    default boolean isBreathMarkAt(int index) {
        return hasIndex(index) && getElement(index).getType().isBreathMark();
    }

    private boolean isBarAt(int index) {
        return hasIndex(index) && getElement(index).getType().isBar();
    }

    default boolean isDurationAt(int index) {
        return hasIndex(index) && getElement(index).getType().isDuration();
    }

    /**
     * A closing repeat and an opening repeat directly behind it join into one
     * {@link ElementType#REPEAT_LEFT_RIGHT}. No other two signs join.
     *
     * @param index the index of any element
     * @return the index of the other repeat of the pair, or {@code null} when the element at
     *     {@code index} joins nothing
     */
    default @Nullable Integer joinedRepeatIndex(int index) {
        return switch (getElement(index).getType()) {
            case REPEAT_LEFT -> isTypeAt(index - 1, ElementType.REPEAT_RIGHT) ? index - 1 : null;
            case REPEAT_RIGHT -> isTypeAt(index + 1, ElementType.REPEAT_LEFT) ? index + 1 : null;
            default -> null;
        };
    }

    private boolean isTypeAt(int index, ElementType type) {
        return hasIndex(index) && getElement(index).getType() == type;
    }

    /**
     * The sign that two joined repeats become.
     *
     * @param index the index of the repeat of the pair whose attachments the sign keeps
     * @return a detached {@code REPEAT_LEFT_RIGHT}, in no line
     */
    default StaffElement joinedRepeatFrom(int index) {
        return StaffElement.convertedFrom(ElementType.REPEAT_LEFT_RIGHT, getElement(index));
    }

    /**
     * @return {@code null} when the element before {@code index} is not a note with a glissando,
     *     or when there is no element before it
     */
    default @Nullable NoteElement noteWithGlissandoInto(int index) {
        return hasIndex(index - 1) && getElement(index - 1) instanceof NoteElement note && note.hasGlissando()
            ? note
            : null;
    }

    default boolean hasGlissandoInto(int index) {
        return noteWithGlissandoInto(index) != null;
    }

    /**
     * @param index an insertion index, {@code 0..}{@link #elementCount()}
     * @return whether a {@link ElementType#SINGLE_BARLINE} inserted at {@code index} would end a span
     *     or a glissando
     */
    boolean breaksSpanWithBarlineAt(int index);

    /**
     * @return the pitched note directly after {@code index}, which can be a note at the same pitch;
     *     {@code null} when another element, or nothing, stands there
     */
    default @Nullable NoteElement pitchedNoteAfter(int index) {
        return hasIndex(index + 1)
            && getElement(index + 1) instanceof NoteElement note
            && note.getType().isPitchedNote()
            ? note
            : null;
    }

    /**
     * @return the note that the song's glissando from the note at {@code sourceIndex} leads to;
     *     {@code null} when no pitched note stands directly after it, as while a grace note waits
     *     there for its host, or when the two sound the same pitch, as while a drag holds one of them
     *     on the pitch of the other
     */
    default @Nullable NoteElement glissandoTargetAt(int sourceIndex) {
        return isSamePitchAsFollower(sourceIndex) ? null : pitchedNoteAfter(sourceIndex);
    }

    /**
     * @return whether the element at {@code index} is a note with a glissando and no pitched note
     *     stands directly after it in this run; false when {@code index} is -1, before the first element
     */
    default boolean hasGlissandoWithoutSecondNote(int index) {
        return hasIndex(index)
            && getElement(index) instanceof NoteElement note
            && note.hasGlissando()
            && pitchedNoteAfter(index) == null;
    }

    /**
     * @param insertionIndex the index the key change would land at, at least
     *     {@link #FIRST_LEGAL_KEY_CHANGE_INDEX}
     * @return {@code true} when the element already at {@code insertionIndex - 1} is neither a
     *     barline nor a repeat, so a {@link ElementType#SINGLE_BARLINE} is owed in front
     */
    default boolean needsBarlineBeforeKeyChangeAt(int insertionIndex) {
        return !isBarAt(insertionIndex - 1);
    }

    /**
     * Returns {@code range} narrowed to the elements that are not grace notes: the same range
     * with its ends drawn inward to the first and last non-grace element.
     *
     * @param range the range to narrow; every index in it satisfies {@link #hasIndex}
     * @return the sub-range of {@code range} from its first non-grace element to its last, or
     *     {@code null} when every element in {@code range} is a grace note
     * @invariant a non-null result lies within {@code range} and holds at least one element
     */
    default @Nullable ElementRange nonGraceRange(ElementRange range) {
        var first = range.begin();

        while (first <= range.end() && getElement(first).getType().isGraceNote()) {
            first++;
        }

        if (first > range.end()) {
            return null;
        }

        var last = range.end();

        while (getElement(last).getType().isGraceNote()) {
            last--;
        }

        return new ElementRange(first, last);
    }

    private boolean isKeyChangeBarlineAt(int index) {
        return isKeyChangeBehindBarline(index + 1);
    }

    private boolean isBarDirectlyBeforeLineStartAt(int index) {
        return isBarAt(index) && isFollowedByLineStart(index);
    }

    /**
     * @return whether the element is the barline or the repeat that a line start stands
     *     {@linkplain #isBehindBar behind}, also when a key change stands between the two
     */
    default boolean isBarOfLineStartAt(int index) {
        return isBarDirectlyBeforeLineStartAt(index)
            || (isKeyChangeBehindBarline(index + 1) && isFollowedByLineStart(index + 1));
    }

    /**
     * Whether the element at {@code index} may be replaced in place, keeping its index, by an
     * element of type {@code incoming}.
     *
     * <p>Two things are refused whatever {@code incoming} is, both because they are half of a
     * pair that only means anything whole: a <b>grace note</b>, which belongs to the host that
     * follows it, and either half of a <b>key change and the barline it sits behind</b>.
     *
     * <p>A <b>barline</b> — an {@code incoming} whose {@link ElementType#isBar()} is true — is
     * also refused where it would stand first in the song ({@link SongStartRule}): at the song-start
     * slot, or on the host of a paired grace note at that slot. A replacement by anything but a
     * pitched note takes the paired grace note in front of it along, so the barline would then
     * stand where the grace note stood.
     *
     * <p>A <b>bar directly in front of an element that starts a line</b> of the lyric text
     * ({@link #startsLineAt}) is refused unless {@code incoming} is a bar too, because the line start
     * must stand behind one.
     *
     * <p>Says nothing about what may be <em>inserted</em> at {@code index}: a replacement takes
     * the element's place, while an insertion lands in front of it.
     * {@link #canInsertElementAt} is the insertion-side question.
     *
     * @param index    element index; out of range yields true, since nothing stands there to
     *                 protect and the caller's own bounds decide what happens next
     * @param incoming the type of the element that would take the place of the one at
     *                 {@code index}
     * @return {@code true} when an element of type {@code incoming} may replace the element at
     *     {@code index}
     */
    default boolean canReplaceElementAt(int index, ElementType incoming) {
        if (!hasIndex(index)) {
            return true;
        }

        return !getElement(index).getType().isGraceNote()
            && !isKeyChangeAt(index)
            && !isKeyChangeBarlineAt(index)
            && (incoming.isBar() || !isBarDirectlyBeforeLineStartAt(index))
            && !(incoming.isBar() && isSongStartAt(effectiveBegin(index)));
    }

    /**
     * Whether an element may be inserted in front of the element at {@code index} — the sibling
     * of {@link #canReplaceElementAt}, which answers whether the element at {@code index} may be
     * written over instead.
     *
     * <p>Two slots are refused, both because they sit <em>inside</em> a pair that only means
     * anything adjacent:
     *
     * <ul>
     *   <li>in front of a <b>mid-line key change</b>, which is the gap between it and the
     *       barline it stands behind. Anything landing there leaves the key change preceded by
     *       something other than a barline, breaking {@link KeyChangeElement}'s position
     *       invariant.</li>
     *   <li>in front of the <b>host of a paired grace note</b>, which is the gap between the
     *       grace note and the note it decorates. The two mean nothing apart, so nothing goes
     *       between them.</li>
     * </ul>
     *
     * <p>Says nothing about which of the remaining slots a particular operation wants. That is
     * each operation's own rule, and it is asked separately — a key change is never the first
     * element on a line, for instance, which this does not know or care about.
     *
     * @param index the slot an element would be inserted at, so that it lands in front of the
     *     element currently at {@code index}; out of range — including
     *     {@link #effectiveElementCount()}, the slot past the last element — yields true, since
     *     nothing stands there to be split
     * @return {@code true} when an element may be inserted at {@code index}
     */
    default boolean canInsertElementAt(int index) {
        return !isKeyChangeAt(index) && !isPairedGraceNoteTarget(index);
    }

    /**
     * Whether a run of elements may be inserted in front of the element at {@code index}: the
     * rule {@link #canInsertElementAt} states for a single element, the song-start rule for the
     * run's first element, and the breath-mark placement rule for the run's two ends.
     *
     * <p><b>No barline stands first in the song</b> ({@link SongStartRule}), so a run whose first
     * element is a barline — its {@link ElementType#isBar()} is true — is refused at the
     * song-start slot, {@link #isSongStartAt}.
     *
     * <p><b>A breath mark stands only immediately after a duration element</b> — a pitched note
     * or a rest, the types whose {@link ElementType#isDuration()} is true. {@code canInsertElementAt}
     * refuses the two slots inside a pair; this rule adds the two ways a run can break that
     * invariant at its ends:
     *
     * <ul>
     *   <li>the run's <b>first</b> element is a breath mark, so it needs a duration element in
     *       front of it and no breath mark already at {@code index} —
     *       {@link #canLeadRunAt(int)};</li>
     *   <li>a breath mark already stands at {@code index}, so the run's <b>last</b> element,
     *       which will stand in front of it, must be a duration element —
     *       {@link #canTrailRunAt(int, ElementType)}.</li>
     * </ul>
     *
     * @param index the slot the run would be inserted at, so that its first element lands in
     *     front of the element currently at {@code index}
     * @param run the elements that would land there, in order; must not be empty
     * @return {@code true} when {@code run} may be inserted at {@code index}
     */
    default boolean canInsertRunAt(int index, List<? extends StaffElement> run) {
        if (!canInsertElementAt(index)) {
            return false;
        }

        var firstType = run.getFirst().getType();

        if (firstType.isBar() && isSongStartAt(index)) {
            return false;
        }

        if (firstType.isBreathMark() && !canLeadRunAt(index)) {
            return false;
        }

        return canTrailRunAt(index, run.getLast().getType());
    }

    default boolean canLeadRunAt(int index) {
        return canLeadRunAt(new InsertionTarget.AtIndex(index));
    }

    default boolean canLeadRunAt(InsertionTarget target) {
        return isDurationAt(target.insertIndex() - 1) && !isBreathMarkAt(target.successorIndex());
    }

    default boolean canTrailRunAt(int index, ElementType last) {
        return canTrailRunAt(new InsertionTarget.AtIndex(index), last);
    }

    default boolean canTrailRunAt(InsertionTarget target, ElementType last) {
        return !isBreathMarkAt(target.successorIndex()) || last.isDuration();
    }

    /**
     * Whether a mid-line key change, with the barline it stands behind, may be inserted in front
     * of the element at {@code index}.
     *
     * <p>The two slots {@link #canInsertElementAt} refuses are refused here too, and four more:
     *
     * <ul>
     *   <li><b>Index 0.</b> A {@link KeyChangeElement} is never the first element of a line —
     *       its position invariant — and a key change there would only restate what the line's
     *       header already says.</li>
     *   <li><b>Every index past the last note.</b> A key change there
     *       governs no note on this line, so it says nothing the next line's own key does not
     *       say, and the cautionary already draws that key at this line's end. The test is the
     *       last note rather than the last element, because what a key change is worth is the
     *       pitches it moves: the index of the last note is taken, and the positions before a
     *       trailing barline, a trailing rest, or the end of the line are refused alike. A run
     *       holding no note at all offers no position.</li>
     *   <li><b>The two indices flanking a key change already on the run</b>: immediately before
     *       the barline it sits behind, and immediately after it. The barline and the key change
     *       are one unit — {@link #effectiveBegin} deletes them together — so the position in
     *       front of the pair goes as well as the one behind it, or a second barline-plus-key
     *       could be dropped directly in front of the first.</li>
     *   <li><b>The index in front of a breath mark.</b> A breath mark stands only directly after
     *       a duration element, and the inserted run ends with the key change —
     *       {@link #canTrailRunAt(int, ElementType)}.</li>
     * </ul>
     *
     * @param index the slot the key change would be inserted at, so that it lands in front of the
     *     element currently at {@code index}; out of range yields {@code false}, since no note
     *     follows it
     * @return {@code true} when a key change may be inserted at {@code index}
     */
    default boolean canInsertKeyChangeAt(int index) {
        var lastNoteIndex = lastNoteIndex();

        if (lastNoteIndex == null) {
            return false;
        }

        return index > 0
            && index <= lastNoteIndex
            && canInsertElementAt(index)
            && !isKeyChangeAt(index - 1)
            && !isKeyChangeAt(index + 1)
            && canTrailRunAt(index, ElementType.KEY_CHANGE);
    }

    default boolean isEmpty() {
        return elementCount() == 0;
    }

    private @Nullable Integer lastNoteIndex() {
        return lastIndexBefore(this::getElement, elementCount(), ElementType::isNote);
    }

    /**
     * @param index not negative. A note there, and a note directly after it, must not be
     *     {@link AccidentalState.Adopting}
     * @return whether the element at {@code index} and the one directly after it are notes that sound
     *     the same pitch, as {@link NoteElement#soundsSamePitchAs} defines it; false also when either
     *     is not a note, or nothing stands after {@code index}
     */
    default boolean isSamePitchAsFollower(int index) {
        if (index + 1 >= elementCount()) {
            return false;
        }

        return getElement(index) instanceof NoteElement note
            && getElement(index + 1) instanceof NoteElement follower
            && note.soundsSamePitchAs(follower);
    }

    /**
     * Does not vary by script. {@link StaffElement#canBearSyllable} states the rule.
     */
    default boolean canBearSyllableAt(int index) {
        return getElement(index).canBearSyllable(index >= 1 ? getElement(index - 1) : null);
    }

    /**
     * A rule about the lyrics of a run asks this and not the element, because the projection of an
     * edit answers with the lyric that the edit leaves, which the element does not hold yet.
     *
     * @return {@code null} when nothing is written there in that script
     */
    default @Nullable Lyric lyricAt(int index, Script script) {
        return getElement(index).getLyricForScript(script);
    }

    /**
     * A rule about a run asks this and not the element, because the projection of an edit answers with
     * the place that the edit leaves, which the element does not hold yet.
     */
    default LinePlace linePlaceAt(int index) {
        return LinePlace.of(getElement(index));
    }

    /**
     * Whether the element is the musical start of a line of the lyric text.
     */
    default boolean startsLineAt(int index) {
        return linePlaceAt(index) == LinePlace.LINE_START;
    }

    /**
     * The index of each musical start on this run, ascending.
     */
    default IntStream lineStartIndexes() {
        return IntStream.range(0, elementCount()).filter(this::startsLineAt);
    }

    /**
     * @param lineStartIndex the index of a musical start
     * @return the index of its lyric start; {@code null} when no note and no grace note stands there or
     *     behind it on this run, as when the opening of the song is the only element of its line
     */
    default @Nullable Integer lyricStartOf(int lineStartIndex) {
        return firstNoteIndexFrom(lineStartIndex);
    }

    /**
     * @param from a position in {@code 0..elementCount()}
     * @return {@code null} when no note and no grace note stands at {@code from} or behind it
     */
    default @Nullable Integer firstNoteIndexFrom(int from) {
        return firstIndexAmong(IntStream.range(from, elementCount()), this::getElement, ElementType::isNote);
    }

    /**
     * Whether a syllable is missing here: the element can bear one, holds no lyric for
     * {@code script}, and no tie reaches it, since a tied note continues a note already sung.
     */
    default boolean isSyllableMissingAt(int index, Script script) {
        return canBearSyllableAt(index)
            && lyricAt(index, script) == null
            && !isReachedByTie(index);
    }

    /**
     * @return whether a tie ends on the element at {@code index}, from a note of this run or of the
     *     line before it; a run that belongs to no line has no line before it
     */
    boolean isReachedByTie(int index);

    /**
     * @param from a position in {@code 0..elementCount()}
     * @return {@code null} when every element from {@code from} on is a legal tie separator
     *     ({@link ElementType#isLegalTieSeparator})
     */
    default @Nullable Integer firstNonTieSeparatorIndexFrom(int from) {
        return firstIndexAmong(
            IntStream.range(from, elementCount()), this::getElement, type -> !type.isLegalTieSeparator());
    }

    /**
     * @param before a position in {@code 0..elementCount()}; the element there is not examined
     * @return {@code null} when every element before {@code before} is a legal tie separator
     *     ({@link ElementType#isLegalTieSeparator})
     */
    default @Nullable Integer lastNonTieSeparatorIndexBefore(int before) {
        return lastIndexBefore(this::getElement, before, type -> !type.isLegalTieSeparator());
    }

    /**
     * @return whether the walk of a tie from a note before {@code range} ends on an element of
     *     {@code range}, whatever that element is
     */
    default boolean endsTieWalk(ElementRange range) {
        var reachedIndex = firstNonTieSeparatorIndexFrom(range.begin());

        return reachedIndex != null && reachedIndex <= range.end();
    }

    /**
     * A grace-host pair's lyric lives on the grace note, so a gesture on the host resolves
     * to the grace note.
     *
     * @return {@code null} when the element the gesture resolves to can bear no syllable
     */
    default @Nullable Integer syllableHolderIndex(int index) {
        var targetIndex = isPairedGraceNoteTarget(index) ? index - 1 : index;
        return canBearSyllableAt(targetIndex) ? targetIndex : null;
    }

    /**
     * Returns the index of the nearest element before {@code fromIndex} that is not a grace
     * note. {@code fromIndex} itself is not examined.
     *
     * <p>Grace notes are transparent to callers reasoning about a note's real neighbors:
     * one can sit between two beamed notes without joining their beam, so the neighbor
     * that matters is the one on its far side.
     *
     * @param fromIndex the index to search back from
     * @return the nearest non-grace index below {@code fromIndex}, or {@code null} when every
     *     element before it is a grace note or nothing stands before it
     */
    default @Nullable Integer previousNonGraceIndex(int fromIndex) {
        return lastIndexBefore(this::getElement, fromIndex, type -> !type.isGraceNote());
    }

    /**
     * @param from at or above 0
     * @return {@code null} when no element from {@code from} on passes
     */
    static @Nullable Integer firstIndexFrom(
        List<? extends StaffElement> elements, int from, Predicate<ElementType> matches
    ) {
        return firstIndexAmong(IntStream.range(from, elements.size()), elements::get, matches);
    }

    private static @Nullable Integer firstIndexAmong(
        IntStream positions, IntFunction<? extends StaffElement> elementAt, Predicate<ElementType> matches
    ) {
        var first = positions.filter(position -> matches.test(elementAt.apply(position).getType())).findFirst();

        return first.isPresent() ? first.getAsInt() : null;
    }

    /**
     * @param before a position in {@code 0..elements.size()}; the element there is not examined
     * @return {@code null} when no element before {@code before} passes
     */
    static @Nullable Integer lastIndexBefore(
        List<? extends StaffElement> elements, int before, Predicate<ElementType> matches
    ) {
        return lastIndexBefore(elements::get, before, matches);
    }

    private static @Nullable Integer lastIndexBefore(
        IntFunction<? extends StaffElement> elementAt, int before, Predicate<ElementType> matches
    ) {
        for (var i = before - 1; i >= 0; i--) {
            if (matches.test(elementAt.apply(i).getType())) {
                return i;
            }
        }

        return null;
    }

    /**
     * Returns the {@link #restatingKeyChangeRange} of every key change at or after
     * {@code fromIndex} that restates the key already in effect immediately before it — a stranded
     * key change, which cancels nothing and so draws no signature at all.
     *
     * <p>{@code keyInEffect} is the key that <em>will</em> be in effect at {@code fromIndex} once
     * the caller's edit commits, not what is in effect now: this query is pure and pre-mutation,
     * like every other reconciliation input, so a caller evaluates it before touching the run.
     *
     * <p>Removing one of these ranges can neither create nor hide another, and cannot change the
     * key in effect at any position — it deletes a step that steps to the value already held. So
     * a caller may compute the whole list once, before anything commits, without its own edit
     * invalidating it.
     *
     * <p>A caller that deletes these ranges must work from the last to the first, because each
     * deletion moves the indices behind it.
     *
     * @param fromIndex   the lowest index to count a key change at
     * @param keyInEffect the key to suppose is in effect from {@code fromIndex} onward once the
     *                    caller's edit commits
     * @return the ranges to remove, in ascending order and pairwise disjoint. The first may begin
     *     one index below {@code fromIndex}, when a key change stands at {@code fromIndex} itself
     *     and the barline in front of it goes with it
     */
    default List<EffectiveRange> redundantKeyChangeRanges(int fromIndex, Key keyInEffect) {
        var ranges = new ArrayList<EffectiveRange>();
        var trackedKey = keyInEffect;

        for (var index = Math.max(fromIndex, FIRST_LEGAL_KEY_CHANGE_INDEX);
             index < effectiveElementCount(); index++) {

            if (getElement(index) instanceof KeyChangeElement keyChange) {
                // The tracked key never advances past a stranded key change, because it already
                // equals it, so one forward pass finds every one of them.
                if (keyChange.getKey() == trackedKey) {
                    ranges.add(restatingKeyChangeRange(index));
                } else {
                    trackedKey = keyChange.getKey();
                }
            }
        }

        return ranges;
    }

    /**
     * As {@link #redundantKeyChangeRanges(int, Key)} over the whole run, with {@code keyInEffect}
     * the key the run will start in once the caller's edit commits.
     *
     * @param keyInEffect the key this run will start in once the caller's edit commits
     * @return the ranges to remove, in ascending order and pairwise disjoint
     */
    default List<EffectiveRange> redundantKeyChangeRanges(Key keyInEffect) {
        return redundantKeyChangeRanges(FIRST_LEGAL_KEY_CHANGE_INDEX, keyInEffect);
    }

    /**
     * Returns the barlines and repeats that stand first in this run, the ones
     * {@link SongStartRule} says a song may not start with, each widened to the pair it belongs to, so a key change behind one goes
     * with it.
     *
     * <p>A line's terminal is never among them, because the walk stops at
     * {@link #effectiveElementCount}.
     *
     * @return {@code null} when this run does not start with a barline or repeat
     */
    default @Nullable LeadingBars leadingBars() {
        var ranges = new ArrayList<EffectiveRange>();
        var index = 0;

        while (index < effectiveElementCount() && getElement(index).getType().isBar()) {
            var effectiveRange = effectiveRange(ElementRange.single(index));
            ranges.add(effectiveRange);
            index = effectiveRange.range().end() + 1;
        }

        return ranges.isEmpty() ? null : new LeadingBars(ranges, lastKeyChangeKeyIn(0, index));
    }

    /**
     * Indices below {@link #FIRST_LEGAL_KEY_CHANGE_INDEX} are treated as that index rather than
     * rejected.
     *
     * @return {@code null} when no key change stands at or after {@code fromIndex}, in which
     *     case the run leaves in effect whatever it started in
     */
    default @Nullable Key lastKeyChangeKeyFrom(int fromIndex) {
        return lastKeyChangeKeyIn(fromIndex, elementCount());
    }

    /**
     * @param index    an insertion index, {@code 0..}{@link #elementCount()}
     * @param startKey the key to suppose this run begins in
     * @return the key an element inserted at {@code index} is in: the key of the last key change
     *     at an index below {@code index}, or {@code startKey} when none stands there. A key
     *     change at {@code index} itself is not counted
     */
    default Key keyBefore(int index, Key startKey) {
        var lastKeyChangeKey = lastKeyChangeKeyIn(0, index);

        return lastKeyChangeKey != null ? lastKeyChangeKey : startKey;
    }

    /**
     * Unlike {@link StaffElement#getGlyphWidthSs}, it measures a key change against the key before it
     * in this run, which need not be the line that the element is on.
     *
     * @param startKey the key to suppose this run begins in
     */
    default double glyphWidthSs(int index, Key startKey) {
        var element = getElement(index);

        return element instanceof KeyChangeElement keyChange
            ? keyChange.getKey().signatureRunFrom(keyBefore(index, startKey)).widthSs()
            : element.getGlyphWidthSs();
    }

    /**
     * @return {@code null} when no key change stands in {@code fromIndex..toIndex - 1}
     */
    private @Nullable Key lastKeyChangeKeyIn(int fromIndex, int toIndex) {
        var lowestIndex = Math.max(fromIndex, FIRST_LEGAL_KEY_CHANGE_INDEX);

        for (var index = toIndex - 1; index >= lowestIndex; index--) {
            if (getElement(index) instanceof KeyChangeElement keyChange) {
                return keyChange.getKey();
            }
        }

        return null;
    }

    /**
     * Returns the key this run leaves off in when it starts in {@code runningKey}: its last key
     * change's key when it holds one, and {@code runningKey} when it does not.
     *
     * <p>A run holding a key change ends in that change's key however it began, because a key
     * change establishes an absolute key rather than transposing the one before it.
     *
     * @param runningKey the key to suppose this run begins in
     * @return the key in effect after this run's last element under that supposition
     */
    default Key keyAtEndUnder(Key runningKey) {
        return keyAtEndUnder(FIRST_LEGAL_KEY_CHANGE_INDEX, runningKey);
    }

    /**
     * As {@link #keyAtEndUnder(Key)}, counting only key changes at or after {@code fromIndex}.
     *
     * @param fromIndex  the lowest element index to count a key change at
     * @param runningKey the key to suppose is in effect from {@code fromIndex} onward
     * @return the key in effect after this run's last element under that supposition
     */
    default Key keyAtEndUnder(int fromIndex, Key runningKey) {
        var lastKeyChangeKey = lastKeyChangeKeyFrom(fromIndex);

        return lastKeyChangeKey != null ? lastKeyChangeKey : runningKey;
    }

    /**
     * What {@link #leadingBars} found at the start of a run.
     *
     * <p>Removing the ranges takes the key changes behind the barlines with them. The key of the
     * last of those key changes is the key the rest of the run sounds in, so it moves onto the
     * line the run starts.
     *
     * @param ranges   ascending, pairwise disjoint and contiguous from index 0; never empty
     * @param movedKey the key of the last key change in {@code ranges}; {@code null} when they
     *                 hold none, and their removal moves no key
     */
    record LeadingBars(List<EffectiveRange> ranges, @Nullable Key movedKey) {

        public LeadingBars {
            ranges = List.copyOf(ranges);
        }
    }

    /**
     * The inclusive element range {@code [begin, end]} on a run. It says nothing about pairing:
     * {@link #effectiveRange} turns it into the range a deletion or a copy really covers.
     */
    record ElementRange(int begin, int end) {

        public ElementRange {
            if (begin < 0) {
                throw new IllegalArgumentException("ElementRange begin " + begin + " is negative");
            }

            if (begin > end) {
                throw new IllegalArgumentException(
                    "ElementRange begin " + begin + " is after end " + end);
            }
        }

        public static ElementRange single(int index) {
            return new ElementRange(index, index);
        }

        public int size() {
            return end - begin + 1;
        }

        public boolean contains(int index) {
            return index >= begin && index <= end;
        }

        public boolean containsExcludingBounds(int index) {
            return index > begin && index < end;
        }

        public boolean overlaps(ElementRange other) {
            return begin <= other.end() && other.begin() <= end;
        }

        public boolean contains(ElementRange other) {
            return begin <= other.begin() && other.end() <= end;
        }

        public ElementRange shiftedBy(int offset) {
            return new ElementRange(begin + offset, end + offset);
        }
    }

    /**
     * An {@link ElementRange} whose removal leaves no element without the neighbor that it cannot
     * stand without. The methods that delete take this type, so a range that nobody checked for
     * that cannot reach them.
     *
     * <p>It always comes from {@link StaffElementRun#effectiveRange} or
     * {@link StaffElementRun#restatingKeyChangeRange} of the run, and can be moved along it.
     */
    final class EffectiveRange {

        private final ElementRange range;

        private EffectiveRange(ElementRange range) {
            this.range = range;
        }

        public ElementRange range() {
            return range;
        }

        public EffectiveRange shiftedBy(int offset) {
            return new EffectiveRange(range.shiftedBy(offset));
        }

        @Override
        public boolean equals(@Nullable Object other) {
            return other instanceof EffectiveRange that && range.equals(that.range);
        }

        @Override
        public int hashCode() {
            return range.hashCode();
        }

        @Override
        public String toString() {
            return "EffectiveRange" + range;
        }
    }

    /**
     * Where a run of elements is inserted: at a plain index, or in place of a range this
     * insertion deletes first.
     */
    sealed interface InsertionTarget {

        int insertIndex();

        /**
         * @return {@code null} for {@link AtIndex}
         */
        @Nullable EffectiveRange deleteRange();

        /**
         * The first index that the insertion leaves standing after itself, in the indices of the
         * run before the insertion.
         */
        int successorIndex();

        record AtIndex(int index) implements InsertionTarget {

            @Override
            public int insertIndex() {
                return index;
            }

            @Override
            public @Nullable EffectiveRange deleteRange() {
                return null;
            }

            @Override
            public int successorIndex() {
                return index;
            }
        }

        record Replacing(EffectiveRange range) implements InsertionTarget {

            @Override
            public int insertIndex() {
                return range.range().begin();
            }

            @Override
            public EffectiveRange deleteRange() {
                return range;
            }

            @Override
            public int successorIndex() {
                return range.range().end() + 1;
            }
        }
    }
}
