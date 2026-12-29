/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.ui.dialog;

import java.util.List;
import java.util.stream.Stream;
import javax.swing.JList;
import javax.swing.plaf.basic.ComboPopup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class OtherValueComboBoxTest extends UnitTest {

    private static final String FIRST_CHOICE = "Andante";
    private static final String ADDED_VALUE = "Poco a poco accelerando";

    private OtherValueComboBox combo() {
        var prompt = new OtherValuePrompt("title", "label", text -> text);

        var choices = new OtherValueComboBox.Choices(List.of(FIRST_CHOICE, "Allegro"), prompt);

        return new OtherValueComboBox(mock(MainFrame.class), messageCenter, choices);
    }

    @Test
    void testUnknownValueIsAddedAboveOtherAndSelected() {
        var combo = combo();

        combo.value().set(ADDED_VALUE);

        assertThat(combo.value().get()).isEqualTo(ADDED_VALUE);

        var lastIndex = combo.getItemCount() - 1;
        assertThat(combo.getItemAt(lastIndex)).isEqualTo(OtherValueComboBox.Command.OTHER);
        assertThat(combo.getItemAt(lastIndex - 1)).isEqualTo(new OtherValueComboBox.Value(ADDED_VALUE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", FIRST_CHOICE})
    void testWritingAHeldValueSelectsItWithoutAddingARow(String heldValue) {
        var combo = combo();
        var itemCountBefore = combo.getItemCount();

        combo.value().set(heldValue);

        assertThat(combo.value().get()).isEqualTo(heldValue);
        assertThat(combo.getItemCount()).isEqualTo(itemCountBefore);
    }

    @Test
    void testEmptyRowIsFirstAndSelected() {
        var combo = combo();

        assertThat(combo.getItemAt(OtherValueComboBox.EMPTY_INDEX)).isEqualTo(new OtherValueComboBox.Value(""));
        assertThat(combo.value().get()).isEmpty();
    }

    /**
     * The list the drop-down shows, which is what every route the user takes selects into, and
     * what the Enter key reads the committed value from.
     */
    private static JList<Object> popupList(OtherValueComboBox combo) {
        return ((ComboPopup) combo.getUI().getAccessibleChild(combo, 0)).getList();
    }

    @Test
    void testBarredEmptyRowCannotBecomeThePopupSelection() {
        var combo = combo();
        var list = popupList(combo);
        combo.value().set(FIRST_CHOICE);

        combo.setEmptyChoiceBarred(true);
        list.setSelectedIndex(OtherValueComboBox.EMPTY_INDEX);

        // Nothing the Enter key could commit is the barred row.
        assertThat(list.getSelectedIndex()).isNotEqualTo(OtherValueComboBox.EMPTY_INDEX);

        combo.setEmptyChoiceBarred(false);
        list.setSelectedIndex(OtherValueComboBox.EMPTY_INDEX);

        assertThat(list.getSelectedIndex()).isEqualTo(OtherValueComboBox.EMPTY_INDEX);
    }

    @Test
    void testBarredEmptyRowRefusesTheUserButNotACaller() {
        var combo = combo();
        combo.value().set(FIRST_CHOICE);

        combo.setEmptyChoiceBarred(true);

        // The user's route, which every popup, arrow key and typeahead selection arrives at.
        combo.setSelectedIndex(OtherValueComboBox.EMPTY_INDEX);
        assertThat(combo.value().get()).isEqualTo(FIRST_CHOICE);

        // A caller's route, which barring does not govern.
        combo.value().set("");
        assertThat(combo.value().get()).isEmpty();

        combo.value().set(FIRST_CHOICE);
        combo.setEmptyChoiceBarred(false);
        combo.setSelectedIndex(OtherValueComboBox.EMPTY_INDEX);
        assertThat(combo.value().get()).isEmpty();
    }

    private record ShownTextCase(String description, String text, boolean shown) {}

    private static Stream<ShownTextCase> shownTextCases() {
        return Stream.of(
            new ShownTextCase("the (none) label", Strings.LABEL_NONE.get(), true),
            new ShownTextCase("the Other… label", Strings.LABEL_OTHER.get(), true),
            new ShownTextCase("an original value", FIRST_CHOICE, true),
            new ShownTextCase("the added value", ADDED_VALUE, true),
            new ShownTextCase("a text that no row has", "Largo", false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shownTextCases")
    void testATextIsShownExactlyWhenARowDisplaysIt(ShownTextCase testCase) {
        var combo = combo();
        combo.value().set(ADDED_VALUE);

        assertThat(combo.showsText(testCase.text())).isEqualTo(testCase.shown());
    }

    static Stream<Strings.PlainKey> commandRowLabelKeys() {
        return Stream.of(Strings.LABEL_OTHER, Strings.LABEL_NONE);
    }

    @ParameterizedTest
    @MethodSource("commandRowLabelKeys")
    void testValueThatReadsAsACommandRowLabelIsSelectedAsAValue(Strings.PlainKey labelKey) {
        var combo = combo();
        var label = labelKey.get();

        combo.value().set(label);

        assertThat(combo.value().get()).isEqualTo(label);
    }
}
