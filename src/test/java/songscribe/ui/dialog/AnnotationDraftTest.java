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
package songscribe.ui.dialog;

import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The text an annotation dialog shows and saves across placement changes, edits and presets,
 * including when a hidden line comes back and when it is gone.
 */
class AnnotationDraftTest extends UnitTest {

    private static final String THREE_LINES = "a\nb\nc";

    private static final String FIRST_LINE = "a";

    private record DraftCase(
        String description,
        AnnotationDraft start,
        UnaryOperator<AnnotationDraft> change,
        String expectedShownText
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<DraftCase> draftCases() {
        return Stream.of(
            new DraftCase("a below-staff draft shows every line",
                AnnotationDraft.of(THREE_LINES, Direction.DOWN), draft -> draft, THREE_LINES),
            new DraftCase("an above-staff draft shows its first line",
                AnnotationDraft.of(THREE_LINES, Direction.UP), draft -> draft, FIRST_LINE),
            new DraftCase("moving above the staff hides the lines after the first",
                AnnotationDraft.of(THREE_LINES, Direction.DOWN),
                draft -> draft.withPlacement(Direction.UP), FIRST_LINE),
            new DraftCase("moving back below the staff with no edit shows every line again",
                AnnotationDraft.of(THREE_LINES, Direction.DOWN),
                draft -> draft.withPlacement(Direction.UP).withPlacement(Direction.DOWN), THREE_LINES),
            new DraftCase("an edit that leaves the shown text unchanged keeps the hidden lines",
                AnnotationDraft.of(THREE_LINES, Direction.DOWN),
                draft -> draft.withPlacement(Direction.UP).withEdit(FIRST_LINE).withPlacement(Direction.DOWN),
                THREE_LINES),
            new DraftCase("an edit that changes the shown text discards the hidden lines",
                AnnotationDraft.of(THREE_LINES, Direction.DOWN),
                draft -> draft.withPlacement(Direction.UP).withEdit("x").withPlacement(Direction.DOWN),
                "x"),
            new DraftCase("an edit below the staff replaces every line",
                AnnotationDraft.of(THREE_LINES, Direction.DOWN), draft -> draft.withEdit("x\ny"), "x\ny"),
            new DraftCase("a preset replaces the hidden lines too",
                AnnotationDraft.of(THREE_LINES, Direction.UP),
                draft -> draft.withPreset("x\ny").withPlacement(Direction.DOWN),
                "x\ny"),
            new DraftCase("a preset above the staff shows its first line",
                AnnotationDraft.of(THREE_LINES, Direction.DOWN),
                draft -> draft.withPlacement(Direction.UP).withPreset("x\ny"),
                "x"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("draftCases")
    void testTheDraftShowsAndSavesTheTextItsPlacementAllows(DraftCase testCase) {
        var draft = testCase.change().apply(testCase.start());

        assertThat(draft.shownText()).isEqualTo(testCase.expectedShownText());
        assertThat(draft.savedText()).isEqualTo(testCase.expectedShownText());
    }
}
