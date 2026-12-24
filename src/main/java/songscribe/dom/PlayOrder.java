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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * The elements of a song in the order in which they sound, from a start element to the end.
 *
 * <p>A snapshot of the song when the order was made; it does not follow later edits.
 */
public final class PlayOrder {

    /**
     * One element, at one of the times that it sounds.
     *
     * @param startsPassage {@code true} when this is the first step, or when the step before it is
     *                      not the element before it in the score: a repeat went back, or a first
     *                      ending was skipped
     */
    public record Step(ElementLocation location, boolean startsPassage) {}

    private final List<Step> steps;

    private PlayOrder(List<Step> steps) {
        this.steps = List.copyOf(steps);
    }

    /**
     * Each right repeat goes back one time to {@link RepeatSections#sectionStart}, also when
     * {@code start} is inside the section. The second time, its first ending is skipped. A right
     * repeat that closes no section is an ordinary bar.
     */
    public static PlayOrder withRepeats(Song song, ElementLocation start) {
        return from(song, start, new HashSet<>());
    }

    /**
     * Each section sounds one time, with its second ending and not its first.
     */
    public static PlayOrder withoutRepeats(Song song, ElementLocation start) {
        return from(song, start, rightRepeatsOf(song));
    }

    /**
     * The terminal that the song maintains at its end is not a step.
     */
    public List<Step> steps() {
        return steps;
    }

    private static Set<ElementLocation> rightRepeatsOf(Song song) {
        var rightRepeats = new HashSet<ElementLocation>();
        var lines = song.getLines();

        for (var lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            var elements = lines.get(lineIndex).getElements();

            for (var elementIndex = 0; elementIndex < elements.size(); elementIndex++) {
                if (elements.get(elementIndex).getType().closesRepeat()) {
                    rightRepeats.add(new ElementLocation(lineIndex, elementIndex));
                }
            }
        }

        return rightRepeats;
    }

    /**
     * @param spentRepeats the right repeats that do not go back; the walk adds each one that does
     */
    private static PlayOrder from(Song song, ElementLocation start, Set<ElementLocation> spentRepeats) {
        var steps = new ArrayList<Step>();
        var lines = song.getLines();
        var firstEndings = lines.stream().map(PlayOrder::firstEndingsOf).toList();
        var repeatSections = RepeatSections.from(song);
        var lineIndex = start.lineIndex();
        var elementIndex = start.elementIndex();
        var startsPassage = true;

        while (lineIndex < lines.size()) {
            var line = lines.get(lineIndex);

            if (elementIndex >= line.elementCount()) {
                lineIndex++;
                elementIndex = 0;
                continue;
            }

            var location = new ElementLocation(lineIndex, elementIndex);

            if (line.getElement(elementIndex).getType().closesRepeat() && spentRepeats.add(location)) {
                var sectionStart = repeatSections.sectionStart(location);

                if (sectionStart != null) {
                    lineIndex = sectionStart.lineIndex();
                    elementIndex = sectionStart.elementIndex();
                    startsPassage = true;
                    continue;
                }
            }

            var firstEnding = firstEndingAt(firstEndings.get(lineIndex), elementIndex);

            if (firstEnding != null
                && spentRepeats.contains(new ElementLocation(lineIndex, firstEnding.end()))) {
                elementIndex = firstEnding.end() + 1;
                startsPassage = true;
                continue;
            }

            if (elementIndex < line.effectiveElementCount()) {
                steps.add(new Step(location, startsPassage));
                startsPassage = false;
            }

            elementIndex++;
        }

        return new PlayOrder(steps);
    }

    /**
     * @return for each ending of {@code line}, its first bracket and the right repeat that ends it
     */
    private static List<ElementRange> firstEndingsOf(Line line) {
        return line.spanRegistry().findEndings().stream()
            .map(ending -> new ElementRange(ending.firstBracket().begin(), ending.getSplitIndex()))
            .toList();
    }

    private static @Nullable ElementRange firstEndingAt(List<ElementRange> firstEndings, int elementIndex) {
        for (var firstEnding : firstEndings) {
            if (firstEnding.contains(elementIndex)) {
                return firstEnding;
            }
        }

        return null;
    }
}
