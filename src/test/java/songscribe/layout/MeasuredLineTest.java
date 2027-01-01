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

package songscribe.layout;

import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.ProjectedEdit;
import songscribe.dom.ProvisionalStamps;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.MID_LINE_KEY_CHANGE_INDEX;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetWithGlissando;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.layout.LineLayouts.EditOutcome;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.assertAcceptedExactlyWhereTheLineLeftFits;
import static songscribe.layout.LineLayouts.committedLineFits;
import static songscribe.layout.LineLayouts.fillers;
import static songscribe.layout.LineLayouts.fineLineWidths;
import static songscribe.layout.LineLayouts.measuredAsItStands;
import static songscribe.layout.LineLayouts.restOnSecondNote;

/**
 * {@link MeasuredLine} measures the line that an edit leaves as the committed layout will: a key
 * change already on the line is measured against the key a pasted key change in front of it
 * establishes, a key change that the paste removes is not measured, and the edit fits exactly where
 * the line that it leaves fits.
 */
class MeasuredLineTest extends UnitTest {

    private static final Key LINE_KEY = Key.NO_ACCIDENTALS;
    private static final Key EXISTING_CHANGE_KEY = Key.TWO_SHARPS;
    private static final Key PASTED_CHANGE_KEY = Key.SEVEN_FLATS;

    /** Between the line's first note and the barline its key change stands behind. */
    private static final int INSERTION_INDEX = 1;

    private static final int STAFF_POSITION = 3;

    /** @param element on a line */
    private static double widthOnItsLineSs(StaffElement element) {
        var extents = ElementColumn.Extents.of(measuredAsItStands(element), Beaming.UNBEAMED);

        return extents.right().fullSs() - extents.leftSs();
    }

    private static double widthSs(ElementColumn column) {
        return column.getRightExtentSs() - column.getLeftExtentSs();
    }

    @Test
    void testAnExistingKeyChangeIsMeasuredAgainstThePastedKeyInFrontOfIt() {
        var song = buildSong(line -> {
            line.line().setKey(LINE_KEY);
            notesAroundKeyChange(line, EXISTING_CHANGE_KEY);
        });
        var line = song.getLine(0);
        var existingKeyChange = line.getElement(MID_LINE_KEY_CHANGE_INDEX);
        var fragment = List.of(singleBarline(), keyChange(PASTED_CHANGE_KEY), crotchet());

        var widthBeforePasteSs = widthOnItsLineSs(existingKeyChange);
        var projectedColumns = measuredLineOf(ProjectedEdit.inserting(line, INSERTION_INDEX, fragment).settled()).columns();
        var projectedColumn = projectedColumns.get(MID_LINE_KEY_CHANGE_INDEX + fragment.size());
        var projectedWidthSs = widthSs(projectedColumn);

        assertThat(projectedColumn.getElement())
            .as("the column holds the line's own key change")
            .isSameAs(existingKeyChange);

        song.withModification(() -> line.insertRun(INSERTION_INDEX, fragment));

        var committedWidthSs = widthOnItsLineSs(existingKeyChange);

        assertThat(committedWidthSs)
            .as("the fixture reaches the case only if the pasted key changes what the existing key change draws")
            .isNotEqualTo(widthBeforePasteSs);
        assertThat(projectedWidthSs).isEqualTo(committedWidthSs);
    }

    @Test
    void testAKeyChangeThatThePasteRemovesIsNotMeasured() {
        var song = buildSong(line -> {
            line.line().setKey(LINE_KEY);
            notesAroundKeyChange(line, EXISTING_CHANGE_KEY);
        });
        var line = song.getLine(0);
        var fragment = List.of(singleBarline(), keyChange(EXISTING_CHANGE_KEY), crotchet());

        var measuredLine = measuredLineOf(
            ProjectedEdit.inserting(line, INSERTION_INDEX, fragment).withoutRestatedKeyChanges().settled());

        assertThat(measuredLine.columns())
            .extracting(column -> column.getElement().getType())
            .containsExactly(
                ElementType.CROTCHET, ElementType.SINGLE_BARLINE, ElementType.KEY_CHANGE,
                ElementType.CROTCHET, ElementType.CROTCHET);
    }

    @Test
    void testARestOnTheSecondNoteOfAGlissandoIsAcceptedExactlyWhereTheLineItLeavesFits() {
        assertAcceptedExactlyWhereTheLineLeftFits(fineLineWidths(), fillerCount -> {
            var lineBefore = songWithGlissando(fillerCount).getLine(0);
            var songLeft = songWithGlissando(fillerCount);
            var lineLeft = songLeft.getLine(0);
            songLeft.withModification(restOnSecondNote(lineLeft)::make);

            var measuredLine = measuredLineOf(restOnSecondNote(lineBefore).projectedEdit());

            return new EditOutcome(measuredLine.fits(), committedLineFits(lineLeft));
        });
    }

    private static MeasuredLine measuredLineOf(ProjectedEdit edit) {
        try (var _ = new ProvisionalStamps(edit.walk())) {
            return MeasuredLine.from(edit, LYRIC_MEASUREMENT);
        }
    }

    /** One line of three notes and the fillers, with a glissando from the first note to the second. */
    private static Song songWithGlissando(int fillerCount) {
        return buildSong(line -> {
            line.append(crotchetWithGlissando());
            line.append(note(STAFF_POSITION));
            line.append(crotchet());
            fillers(fillerCount).forEach(line::append);
        });
    }
}
