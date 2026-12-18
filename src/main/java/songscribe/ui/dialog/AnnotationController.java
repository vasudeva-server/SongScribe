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
package songscribe.ui.dialog;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementWrite;
import songscribe.dom.OpName;

/**
 * Reads and writes the annotation on one element, for {@link AnnotationDialog}.
 *
 * <p>Nothing is refused, so {@link DialogController#validate} keeps its default: an
 * {@link Annotation} cannot be blank.
 */
public final class AnnotationController extends AttachmentDialogController<Annotation> {

    public AnnotationController(AttachmentTarget target) {
        super(target);
    }

    @Override
    protected AttachmentKind<AnnotationAttachment> kind() {
        return AttachmentKind.ANNOTATION;
    }

    @Override
    protected OpName opLabel(AttachmentOp op) {
        return OpName.of(switch (op) {
            case ADD -> Strings.ACTION_EDIT_OP_ADD_ANNOTATION;
            case CHANGE -> Strings.ACTION_EDIT_OP_CHANGE_ANNOTATION;
            case REMOVE -> Strings.ACTION_EDIT_OP_REMOVE_ANNOTATION;
        });
    }

    @Override
    protected @Nullable Annotation read() {
        var attachment = element().findAttachment(kind());

        return attachment != null ? attachment.getAnnotation() : null;
    }

    /**
     * A change that keeps the placement keeps the annotation's hand-placed offsets. A change of
     * placement does not, because the offsets are measured from where layout put the annotation on
     * the other side of the staff: the annotation goes where layout places it on the new side.
     */
    @Override
    protected AfterCommit commit(Annotation change) {
        var current = read();
        var placementChanged = current != null && current.placement() != change.placement();
        var put = new ElementWrite.PutAttachment(new AnnotationAttachment(change));

        if (placementChanged) {
            return modifyTarget(commitOp(), new ElementWrite.RemoveAttachment(kind()), put);
        }

        return modifyTarget(commitOp(), put);
    }
}
