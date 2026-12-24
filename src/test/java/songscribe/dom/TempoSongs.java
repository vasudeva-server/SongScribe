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
import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;

import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * Songs of crotchets whose elements carry the tempo changes and beat changes a test names, for
 * tests of what those marks make of the beat and the speed.
 *
 * <p>A mark is the attachment of one element, and {@link #NO_MARK} is an element with none. A song
 * is built outside any modification bracket, so no modification rule has judged its marks.
 */
public final class TempoSongs {

    public static final @Nullable Attachment NO_MARK = null;

    /** How much slower {@link #SLOWER_BPM} is than the default tempo, in beats per minute. */
    public static final int SLOWER_STEP_BPM = 20;

    /** A speed slower than that of {@link Tempo#DEFAULT}. */
    public static final int SLOWER_BPM = Tempo.DEFAULT.beatsPerMinute().value() - SLOWER_STEP_BPM;

    private TempoSongs() {}

    public static Tempo tempo(BeatUnit beat, int beatsPerMinute) {
        return new Tempo(beat, new BeatsPerMinute(beatsPerMinute), new TempoMarking.Metronome(""));
    }

    public static TempoChangeAttachment tempoChange(BeatUnit beat, int beatsPerMinute) {
        return new TempoChangeAttachment(tempo(beat, beatsPerMinute));
    }

    public static BeatChangeAttachment beatChange(BeatUnit duration, BeatUnit beat) {
        return new BeatChangeAttachment(new BeatChange(duration, beat));
    }

    /** The marks of one line's elements, in order. */
    public static List<@Nullable Attachment> marks(@Nullable Attachment... marks) {
        return Arrays.asList(marks);
    }

    /** The marks of each line, in song order. */
    @SafeVarargs
    public static List<List<@Nullable Attachment>> lines(List<@Nullable Attachment>... lines) {
        return List.of(lines);
    }

    /**
     * @param songTempo the song's own tempo
     * @param lines     the marks of each element of each line, in song order
     * @return a song of one crotchet per mark
     */
    public static Song songOf(Tempo songTempo, List<List<@Nullable Attachment>> lines) {
        var elementLines = new ArrayList<List<StaffElement>>();

        for (var marks : lines) {
            var elements = new ArrayList<StaffElement>();

            for (var mark : marks) {
                elements.add(marked(crotchet(), mark));
            }

            elementLines.add(elements);
        }

        return songOfElements(songTempo, elementLines);
    }

    /**
     * @param element the element to mark
     * @param mark    the attachment it carries, or {@link #NO_MARK}
     * @return {@code element}
     */
    public static StaffElement marked(StaffElement element, @Nullable Attachment mark) {
        if (mark != null) {
            element.putAttachment(mark);
        }

        return element;
    }

    /**
     * @param songTempo the song's own tempo
     * @param lines     the elements of each line, in song order, with the marks they carry
     * @return a song of exactly those elements
     */
    public static Song songOfElements(Tempo songTempo, List<? extends List<? extends StaffElement>> lines) {
        var song = songOfLines(lines);

        song.withoutMutationTracking(() -> song.setTempo(songTempo));

        return song;
    }
}
