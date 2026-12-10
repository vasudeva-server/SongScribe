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

package songscribe.dom;

import songscribe.message.mutation.ElementField;

/**
 * The one name of a kind of attachment, of which an element holds at most one.
 *
 * <p>A class with constants rather than an enum, because a Java enum cannot be generic and
 * {@link StaffElement#findAttachment} returns the attachment typed by its kind.
 *
 * @param <T> the class of every attachment of this kind
 */
public final class AttachmentKind<T extends Attachment> {

    public static final AttachmentKind<FermataAttachment> FERMATA =
        new AttachmentKind<>(FermataAttachment.class, ElementField.FERMATA);

    public static final AttachmentKind<DynamicAttachment> DYNAMIC =
        new AttachmentKind<>(DynamicAttachment.class, ElementField.DYNAMIC_ATTACHMENT);

    public static final AttachmentKind<AnnotationAttachment> ANNOTATION =
        new AttachmentKind<>(AnnotationAttachment.class, ElementField.ANNOTATION);

    public static final AttachmentKind<TempoChangeAttachment> TEMPO_CHANGE =
        new AttachmentKind<>(TempoChangeAttachment.class, ElementField.TEMPO_CHANGE);

    public static final AttachmentKind<BeatChangeAttachment> BEAT_CHANGE =
        new AttachmentKind<>(BeatChangeAttachment.class, ElementField.BEAT_CHANGE);

    private final Class<T> attachmentClass;
    private final ElementField field;

    private AttachmentKind(Class<T> attachmentClass, ElementField field) {
        this.attachmentClass = attachmentClass;
        this.field = field;
    }

    /**
     * The field that an edit of this kind's attachment writes, so a span that a change of this
     * kind invalidates ({@link Tuplet#outcomeFor}) sees the same field on every route.
     */
    public ElementField field() {
        return field;
    }

    /**
     * @param attachment an attachment of this kind
     */
    T cast(Attachment attachment) {
        return attachmentClass.cast(attachment);
    }

    @Override
    public String toString() {
        return "AttachmentKind{" + attachmentClass.getSimpleName() + '}';
    }
}
