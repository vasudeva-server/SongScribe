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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * The beat and the speed in force at each element of one song.
 *
 * <p>A mark on an element is in force at that element, and every query but
 * {@link #quarterNotesPerMinuteBefore} answers for the element including its own mark. Before the
 * first mark of the song, the song's own tempo is in force. A tempo change sets the beat to its
 * {@link Tempo#beat()} and the speed to its {@link Tempo#quarterNotesPerMinute()}. A beat change
 * sets the beat to its {@link BeatChange#beat()} and the speed to {@link BeatChange#applyTo} of
 * the speed in force before the element.
 *
 * <p>A map answers for the song as it was when the map was built, and an edit does not update it.
 * A caller builds one for a run and never keeps one across an edit that can change a beat or a
 * speed. A location passed to a query names an element of the song as it was when the map was built.
 *
 * <p>A song without its {@link #redundantMarks()} gives the same beat and the same speed, as
 * {@link QuarterNotesPerMinute#isSameSpeedAs} compares speeds, at every element. One map therefore
 * answers for a run that removes them all.
 */
public final class TempoMap {

    private final List<InForce[]> lines;
    private final List<ElementLocation> redundantMarks;

    private TempoMap(List<InForce[]> lines, List<ElementLocation> redundantMarks) {
        this.lines = lines;
        this.redundantMarks = redundantMarks;
    }

    public static TempoMap of(Song song) {
        return walk(song, (_, element) -> element.findAttachment(AttachmentKind.METRONOME));
    }

    /**
     * The map of {@code song} as it would be if the element at {@code location} carried
     * {@code mark} in place of any mark it has.
     *
     * @param song     it is not changed
     * @param location names an element of {@code song}
     * @param mark     it need not be on any element
     * @return a map whose every answer equals that of {@link #of} for a song that differs from
     *     {@code song} only in that mark
     */
    public static TempoMap withMark(Song song, ElementLocation location, MetronomeAttachment mark) {
        return walk(
            song,
            (visited, element) ->
                visited.equals(location) ? mark : element.findAttachment(AttachmentKind.METRONOME));
    }

    private static TempoMap walk(Song song, MarkSource marks) {
        var songTempo = song.getTempo();
        var beat = songTempo.beat();
        var speed = songTempo.quarterNotesPerMinute();
        var songLines = song.getLines();
        var lines = new ArrayList<InForce[]>();
        var unchangingMarks = new LinkedHashMap<ElementLocation, MetronomeAttachment>();

        for (var i = 0; i < songLines.size(); i++) {
            var elements = songLines.get(i).getElements();
            var elementCount = elements.size();
            var inForceOnLine = new InForce[elementCount];

            for (var j = 0; j < elementCount; j++) {
                var location = new ElementLocation(i, j);
                var mark = marks.markAt(location, elements.get(j));
                var beatBefore = beat;
                var speedBefore = speed;

                switch (mark) {
                    case null -> {}
                    case TempoChangeAttachment tempoChange -> {
                        var tempo = tempoChange.getTempo();
                        beat = tempo.beat();
                        speed = tempo.quarterNotesPerMinute();
                    }
                    case BeatChangeAttachment beatChangeAttachment -> {
                        var beatChange = beatChangeAttachment.getBeatChange();
                        beat = beatChange.beat();
                        speed = beatChange.applyTo(speed);
                    }
                }

                var inForce = new InForce(beat, speed, beat != beatBefore, speedBefore);
                inForceOnLine[j] = inForce;

                if (mark != null && !inForce.changesTempo()) {
                    unchangingMarks.put(location, mark);
                }
            }

            lines.add(inForceOnLine);
        }

        return new TempoMap(List.copyOf(lines), withoutRepeatRestatements(unchangingMarks, song, lines));
    }

    private static List<ElementLocation> withoutRepeatRestatements(
        SequencedMap<ElementLocation, MetronomeAttachment> unchangingMarks, Song song, List<InForce[]> lines
    ) {
        if (unchangingMarks.values().stream().noneMatch(TempoChangeAttachment.class::isInstance)) {
            return List.copyOf(unchangingMarks.keySet());
        }

        var restatementSites = repeatRestatementSites(song, lines);

        return unchangingMarks.entrySet().stream()
            .filter(entry -> !(entry.getValue() instanceof TempoChangeAttachment
                && restatementSites.contains(entry.getKey())))
            .map(Map.Entry::getKey)
            .toList();
    }

    private static boolean startsSongSection(Song song, List<ElementLocation> before) {
        return before.stream().noneMatch(location -> song.elementAt(location).getType().isDuration());
    }

    /**
     * @param lines at least one line has an element
     */
    private static Set<ElementLocation> repeatRestatementSites(Song song, List<InForce[]> lines) {
        var repeatSections = RepeatSections.of(song);
        var locations = locationsIn(lines);
        var sites = new HashSet<ElementLocation>();

        for (var i = 0; i < locations.size(); i++) {
            var location = locations.get(i);

            if (!song.elementAt(location).getType().closesRepeat()) {
                continue;
            }

            var sectionStart = repeatSections.sectionStart(location);

            if (sectionStart == null) {
                continue;
            }

            var sectionStartIndex = locations.indexOf(sectionStart);

            if (startsSongSection(song, locations.subList(0, sectionStartIndex))) {
                continue;
            }

            var atRightRepeat = at(lines, location);

            for (var j = sectionStartIndex; j < i; j++) {
                var candidate = locations.get(j);

                if (!at(lines, candidate).isSameTempoAs(atRightRepeat)) {
                    sites.add(candidate);
                }

                if (song.elementAt(candidate).getType().isDuration()) {
                    break;
                }
            }
        }

        return sites;
    }

    private static List<ElementLocation> locationsIn(List<InForce[]> lines) {
        var locations = new ArrayList<ElementLocation>();

        for (var i = 0; i < lines.size(); i++) {
            for (var j = 0; j < lines.get(i).length; j++) {
                locations.add(new ElementLocation(i, j));
            }
        }

        return locations;
    }

    /**
     * The beat that beams and tuplets count in.
     */
    public BeatUnit beatAt(ElementLocation location) {
        return at(location).beat();
    }

    public QuarterNotesPerMinute quarterNotesPerMinuteAt(ElementLocation location) {
        return at(location).speed();
    }

    public QuarterNotesPerMinute quarterNotesPerMinuteBefore(ElementLocation location) {
        return at(location).speedBefore();
    }

    /**
     * The first element, in song order, whose own mark takes the speed out of range. That mark is
     * always a beat change, because every {@link Tempo} states a speed in range.
     *
     * @return {@code null} when every speed in the song is in range
     */
    public @Nullable ElementLocation firstOutOfRange() {
        for (var i = 0; i < lines.size(); i++) {
            var inForce = lines.get(i);

            for (var j = 0; j < inForce.length; j++) {
                if (!inForce[j].speed().isInRange()) {
                    return new ElementLocation(i, j);
                }
            }
        }

        return null;
    }

    /**
     * The elements whose mark tells the performer nothing. A mark is redundant when neither the beat
     * nor the speed in force at its element differs from the one in force before it, unless the mark
     * is a repeat restatement. Speeds are compared with {@link QuarterNotesPerMinute#isSameSpeedAs},
     * and the description of a tempo change does not count.
     *
     * <p>A repeat restatement tells the performer which tempo to return to on the second pass of a
     * repeated section. It is a tempo change, never a beat change, for which all of these hold:
     * <ul>
     *   <li>A right repeat ({@link ElementType#closesRepeat()}) closes the section, and
     *       {@link RepeatSections#sectionStart} answers where the section starts.</li>
     *   <li>No note or rest comes before the section, because the song's own tempo mark stands
     *       there; a section that starts on the song's first element, or just after an opening
     *       repeat that leads the song, is such a section.</li>
     *   <li>The tempo change stands on an element from the section start to the first note or rest
     *       ({@link ElementType#isDuration()}) of the section, both included.</li>
     *   <li>The beat or the speed in force at the right repeat differs from the one in force at the
     *       tempo change.</li>
     * </ul>
     *
     * @return the location of every redundant mark, in song order; an element with no mark is never
     *     in the list, and the list is unmodifiable
     */
    public List<ElementLocation> redundantMarks() {
        return redundantMarks;
    }

    /**
     * Whether the element changes the beat: a mark that restates the beat in force before it is
     * not a barrier.
     */
    public boolean isBarrier(ElementLocation location) {
        return at(location).isBarrier();
    }

    /**
     * Whether the speed at the element differs from the speed in force before it: a mark that
     * restates that speed does not change it.
     */
    public boolean speedChangesAt(ElementLocation location) {
        var inForce = at(location);

        return !inForce.speed().isSameSpeedAs(inForce.speedBefore());
    }

    private InForce at(ElementLocation location) {
        return at(lines, location);
    }

    private static InForce at(List<InForce[]> lines, ElementLocation location) {
        return lines.get(location.lineIndex())[location.elementIndex()];
    }

    @FunctionalInterface
    private interface MarkSource {

        /**
         * @return {@code null} when the element holds no mark
         */
        @Nullable MetronomeAttachment markAt(ElementLocation location, StaffElement element);
    }

    private record InForce(
        BeatUnit beat,
        QuarterNotesPerMinute speed,
        boolean isBarrier,
        QuarterNotesPerMinute speedBefore
    ) {

        boolean changesTempo() {
            return isBarrier || !speed.isSameSpeedAs(speedBefore);
        }

        boolean isSameTempoAs(InForce other) {
            return beat == other.beat && speed.isSameSpeedAs(other.speed);
        }
    }
}
