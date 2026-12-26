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

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.IntStream;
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
import songscribe.engraving.StaffPosition;
import songscribe.layout.stacking.NoteAttachedStacker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * The articulations of a previewed note stand where those of the same note in a line do
 * ({@link NoteAttachedStacker#computePreviewDecorationLayouts}).
 */
class PreviewArticulationTest extends UnitTest {

    private record PreviewCase(
        int staffPosition, Direction stemDirection, Set<ArticulationType> articulationTypes) {

        NoteElement articulatedNote() {
            var note = note(staffPosition, new Stem.Forced(stemDirection));

            for (var type : articulationTypes) {
                ElementWrite.writeDetached(note, new ElementWrite.PutArticulation(new Articulation(type)));
            }

            return note;
        }
    }

    static Stream<PreviewCase> previewCases() {
        return IntStream.rangeClosed(StaffPosition.MIN.value(), StaffPosition.MAX.value())
            .boxed()
            .flatMap(staffPosition -> Stream.of(Direction.values())
                .flatMap(stemDirection -> articulationCombinations()
                    .map(types -> new PreviewCase(staffPosition, stemDirection, types))));
    }

    /** Each articulation alone, and all of them together. */
    private static Stream<Set<ArticulationType>> articulationCombinations() {
        return Stream.concat(
            Stream.of(ArticulationType.values()).map(EnumSet::of),
            Stream.of(EnumSet.allOf(ArticulationType.class)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("previewCases")
    void testThePreviewPlacesEachArticulationWhereTheLineDoes(PreviewCase testCase) {
        var lineNote = testCase.articulatedNote();
        var previewNote = testCase.articulatedNote();
        var layout = LineLayouts.layOut(buildSong(line -> line.append(lineNote)).getLine(0));
        var previewLayouts = NoteAttachedStacker.computePreviewDecorationLayouts(previewNote);

        assertThat(testCase.articulationTypes()).allSatisfy(type -> {
            var inLine = placementOf(lineNote, type, layout.decorationLayouts());
            var inPreview = placementOf(previewNote, type, previewLayouts);

            assertThat(inPreview.xSs())
                .as("the X from the origin of the note")
                .isCloseTo(inLine.xSs() - layout.getElementXSs(lineNote), within(TOLERANCE_SS));
            assertThat(inPreview.ySs()).as("the Y").isCloseTo(inLine.ySs(), within(TOLERANCE_SS));
        });
    }

    private static DecorationLayout placementOf(
        NoteElement note, ArticulationType type, DecorationLayouts layouts) {

        var articulation = note.findArticulation(type);
        assertThat(articulation).isNotNull();

        return layouts.requireDecorationLayout(articulation);
    }
}
