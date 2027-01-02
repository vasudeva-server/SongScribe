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

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.font.DocumentFont;
import songscribe.font.FontSize;
import songscribe.message.MessageCenter;
import songscribe.ui.FlatLafKey;
import songscribe.ui.dialog.LabeledField;
import songscribe.ui.dialog.fontchooser.listeners.FamilyListSelectionListener;
import songscribe.ui.dialog.fontchooser.listeners.StyleListSelectionListener;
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

    private final FamilyPane familyPane;

    private final PreviewPane previewPane;

    private final StylePane stylePane = new StylePane();

    private final SizePane sizePane;

    private DocumentFont selectedFont;

    /**
     * @param font the font to show; the user can choose a size in the range of its role
     */
    public FontChooser(MessageCenter messageCenter, Bindings bindings, DocumentFont font) {
        familyPane = new FamilyPane(messageCenter, bindings);
        previewPane = new PreviewPane(messageCenter);
        sizePane = new SizePane(font.role().sizes());
        selectedFont = font;
        addComponents();
        initPanes();
        familyPane.addListSelectionListener(new FamilyListSelectionListener(this));
        stylePane.addListSelectionListener(new StyleListSelectionListener(this));
        bindings.onNotify(sizePane.committedSize(), this::applySelectedSize);
    }

    @Override
    public DocumentFont getSelectedFont() {
        return selectedFont;
    }

    @Override
    public void setSelectedFont(DocumentFont font) {
        // Before initPanes changes a list: the listener of a list does nothing when the selection names
        // the current font, so a change that comes from here does not choose a font again.
        selectedFont = font;

        initPanes();
    }

    private void applySelectedSize() {
        var size = sizePane.getSelectedSize();

        // initPanes writes the size of the current font to the spinner, and must not run again from there.
        if (!size.equals(selectedFont.size())) {
            setSelectedFont(selectedFont.withSize(size));
        }
    }

    private void initPanes() {
        var face = selectedFont.resolve();
        var family = face.getFamily();

        familyPane.setSelectedFamily(family);

        stylePane.loadFamily(family);
        stylePane.setSelectedStyle(face);

        sizePane.setSelectedSize(selectedFont.size());
        previewPane.setPreviewFont(selectedFont);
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
