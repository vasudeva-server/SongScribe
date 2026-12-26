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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import songscribe.UnitTest;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

/**
 * What an {@link ActionReflector} saves and brings back.
 */
class ActionReflectorTest extends UnitTest {

    private static final class ManagedAction extends ToggleUIAction {

        private ManagedAction(MainFrame mainFrame) {
            super(mainFrame, ActionPresentation.named("managed"), Flag.DISABLE_WHEN_BAR_SELECTED);
        }

        @Override
        protected void applySelectedState(ActionEvent e) {
        }
    }

    private MockedStatic<Actions> registry;
    private ManagedAction action;
    private ActionReflector reflector;

    @BeforeEach
    void setUp() {
        var env = MockEnvHelper.setupMockEnv();
        action = new ManagedAction(env.frame());
        registry = mockStatic(Actions.class);
        registry.when(Actions::allActions).thenReturn(List.of(action));
        reflector = new ActionReflector(env.score(), env.coordinator());
    }

    @AfterEach
    void tearDown() {
        registry.close();
    }

    private void setStates(boolean selected, boolean enabled) {
        action.setSelected(selected);
        action.setEnabled(enabled);
    }

    @Test
    void testASecondSaveKeepsTheStatesOfTheFirst() {
        setStates(true, true);
        reflector.saveActionStates();
        setStates(false, false);
        reflector.saveActionStates();

        reflector.restoreSelectedActionStates();

        assertThat(action.isSelected()).isTrue();
        assertThat(action.isEnabled()).isFalse();
    }

    @Test
    void testASaveAfterARestoreOfTheSelectedStatesRecordsTheNewStates() {
        setStates(true, true);
        reflector.saveActionStates();
        reflector.restoreSelectedActionStates();

        setStates(false, true);
        reflector.saveActionStates();
        setStates(true, true);
        reflector.restoreSelectedActionStates();

        assertThat(action.isSelected()).isFalse();
    }

    @Test
    void testARestoreByFlagBringsBackOnlyTheEnabledStateAndDiscardsWhatWasSaved() {
        setStates(true, true);
        reflector.saveActionStates();
        setStates(false, false);

        reflector.restoreEnabledStatesLackingFlag(UIAction.Flag.ENABLED_IN_GRACE_MODE);
        reflector.restoreSelectedActionStates();

        assertThat(action.isEnabled()).isTrue();
        assertThat(action.isSelected()).isFalse();
    }
}
