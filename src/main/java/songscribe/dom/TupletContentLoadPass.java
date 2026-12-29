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

import java.util.ArrayList;

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * Takes out of each tuplet of a loaded song the barlines, repeats and breath marks that a tuplet
 * cannot hold.
 */
final class TupletContentLoadPass {

    private TupletContentLoadPass() {
    }

    /**
     * @param song the song being loaded, with every mark placed and every glissando settled
     * @invariant afterwards no element strictly inside a tuplet of {@code song} is a bar, a repeat
     *     or a breath mark
     * @invariant every tuplet of {@code song} stays, with its ratio
     * @invariant every note sounds as before; {@link SongLoad} then decides which accidentals are
     *     written
     * @invariant afterwards no key change, and no own key of a line, restates the key in effect
     * @effects a key change behind a removed bar or repeat is removed with it, and so is each later
     *     key change that then restates the key in effect
     * @effects records to the load's report, in document order, one entry for each bar, repeat and
     *     breath mark removed from a tuplet, and one for each annotation on a removed bar or repeat,
     *     each before the entries of the spans that the removal takes
     * @effects each ending whose split then closes no open repeat section is removed, and recorded
     *     with {@link ChangeReason.General#ENDING_NO_OPEN_SECTION} after those entries
     */
    static void run(Song song) {
        for (var line : song.getLines()) {
            var index = 0;

            while (index < line.elementCount()) {
                if (isForbiddenAt(line, index)) {
                    var range = line.effectiveRange(ElementRange.single(index)).range();

                    report(song, line, range);
                    line.removeRange(range);
                } else {
                    index++;
                }
            }
        }

        removeRestatedKeys(song);
        EndingSectionRule.removeEndingsWithoutOpenSection(song);
    }

    private static boolean isForbiddenAt(Line line, int index) {
        return Tuplet.forbidsInside(line.getElement(index).getType())
            && line.spanRegistry().hasSpan(Tuplet.class, Span.strictlyContaining(index));
    }

    private static void report(Song song, Line line, ElementRange range) {
        var removedKey = line.getElement(range.end()) instanceof KeyChangeElement keyChange ? keyChange : null;
        var annotationChanges = new ArrayList<RecordedChange>();

        for (var element : line.getElements(range)) {
            var type = element.getType();

            if (type.isBar()) {
                var barRemoved = RecordedChange.tupletBarRemoved(line, removedKey);
                song.report(barRemoved);

                for (var attachment : element.getAttachments()) {
                    annotationChanges.add(
                        RecordedChange.attachmentRemoved(line, attachment, barRemoved.reason()));
                }
            } else if (type.isBreathMark()) {
                song.report(RecordedChange.tupletBreathMarkRemoved(line));
            }
        }

        annotationChanges.forEach(song::report);
    }

    /**
     * Must follow the removal of all the content, because the barline in front of a key change that
     * this removes goes with no entry in the report, and a barline inside a tuplet must have one.
     * It repairs no lyric, because {@link LyricLoadPass} reports each repair that it makes.
     */
    private static void removeRestatedKeys(Song song) {
        song.keyInheritance().clearRedundantKeys();

        for (var line : song.getLines()) {
            var ranges = line.redundantKeyChangeRanges(line.getRunningKey());

            // Last first, because each removal moves the indices behind it.
            for (var i = ranges.size() - 1; i >= 0; i--) {
                line.removeRange(ranges.get(i).range());
            }
        }
    }
}
