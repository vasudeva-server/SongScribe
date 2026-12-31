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

import java.util.function.BiConsumer;
import java.util.stream.Stream;
import javax.swing.Action;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;

class PreferenceToggleActionTest extends UnitTest {

    private static final PrefsKey<Boolean> KEY = PrefsKey.LOOP_PLAYBACK;

    private static final ActionPresentation PRESENTATION =
        ActionPresentation.named("Toggle").withCommand("toggle");

    private MainFrame frame;
    private boolean storedBefore;

    @BeforeEach
    void setUp() {
        frame = MockEnvHelper.setupMockEnv(messageCenter).frame();
        storedBefore = Prefs.get(KEY);
    }

    @AfterEach
    void restorePreference() {
        Prefs.put(KEY, storedBefore);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void testTheActionStartsFromTheStoredValue(boolean stored) {
        Prefs.put(KEY, stored);

        var action = newAction();

        assertThat(action.isSelected()).isEqualTo(stored);
    }

    private PreferenceToggleAction newAction() {
        var context = new ActionContext(frame, messageCenter);

        return new PreferenceToggleAction(context, PRESENTATION, KEY, AvailabilityRules.DEFAULT);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void testTheActionFollowsAChangeOfThePreference(boolean stored) {
        Prefs.put(KEY, !stored);
        var action = newAction();

        Prefs.put(KEY, stored);

        assertThat(action.isSelected()).isEqualTo(stored);
    }

    private record ChangeCase(String description, BiConsumer<PreferenceToggleAction, Boolean> change, boolean selected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ChangeCase> changeCases() {
        BiConsumer<PreferenceToggleAction, Boolean> setter = PreferenceToggleAction::setSelected;
        BiConsumer<PreferenceToggleAction, Boolean> property =
            (action, selected) -> action.putValue(Action.SELECTED_KEY, selected);

        return Stream.of(
            new ChangeCase("set as selected", setter, true),
            new ChangeCase("set as not selected", setter, false),
            new ChangeCase("selected through the property", property, true),
            new ChangeCase("deselected through the property", property, false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("changeCases")
    void testAChangeOfTheSelectedStateStoresItInThePreference(ChangeCase testCase) {
        Prefs.put(KEY, !testCase.selected());
        var action = newAction();

        testCase.change().accept(action, testCase.selected());

        assertThat(Prefs.get(KEY)).isEqualTo(testCase.selected());
    }
}
