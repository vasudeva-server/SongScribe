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

import java.util.EnumMap;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.action.PreferenceToggleAction;
import songscribe.ui.playback.PlaybackController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Loop and Play with Repeats toolbar buttons of the playback toolbar each toggle their selected
 * state and store it in their preference.
 */
class PlaybackPreferenceToggleTest extends E2ETest {

    private final EnumMap<PrefsKey, Boolean> startValues = new EnumMap<>(PrefsKey.class);

    /**
     * @param action answers the action, which exists only once the frame is built
     * @param key    the preference that the action stores
     */
    private record ToggleCase(String description, Supplier<PreferenceToggleAction> action, PrefsKey key) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ToggleCase> toggleCases() {
        return Stream.of(
            new ToggleCase("loop playback", () -> PlaybackController.LOOP_PLAYBACK_ACTION, PrefsKey.LOOP_PLAYBACK),
            new ToggleCase(
                "play with repeats", () -> PlaybackController.PLAY_WITH_REPEATS_ACTION, PrefsKey.PLAY_WITH_REPEATS));
    }

    @BeforeEach
    void rememberPreferences() {
        toggleCases().forEach(testCase ->
            startValues.put(testCase.key(), AppDriver.readOnEventThread(() -> Prefs.getBoolean(testCase.key()))));
    }

    @AfterEach
    void restorePreferences() {
        startValues.forEach((key, value) -> {
            var action = toggleCases().filter(testCase -> testCase.key() == key).findFirst().orElseThrow().action().get();

            GuiActionRunner.execute(() -> {
                Prefs.put(key, value);
                action.setSelected(value);
            });
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("toggleCases")
    void testTheButtonTogglesItsSelectedStateAndStoresItInThePreference(ToggleCase testCase) {
        score.loadFixture(SongFixture.THREE_NOTES);

        var action = testCase.action().get();
        boolean before = Objects.requireNonNull(startValues.get(testCase.key()));
        assertThat(app.isEnabled(action)).as("the button is enabled").isTrue();
        assertThat(AppDriver.readOnEventThread(action::isSelected)).as("it starts from the preference").isEqualTo(before);

        app.clickToolbarButton(action);

        assertThat(AppDriver.readOnEventThread(action::isSelected)).as("the click toggles the button").isEqualTo(!before);
        assertThat(AppDriver.readOnEventThread(() -> Prefs.getBoolean(testCase.key())))
            .as("the click stores the new state")
            .isEqualTo(!before);
    }
}
