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

import org.junit.jupiter.api.Test;

import songscribe.dom.ElementLocation;
import songscribe.dom.Hairpin;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.action.Actions;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;

/**
 * The commands that add a span over the selected range, a first/second ending, a hairpin and a
 * beam: each is enabled by the selection and adds its span, and one Undo takes the span away.
 */
class SpanEditTest extends E2ETest {

    private final UndoDriver undo = new UndoDriver(score);

    @Test
    void testMakeFirstSecondEndingAddsTheEndingOverTheSelectionAndOneUndoRemovesIt() {
        var fixture = SongFixture.NOTE_BETWEEN_REPEATS;
        score.loadFixture(fixture);
        score.selectNote(fixture.at(Place.FIRST_NOTE));
        app.shiftClickAt(score.elementScreenPoint(fixture.at(Place.FIRST_NOTE_AFTER_REPEAT)));
        var action = Actions.MAKE_ENDING_ACTION;
        assertThat(app.isEnabled(action)).as("a note, a right repeat and a note take an ending").isTrue();
        assertThat(endingCount()).as("before the command").isZero();

        app.clickMenuItem(action);

        assertThat(endingCount()).as("the command adds the ending").isOne();

        undo.undo();

        assertThat(endingCount()).as("one Undo removes the ending").isZero();
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    @Test
    void testACrescendoOverThreeNotesAddsTheHairpinAndOneUndoRemovesIt() {
        var fixture = SongFixture.THREE_NOTES;
        score.loadFixture(fixture);
        score.selectNote(fixture.at(Place.FIRST_NOTE));
        app.shiftClickAt(score.elementScreenPoint(fixture.at(Place.THIRD_NOTE)));
        var action = Actions.HAIRPIN_CRESCENDO_ACTION;
        assertThat(app.isEnabled(action)).as("the three notes take a crescendo").isTrue();
        assertThat(hasHairpinOf(Hairpin.Kind.CRESCENDO)).as("before the command").isFalse();

        app.clickMenuItem(action);

        assertThat(hasHairpinOf(Hairpin.Kind.CRESCENDO)).as("the command adds the hairpin").isTrue();

        undo.undo();

        assertThat(hasHairpinOf(Hairpin.Kind.CRESCENDO)).as("one Undo removes the hairpin").isFalse();
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    @Test
    void testToggleBeamOverTwoEighthNotesBeamsThemAndOneUndoRemovesTheBeam() {
        var fixture = SongFixture.TWO_EIGHTH_NOTES;
        score.loadFixture(fixture);
        var first = fixture.at(Place.FIRST_NOTE);
        var second = fixture.at(Place.SECOND_NOTE);
        score.selectNote(first);
        app.shiftClickAt(score.elementScreenPoint(second));
        var action = Actions.TOGGLE_BEAM_ACTION;
        assertThat(app.isEnabled(action)).as("two eighth notes take a beam").isTrue();
        assertThat(isOneBeamOver(first, second)).as("before the command").isFalse();

        app.clickToolbarButton(action);

        assertThat(isOneBeamOver(first, second)).as("the command beams the two notes").isTrue();

        undo.undo();

        assertThat(isOneBeamOver(first, second)).as("one Undo removes the beam").isFalse();
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    private boolean isOneBeamOver(ElementLocation first, ElementLocation last) {
        return AppDriver.readOnEventThread(() -> {
            var spans = score.song().getLine(first.lineIndex()).spanRegistry();
            var beam = spans.findBeamAt(first.elementIndex());

            //noinspection ObjectEquality
            return beam != null && beam == spans.findBeamAt(last.elementIndex());
        });
    }

    private int endingCount() {
        return AppDriver.readOnEventThread(() -> score.song().getLine(FIRST_LINE).spanRegistry().findEndings().size());
    }

    private boolean hasHairpinOf(Hairpin.Kind kind) {
        return AppDriver.readOnEventThread(
            () -> score.song().getLine(FIRST_LINE).spanRegistry().hasHairpin(kind, range -> true));
    }
}
