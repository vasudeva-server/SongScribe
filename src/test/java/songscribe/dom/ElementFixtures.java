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

import songscribe.engraving.StaffPosition;

/**
 * Writes an element in place without recording, for building a fixture. A test of recording
 * writes through {@link Line#write}.
 */
public final class ElementFixtures {

    private ElementFixtures() {}

    public static void putAttachment(StaffElement element, Attachment attachment) {
        element.putAttachment(attachment);
    }

    public static void removeAttachment(StaffElement element, AttachmentKind<?> kind) {
        element.removeAttachment(kind);
    }

    public static void putArticulation(NoteElement note, Articulation articulation) {
        note.putArticulation(articulation);
    }

    public static void removeArticulation(NoteElement note, ArticulationType type) {
        note.removeArticulation(type);
    }

    public static void setSlide(NoteElement note, Slide slide) {
        note.setSlide(slide);
    }

    public static void putLyric(StaffElement element, Script script, Lyric lyric) {
        element.putLyric(script, lyric);
    }

    public static void removeLyric(StaffElement element, Script script) {
        element.removeLyricForScript(script);
    }

    public static void setStaffPosition(NoteElement note, StaffPosition staffPosition) {
        note.setStaffPosition(staffPosition);
    }

    public static void setUserXOffsetSs(StaffElement element, double userXOffsetSs) {
        element.setUserXOffsetSs(userXOffsetSs);
    }
}
