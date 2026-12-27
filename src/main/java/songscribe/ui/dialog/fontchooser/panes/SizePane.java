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

package songscribe.ui.dialog.fontchooser.panes;

import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JFormattedTextField;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.event.ListSelectionListener;
import javax.swing.plaf.UIResource;

import songscribe.Strings;
import songscribe.font.FontSize;
import songscribe.ui.FlatLafKey;
import songscribe.ui.component.NumericRange;
import songscribe.ui.component.NumericSpinner;
import songscribe.ui.dialog.FontDialog;
import songscribe.ui.dialog.LabeledField;

public class SizePane extends JPanel implements LabeledField.Composite {

    private static final int DEFAULT_FONT_SIZE = 12;
    private static final NumericRange.Bounds FONT_SIZE_BOUNDS =
        new NumericRange.Bounds(FontSize.MIN, FontSize.MAX);
    private static final int LAST_SIZE_AT_STEP_ONE = 14;
    private static final int SIZE_COLUMN_WIDTH = 80;
    private static final int SIZE_COLUMN_MIN_WIDTH = 70;
    private static final int SIZE_LIST_HEIGHT = 100;

    private final JList<Integer> sizeList = new JList<>();

    private final JSpinner sizeSpinner = new NumericSpinner(FONT_SIZE_BOUNDS, DEFAULT_FONT_SIZE);

    private final DefaultListModel<Integer> sizeListModel =
        new DefaultListModel<>();

    public SizePane() {
        setLayout(new GridBagLayout());
        initSizeListModel();
        initSizeList();
        initSizeSpinner();
        addSizeSpinner();
        addSizeScrollPane();
    }

    @Override
    public JComponent labeledControl() {
        return sizeList;
    }

    private void addSizeScrollPane() {
        var sizeScrollPane = new JScrollPane();
        sizeScrollPane.setMinimumSize(new Dimension(SIZE_COLUMN_MIN_WIDTH, SIZE_LIST_HEIGHT));
        sizeScrollPane.setPreferredSize(new Dimension(SIZE_COLUMN_WIDTH, SIZE_LIST_HEIGHT));
        sizeScrollPane.setViewportView(sizeList);
        var gridBagConstraints = new GridBagConstraints();
        gridBagConstraints.gridy = 1;
        gridBagConstraints.fill = GridBagConstraints.VERTICAL;
        gridBagConstraints.anchor = GridBagConstraints.LINE_START;
        gridBagConstraints.weighty = 1.0;
        add(sizeScrollPane, gridBagConstraints);
    }

    private void addSizeSpinner() {
        var gridBagConstraints = new GridBagConstraints();
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = GridBagConstraints.VERTICAL;
        gridBagConstraints.anchor = GridBagConstraints.LINE_START;
        gridBagConstraints.insets =
            new Insets(0, 0, FlatLafKey.DIALOG_FONT_CHOOSER_SIZE_SPINNER_GAP.get(), 0);
        add(sizeSpinner, gridBagConstraints);
    }

    private void initSizeSpinner() {
        var spinnerHeight = (int) sizeSpinner.getPreferredSize().getHeight();
        sizeSpinner.setPreferredSize(new Dimension(SIZE_COLUMN_WIDTH, spinnerHeight));
        sizeSpinner.setName(FontDialog.SIZE_SPINNER);
        setupSpinnerEditor(sizeSpinner);

        var spokenName = Strings.get(Strings.LABEL_FONT_SIZE);
        sizeSpinner.getAccessibleContext().setAccessibleName(spokenName);

        // The text field takes the focus, and a screen reader speaks the name of what has the focus.
        editorTextField(sizeSpinner).getAccessibleContext().setAccessibleName(spokenName);

        sizeSpinner.addChangeListener(event -> {
            var value = (Integer) sizeSpinner.getValue();
            var model = (DefaultListModel<Integer>) sizeList.getModel();

            if (model.contains(value)) {
                sizeList.setSelectedValue(value, true);
            } else {
                sizeList.clearSelection();
            }
        });
    }

    private static void setupSpinnerEditor(JSpinner spinner) {
        var border = new JScrollPane().getBorder();

        if ((border != null) && !(border instanceof UIResource)) {
            editorTextField(spinner).setBorder(border);
        }
    }

    private static JFormattedTextField editorTextField(JSpinner spinner) {
        return ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
    }

    private void initSizeList() {
        sizeList.setName(FontDialog.SIZE_LIST);
        sizeList.setModel(sizeListModel);
        sizeList
            .getSelectionModel()
            .setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        sizeList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                var index =
                    ((DefaultListModel<Integer>) sizeList.getModel()).indexOf(
                            sizeList.getSelectedValue()
                        );

                if (index >= 0) {
                    sizeSpinner.setValue(sizeList.getSelectedValue());
                }
            }
        });

        var renderer = (DefaultListCellRenderer) sizeList.getCellRenderer();
        renderer.setHorizontalAlignment(SwingConstants.RIGHT);
    }

    private void initSizeListModel() {
        var size = FONT_SIZE_BOUNDS.min();
        var step = 1;
        var ceil = LAST_SIZE_AT_STEP_ONE;

        do {
            sizeListModel.addElement(size);

            if (size == ceil) {
                ceil += ceil;
                step += step;
            }

            size += step;
        } while (size <= FONT_SIZE_BOUNDS.max());
    }

    @Override
    public void updateUI() {
        super.updateUI();

        // updateUI() is invoked from the JPanel superclass constructor,
        // before our fields are initialized; skip on that first call.
        if (sizeSpinner != null) {
            setupSpinnerEditor(sizeSpinner);
        }
    }

    public void addListSelectionListener(ListSelectionListener listener) {
        sizeList.addListSelectionListener(listener);
    }

    public void removeListSelectionListener(ListSelectionListener listener) {
        sizeList.removeListSelectionListener(listener);
    }

    public void setSelectedSize(int size) {
        if (sizeListModel.contains(size)) {
            sizeList.setSelectedValue(size, true);
        }

        sizeSpinner.setValue(size);
    }

    public int getSelectedSize() {
        if (!sizeList.isSelectionEmpty()) {
            return sizeList.getSelectedValue();
        }

        return (Integer) sizeSpinner.getValue();
    }
}
