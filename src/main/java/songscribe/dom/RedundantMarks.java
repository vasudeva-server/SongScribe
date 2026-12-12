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

import songscribe.error.RuntimeError;
import songscribe.message.mutation.ElementField;

/**
 * The rule that a song holds no redundant tempo change or beat change, as
 * {@link TempoMap#redundantMarks()} defines one.
 */
final class RedundantMarks {

    private RedundantMarks() {
    }

    /**
     * @param song in a load, or in an open modification bracket
     * @effects afterwards {@link TempoMap#redundantMarks()} of {@link TempoMap#of TempoMap.of(song)}
     *     is empty, and every mark that was not redundant is still on its element
     * @effects the beat and the speed in force at every element are as before, as
     *     {@link QuarterNotesPerMinute#isSameSpeedAs} compares speeds
     * @effects reports one {@link RecordedChange#redundantMarkRemoved} entry for each removed mark,
     *     in song order
     * @effects in an edit, the removals belong to the open bracket, so an undo of the edit restores
     *     each removed mark
     */
    static void removeAll(Song song) {
        for (var location : TempoMap.of(song).redundantMarks()) {
            var line = song.getLine(location.lineIndex());
            var elementIndex = location.elementIndex();
            var element = line.getElement(elementIndex);
            var mark = element.findAttachment(AttachmentKind.METRONOME);

            if (mark == null) {
                throw RuntimeError.exit("a redundant mark is not on its element: " + location);
            }

            line.modifyElement(
                elementIndex, ElementField.METRONOME, () -> element.removeAttachment(AttachmentKind.METRONOME));
            song.report(RecordedChange.redundantMarkRemoved(line, mark));
        }
    }
}
