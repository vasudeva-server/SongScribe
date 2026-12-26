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

import songscribe.message.mutation.Mutation;

/**
 * Keeps text dynamics out from under hairpins, after an edit and in a load.
 */
final class HairpinDynamicRule implements ModificationRule {

    /**
     * {@inheritDoc}
     *
     * @effects afterwards, no element of a line that {@code batch} touched
     *     ({@link ModificationRule#touchedLines}) that stands between the two ends of a hairpin
     *     has a text dynamic
     * @effects reports each dynamic removed, with
     *     {@link ChangeReason.General#DYNAMIC_INSIDE_HAIRPIN}
     */
    @Override
    public void apply(Song song, List<Mutation> batch) {
        for (var line : ModificationRule.touchedLines(song, batch)) {
            removeFrom(song, line);
        }
    }

    /**
     * Removes and reports each text dynamic that stands between the two ends of a hairpin of
     * {@code line}. A modification bracket is open on {@code song}, or {@code song} is in a load.
     */
    static void removeFrom(Song song, Line line) {
        for (var hairpin : line.spanRegistry().findSpans(Hairpin.class)) {
            for (var dynamic : hairpin.removeInteriorDynamics()) {
                song.report(RecordedChange.attachmentRemoved(
                    line, dynamic, ChangeReason.General.DYNAMIC_INSIDE_HAIRPIN));
            }
        }
    }
}
