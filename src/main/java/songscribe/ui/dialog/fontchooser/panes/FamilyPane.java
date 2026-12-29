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
import java.util.Locale;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.event.ListSelectionListener;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.icons.FlatSearchIcon;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.message.MessageCenter;
import songscribe.ui.binding.Controls;
import songscribe.ui.component.BaseTextField;
import songscribe.ui.dialog.FontDialog;
import songscribe.ui.dialog.LabeledField;
import songscribe.ui.dialog.fontchooser.model.FamilyListModel;

public class FamilyPane extends JPanel implements LabeledField.Composite {

    private final JList<String> familyList = new JList<>();

    private final FamilyListModel familyListModel = new FamilyListModel();

    public FamilyPane(MessageCenter messageCenter, Bindings bindings) {
        initializeList();
        setMinimumSize(new Dimension(80, 100));
        setPreferredSize(new Dimension(240, 160));

        setLayout(new GridBagLayout());
        addSearchField(messageCenter, bindings);
        addScrollPane();
    }

    @Override
    public JComponent labeledControl() {
        return familyList;
    }

    private void initializeList() {
        familyList.setName(FontDialog.FAMILY_LIST);
        familyList.setModel(familyListModel);
        familyList.setSelectionModel(new RequiredSelectionModel());
    }

    private void addSearchField(MessageCenter messageCenter, Bindings bindings) {
        var gridBagConstraints = new GridBagConstraints();
        gridBagConstraints.fill = GridBagConstraints.HORIZONTAL;
        gridBagConstraints.insets = new Insets(0, 0, 5, 0);
        gridBagConstraints.weightx = 1.0;

        var searchField = new BaseTextField(messageCenter);
        searchField.setName(FontDialog.SEARCH_FIELD);
        searchField.setMargin(new Insets(4, 4, 4, 4));
        var searchLabel = Strings.LABEL_FONT_SEARCH.get();
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, searchLabel);
        searchField.getAccessibleContext().setAccessibleName(searchLabel);
        searchField.putClientProperty(
            FlatClientProperties.TEXT_FIELD_LEADING_ICON,
            new FlatSearchIcon()
        );
        var typedText = Controls.typedText(searchField);
        bindings.onNotify(typedText, () -> selectFirstMatch(typedText.get()));
        add(searchField, gridBagConstraints);
    }

    private void selectFirstMatch(String searchText) {
        if (searchText.isEmpty()) {
            return;
        }

        var family = familyListModel.findFirst(searchText.toLowerCase(Locale.ENGLISH));

        if (family != null) {
            setSelectedFamily(family);
        }
    }

    private void addScrollPane() {
        var gridBagConstraints = new GridBagConstraints();
        gridBagConstraints.fill = GridBagConstraints.BOTH;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        add(new JScrollPane(familyList), gridBagConstraints);
    }

    public void setSelectedFamily(String family) {
        familyList.setSelectedValue(family, false);
        SwingUtilities.invokeLater(() -> {
            var index = familyList.getSelectedIndex();

            if (index >= 0) {
                familyList.ensureIndexIsVisible(index);
            }
        });
    }

    public void addListSelectionListener(ListSelectionListener listener) {
        familyList.addListSelectionListener(listener);
    }

    public void removeListSelectionListener(ListSelectionListener listener) {
        familyList.removeListSelectionListener(listener);
    }

    public String getSelectedFamily() {
        return familyList.getSelectedValue();
    }
}
