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

package songscribe.layout;

import java.util.List;

import songscribe.dom.Beam;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * A beam in a layout of its line. The outer edge of the beam comes from the tips of its stems, never from
 * an outline of the beam, so that a test can check an outline against it.
 */
record LaidOutBeam(LayoutResult result, Beam beam) {

    /** @param notes the notes that the beam joins, which are the whole line */
    static LaidOutBeam of(List<NoteElement> notes) {
        return startingLine(beamedSong(notes).getLine(0));
    }

    /** Fails when no beam starts on the first note of {@code line}. */
    static LaidOutBeam startingLine(Line line) {
        var beam = line.spanRegistry().findBeamAt(0);

        assertThat(beam).as("the notes are beamed").isNotNull();

        return new LaidOutBeam(LineLayouts.layOut(line), beam);
    }

    BeamLayout layout() {
        return result.requireBeamLayout(beam);
    }

    double stemCenterXSs(NoteElement note) {
        return result.lineColumns().stemCenterXSs(note, beam.direction());
    }

    LayoutResult.StemLayout stemOf(NoteElement note) {
        var stem = layout().stems().get(note);

        assertThat(stem).as("every member has a stem").isNotNull();

        return stem;
    }

    /** @return the Y, at {@code xSs}, of the straight line through the tips of the first and the last stem */
    double tipLineYAtSs(double xSs) {
        var first = beam.getAnchorElement();
        var last = beam.getEndElement();
        var firstXSs = stemCenterXSs(first);
        var firstYSs = stemOf(first).tipYSs();
        var slope = (stemOf(last).tipYSs() - firstYSs) / (stemCenterXSs(last) - firstXSs);

        return firstYSs + slope * (xSs - firstXSs);
    }

    void assertEveryStemTipLiesOnTheTipLine() {
        for (var member : beam.members()) {
            var note = member.note();

            assertThat(stemOf(note).tipYSs())
                .as("the tip of the stem at %s is on the line through the first and the last tip", stemCenterXSs(note))
                .isCloseTo(tipLineYAtSs(stemCenterXSs(note)), within(TOLERANCE_SS));
        }
    }

    /** @return the change of Y of a step of {@code distanceSs} from the stem tips toward the note heads */
    double towardNoteheadsSs(double distanceSs) {
        return beam.direction().opposite().ySign() * distanceSs;
    }
}
