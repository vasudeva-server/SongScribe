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
package songscribe.ui.binding;

import java.awt.event.FocusEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.swing.JList;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.binding.Bindings;
import songscribe.binding.Property;
import songscribe.ui.component.MyJTextArea;
import songscribe.ui.component.MyJTextField;

import static org.assertj.core.api.Assertions.assertThat;

/** The promises {@link Controls} makes across several calls, over real Swing controls. */
class ControlsTest extends UnitTest {

    private static final int LAST_ROW = 2;

    private record TextControl(String description, JTextComponent field, Function<Timing, Property<String>> property) {
        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<TextControl> textControls() {
        var field = new MyJTextField();
        var area = new MyJTextArea();

        return Stream.of(
            new TextControl("MyJTextField", field, timing -> Controls.text(field, timing)),
            new TextControl("MyJTextArea", area, timing -> Controls.text(area, timing))
        );
    }

    @ParameterizedTest
    @MethodSource("textControls")
    void testSetTextOnABoundControlReachesItOnceAndNotifies(TextControl testCase) {
        var property = testCase.property().apply(Timing.ON_COMMIT);
        var seen = new ArrayList<String>();
        var bindings = new Bindings();
        bindings.onNotify(property, () -> seen.add(property.get()));

        testCase.field().setText("Paris");

        assertThat(testCase.field().getText()).isEqualTo("Paris");
        assertThat(seen).containsExactly("Paris");

        testCase.field().setText(null);

        assertThat(seen).containsExactly("Paris", "");
    }

    @ParameterizedTest
    @EnumSource(Timing.class)
    void testFocusLossNormalizesTheTextBeforeThePropertyNotifies(Timing timing) throws BadLocationException {
        var field = new MyJTextField();
        var property = Controls.text(field, timing, String::strip);
        var seen = new ArrayList<String>();
        var bindings = new Bindings();
        bindings.onNotify(property, () -> seen.add(field.getText()));

        // Typing changes the document and does not call setText.
        field.getDocument().insertString(0, "  Paris  ", null);
        seen.clear();

        loseFocus(field);

        assertThat(field.getText()).isEqualTo("Paris");
        assertThat(seen).last().isEqualTo("Paris");

        seen.clear();
        loseFocus(field);

        // With nothing to normalize, only a property that notifies on commit has a notification.
        var expected = switch (timing) {
            case ON_COMMIT -> List.of("Paris");
            case WHILE_TYPING -> List.<String>of();
        };
        assertThat(seen).containsExactlyElementsOf(expected);
    }

    private enum RowSelection {
        BEFORE_THE_VIEW,
        THROUGH_THE_VIEW
    }

    private enum Adjustment {
        SETTLED,
        ADJUSTING
    }

    private record RemovedSelectionCase(RowSelection selection, Adjustment adjustment) {}

    static Stream<RemovedSelectionCase> removedSelectionCases() {
        return Stream.of(RowSelection.values()).flatMap(selection ->
            Stream.of(Adjustment.values()).map(adjustment -> new RemovedSelectionCase(selection, adjustment))
        );
    }

    @ParameterizedTest
    @MethodSource("removedSelectionCases")
    void testRemovingTheSelectionOfAListSelectsTheSameRowAgain(RemovedSelectionCase testCase) {
        var list = new JList<>(new String[] {"Piano", "Organ", "Flute"});

        if (testCase.selection() == RowSelection.BEFORE_THE_VIEW) {
            list.setSelectedIndex(LAST_ROW);
        }

        var property = Controls.selectedIndex(list);

        if (testCase.selection() == RowSelection.THROUGH_THE_VIEW) {
            property.set(LAST_ROW);
        }

        var seen = new ArrayList<Integer>();
        var bindings = new Bindings();
        bindings.onNotify(property, () -> seen.add(property.get()));
        list.setValueIsAdjusting(testCase.adjustment() == Adjustment.ADJUSTING);

        // What a Cmd-click or Ctrl+Space on the selected row does.
        list.removeSelectionInterval(LAST_ROW, LAST_ROW);

        assertThat(list.getSelectedIndex()).isEqualTo(LAST_ROW);

        list.setValueIsAdjusting(false);

        assertThat(property.get()).isEqualTo(LAST_ROW);
        assertThat(seen).containsOnly(LAST_ROW);
    }

    private static void loseFocus(JTextComponent field) {
        var event = new FocusEvent(field, FocusEvent.FOCUS_LOST);

        for (var listener : field.getFocusListeners()) {
            listener.focusLost(event);
        }
    }
}
