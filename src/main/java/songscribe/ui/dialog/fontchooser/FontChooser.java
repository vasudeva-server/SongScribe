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
package songscribe.ui.dialog.fontchooser;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.event.ListSelectionListener;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.font.DocumentFont;
import songscribe.font.FontKey;
import songscribe.font.FontSize;
import songscribe.message.MessageCenter;
import songscribe.ui.FlatLafKey;
import songscribe.ui.dialog.LabeledField;
import songscribe.ui.dialog.fontchooser.listeners.FamilyListSelectionListener;
import songscribe.ui.dialog.fontchooser.listeners.StyleListSelectionListener;
import songscribe.ui.dialog.fontchooser.model.DefaultFontSelectionModel;
import songscribe.ui.dialog.fontchooser.model.FontSelectionModel;
import songscribe.ui.dialog.fontchooser.panes.FamilyPane;
import songscribe.ui.dialog.fontchooser.panes.PreviewPane;
import songscribe.ui.dialog.fontchooser.panes.SizePane;
import songscribe.ui.dialog.fontchooser.panes.StyleEntry;
import songscribe.ui.dialog.fontchooser.panes.StylePane;

/**
 * @author Christos Bohoris
 * @author Aparaajita Fishman
 */
public class FontChooser extends JPanel implements FontContainer {

    private final FontSelectionModel selectionModel;

    private final FamilyPane familyPane;

    private final PreviewPane previewPane;

    private final StylePane stylePane = new StylePane();

    private final SizePane sizePane;

    private final ListSelectionListener familyPaneListener =
        new FamilyListSelectionListener(this);

    private final ListSelectionListener stylePaneListener =
        new StyleListSelectionListener(this);

    public FontChooser(MessageCenter messageCenter, Bindings bindings, FontKey fontKey) {
        familyPane = new FamilyPane(messageCenter, bindings);
        previewPane = new PreviewPane(messageCenter);
        sizePane = new SizePane(fontKey.sizes());
        selectionModel = new DefaultFontSelectionModel(fontKey.builtInFont());
        selectionModel.addChangeListener(stylePane);
        addComponents();
        initPanes();
        bindings.onNotify(sizePane.committedSize(), this::applySelectedSize);
    }

    @Override
    public DocumentFont getSelectedFont() {
        return selectionModel.getSelectedFont();
    }

    @Override
    public void setSelectedFont(DocumentFont font) {
        familyPane.removeListSelectionListener(familyPaneListener);
        stylePane.removeListSelectionListener(stylePaneListener);

        selectionModel.setSelectedFont(font);

        initPanes();
    }

    private void applySelectedSize() {
        var font = selectionModel.getSelectedFont();
        var size = sizePane.getSelectedSize();

        // initPanes writes the model's own size to the spinner, and must not run again from there.
        if (!size.equals(font.size())) {
            setSelectedFont(new DocumentFont(font.psName(), size));
        }
    }

    private void initPanes() {
        var font = selectionModel.getSelectedFont();
        var family = selectionModel.getSelectedFontFamily();

        familyPane.setSelectedFamily(family);
        familyPane.addListSelectionListener(familyPaneListener);

        stylePane.loadFamily(family);
        stylePane.setSelectedStyle(font.resolve());
        stylePane.addListSelectionListener(stylePaneListener);

        sizePane.setSelectedSize(font.size());
        previewPane.setPreviewFont(font);
    }

    private void addComponents() {
        var gap = FlatLafKey.DIALOG_FONT_CHOOSER_GAP.get();

        setLayout(new GridBagLayout());
        var gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;
        gbc.insets = new Insets(0, 0, gap, 0);

        var familyColumn = createColumn();
        familyColumn.add(LabeledField.stackedComposite(Strings.LABEL_FONT_FAMILY.get(), familyPane));
        gbc.weightx = 1.0;
        add(familyColumn, gbc);

        var styleColumn = createColumn();
        styleColumn.add(LabeledField.stackedComposite(Strings.LABEL_FONT_STYLE.get(), stylePane));
        gbc.weightx = 0;
        gbc.insets = new Insets(0, gap, gap, 0);
        add(styleColumn, gbc);

        var sizeColumn = createColumn();
        sizeColumn.add(LabeledField.stackedComposite(Strings.LABEL_FONT_SIZE.get(), sizePane));
        add(sizeColumn, gbc);

        gbc.gridy = 1;
        gbc.gridwidth = 3;
        gbc.weightx = 1.0;
        gbc.weighty = 0;
        gbc.insets = new Insets(0, 0, 0, 0);
        var previewColumn = createColumn();
        previewColumn.add(LabeledField.stackedComposite(Strings.LABEL_FONT_PREVIEW.get(), previewPane));
        add(previewColumn, gbc);
    }

    private static JPanel createColumn() {
        var panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    @Override
    public StyleEntry getSelectedStyle() {
        return stylePane.getSelectedStyle();
    }

    @Override
    public FontSize getSelectedSize() {
        return sizePane.getSelectedSize();
    }

    @Override
    public String getSelectedFamily() {
        return familyPane.getSelectedFamily();
    }
}
