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
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * One concrete kind of {@link Attachment} and how to build an attachment of it, so a table of
 * tests can run once per kind.
 *
 * @param kind    the concrete type, which pins a table to the sealed hierarchy
 * @param builder builds a new attachment of that kind each time it is called
 */
public record AttachmentCase(Class<? extends Attachment> kind, Supplier<Attachment> builder) {

    static Stream<AttachmentCase> cases() {
        return Stream.of(
            new AttachmentCase(
                AnnotationAttachment.class,
                () -> new AnnotationAttachment(new Annotation("dolce"))),
            new AttachmentCase(
                BeatChangeAttachment.class,
                () -> new BeatChangeAttachment(
                    new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET))),
            new AttachmentCase(
                TempoChangeAttachment.class,
                () -> new TempoChangeAttachment(new Tempo())),
            new AttachmentCase(
                FermataAttachment.class, FermataAttachment::new),
            new AttachmentCase(
                DynamicAttachment.class,
                () -> new DynamicAttachment(DynamicAttachment.DynamicType.FORTE))
        );
    }

    /**
     * @return every concrete attachment type, walking through {@link MetronomeAttachment}, which is
     *         itself sealed and abstract rather than a kind an element can carry
     */
    public static List<Class<?>> concreteAttachmentKinds() {
        return Stream.of(Attachment.class.getPermittedSubclasses())
            .flatMap(kind -> kind.isSealed()
                ? Stream.of(kind.getPermittedSubclasses())
                : Stream.of(kind))
            .toList();
    }

    @Override
    public String toString() {
        return kind.getSimpleName();
    }
}
