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
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.text.JTextComponent;

import songscribe.binding.ObservableValue;
import songscribe.binding.ObservableView;
import songscribe.binding.Property;
import songscribe.binding.ViewProperty;
import songscribe.binding.ViewProperty.WriteNotification;
import songscribe.binding.WritableValue;

/**
 * Property views over the Swing controls a user edits — the framework's <i>sources</i>.
 * Presentation state a dialog merely computes lives in {@link Widgets} as a
 * {@link WritableValue} instead.
 *
 * <p>A view is not a copy: the control remains the storage and nothing is cached, so a control
 * changed by code that knows nothing of this package is still read correctly — it just does not
 * <i>notify</i> unless the route carries the write.
 *
 * <p>A text control has at most one property, because a {@code setText} is routed into one only.
 * Code that needs the text at another time than its property reports it reads {@link #typedText}.
 *
 * <p>Every adapter names, in its own contract, the Swing route it observes and whether that
 * route fires on a programmatic write, because the wrong route loses writes and nothing
 * reports the loss.
 *
 * <h2>Lifecycle</h2>
 *
 * <p>Each factory registers a listener on the control and never removes it: the view lives
 * as long as the control, and both die with the dialog that built them. Do not build a view
 * over a control that outlives the dialog holding the bindings.
 *
 * <p><b>Threading:</b> EDT-only, like everything in this package.
 */
public final class Controls {

    private Controls() {}

    public static <F extends JTextComponent & RoutesTextWrites> Property<String> text(F field, Timing timing) {
        return text(field, timing, UnaryOperator.identity());
    }

    /**
     * The normalizer always runs on focus loss, whichever {@code timing} was asked for. One
     * focus listener normalizes, writes back, then notifies: two separate adapters would make
     * the notified value depend on registration order. One focus loss notifies at most once.
     *
     * @param normalizer must be idempotent, because it is applied to text it has already
     *     produced
     */
    public static <F extends JTextComponent & RoutesTextWrites> Property<String> text(
        F field,
        Timing timing,
        UnaryOperator<String> normalizer
    ) {
        // ON_COMMIT observes focusLost, which no write reaches, so for that timing the
        // write itself is the only notification there is.
        var writeNotification = timing == Timing.ON_COMMIT
            ? WriteNotification.FROM_WRITE
            : WriteNotification.FROM_SOURCE;

        var boundText = BoundText.associate(field, writeNotification);
        var property = boundText.property();

        if (timing == Timing.WHILE_TYPING) {
            notifyOnDocumentChange(field, property);
        }

        field.addFocusListener(new FocusAdapter() {

            @Override
            public void focusLost(FocusEvent event) {
                var typed = field.getText();
                var normalized = normalizer.apply(typed);

                // Writing text the field already holds would churn the document and notify
                // for nothing.
                if (!normalized.equals(typed)) {
                    // Not through the property, which would notify a second time for one
                    // focus loss.
                    boundText.write(normalized);
                }

                // The write above is its own notification for WHILE_TYPING, whose document
                // route carries it. For ON_COMMIT this is the only notification there is, and
                // it is still owed when the normalizer changed nothing.
                if (timing == Timing.ON_COMMIT) {
                    property.notifyObservers();
                }
            }
        });

        return property;
    }

    /**
     * Observes the document, so it notifies at each edit the user makes, and also on a write from
     * the program. One replacement of the text can notify twice, the first time with the field
     * empty.
     */
    public static ObservableValue<String> typedText(JTextComponent field) {
        var view = new ObservableView<String>(field::getText);
        notifyOnDocumentChange(field, view);

        return view;
    }

    /**
     * @param combo must be uneditable, because an editable combo's editor text can diverge
     *     from the selection, and must always have a selection
     */
    public static <E> Property<E> item(JComboBox<E> combo) {
        var property = new ViewProperty<E>(
            () -> selectedItem(combo),
            combo::setSelectedItem,
            WriteNotification.FROM_SOURCE
        );
        combo.addActionListener(event -> property.notifyObservers());

        return property;
    }

    /** Observes items, not actions: an {@code ActionListener} would lose every programmatic write. */
    public static Property<Boolean> selected(AbstractButton button) {
        var property = new ViewProperty<Boolean>(
            button::isSelected,
            button::setSelected,
            WriteNotification.FROM_SOURCE
        );
        button.addItemListener(event -> property.notifyObservers());

        return property;
    }

    /**
     * The value is an index into the list's current data, so the caller has the data in place
     * first and writes a selection before the first read.
     *
     * <p>The list then always has a selection: a click or a key that removes it, such as a
     * Cmd-click on the selected row, selects the same row again.
     */
    public static Property<Integer> selectedIndex(JList<?> list) {
        var property = new ViewProperty<Integer>(
            () -> selectedRow(list),
            list::setSelectedIndex,
            WriteNotification.FROM_SOURCE
        );
        list.addListSelectionListener(new ListSelectionListener() {

            private int lastSelected = 0;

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
     * <b>The value is read from the group, never by polling the buttons.</b> Swing turns the
     * outgoing button off and announces that before turning the incoming one on, so in between
     * no button reports itself selected while the group already names the incoming one. Do not
     * change this to a scan of {@code isSelected()}.
     *
     * <p>A group with no selection has no value, and a caller binding one must select a button
     * before the first read.
     *
     * @param buttonFor answers the same button each time for one constant, and a different button
     *     for each constant
     */
    public static <E extends Enum<E>> Property<E> radioGroup(Class<E> type, Function<E, AbstractButton> buttonFor) {
        var group = new ButtonGroup();
        var byModel = new HashMap<ButtonModel, E>();
        var property = new ViewProperty<E>(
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

    private static void notifyOnDocumentChange(JTextComponent field, ObservableView<String> view) {
        field.getDocument().addDocumentListener(new DocumentListener() {

            @Override
            public void insertUpdate(DocumentEvent event) {
                view.notifyObservers();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                view.notifyObservers();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                view.notifyObservers();
            }
        });
    }

    private static <E> E selectedItem(JComboBox<E> combo) {
        var index = combo.getSelectedIndex();

        if (index < 0) {
            throw new IllegalStateException("A combo box viewed as a property must always have a selection, and this one has none");
        }

        return combo.getItemAt(index);
    }

    private static <E extends Enum<E>> E chosenConstant(ButtonGroup group, Map<ButtonModel, E> constants) {
        var selection = group.getSelection();
        var constant = selection == null ? null : constants.get(selection);

        if (constant == null) {
            throw new IllegalStateException("A radio group viewed as a property must always have a selection, and this one has none");
        }

        return constant;
    }

    private static int selectedRow(JList<?> list) {
        if (list.isSelectionEmpty()) {
            throw new IllegalStateException("A list viewed as a property must always have a selection, and this one has none");
        }

        return list.getSelectedIndex();
    }
}
