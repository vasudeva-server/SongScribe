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

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Line;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElementFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;

class LayoutHitTesterTest extends UnitTest {

    private static final int NOTE_POSITION = 3;

    /** Farther than the distance between two neighboring notes on a line with room to spare. */
    private static final double PAST_THE_NEXT_NOTE_SS = 10.0;

    /** Moves a grace note so near its main note that the two overlap, which spacing alone never does. */
    private static final double ONTO_THE_MAIN_NOTE_SS = 2.6;

    @Test
    void testAnElementIsFoundWhenTheElementBeforeItIsMovedPastIt() {
        var moved = StaffElementFactory.movedSideways(crotchet(), PAST_THE_NEXT_NOTE_SS);
        var next = crotchet();
        var line = lineNotLastInItsSong(draft -> {
            draft.append(moved);
            draft.append(next);
        });
        var layout = LineLayouts.layOut(line);
        var nextColumn = layout.requireElementColumn(next);

        assertThat(layout.getElementXSs(moved))
            .as("the whole of the next note, and so the mouse, is left of the moved note")
            .isGreaterThan(nextColumn.getRightEdgeXSs());

        assertThat(new LayoutHitTester(layout).findElementAtXSs(nextColumn.getNoteheadCenterXSs()))
            .isEqualTo(line.getElementIndex(next));
    }

    @Test
    void testAGraceNoteIsFoundWhereItOverlapsItsMainNote() {
        var graceNote = StaffElementFactory.movedSideways(graceQuaver(), ONTO_THE_MAIN_NOTE_SS);
        var mainNote = crotchet();
        var line = lineNotLastInItsSong(draft -> {
            draft.append(graceNote);
            draft.append(mainNote);
        });
        var layout = LineLayouts.layOut(line);
        var graceColumn = layout.requireElementColumn(graceNote);
        var mainColumn = layout.requireElementColumn(mainNote);
        var overlapLeftXSs = Math.max(graceColumn.getXSs(), mainColumn.getXSs());
        var overlapRightXSs = Math.min(graceColumn.getRightEdgeXSs(), mainColumn.getRightEdgeXSs());

        assertThat(overlapLeftXSs).as("the areas overlap").isLessThan(overlapRightXSs);

        assertThat(new LayoutHitTester(layout).findElementAtXSs((overlapLeftXSs + overlapRightXSs) / 2))
            .isEqualTo(line.getElementIndex(graceNote));
    }

    @Test
    void testAnAccidentalIsNoPartOfTheAreaOfItsNote() {
        var sharpNote = note(NOTE_POSITION, Accidental.SHARP);
        var layout = LineLayouts.layOut(lineNotLastInItsSong(draft -> draft.append(sharpNote)));
        var column = layout.requireElementColumn(sharpNote);
        var leftEdgeXSs = column.getLeftEdgeXSs();
        var originXSs = column.getXSs();

        assertThat(leftEdgeXSs).as("the accidental stands in front of the note").isLessThan(originXSs);

        assertThat(new LayoutHitTester(layout).findElementAtXSs((leftEdgeXSs + originXSs) / 2)).isNull();
    }

    /** A line with no final barline, which only the last line of a song ends with. */
    private static Line lineNotLastInItsSong(SongFactory.LineBuilder builder) {
        return buildSong(builder, draft -> {}).getLine(0);
    }
}
