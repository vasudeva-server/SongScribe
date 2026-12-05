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

    static Stream<AttachmentKind> kinds() {
        return Stream.of(ANNOTATION, BEAT_CHANGE, TEMPO_CHANGE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("kinds")
    void testOnlyACommitThatChangesTheValueAddsOneUndoStep(AttachmentKind kind) {
        loadFixture(kind.fixture());

        var cleanTitle = title();
        var carrier = kind.carrierIndex();
        var carried = valueAt(kind, carrier);
        assertThat(carried).as("the fixture's element carries one").isNotNull();
        assertUnmodified(cleanTitle, "the fixture loads clean");

        var unchanged = openDialog(kind, carrier);
        button(unchanged, modifyLabel()).requireEnabled();
        pressButton(unchanged, modifyLabel());
        assertUnmodified(cleanTitle, "an unchanged OK writes nothing");

        var reverted = openDialog(kind, carrier);
        kind.change().apply(reverted).run();
        button(reverted, modifyLabel()).requireEnabled();
        pressButton(reverted, modifyLabel());
        assertUnmodified(cleanTitle, "a changed and reverted OK writes nothing");
        assertThat(valueAt(kind, carrier)).as("the element keeps its value").isEqualTo(carried);

        var changed = openDialog(kind, carrier);
        kind.change().apply(changed);
        button(changed, modifyLabel()).requireEnabled();
        pressButton(changed, modifyLabel());
        assertThat(valueAt(kind, carrier)).as("a changed OK commits").isNotEqualTo(carried);
        assertOneUndoStep(kind.changeOpKey(), cleanTitle);
        assertThat(valueAt(kind, carrier)).as("Undo restores the value").isEqualTo(carried);

        var adding = openDialog(kind, BARE_NOTE);
        pressButton(adding, Strings.get(Strings.LABEL_BUTTON_ADD));
        assertThat(valueAt(kind, BARE_NOTE)).as("Add on an element carrying none writes").isNotNull();
        assertOneUndoStep(kind.addOpKey(), cleanTitle);
        assertThat(valueAt(kind, BARE_NOTE)).as("Undo takes the added one away").isNull();
    }
}
