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

import javax.swing.Action;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;

class PreferenceToggleActionTest {

    private static final PrefsKey KEY = PrefsKey.LOOP_PLAYBACK;
    private static final int ICON_SIZE = 20;

    private static final PreferenceToggleAction.Definition DEFINITION = new PreferenceToggleAction.Definition(
        "Toggle",
        new ActionPresentation.Icon("@\uF358", ICON_SIZE),
        "toggle",
        KEY,
        "A toggle");

    private static final class TestToggleAction extends PreferenceToggleAction {

        TestToggleAction(MainFrame mainFrame) {
            super(mainFrame, DEFINITION);
        }
    }

    private MainFrame frame;
    private boolean storedBefore;

    @BeforeEach
    void setUp() {
        frame = MockEnvHelper.setupMockEnv().frame();
        storedBefore = Prefs.getBoolean(KEY);
    }

    @AfterEach
    void restorePreference() {
        Prefs.put(KEY, storedBefore);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void testTheActionStartsFromTheStoredValue(boolean stored) {
        Prefs.put(KEY, stored);

        var action = new TestToggleAction(frame);

        assertThat(action.isSelected()).isEqualTo(stored);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void testSettingTheSelectedStateStoresItInThePreference(boolean selected) {
        Prefs.put(KEY, !selected);
        var action = new TestToggleAction(frame);

        action.setSelected(selected);

        assertThat(Prefs.getBoolean(KEY)).isEqualTo(selected);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void testAChangeThroughThePropertyStoresItInThePreference(boolean selected) {
        Prefs.put(KEY, !selected);
        var action = new TestToggleAction(frame);

        action.putValue(Action.SELECTED_KEY, selected);

        assertThat(Prefs.getBoolean(KEY)).isEqualTo(selected);
    }
}
