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
 * Removes the glissando from every grace note in a freshly parsed song that has no note after it
 * on its line to lead to.
 */
final class GraceGlissandoLoadPass {

    private GraceGlissandoLoadPass() {
    }

    /**
     * Removes the glissando from every grace note in {@code song} that ends its line.
     *
     * @param song the song to settle, immediately after parsing and before it is installed
     * @invariant afterwards every grace note in {@code song} that has a glissando has an element
     *     after it on its line
     * @effects every grace note that is its line's last element has no glissando
     * @effects records to the load's report one entry per line it changed, naming that line, in
     *     line order, under {@link ChangeHeading#GLISSANDOS_REMOVED}
     */
    static void run(Song song) {
        for (var line : song.getLines()) {
            var lastIndex = line.elementCount() - 1;

            if (lastIndex >= 0
                && line.getElement(lastIndex) instanceof NoteElement note
                && note.getType().isGraceNote()
                && note.hasGlissando()) {
                note.removeSlide();
                song.report(RecordedChange.glissandoRemoved(line));
            }
        }
    }
}
