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
import songscribe.binding.Bindings;
import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontDescription;
import songscribe.font.FontKey;
import songscribe.ui.FlatLafKey;
import songscribe.ui.UIUtils;
import songscribe.ui.binding.Widgets;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ThemeAwareMatteBorder;

/**
 * The editor of the font of one role. A font that neither of its buttons writes keeps its stated
 * name, installed or not.
 */
final class FontSettingRow extends JPanel {

    /**
     * @param fontKey the role that the row edits
     */
    record Spec(JLabel caption, FontKey fontKey, Names names) {

        /** A row whose caption is the word for a font. */
        static Spec captionedFont(FontKey fontKey, Names names) {
            return new Spec(new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_FONT)), fontKey, names);
        }
    }

    /**
     * The component names of the row's description label and its two buttons, each unique within
     * its dialog.
     */
    record Names(String description, String choose, String reset) {}

    private final FontKey fontKey;
    private final ValueProperty<DocumentFont> font;

    FontSettingRow(MainFrame mainFrame, Bindings bindings, Spec spec) {
        super(new GridBagLayout());
        fontKey = spec.fontKey();
        font = new ValueProperty<>(fontKey.builtInFont());
        setAlignmentX(Component.LEFT_ALIGNMENT);

        var names = spec.names();
        var description = createDescriptionLabel();
        description.setName(names.description());
        bindings.bind(Widgets.labelText(description), font, FontSettingRow::describe);

        var gap = FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get();
        var constraints = new GridBagConstraints();
        constraints.gridy = 0;
        constraints.anchor = GridBagConstraints.WEST;

        var caption = spec.caption();
        caption.setLabelFor(description);
        constraints.gridx = 0;
        constraints.weightx = 0;
        constraints.fill = GridBagConstraints.NONE;
        // Lead with the horizontal gap so the label indents to match the
        // FlowLayout-based rows in the other sections (which carry the gap
        // either as the layout's leading hgap or a leading empty border).
        constraints.insets = new Insets(0, gap, 0, gap);
        add(caption, constraints);

        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        add(description, constraints);

        var chooseButton = new JButton(Strings.get(Strings.DIALOG_SONG_SETTINGS_CHOOSE));
        chooseButton.setName(names.choose());
        chooseButton.addActionListener(_ -> choose(mainFrame));
        var resetButton = new JButton(Strings.get(Strings.DIALOG_SONG_SETTINGS_RESET));
        resetButton.setName(names.reset());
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
        add(buttons, constraints);

        UIUtils.flexWidthAtPreferredHeight(this);
    }

    /** The stated font of the role. */
    ObservableValue<DocumentFont> font() {
        return font;
    }

    void show(DocumentFonts fonts) {
        font.set(fonts.get(fontKey));
    }

    /**
     * @return {@code fonts} with this row's font for its role
     */
    DocumentFonts applyTo(DocumentFonts fonts) {
        return fonts.withFont(fontKey, font.get());
    }

    private static JLabel createDescriptionLabel() {
        var label = new JLabel();
        label.setBorder(BorderFactory.createCompoundBorder(
            new ThemeAwareMatteBorder(
                EnumSet.allOf(ThemeAwareMatteBorder.Side.class),
                FlatLafKey.DIALOG_SONG_SETTINGS_FONT_LABEL_BORDER_COLOR
            ),
            UIUtils.spacingBorder(FlatLafKey.DIALOG_SONG_SETTINGS_FONT_LABEL_PADDING)
        ));
        return label;
    }

    private static String describe(DocumentFont font) {
        return FontDescription.full(font.resolve());
    }

    private void choose(MainFrame mainFrame) {
        var seed = font.get().resolve();
        var chosen = FontDialog.showDialog(mainFrame, seed);

        // The chooser hands back the seed when the user changes nothing, and the seed is a substitute
        // when the stated font is not installed; writing it would replace the stated name.
        if (!chosen.equals(seed)) {
            font.set(DocumentFont.of(chosen));
        }
    }
}
