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

import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.Mutation;

/**
 * The speed-range rule, kept by every edit: no beat change takes the speed out of the range of
 * {@link QuarterNotesPerMinute}.
 * <p>
 * The rule judges the whole song, not only the lines the edit touched: a beat change multiplies the
 * speed in force before it, so an edit of one mark, or of the song's tempo, can take a beat change
 * any number of lines later out of range.
 */
final class SpeedRangeRule implements ModificationRule {

    /**
     * {@inheritDoc}
     *
     * @effects afterwards, every speed in {@code song} is in range
     *     ({@link QuarterNotesPerMinute#isInRange}); each beat change that took the speed out of
     *     range, given the marks that stay before it, is removed into the same bracket
     * @effects records to {@code report} one {@link RecordedChange#beatChangeRemoved} entry for each
     *     beat change removed
     */
    @Override
    public void apply(Song song, List<Mutation> batch, ChangeReport.Builder report) {
        // Each removal changes the speeds after it, so each pass judges a new map.
        var location = TempoMap.of(song).firstOutOfRange();

        while (location != null) {
            var line = song.getLine(location.lineIndex());
            var elementIndex = location.elementIndex();
            var element = line.getElement(elementIndex);

            line.modifyElement(
                elementIndex,
                ElementField.METRONOME,
                () -> element.removeAttachment(AttachmentKind.METRONOME));
            report.record(RecordedChange.beatChangeRemoved(line));

            location = TempoMap.of(song).firstOutOfRange();
        }
    }
}
