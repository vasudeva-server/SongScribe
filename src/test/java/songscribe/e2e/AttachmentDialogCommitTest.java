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

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The open, populate and commit path of the Annotation, Beat Change and Tempo Change dialogs, each
 * opened from the menu on a fixture that loads clean. Only a commit that changes the value writes:
 * it adds exactly one undo step and marks the document modified. Which values count as a change is
 * unit-tested in {@code AttachmentDialogControllerTest}.
 */
class AttachmentDialogCommitTest extends AttachmentDialogE2ETest {

    static Stream<DialogCase> dialogCases() {
        return Stream.of(ANNOTATION, BEAT_CHANGE, TEMPO_CHANGE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dialogCases")
    void testOnlyACommitThatChangesTheValueAddsOneUndoStep(DialogCase dialogCase) {
        loadFixture(dialogCase.fixture());

        var cleanTitle = title();
        var carrier = dialogCase.carrierIndex();
        var carried = valueAt(dialogCase, carrier);
        assertThat(carried).as("the fixture's element carries one").isNotNull();
        assertUnmodified(cleanTitle, "the fixture loads clean");

        var unchanged = openDialog(dialogCase, carrier);
        button(unchanged, modifyLabel()).requireEnabled();
        pressButton(unchanged, modifyLabel());
        assertUnmodified(cleanTitle, "an unchanged OK writes nothing");

        var reverted = openDialog(dialogCase, carrier);
        dialogCase.change().apply(reverted).run();
        button(reverted, modifyLabel()).requireEnabled();
        pressButton(reverted, modifyLabel());
        assertUnmodified(cleanTitle, "a changed and reverted OK writes nothing");
        assertThat(valueAt(dialogCase, carrier)).as("the element keeps its value").isEqualTo(carried);

        var changed = openDialog(dialogCase, carrier);
        dialogCase.change().apply(changed);
        button(changed, modifyLabel()).requireEnabled();
        pressButton(changed, modifyLabel());
        assertThat(valueAt(dialogCase, carrier)).as("a changed OK commits").isNotEqualTo(carried);
        assertOneUndoStep(dialogCase.changeOpKey(), cleanTitle);
        assertThat(valueAt(dialogCase, carrier)).as("Undo restores the value").isEqualTo(carried);

        var bare = dialogCase.bareIndex();
        var adding = openDialog(dialogCase, bare);
        pressButton(adding, Strings.get(Strings.LABEL_BUTTON_ADD));
        assertThat(valueAt(dialogCase, bare)).as("Add on an element carrying none writes").isNotNull();
        assertOneUndoStep(dialogCase.addOpKey(), cleanTitle);
        assertThat(valueAt(dialogCase, bare)).as("Undo takes the added one away").isNull();
    }
}
