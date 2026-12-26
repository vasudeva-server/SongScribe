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

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Direction;
import songscribe.dom.ElementWrite;
import songscribe.dom.NoteElement;
import songscribe.dom.Stem;
import songscribe.layout.stacking.NoteAttachedStacker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * The articulations of a previewed note stand where those of the same note in a line do
 * ({@link songscribe.ui.renderer.ElementFrame#decorationLayoutsFor}).
 */
class PreviewArticulationTest extends UnitTest {

    /**
     * @param staffPosition inside the staff, or so far outside it on the side of the articulations that
     *                      the note and not the staff line decides how far out they stand
     */
    private record PreviewCase(String description, int staffPosition, Direction stemDirection) {

        NoteElement articulatedNote() {
            var note = note(staffPosition, new Stem.Forced(stemDirection));

            for (var type : ArticulationType.values()) {
                ElementWrite.writeDetached(note, new ElementWrite.PutArticulation(new Articulation(type)));
            }

            return note;
        }

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<PreviewCase> previewCases() {
        return Stream.of(
            new PreviewCase("a stem up, inside the staff", 1, Direction.UP),
            new PreviewCase("a stem up, far below the staff", 8, Direction.UP),
            new PreviewCase("a stem down, inside the staff", -1, Direction.DOWN),
            new PreviewCase("a stem down, far above the staff", -8, Direction.DOWN));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("previewCases")
    void testThePreviewPlacesEachArticulationWhereTheLineDoes(PreviewCase testCase) {
        var lineNote = testCase.articulatedNote();
        var previewNote = testCase.articulatedNote();
        var layout = LineLayouts.layOut(buildSong(line -> line.append(lineNote)).getLine(0));
        var previewLayouts = NoteAttachedStacker.computePreviewDecorationLayouts(previewNote);

        assertThat(ArticulationType.values()).allSatisfy(type -> {
            var inLine = placementOf(lineNote, type, layout.decorationLayouts());
            var inPreview = placementOf(previewNote, type, previewLayouts);

            assertThat(inPreview.xSs())
                .as("the X from the origin of the note")
                .isCloseTo(inLine.xSs() - layout.getElementXSs(lineNote), within(TOLERANCE_SS));
            assertThat(inPreview.ySs()).as("the Y").isCloseTo(inLine.ySs(), within(TOLERANCE_SS));
        });
    }

    private static LayoutResult.DecorationLayout placementOf(
        NoteElement note, ArticulationType type, DecorationLayouts layouts) {

        var articulation = note.findArticulation(type);
        assertThat(articulation).isNotNull();

        return layouts.requireDecorationLayout(articulation);
    }
}
