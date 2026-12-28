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
import javax.swing.JToggleButton;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.hit.HitTarget;
import songscribe.message.MessageCenter;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.ui.component.MainFrame;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.EntryChoices;
import songscribe.ui.selection.Selection;
import songscribe.ui.selection.SelectionCoordinator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;

/**
 * When an action shows what the next click enters, and when it shows what the selected elements
 * have.
 */
class ActionReflectorTest extends UnitTest {

    /** Lit for a selection of rests only. It chooses rest mode, and changes no selected element. */
    private static final class RestDescribingAction extends ToggleUIAction
        implements UIAction.EntryChooser<StaffElement>, UIAction.SelectionApplicable<StaffElement> {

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
        public SelectionActionApplier.@Nullable Plan plan(ElementRangeInLine elementRange, Toggle toggle) {
            return null;
        }

        @Override
        protected void applySelectedState(ActionEvent e) {
            SelectionActionApplier.applyToSelectionOrChoose(getScoreView(), this);
        }

        @Override
        public boolean isChosenIn(EntryChoices choices) {
            return choices.restMode();
        }

        @Override
        public EntryChoices chosenIn(EntryChoices choices, Toggle toggle) {
            return choices.withRestMode(toggle == Toggle.APPLY);
        }
    }

    private RestDescribingAction action;
    private JToggleButton button;
    private SelectionCoordinator coordinator;
    private Line lineOfNotes;

    @BeforeEach
    void setUp() {
        var env = MockEnvHelper.setupMockEnv();
        action = new RestDescribingAction(env.frame());
        action.updateEnabledState();
        button = new JToggleButton(action);
        coordinator = env.coordinator();
        // A reflector stays on the message bus for the life of the process, so the reflector of an
        // earlier test still answers each message. It must not reach the action of this test.
        var reflector = new ActionReflector(coordinator);
        reflector.setActions(List.of(action));
        when(env.score().getActionReflector()).thenReturn(reflector);
        lineOfNotes = lineOf(crotchet(), crotchet());
    }

    /** The entry state lives for the process, so other test classes read it too. */
    @AfterEach
    void resetEntryState() {
        EditModeManager.getEntryState().reset();
    }

    private void select(@Nullable Selection selection) {
        var elementRange = selection == null ? null : selection.elementRange();
        when(coordinator.selection()).thenReturn(selection);
        when(coordinator.getSelectedElementRange()).thenReturn(elementRange);
        MessageCenter.post(new MusicSelectionDidChangeNotification());
    }

    @Test
    void testTheChoiceOfTheUserComesBackWhenTheSelectionGoes() {
        button.doClick(0);

        select(Selection.Range.single(lineOfNotes, 0));
        assertThat(action.isSelected()).as("lit while a note is selected").isFalse();

        select(Selection.Range.single(lineOfNotes, 1));
        select(null);

        assertThat(action.isSelected()).as("lit when the selection is gone").isTrue();
    }

    @Test
    void testTheActionIsOffWhileAWholeLineIsSelected() {
        var lineOfRests = lineOf(crotchetRest(), crotchetRest());
        button.doClick(0);

        select(new Selection.WholeLine(lineOfRests));
        assertThat(action.isSelected()).as("lit while the line is selected").isFalse();

        select(null);
        assertThat(action.isSelected()).as("lit when the selection is gone").isTrue();
    }

    @Test
    void testAnActionPerformedWithNoChangeToTheSongDescribesTheSelectionAgain() {
        select(Selection.Range.single(lineOfNotes, 0));

        button.doClick(0);

        assertThat(action.isSelected()).isFalse();
    }

    @Test
    void testAnActionFollowsAChangeToTheSelectedElements() {
        var song = compactSong(Key.NO_ACCIDENTALS, "N N");
        var line = song.getLine(0);
        select(Selection.Range.single(line, 0));
        assertThat(action.isSelected()).as("lit while the element is a note").isFalse();

        song.withModification(() -> line.setElement(0, crotchetRest()));

        assertThat(action.isSelected()).as("lit when the element is a rest").isTrue();
    }

    @Test
    void testAChoiceMadeWhileAMarkIsSelectedStaysWhenTheSelectionGoes() {
        var slide = (HitTarget.Slide) HitTarget.ofSlide((NoteElement) lineOfNotes.getElement(0));
        select(new Selection.Target(lineOfNotes, slide));

        button.doClick(0);
        select(null);

        assertThat(action.isSelected()).isTrue();
    }
}
