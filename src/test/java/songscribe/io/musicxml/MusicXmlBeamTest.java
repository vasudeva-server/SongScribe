/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.io.musicxml;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.audiveris.proxymusic.BeamValue;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.ScorePartwise;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Beam;
import songscribe.dom.EditRelay;
import songscribe.dom.NoteElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.StaffElementFactory.demiSemiquaver;
import static songscribe.dom.StaffElementFactory.dottedQuaver;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.semiquaver;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.build;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * The {@code <beam>} markers a beam group writes, one list per written note, in level order: the
 * primary beam runs begin, continue, end; a secondary level shared by a run of members does the
 * same over that run; a secondary level on one member alone is a hook; and a grace note inside the
 * group is not a member and carries none. Read back, a group written with secondary levels, with or
 * without a hook, is one beam over the same notes: a secondary level neither opens, closes nor drops
 * a beam span.
 */
class MusicXmlBeamTest extends UnitTest {

    private static final int FIRST_LINE_INDEX = 0;

    /**
     * One {@code <beam>} element of a note.
     *
     * @param number the attribute that names the level
     */
    private record Marker(int number, BeamValue value) {}

    /**
     * One beam group over every note of a one-line song, and the markers each note writes.
     *
     * @param description the group, as the test's display name
     * @param notes       builds the line's notes, in order; the beam runs from the first to the last
     * @param markers     each written note's {@code <beam>} elements, in document order
     */
    private record BeamCase(
        String description, Supplier<List<NoteElement>> notes, List<List<Marker>> markers
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("beamCases")
    void testABeamGroupWritesEachLevelAsARunOrAHook(BeamCase testCase) {
        var notes = testCase.notes().get();
        var song = beamedSong(notes);

        assertThat(beamMarkersByNote(build(song))).isEqualTo(testCase.markers());
    }

    static Stream<BeamCase> beamCases() {
        return Stream.of(
            new BeamCase("two quavers",
                () -> List.of(quaver(), quaver()),
                List.of(levels(BeamValue.BEGIN), levels(BeamValue.END))),
            new BeamCase("three quavers",
                () -> List.of(quaver(), quaver(), quaver()),
                List.of(levels(BeamValue.BEGIN), levels(BeamValue.CONTINUE), levels(BeamValue.END))),
            new BeamCase("a grace note inside the group",
                () -> List.of(quaver(), graceQuaver(), quaver()),
                List.of(levels(BeamValue.BEGIN), levels(), levels(BeamValue.END))),
            new BeamCase("two semiquavers share both levels",
                () -> List.of(semiquaver(), semiquaver()),
                List.of(levels(BeamValue.BEGIN, BeamValue.BEGIN), levels(BeamValue.END, BeamValue.END))),
            new BeamCase("two demisemiquavers share all three levels",
                () -> List.of(demiSemiquaver(), demiSemiquaver()),
                List.of(levels(BeamValue.BEGIN, BeamValue.BEGIN, BeamValue.BEGIN),
                    levels(BeamValue.END, BeamValue.END, BeamValue.END))),
            new BeamCase("a third-level sub-beam over the last two members",
                () -> List.of(quaver(), demiSemiquaver(), demiSemiquaver()),
                List.of(levels(BeamValue.BEGIN),
                    levels(BeamValue.CONTINUE, BeamValue.BEGIN, BeamValue.BEGIN),
                    levels(BeamValue.END, BeamValue.END, BeamValue.END))),
            new BeamCase("a sub-beam over the last two members",
                () -> List.of(quaver(), semiquaver(), semiquaver()),
                List.of(levels(BeamValue.BEGIN),
                    levels(BeamValue.CONTINUE, BeamValue.BEGIN),
                    levels(BeamValue.END, BeamValue.END))),
            new BeamCase("a lone semiquaver last hooks backward",
                () -> List.of(dottedQuaver(), semiquaver()),
                List.of(levels(BeamValue.BEGIN), levels(BeamValue.END, BeamValue.BACKWARD_HOOK))),
            new BeamCase("a lone semiquaver first hooks forward",
                () -> List.of(semiquaver(), dottedQuaver()),
                List.of(levels(BeamValue.BEGIN, BeamValue.FORWARD_HOOK), levels(BeamValue.END)))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("secondaryLevelGroups")
    void testASecondaryBeamLevelDoesNotBoundTheBeamSpan(String description, Supplier<List<NoteElement>> notes)
        throws Exception {
        var song = beamedSong(notes.get());
        var written = song.getLine(FIRST_LINE_INDEX).spanRegistry().getSpans();

        var result = parseResult(writeToString(song));

        var read = EditRelay.open(result).getLine(FIRST_LINE_INDEX).spanRegistry().getSpans();
        assertThat(read).singleElement().isInstanceOf(Beam.class);
        assertThat(read.getFirst().range()).isEqualTo(written.getFirst().range());
        assertThat(result.report().changes()).isEmpty();
    }

    static Stream<Object[]> secondaryLevelGroups() {
        Supplier<List<NoteElement>> sharedLevels = () -> List.of(semiquaver(), semiquaver(), semiquaver());
        Supplier<List<NoteElement>> hookedLevel = () -> List.of(dottedQuaver(), semiquaver());

        return Stream.of(
            new Object[]{"semiquavers share the secondary level", sharedLevels},
            new Object[]{"a lone semiquaver is a hook", hookedLevel}
        );
    }

    /** The {@code <beam>} elements one note writes, {@code values[0]} on level 1, the next on level 2. */
    private static List<Marker> levels(BeamValue... values) {
        return IntStream.range(0, values.length)
            .mapToObj(i -> new Marker(i + 1, values[i]))
            .toList();
    }

    /** Every written note's {@code <beam>} elements, notes and elements both in document order. */
    private static List<List<Marker>> beamMarkersByNote(ScorePartwise score) {
        var markers = new ArrayList<List<Marker>>();

        for (var part : score.getPart()) {
            for (var measure : part.getMeasure()) {
                for (var child : measure.getNoteOrBackupOrForward()) {
                    if (child instanceof Note note) {
                        markers.add(note.getBeam().stream()
                            .map(beam -> new Marker(beam.getNumber(), beam.getValue()))
                            .toList());
                    }
                }
            }
        }

        return markers;
    }
}
