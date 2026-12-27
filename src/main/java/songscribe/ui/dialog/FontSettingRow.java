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
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.EnumSet;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import songscribe.Strings;
import songscribe.binding.Property;
import songscribe.font.DocumentFont;
import songscribe.font.FontDescription;
import songscribe.font.FontKey;
import songscribe.ui.FlatLafKey;
import songscribe.ui.UIUtils;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ThemeAwareMatteBorder;

/**
 * Factory for the reusable "font setting" row, which knows nothing about any particular tab or
 * document font. The row lays the description label out but never writes it: the tab derives the
 * label from the chosen font, and a second route would fire only when the font is chosen through
 * this row.
 */
final class FontSettingRow {

    private FontSettingRow() {
    }

    /**
     * @param fontKey the font this row sets, which is also the key Reset restores from
     * @param font holds the stated font. The row resolves it to seed the chooser. Choose writes
     *     the chosen font to it, and Reset writes the built-in default for {@code fontKey}. A font
     *     that neither button writes keeps its stated name, installed or not.
     * @param buttonNames the component names of the row's Choose and Reset buttons
     */
    record Spec(DescriptionLabel description, FontKey fontKey, Property<DocumentFont> font, ButtonNames buttonNames) {}

    /**
     * Each name is unique within its dialog.
     */
    record ButtonNames(String choose, String reset) {}

    /**
     * Its own type so that it cannot be passed where a row's caption belongs.
     */
    static final class DescriptionLabel extends JLabel {}

    static JPanel create(MainFrame mainFrame, Spec spec) {
        return create(mainFrame, new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_FONT)), spec);
    }

    static JPanel create(MainFrame mainFrame, JLabel rowLabel, Spec spec) {
        var fontDescription = spec.description();
        var fontKey = spec.fontKey();
        var font = spec.font();
        var gap = FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get();
        var row = new JPanel(new GridBagLayout());
        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        var constraints = new GridBagConstraints();
        constraints.gridy = 0;
        constraints.anchor = GridBagConstraints.WEST;

        rowLabel.setLabelFor(fontDescription);
        constraints.gridx = 0;
        constraints.weightx = 0;
        constraints.fill = GridBagConstraints.NONE;
        // Lead with the horizontal gap so the label indents to match the
        // FlowLayout-based rows in the other sections (which carry the gap
        // either as the layout's leading hgap or a leading empty border).
        constraints.insets = new Insets(0, gap, 0, gap);
        row.add(rowLabel, constraints);

        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        row.add(fontDescription, constraints);

        var buttonNames = spec.buttonNames();
        var chooseButton = new JButton(Strings.get(Strings.DIALOG_SONG_SETTINGS_CHOOSE));
        chooseButton.setName(buttonNames.choose());
        chooseButton.addActionListener(_ -> choose(mainFrame, font));
        var resetButton = new JButton(Strings.get(Strings.DIALOG_SONG_SETTINGS_RESET));
        resetButton.setName(buttonNames.reset());
        resetButton.addActionListener(_ -> font.set(fontKey.builtInFont()));

        var buttons = new JPanel();
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        buttons.add(chooseButton);
        buttons.add(Gap.LARGE.horizontal());
        buttons.add(resetButton);

        constraints.gridx = 2;
        constraints.weightx = 0;
        constraints.fill = GridBagConstraints.NONE;
        constraints.insets = new Insets(0, gap, 0, 0);
        row.add(buttons, constraints);

        UIUtils.flexWidthAtPreferredHeight(row);
        return row;
    }

    static DescriptionLabel createFontDescriptionLabel() {
        var label = new DescriptionLabel();
        label.setBorder(BorderFactory.createCompoundBorder(
            new ThemeAwareMatteBorder(
                EnumSet.allOf(ThemeAwareMatteBorder.Side.class),
                FlatLafKey.DIALOG_SONG_SETTINGS_FONT_LABEL_BORDER_COLOR
            ),
            UIUtils.spacingBorder(FlatLafKey.DIALOG_SONG_SETTINGS_FONT_LABEL_PADDING)
        ));
        return label;
    }

    static String describe(DocumentFont font) {
        return FontDescription.full(font.resolve());
    }

    private static void choose(MainFrame mainFrame, Property<DocumentFont> font) {
        var seed = font.get().resolve();
        var chosen = FontDialog.showDialog(mainFrame, seed);

        // The chooser hands back the seed when the user changes nothing, and the seed is a substitute
        // when the stated font is not installed; writing it would replace the stated name.
        if (!chosen.equals(seed)) {
            font.set(DocumentFont.of(chosen));
        }
    }
}
