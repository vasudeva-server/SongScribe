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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * One element's attachments, at most one of each {@link AttachmentKind}.
 */
final class Attachments {

    private final Map<AttachmentKind<?>, Attachment> byKind = new LinkedHashMap<>();

    /**
     * When {@code attachment}'s kind already holds an attachment, {@code attachment} takes that
     * attachment's hand-placed offsets and replaces it.
     */
    void put(Attachment attachment) {
        var replaced = byKind.put(attachment.kind(), attachment);

        if (replaced != null) {
            attachment.copyBaseStateFrom(replaced);
        }
    }

    void remove(AttachmentKind<?> kind) {
        byKind.remove(kind);
    }

    /**
     * @return {@code null} when no attachment of {@code kind} is stored
     */
    <T extends Attachment> @Nullable T find(AttachmentKind<T> kind) {
        var attachment = byKind.get(kind);

        return attachment != null ? kind.cast(attachment) : null;
    }

    List<Attachment> view() {
        return List.copyOf(byKind.values());
    }

    /**
     * Afterwards this store holds a copy of each of {@code source}'s attachments, each with the
     * offsets of the attachment it copies, and nothing else.
     */
    void replaceWithCopiesOf(Attachments source) {
        byKind.clear();

        for (var attachment : source.byKind.values()) {
            put(attachment.copy());
        }
    }
}
