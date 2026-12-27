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

package songscribe.ui.action;

import java.awt.event.ActionEvent;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.hit.HitTarget;
import songscribe.message.MessageCenter;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.ui.component.MainFrame;
import songscribe.ui.selection.Selection;
import songscribe.ui.selection.SelectionCoordinator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * When an action shows the user's choice, and when it shows what the selected elements have.
 */
class ActionReflectorTest extends UnitTest {

    /** Lit for a selection of rests only. */
    private static final class RestDescribingAction extends ToggleUIAction
        implements UIAction.Reflectable<StaffElement> {

        private RestDescribingAction(MainFrame mainFrame) {
            super(mainFrame, ActionPresentation.named("rest describing"), AvailabilityRules.DEFAULT);
        }

        @Override
        public StaffElement admit(StaffElement element) {
            return element;
        }

        @Override
        public boolean matchesElement(StaffElement element) {
            return element.getType().isRest();
        }

        @Override
        protected void applySelectedState(ActionEvent e) {
        }
    }

    private RestDescribingAction action;
    private SelectionCoordinator coordinator;
    private Line lineOfNotes;

    @BeforeEach
    void setUp() {
        var env = MockEnvHelper.setupMockEnv();
        action = new RestDescribingAction(env.frame());
        coordinator = env.coordinator();
        var reflector = new ActionReflector(coordinator, () -> List.of(action));
        when(env.score().getActionReflector()).thenReturn(reflector);
        lineOfNotes = lineOf(crotchet(), crotchet());
    }

    private void select(@Nullable Selection selection) {
        when(coordinator.selection()).thenReturn(selection);
        MessageCenter.post(new MusicSelectionDidChangeNotification());
    }

    /** A button flips the state itself before it performs the action. */
    private void click() {
        action.setSelected(!action.isSelected());
        action.perform(action);
    }

    @Test
    void testTheChoiceOfTheUserComesBackWhenTheSelectionGoes() {
        action.setSelected(true);

        select(Selection.Range.single(lineOfNotes, 0));
        assertThat(action.isSelected()).as("lit while a note is selected").isFalse();

        select(Selection.Range.single(lineOfNotes, 1));
        select(null);

        assertThat(action.isSelected()).as("lit when the selection is gone").isTrue();
    }

    @Test
    void testAnActionPerformedWithNoChangeToTheSongDescribesTheSelectionAgain() {
        select(Selection.Range.single(lineOfNotes, 0));

        click();

        assertThat(action.isSelected()).isFalse();
    }

    @Test
    void testAChoiceMadeWhileAMarkIsSelectedStaysWhenTheSelectionGoes() {
        var slide = (HitTarget.Slide) HitTarget.ofSlide((NoteElement) lineOfNotes.getElement(0));
        select(new Selection.Target(lineOfNotes, slide));

        click();
        select(null);

        assertThat(action.isSelected()).isTrue();
    }
}
