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
import java.util.List;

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
 * A caller builds one for a run and never keeps one across an edit. Every query takes a location
 * that names an element of the song as it was built.
 */
public final class TempoMap {

    private final List<InForce[]> lines;

    private TempoMap(List<InForce[]> lines) {
        this.lines = lines;
    }

    public static TempoMap of(Song song) {
        var songTempo = song.getTempo();
        var beat = songTempo.beat();
        var speed = songTempo.quarterNotesPerMinute();
        var lines = new ArrayList<InForce[]>();

        for (var line : song.getLines()) {
            var elements = line.getElements();
            var elementCount = elements.size();
            var inForce = new InForce[elementCount];

            for (var i = 0; i < elementCount; i++) {
                var element = elements.get(i);
                var beatBefore = beat;
                var speedBefore = speed;

                switch (element.findAttachment(AttachmentKind.METRONOME)) {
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

                inForce[i] = new InForce(beat, speed, beat != beatBefore, speedBefore);
            }

            lines.add(inForce);
        }

        return new TempoMap(List.copyOf(lines));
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

    /**
     * The speed in force before the element's own mark.
     */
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

        return !inForce.speed().equals(inForce.speedBefore());
    }

    private InForce at(ElementLocation location) {
        return lines.get(location.lineIndex())[location.elementIndex()];
    }

    private record InForce(
        BeatUnit beat,
        QuarterNotesPerMinute speed,
        boolean isBarrier,
        QuarterNotesPerMinute speedBefore
    ) {}
}
