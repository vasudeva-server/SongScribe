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

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

/**
 * One concrete class of {@link Attachment} and how to build an attachment of it, so a table of
 * tests can run once per class. Two classes can share one {@link AttachmentKind}.
 *
 * @param attachmentClass    the concrete type, which pins a table to the sealed hierarchy
 * @param builder builds a new attachment of that class each time it is called
 * @param payload reads the value the attachment carries, or {@code null} for a class that carries
 *                none
 */
public record AttachmentCase(
    Class<? extends Attachment> attachmentClass,
    Supplier<Attachment> builder,
    @Nullable Function<Attachment, Object> payload
) {

    public static Stream<AttachmentCase> cases() {
        return Stream.of(
            new AttachmentCase(
                AnnotationAttachment.class,
                () -> new AnnotationAttachment(Annotation.of("dolce")),
                attachment -> ((AnnotationAttachment) attachment).getAnnotation()),
            new AttachmentCase(
                BeatChangeAttachment.class,
                () -> new BeatChangeAttachment(
                    new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET)),
                attachment -> ((BeatChangeAttachment) attachment).getBeatChange()),
            new AttachmentCase(
                TempoChangeAttachment.class,
                () -> new TempoChangeAttachment(Tempo.DEFAULT),
                attachment -> ((TempoChangeAttachment) attachment).getTempo()),
            new AttachmentCase(
                FermataAttachment.class,
                FermataAttachment::new,
                null),
            new AttachmentCase(
                DynamicAttachment.class,
                () -> new DynamicAttachment(DynamicAttachment.DynamicType.FORTE),
                attachment -> ((DynamicAttachment) attachment).getType())
        );
    }

    /**
     * @return every concrete attachment type, walking through {@link GlyphAttachment} and
     *         {@link MetronomeAttachment}, which are themselves sealed and abstract rather than
     *         classes an element can carry
     */
    public static List<Class<?>> concreteAttachmentClasses() {
        return Stream.of(Attachment.class.getPermittedSubclasses())
            .flatMap(kind -> kind.isSealed()
                ? Stream.of(kind.getPermittedSubclasses())
                : Stream.of(kind))
            .toList();
    }

    @Override
    public String toString() {
        return attachmentClass.getSimpleName();
    }
}
