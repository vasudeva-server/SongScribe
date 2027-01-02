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

import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.ItemEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import javax.swing.AbstractButton;
import javax.swing.ButtonGroup;
import javax.swing.ButtonModel;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.text.JTextComponent;

import songscribe.binding.ObservableValue;
import songscribe.binding.Property;
import songscribe.binding.ViewProperty;
import songscribe.binding.ViewProperty.WriteNotification;

/**
 * Views over the Swing controls that a user edits. A view is not a copy: the control is the
 * storage, so a read is correct even after a change that did not notify.
 *
 * <p>A combo box, a list or a radio group must have a selection before the first read. A read
 * without one throws {@code IllegalStateException}.
 *
 * <p>Make at most one {@code text} property for a control, because a {@code setText} is routed
 * into one only. Code that needs the text at other times than that property notifies reads
 * {@link #typedText}.
 *
 * <p>A view is never removed from its control, so build one only over a control that is discarded
 * with the {@code Bindings} that observes it.
 */
public final class Controls {

    private Controls() {}

    public static <F extends JTextComponent & RoutesTextWrites> Property<String> text(F field, Timing timing) {
        return text(field, timing, UnaryOperator.identity());
    }

    /**
     * @param normalizer must be idempotent, because it is applied to text that it has already
     *     produced
     * @effects when the field loses focus, whichever {@code timing} is given, the field holds
     *     {@code normalizer} of its text before the property notifies of that focus loss
     */
    public static <F extends JTextComponent & RoutesTextWrites> Property<String> text(
        F field,
        Timing timing,
        UnaryOperator<String> normalizer
    ) {
        var property = BoundText.of(field).property(timing);

        // One listener normalizes and then notifies, because with two the notified value would
        // depend on the order of their registration.
        field.addFocusListener(new FocusAdapter() {

            @Override
            public void focusLost(FocusEvent event) {
                var typed = field.getText();
                var normalized = normalizer.apply(typed);

                if (!normalized.equals(typed)) {
                    property.set(normalized);
                } else if (timing == Timing.ON_COMMIT) {
                    property.notifyObservers();
                }
            }
        });

        return property;
    }

    /** Notifies as {@link Timing#WHILE_TYPING} does. */
    public static <F extends JTextComponent & RoutesTextWrites> ObservableValue<String> typedText(F field) {
        return BoundText.of(field).typedText();
    }

    /**
     * The property also notifies when {@code combo} gets a new model. A new model must have a
     * selected item.
     *
     * @param combo must be uneditable, because an editable combo's editor text can diverge
     *     from the selection
     */
    public static <E> Property<E> selectedItem(JComboBox<E> combo) {
        var property = new ViewProperty<>(
            () -> requireSelectedItem(combo),
            combo::setSelectedItem,
            WriteNotification.FROM_SOURCE
        );
        combo.addActionListener(event -> property.notifyObservers());

        // JComboBox.setModel changes the selection and fires no action event.
        combo.addPropertyChangeListener("model", event -> property.notifyObservers());

        return property;
    }

    /** Notifies at a change that the program makes as well as at one that the user makes. */
    public static Property<Boolean> selected(AbstractButton button) {
        var property = new ViewProperty<>(
            button::isSelected,
            button::setSelected,
            WriteNotification.FROM_SOURCE
        );
        button.addItemListener(event -> property.notifyObservers());

        return property;
    }

    /**
     * The value is an index into the current data of the list, so put the data in place first.
     *
     * @invariant once the list has a selection it always has one: a change that removes it, such
     *     as a Cmd-click on the selected row, selects the same row again
     */
    public static Property<Integer> selectedIndex(JList<?> list) {
        var property = new ViewProperty<>(
            () -> selectedRow(list),
            list::setSelectedIndex,
            WriteNotification.FROM_SOURCE
        );
        list.addListSelectionListener(new ListSelectionListener() {

            private int lastSelected = list.getSelectedIndex();

            @Override
            public void valueChanged(ListSelectionEvent event) {
                if (list.isSelectionEmpty()) {
                    // During an adjusting event too, or the row shows no selection until the
                    // mouse button is released.
                    list.setSelectedIndex(lastSelected);

                    return;
                }

                lastSelected = list.getSelectedIndex();

                if (!event.getValueIsAdjusting()) {
                    property.notifyObservers();
                }
            }
        });

        return property;
    }

    /**
     * @param buttonFor answers the same button each time for one constant, and a different button
     *     for each constant
     */
    public static <E extends Enum<E>> Property<E> radioGroup(Class<E> type, Function<E, AbstractButton> buttonFor) {
        var group = new ButtonGroup();
        var byModel = new HashMap<ButtonModel, E>();
        var property = new ViewProperty<>(
            () -> chosenConstant(group, byModel),
            constant -> buttonFor.apply(constant).setSelected(true),
            WriteNotification.FROM_SOURCE
        );

        for (var constant : type.getEnumConstants()) {
            var button = buttonFor.apply(constant);
            group.add(button);
            byModel.put(button.getModel(), constant);
            button.addItemListener(event -> {
                if (event.getStateChange() == ItemEvent.SELECTED) {
                    property.notifyObservers();
                }
            });
        }

        return property;
    }

    private static <E> E requireSelectedItem(JComboBox<E> combo) {
        var index = combo.getSelectedIndex();

        if (index < 0) {
            throw noSelection("combo box");
        }

        return combo.getItemAt(index);
    }

    private static <E extends Enum<E>> E chosenConstant(ButtonGroup group, Map<ButtonModel, E> constants) {
        // Do not replace this with a scan of isSelected(). Swing turns the outgoing button off and
        // announces that before it turns the incoming one on, so in between no button reports
        // itself selected while the group already names the incoming one.
        var selection = group.getSelection();
        var constant = selection == null ? null : constants.get(selection);

        if (constant == null) {
            throw noSelection("radio group");
        }

        return constant;
    }

    private static int selectedRow(JList<?> list) {
        if (list.isSelectionEmpty()) {
            throw noSelection("list");
        }

        return list.getSelectedIndex();
    }

    private static IllegalStateException noSelection(String control) {
        return new IllegalStateException(
            "A " + control + " viewed as a property must always have a selection, and this one has none"
        );
    }
}
