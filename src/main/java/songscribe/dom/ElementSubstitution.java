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

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * An element that takes the place of another on a line, as one edit that has not happened yet.
 *
 * <p>The replaced element takes along what cannot stand without it: the breath mark behind it,
 * unless the new element is a duration element, and the grace note paired with it, unless the new
 * element is a pitched note. A grace note that starts a line of the lyric text takes along the bar
 * that a deletion of the grace note takes ({@link StaffElementRun#effectiveRange}). When the new
 * element is then a repeat directly beside its opposite, the two become one
 * {@link ElementType#REPEAT_LEFT_RIGHT} ({@link StaffElementRun#joinedRepeatIndex}). At most one
 * pair joins.
 *
 * <p>The joined repeat keeps the annotation of the repeat that already stood on the line. It takes
 * the annotation of the new element only when that repeat has none.
 *
 * <p>Valid until the line next changes.
 */
public final class ElementSubstitution {

    /**
     * @param neighbor       the repeat that already stands on the line
     * @param sign           the repeat that the neighbor and the new element become
     * @param lostAnnotation the annotation of the new element, when {@code sign} cannot take it;
     *                       null when no annotation is lost
     */
    private record Join(StaffElement neighbor, StaffElement sign, @Nullable AnnotationAttachment lostAnnotation) {

        static Join of(ProjectedLine projectedLine, int neighborIndex, StaffElement newElement) {
            var sign = projectedLine.joinedRepeatFrom(neighborIndex);
            var annotation = newElement.findAttachment(AttachmentKind.ANNOTATION);
            var signHasAnnotation = sign.findAttachment(AttachmentKind.ANNOTATION) != null;

            if (annotation != null && !signHasAnnotation) {
                sign.putAttachment(annotation.copy());
            }

            return new Join(
                projectedLine.getElement(neighborIndex), sign, signHasAnnotation ? annotation : null);
        }
    }

    private final Line line;
    private final StaffElement replaced;
    private final StaffElement newElement;

    /** Null when the replaced element takes no grace note along. */
    private final @Nullable StaffElement takenGraceNote;

    /** Null when the replaced element takes no breath mark along. */
    private final @Nullable StaffElement takenBreathMark;

    private final @Nullable Join join;
    private final ProjectedEdit projectedEdit;

    /**
     * @param line       one of its song's lines
     * @param index      a place where {@link StaffElementRun#canReplaceElementAt} accepts the type
     *                   of {@code newElement}, other than that of the line's terminal
     * @param newElement in no line; converted from the element at {@code index}
     *                   ({@link StaffElement#convertedFrom})
     */
    public ElementSubstitution(Line line, int index, StaffElement newElement) {
        this.line = line;
        this.newElement = newElement;
        replaced = line.getElement(index);

        var takenRange = takenRange(line, index, newElement.getType());
        var begin = takenRange.begin();
        takenGraceNote = begin < index ? line.getElement(index - 1) : null;
        takenBreathMark = takenRange.end() > index ? line.getElement(takenRange.end()) : null;

        var projectedSong = ProjectedSong.asItStands(line.getSong());
        var projectedLine = projectedSong.projectedLine(line);
        replaceOn(projectedLine);

        var neighborIndex = projectedLine.joinedRepeatIndex(begin);

        if (neighborIndex == null) {
            join = null;
            projectedEdit = ProjectedEdit.substituted(line, takenRange, newElement, projectedSong).settled();
            return;
        }

        var joinedRange = neighborIndex < begin
            ? new ElementRange(begin - 1, takenRange.end())
            : new ElementRange(begin, takenRange.end() + 1);

        join = Join.of(projectedLine, neighborIndex, newElement);
        joinOn(projectedLine, join);
        projectedEdit = ProjectedEdit.substituted(line, joinedRange, join.sign(), projectedSong).settled();
    }

    private static ElementRange takenRange(Line line, int index, ElementType newType) {
        var takesGraceNote = line.isPairedGraceNoteTarget(index) && !newType.isPitchedNote();
        var takesBreathMark = line.isBreathMarkAt(index + 1) && !newType.isDuration();
        var begin = takesGraceNote
            ? line.effectiveRange(ElementRange.single(index - 1)).range().begin()
            : index;

        return new ElementRange(begin, takesBreathMark ? index + 1 : index);
    }

    /**
     * The line when the edit that calls {@link #make} closes, where one element stands in the place of
     * one range.
     */
    public ProjectedEdit projectedEdit() {
        return projectedEdit;
    }

    /**
     * The caller holds an open modification bracket.
     *
     * @return the index of the element that now stands in the place: the joined repeat, or the new
     *     element when nothing joined
     * @effects when the bracket closes, the line is as {@link #projectedEdit} states, with the line
     *     starts and the barlines in front of them settled ({@link LineStarts}), and one undo of the
     *     bracket restores it
     * @effects the change report has an entry for each attachment of the replaced element that the
     *     new element or the joined repeat cannot hold
     * @effects the change report has an entry when the replacement removes the glissando into the
     *     replaced element
     */
    public int make() {
        var song = line.getSong();

        RecordedChange.attachmentsLostTo(newElement.getType(), line, replaced).forEach(song::report);
        replaceOn(line);

        if (join == null) {
            return line.getElementIndex(newElement);
        }

        var lostAnnotation = join.lostAnnotation();

        if (lostAnnotation != null) {
            song.report(RecordedChange.attachmentRemoved(
                line, lostAnnotation, ChangeReason.General.REPEATS_JOINED));
        }

        joinOn(line, join);

        return line.getElementIndex(join.sign());
    }

    private void replaceOn(EditableRun run) {
        // Before the replacement, which would separate the pair and so end a word on the syllable
        // of the grace note. A deletion closes the word up instead. An ending whose barline goes with
        // the grace note moves to the replaced element, so the replacement still judges it with the new
        // element in place.
        if (takenGraceNote != null) {
            delete(run, takenGraceNote);
        }

        // A replacement and not a deletion, so that a span that ends on the replaced element
        // follows to the new one.
        run.setElement(run.indexOf(replaced), newElement);

        if (takenBreathMark != null) {
            delete(run, takenBreathMark);
        }
    }

    private void joinOn(EditableRun run, Join joinToMake) {
        // The sign takes the place of the neighbor and not of the new element, because a key change
        // can stand behind the neighbor, and a deletion of the neighbor would take it along.
        run.setElement(run.indexOf(joinToMake.neighbor()), joinToMake.sign());
        delete(run, newElement);
    }

    private static void delete(EditableRun run, StaffElement element) {
        run.deleteRange(run.effectiveRange(ElementRange.single(run.indexOf(element))));
    }
}
