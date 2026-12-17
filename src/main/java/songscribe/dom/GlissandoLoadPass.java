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
 * Removes every glissando in a freshly parsed song that does not lead to a pitched note.
 */
final class GlissandoLoadPass {

    private GlissandoLoadPass() {
    }

    /**
     * @param song the song to settle, immediately after parsing and before it is installed
     * @invariant afterwards every note in {@code song} that has a glissando has a pitched note
     *     directly after it on its line
     * @effects records to the load's report, in line order, under
     *     {@link ChangeHeading#GLISSANDOS_REMOVED}, at most two entries per line: one with
     *     {@link ChangeReason.General#GRACE_GLISSANDO_HOST} when a grace note on the line lost its
     *     glissando, then one with {@link MarkDamage#UNBOUND} when another note did
     */
    static void run(Song song) {
        for (var line : song.getLines()) {
            var graceNoteLostOne = false;
            var otherNoteLostOne = false;

            for (var i = 0; i < line.elementCount(); i++) {
                if (!line.hasGlissandoWithoutSecondNote(i)) {
                    continue;
                }

                var note = (NoteElement) line.getElement(i);

                note.removeSlide();

                if (note.getType().isGraceNote()) {
                    graceNoteLostOne = true;
                } else {
                    otherNoteLostOne = true;
                }
            }

            if (graceNoteLostOne) {
                song.report(RecordedChange.graceGlissandoRemoved(line));
            }

            if (otherNoteLostOne) {
                song.report(RecordedChange.damagedMark(
                    ChangeHeading.GLISSANDOS_REMOVED, MarkDamage.UNBOUND, ChangeLines.on(line)));
            }
        }
    }
}
