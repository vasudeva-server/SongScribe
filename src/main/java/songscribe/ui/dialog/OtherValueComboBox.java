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

import java.awt.Component;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListSelectionModel;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.ComboPopup;

import songscribe.Strings;
import songscribe.binding.Property;
import songscribe.binding.ViewProperty;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * A non-editable combo box offering a fixed list of values plus a final {@code Other…} row, which
 * opens a one-field modal prompt for a value the list does not contain.
 *
 * <p><strong>The command rows are the ends of the list.</strong> The last row is always
 * {@link Command#OTHER}; the first row, at {@value #EMPTY_INDEX}, is the {@code (none)} row, whose
 * value is {@code ""}. The values given at construction are between them, in the order given. A new
 * combo shows {@code (none)}. A value may show the same text as a command row, and is still a
 * value.
 *
 * <p><strong>A value row is always selected.</strong> A caller must not clear the selection: "no
 * value" is the {@code (none)} row.
 *
 * <p>Choosing {@code Other…} opens the prompt rather than selecting anything, so no listener,
 * binding, or reader of the selected item ever sees it as the value. The user cannot make two rows
 * that look the same.
 *
 * <p>Values entered through the prompt live as long as this combo does. Nothing persists them: a
 * later dialog starts from the configured list again.
 */
final class OtherValueComboBox extends JComboBox<OtherValueComboBox.Row> {

    /**
     * What the list offers: its values, and the prompt for a value that it does not hold.
     */
    record Choices(List<String> values, OtherValuePrompt prompt) {}

    /** A row of the list. Its {@link Object#toString()} is the text the row displays. */
    sealed interface Row {}

    /** A row that stands for a value; {@code ""} is the value of the {@code (none)} row. */
    record Value(String text) implements Row {

        @Override
        public String toString() {
            return text.isEmpty() ? Strings.LABEL_NONE.get() : text;
        }
    }

    /** A row that does something instead of being a value. */
    enum Command implements Row {
        OTHER;

        @Override
        public String toString() {
            return Strings.LABEL_OTHER.get();
        }
    }

    /** The position of the {@code (none)} row, which is always the first. */
    static final int EMPTY_INDEX = 0;

    private final MainFrame mainFrame;
    private final MessageCenter messageCenter;
    private final OtherValuePrompt prompt;
    private final DefaultComboBoxModel<Row> comboModel = new DefaultComboBoxModel<>();
    private final ViewProperty<String> value;
    private boolean emptyChoiceBarred = false;

    OtherValueComboBox(MainFrame mainFrame, MessageCenter messageCenter, Choices choices) {
        this.mainFrame = mainFrame;
        this.messageCenter = messageCenter;
        prompt = choices.prompt();
        setModel(comboModel);
        comboModel.addElement(new Value(""));
        choices.values().forEach(text -> comboModel.addElement(new Value(text)));
        comboModel.addElement(Command.OTHER);
        setRenderer(new BarredRowRenderer());

        value = new ViewProperty<>(
            this::selectedText,
            text -> setSelectedItem(new Value(text)),
            ViewProperty.WriteNotification.FROM_SOURCE
        );
        addActionListener(_ -> value.notifyObservers());
    }

    /**
     * The selected value. Writing one never opens the prompt, and is never refused, even for the
     * barred {@code (none)} row. A value the list does not hold is added to it, as
     * {@link #setSelectedItem} states, so a song's own value is shown even when the list never
     * offered it.
     */
    Property<String> value() {
        return value;
    }

    /**
     * Swing builds the popup list on every look-and-feel change, so the model is installed here,
     * not in the constructor. {@link JComboBox}'s constructor calls this before any field of this
     * class is assigned, which is harmless: the model reads them only when a row is picked.
     */
    @Override
    public void updateUI() {
        super.updateUI();

        var popup = (ComboPopup) getUI().getAccessibleChild(this, 0);
        popup.getList().setSelectionModel(new BarredSelectionModel());
    }

    /**
     * The prompt for {@link Command#OTHER} opens after this call returns, with the selection
     * unchanged.
     *
     * <p>This never refuses the {@code (none)} row. Barring governs the user's routes only, so a
     * caller may write a value the user may not pick.
     *
     * @param anObject the {@link Row} to select, not {@code null}
     * @effects adds a row for a {@link Value}, immediately above {@code Other…}, when the list
     *          holds no row equal to it
     * @effects opens a modal prompt, later on the event dispatch thread, for
     *          {@link Command#OTHER}
     * @invariant the selection afterwards is never the {@code Other…} row
     */
    @Override
    public void setSelectedItem(Object anObject) {
        if (anObject == Command.OTHER) {
            // This can run inside the drop-down's mouse handling, before the drop-down
            // hides, and a modal dialog shown there would re-enter the event loop with the
            // drop-down still up.
            SwingUtilities.invokeLater(
                () -> new OtherValueDialog(
                    mainFrame, messageCenter, prompt, new OtherValueController(this).ops()).show());
            return;
        }

        if (anObject instanceof Value row && comboModel.getIndexOf(row) < 0) {
            comboModel.insertElementAt(row, otherIndex());
        }

        super.setSelectedItem(anObject);
    }

    /**
     * Overridden because an arrow key pressed while the drop-down is closed works out a row number
     * from the current selection and passes it here, whatever the drop-down list would have
     * allowed.
     *
     * @invariant the selection never moves onto the {@code (none)} row while that row is barred
     *            by {@link #setEmptyChoiceBarred}
     */
    @Override
    public void setSelectedIndex(int index) {
        if (isBarred(index)) {
            return;
        }

        super.setSelectedIndex(index);
    }

    /**
     * A barred row stays in the list and stays at its position, painted disabled. Only the
     * user's routes are refused — a write through {@link #value()} still selects it, so a
     * caller may write a value the user may not choose. That is what lets a caller populate this
     * combo without knowing what is barred.
     *
     * <p>Barring refuses a new selection and never changes the current one. A combo already
     * showing {@code (none)} keeps showing it, and its value stays {@code ""}. A caller that
     * needs the value legal must write a legal one.
     */
    void setEmptyChoiceBarred(boolean barred) {
        emptyChoiceBarred = barred;
    }

    private boolean isBarred(int index) {
        return emptyChoiceBarred && index == EMPTY_INDEX;
    }

    /** The {@code (none)} and {@code Other…} labels count. */
    boolean showsText(String text) {
        for (var index = 0; index < comboModel.getSize(); index++) {
            if (text.equals(comboModel.getElementAt(index).toString())) {
                return true;
            }
        }

        return false;
    }

    private String selectedText() {
        if (getItemAt(getSelectedIndex()) instanceof Value row) {
            return row.text();
        }

        throw new IllegalStateException("The combo box has no selected value");
    }

    private int otherIndex() {
        return comboModel.getSize() - 1;
    }

    /**
     * Every route by which the user picks a row from the open drop-down sets this list's
     * selection first, so refusing the barred row here refuses all of them.
     */
    private final class BarredSelectionModel extends DefaultListSelectionModel {

        @Override
        public void setSelectionInterval(int index0, int index1) {
            if (isBarred(index1)) {
                return;
            }

            super.setSelectionInterval(index0, index1);
        }
    }

    /**
     * Shows the barred row as disabled in the open popup, and never in the closed combo, for which
     * Swing passes an index of -1.
     */
    private final class BarredRowRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(
            JList<?> list,
            Object row,
            int index,
            boolean isSelected,
            boolean cellHasFocus
        ) {
            var barred = isBarred(index);

            var label = super.getListCellRendererComponent(
                list,
                row,
                index,
                isSelected && !barred,
                cellHasFocus
            );

            // Only ever turn a row off. The superclass takes the enabled state from the list
            // on every call, so turning one on here would light a row up in a disabled combo.
            if (barred) {
                label.setEnabled(false);
            }

            return label;
        }
    }
}
