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

package songscribe.e2e;

import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.swing.KeyStroke;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.dom.AttachmentKind;
import songscribe.e2e.SongFixture.Place;
import songscribe.hit.HitTarget;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An undo or a redo that removes the notation a selected decoration names deselects it: the
 * selection is revalidated after every change, on the line the change was made on and across
 * lines. Which targets stay live through a change is unit-tested.
 *
 * <p>The edit that spans lines is the redo of the deletion of a whole line.
 */
class DecorationSelectionRevalidationTest extends E2ETest {

    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final UndoDriver undo = new UndoDriver(score);

    /**
     * One edit made while a decoration is selected.
     *
     * @param description   names the parameterized case
     * @param arrange       builds the song and selects the decoration, and answers its target
     * @param edit          the edit made while the decoration is selected
     */
    private record RevalidationCase(
        String description,
        Function<DecorationSelectionRevalidationTest, HitTarget.Selectable> arrange,
        Consumer<DecorationSelectionRevalidationTest> edit
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<RevalidationCase> revalidationCases() {
        return Stream.of(
            new RevalidationCase(
                "undo of the edit that added a fermata",
                DecorationSelectionRevalidationTest::selectAFermataAddedByTheLastEdit,
                test -> test.undo.undo()),
            new RevalidationCase(
                "redo of the deletion of the line that holds an annotation",
                DecorationSelectionRevalidationTest::selectAnAnnotationOfARestoredLine,
                test -> test.undo.redo())
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("revalidationCases")
    void testAnEditThatRemovesASelectedDecorationsNotationDeselectsIt(RevalidationCase testCase) {
        var target = testCase.arrange().apply(this);
        assertThat(hitRegions.selectedTarget()).as("the arrangement selects the decoration").isEqualTo(target);

        testCase.edit().accept(this);

        assertThat(hitRegions.selectedTarget()).as("no target is selected").isNull();
    }

    private HitTarget.Selectable selectAFermataAddedByTheLastEdit() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var note = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        score.selectNote(note);
        app.clickMenuItem(Actions.FERMATA_ACTION);

        return hitRegions.selectDecoration(
            ScoreDriver.FIRST_LINE, hitRegions.attachmentTarget(note, AttachmentKind.FERMATA));
    }

    private HitTarget.Selectable selectAnAnnotationOfARestoredLine() {
        score.loadFixture(SongFixture.ANNOTATION_ABOVE_EMPTY_LINE);
        score.enterSelectMode();
        app.clickAt(score.staffHeaderPoint(ScoreDriver.FIRST_LINE));
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));
        undo.undo();
        var annotatedNote = SongFixture.ANNOTATION_ABOVE_EMPTY_LINE.at(Place.ANNOTATED_NOTE);

        return hitRegions.selectDecoration(
            ScoreDriver.FIRST_LINE, hitRegions.attachmentTarget(annotatedNote, AttachmentKind.ANNOTATION));
    }
}
