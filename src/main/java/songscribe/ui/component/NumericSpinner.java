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
package songscribe.ui.component;

import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.text.NumberFormat;
import java.util.Locale;
import javax.swing.AbstractAction;
import javax.swing.JFormattedTextField;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultFormatterFactory;
import javax.swing.text.DocumentFilter;
import javax.swing.text.NumberFormatter;

import songscribe.binding.Property;
import songscribe.binding.ViewProperty;
import songscribe.binding.ViewProperty.WriteNotification;

/**
 * An integer spinner whose text field accepts digits and refuses to yield focus while what it
 * holds is outside a {@link NumericRange}.
 *
 * <p>Typed text outside the range never commits, and the arrows stop at its ends. Enter on such
 * text warns the user as leaving the field does, as {@link NumericRangeVerifier} states. Enter on
 * text inside the range commits it and then presses the window's default button.
 */
public class NumericSpinner extends JSpinner {

    private static final int STEP = 1;

    private final ViewProperty<Integer> committedValue;

    /**
     * The spinner rejects blank text, because it always holds a value.
     *
     * @param initialValue within {@code bounds}
     */
    public NumericSpinner(NumericRange.Bounds bounds, int initialValue) {
        this(bounds, new SpinnerNumberModel(initialValue, bounds.min(), bounds.max(), STEP));
    }

    private NumericSpinner(NumericRange.Bounds bounds, SpinnerNumberModel model) {
        super(model);

        committedValue = new ViewProperty<>(
            () -> model.getNumber().intValue(),
            model::setValue,
            WriteNotification.FROM_SOURCE
        );
        model.addChangeListener(_ -> committedValue.notifyObservers());

        var range = new NumericRange(bounds, NumericRange.Blank.REJECTED);
        var textField = ((DefaultEditor) getEditor()).getTextField();
        textField.setFormatterFactory(new DefaultFormatterFactory(new RangeFormatter(range)));
        acceptOnEnter(textField, NumericRangeVerifier.install(textField, () -> range));
    }

    /** Notifies when a value commits, not while the user types one. */
    public Property<Integer> committedValue() {
        return committedValue;
    }

    // JFormattedTextField binds Enter to a commit that is enabled while the text is edited and
    // consumes the key, so neither the field's verifier nor the default button would run: the user
    // would hear only a beep outside the range, and have to press Enter twice inside it.
    private static void acceptOnEnter(JFormattedTextField textField, NumericRangeVerifier verifier) {
        var actionKey = textField.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
        var actions = textField.getActionMap();
        var commit = actions.get(actionKey);

        actions.put(actionKey, new AbstractAction() {

            @Override
            public boolean isEnabled() {
                return commit.isEnabled();
            }

            @Override
            public void actionPerformed(ActionEvent event) {
                if (verifier.acceptsOrWarns()) {
                    commit.actionPerformed(event);
                    pressDefaultButton(textField);
                }
            }
        });
    }

    private static void pressDefaultButton(JFormattedTextField textField) {
        var defaultButton = SwingUtilities.getRootPane(textField).getDefaultButton();

        if (defaultButton != null) {
            defaultButton.doClick();
        }
    }

    /**
     * Checks the range only when the text commits, so the user can type through a value below
     * the minimum on the way to one inside it, such as the "1" of "120" with a minimum of 24.
     */
    private static final class RangeFormatter extends NumberFormatter {

        private final DocumentFilter digitsOnly = InputUtils.integerFilter();

        RangeFormatter(NumericRange range) {
            super(ungroupedIntegerFormat());
            setValueClass(Integer.class);
            setMinimum(range.bounds().min());
            setMaximum(range.bounds().max());
        }

        // DefaultFormatter installs this filter on the field's document each time the field takes
        // the formatter, so a filter set on the document directly would be replaced.
        @Override
        protected DocumentFilter getDocumentFilter() {
            return digitsOnly;
        }

        private static NumberFormat ungroupedIntegerFormat() {
            var format = NumberFormat.getIntegerInstance(Locale.ROOT);
            format.setGroupingUsed(false);

            return format;
        }
    }
}
