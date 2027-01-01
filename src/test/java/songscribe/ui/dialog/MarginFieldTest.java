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

package songscribe.ui.dialog;

import java.awt.event.FocusEvent;

import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.DocumentScale;
import songscribe.dom.MarginPosition;
import songscribe.dom.Ss;
import songscribe.ui.LocalizedMessage;
import songscribe.util.LengthUnit;

import static org.assertj.core.api.Assertions.assertThat;

class MarginFieldTest extends UnitTest {

    private static final Ss POPULATED = DocumentScale.inchesToSs(1);

    private static final Ss ACCEPTED = DocumentScale.inchesToSs(2);

    private static final String ACCEPTED_TEXT = "2";

    private static final String REFUSED_TEXT = "0.1";

    /** The only margin that the page of the field may not have. */
    private static final Ss REFUSED_BY_THE_PAGE = DocumentScale.inchesToSs(3);

    private static final String TEXT_REFUSED_BY_THE_PAGE = "3";

    private static final ValidationFailure PAGE_REFUSAL = new ValidationFailure(
        Strings.ALERT_TITLE_PAGE_SETUP, LocalizedMessage.of(Strings.ALERT_PAGE_MARGINS_UNUSABLE));

    private MarginField populatedField() {
        var rules = new MarginField.Rules(
            new DisplayLength(LengthUnit.INCHES),
            (_, margin) -> margin.equals(REFUSED_BY_THE_PAGE) ? PAGE_REFUSAL : null);
        var field = new MarginField(messageCenter, rules, MarginPosition.LEFT);
        field.populate(POPULATED);

        return field;
    }

    private static void loseFocus(MarginField field) {
        var textField = field.field();
        var event = new FocusEvent(textField, FocusEvent.FOCUS_LOST);

        // The listeners are called because AWT drops a focus event for a field that never had the focus.
        for (var listener : textField.getFocusListeners()) {
            listener.focusLost(event);
        }
    }

    @Test
    void testARefusedTextAfterAPopulationLeavesThePopulatedMargin() {
        var field = populatedField();

        field.field().setText(REFUSED_TEXT);

        assertThat(field.margin()).isEqualTo(POPULATED);
    }

    @Test
    void testATextThatThePageRefusesStaysAndIsNotCommittedWhenTheFocusLeaves() {
        var field = populatedField();
        field.field().setText(TEXT_REFUSED_BY_THE_PAGE);

        loseFocus(field);

        assertThat(field.field().getText()).isEqualTo(TEXT_REFUSED_BY_THE_PAGE);
        assertThat(field.committedMargin()).isEqualTo(POPULATED);
        assertThat(field.margin()).isEqualTo(REFUSED_BY_THE_PAGE);
    }

    @Test
    void testATextInAnotherUnitShowsInTheUnitOfTheDialogWhenTheFocusLeavesAndKeepsItsExactLength() {
        var field = populatedField();
        field.field().setText("10 mm");
        var typed = field.margin();

        loseFocus(field);

        assertThat(field.field().getText()).isEqualTo("0.39 in");
        assertThat(field.margin()).isEqualTo(typed);
    }

    @Test
    void testARefusedTextAfterTheFocusLeftAnAcceptedOneLeavesThatMargin() {
        var field = populatedField();
        field.field().setText(ACCEPTED_TEXT);
        assertThat(field.margin()).isEqualTo(ACCEPTED);
        assertThat(field.committedMargin()).isEqualTo(POPULATED);
        loseFocus(field);

        field.field().setText(REFUSED_TEXT);

        assertThat(field.margin()).isEqualTo(ACCEPTED);
        assertThat(field.committedMargin()).isEqualTo(ACCEPTED);
    }
}
