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

/**
 * Takes from each element of a freshly parsed song the attachments that its type cannot hold.
 */
final class AttachmentLoadPass {

    private AttachmentLoadPass() {
    }

    /**
     * @param song the song being loaded
     * @invariant afterwards every attachment in {@code song} is of a kind that its element's type
     *     can hold ({@link ElementType#canHold})
     * @effects records to the load's report one {@link RecordedChange#attachmentRemoved} entry for
     *     each removed attachment, in document order
     */
    static void run(Song song) {
        for (var line : song.getLines()) {
            for (var i = 0; i < line.elementCount(); i++) {
                removeNotHeld(song, line, i);
            }
        }
    }

    private static void removeNotHeld(Song song, Line line, int index) {
        var element = line.getElement(index);
        var type = element.getType();

        for (var attachment : element.attachmentsNotHeldBy(type)) {
            var kind = attachment.kind();
            song.report(RecordedChange.attachmentRemoved(line, attachment, MarkDamage.WRONG_ELEMENT));
            line.modifyElement(index, kind.field(), () -> element.removeAttachment(kind));
        }
    }
}
