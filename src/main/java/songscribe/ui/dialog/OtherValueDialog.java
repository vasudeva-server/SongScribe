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

import java.util.function.UnaryOperator;

import songscribe.binding.Property;
import songscribe.checks.TestName;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Timing;
import songscribe.ui.component.Columns;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.NonBlankTextField;

/**
 * Asks for a value an {@link OtherValueComboBox} does not offer, with OK and Cancel and no
 * Remove. Its wording and its normalizer come from the combo's owner, as an
 * {@link OtherValuePrompt}.
 *
 * <p><strong>OK is unavailable while the prompt's normalizer gives no value</strong>, rather than
 * such text being refused when OK is pressed. The condition reads the field's property, so it
 * answers to a cut and a paste as readily as to typing.
 *
 * <p><strong>It opens while another modal dialog is already up</strong>: the combo it serves
 * lives inside a dialog.
 */
@TestName("other-value")
public final class OtherValueDialog extends StandardDialog<OtherValue, String> {

    public static final String VALUE_FIELD = "value-field";

    private static final Columns FIELD_COLUMNS = new Columns(24);

    private final NonBlankTextField field = new NonBlankTextField(FIELD_COLUMNS);
    private final Property<String> text = Controls.text(field, Timing.WHILE_TYPING);
    private final UnaryOperator<String> normalizer;

    OtherValueDialog(MainFrame mainFrame, OtherValuePrompt prompt, DialogOps<OtherValue, ? super String> ops) {
        super(mainFrame, prompt.title(), ops);
        normalizer = prompt.normalizer();

        field.setName(VALUE_FIELD);
        addLabeledField(contentPanel, prompt.label(), field, LabelPosition.TOP);
        requireValid(bindings().computed(() -> !normalizedText().isEmpty()));
    }

    private String normalizedText() {
        return normalizer.apply(text.get());
    }

    /**
     * Written through the property, so the value propagates as an edit does.
     */
    @Override
    protected void populate(OtherValue values) {
        text.set(values.text());
    }

    @Override
    protected String gather() {
        return normalizedText();
    }
}
