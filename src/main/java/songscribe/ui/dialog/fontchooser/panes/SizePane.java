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
import javax.swing.plaf.UIResource;

import songscribe.Strings;
import songscribe.binding.ObservableValue;
import songscribe.font.FontSize;
import songscribe.font.FontSizeRange;
import songscribe.ui.FlatLafKey;
import songscribe.ui.component.NumericRange;
import songscribe.ui.component.NumericSpinner;
import songscribe.ui.dialog.FontDialog;
import songscribe.ui.dialog.LabeledField;

public class SizePane extends JPanel implements LabeledField.Composite {

    private static final int SIZE_COLUMN_WIDTH = 80;
    private static final int SIZE_COLUMN_MIN_WIDTH = 70;
    private static final int SIZE_LIST_HEIGHT = 100;

    private final JList<Integer> sizeList = new JList<>();

    private final NumericSpinner sizeSpinner;

    private final DefaultListModel<Integer> sizeListModel =
        new DefaultListModel<>();

    public SizePane(FontSizeRange range) {
        var bounds = new NumericRange.Bounds(range.least().points(), range.greatest().points());
        sizeSpinner = new NumericSpinner(bounds, bounds.min());
        setLayout(new GridBagLayout());
        range.offeredSizes().forEach(size -> sizeListModel.addElement(size.points()));
        initSizeList();
        initSizeSpinner();
        addSizeSpinner();
        addSizeScrollPane();
        selectListedSize();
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

        var spokenName = Strings.LABEL_FONT_SIZE.get();
        sizeSpinner.getAccessibleContext().setAccessibleName(spokenName);

        // The text field takes the focus, and a screen reader speaks the name of what has the focus.
        editorTextField(sizeSpinner).getAccessibleContext().setAccessibleName(spokenName);

        sizeSpinner.addChangeListener(_ -> selectListedSize());
    }

    private void selectListedSize() {
        var points = (Integer) sizeSpinner.getValue();

        if (sizeListModel.contains(points)) {
            sizeList.setSelectedValue(points, true);
        } else {
            sizeList.clearSelection();
        }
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
            if (!event.getValueIsAdjusting() && !sizeList.isSelectionEmpty()) {
                sizeSpinner.setValue(sizeList.getSelectedValue());
            }
        });

        var renderer = (DefaultListCellRenderer) sizeList.getCellRenderer();
        renderer.setHorizontalAlignment(SwingConstants.RIGHT);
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

    /** Notifies when the selected size commits, not while the user types one. */
    public ObservableValue<Integer> committedSize() {
        return sizeSpinner.committedValue();
    }

    public void setSelectedSize(FontSize size) {
        sizeSpinner.setValue(size.points());
    }

    public FontSize getSelectedSize() {
        return new FontSize((Integer) sizeSpinner.getValue());
    }
}
