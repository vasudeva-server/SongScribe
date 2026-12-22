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

import songscribe.binding.Property;
import songscribe.checks.TestName;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Timing;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.NonBlankTextField;
import songscribe.util.StringUtils;

/**
 * Asks for a value an {@link OtherValueComboBox} does not offer, with OK and Cancel and no
 * Remove. Its title and prompt come from the combo, as an {@link OtherValuePrompt}.
 *
 * <p><strong>OK is unavailable while the field has no text that a song can store</strong>, rather
 * than such a value being refused when OK is pressed. The condition reads the field's property, so it
 * answers to a cut and a paste as readily as to typing.
 *
 * <p><strong>It opens while another modal dialog is already up</strong>: the combo it serves
 * lives inside a dialog.
 */
@TestName("other-value")
public final class OtherValueDialog extends StandardDialog<OtherValue, String> {

    public static final String VALUE_FIELD = "value-field";

    private static final int FIELD_COLUMNS = 24;

    private final NonBlankTextField field = new NonBlankTextField(FIELD_COLUMNS);
    private final Property<String> text = Controls.text(field, Timing.WHILE_TYPING);

    OtherValueDialog(MainFrame mainFrame, OtherValuePrompt prompt, DialogOps<OtherValue, ? super String> ops) {
        super(mainFrame, prompt.title(), ops);

        field.setName(VALUE_FIELD);
        addLabeledField(contentPanel, prompt.label(), field, LabelPosition.TOP);
        requireValid(bindings().computed(() -> !enteredValue().isEmpty()));
    }

    /**
     * Pasted text can hold a character that no song can store. It goes here, so that OK is
     * unavailable for a value that a tempo marking would hold as no text at all.
     */
    private String enteredValue() {
        return StringUtils.removeUnstorableCharacters(text.get()).strip();
    }

    /**
     * Written through the property, so the value propagates as an edit does.
     */
    @Override
    protected void populate(OtherValue values) {
        text.set(values.text());
        field.rememberCurrentText();
    }

    @Override
    protected String gather() {
        return enteredValue();
    }
}
