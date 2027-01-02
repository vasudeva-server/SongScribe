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
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import songscribe.Strings;
import songscribe.ui.FlatLafKey;

/** The Reset tab: a button that gives all text of the song its built-in font. */
final class SongSettingsResetTab extends BaseDialog.Tab {

    /** Not empty, because an empty label has no height, and the button would then move when the result shows. */
    private static final String NO_RESULT = " ";

    private final JButton resetButton= new JButton(Strings.DIALOG_SONG_SETTINGS_RESET_ALL.get());
    private final JLabel result = new JLabel(NO_RESULT);

    SongSettingsResetTab(SongSettingsDialog dialog, Runnable resetFonts) {
        dialog.super(Strings.DIALOG_SONG_SETTINGS_TAB_RESET.get());
        resetButton.setName(SongSettingsDialog.RESET_ALL_BUTTON);
        resetButton.addActionListener(_ -> {
            resetFonts.run();
            result.setText(Strings.DIALOG_SONG_SETTINGS_RESET_DONE.get());
        });
        result.setName(SongSettingsDialog.RESET_ALL_RESULT_LABEL);
    }

    @Override
    protected void initContents() {
        var question = new JLabel(Strings.DIALOG_SONG_SETTINGS_RESET_ALL_QUESTION.get());

        for (var component : List.of(question, resetButton, result)) {
            component.setAlignmentX(Component.CENTER_ALIGNMENT);
        }

        var gap = FlatLafKey.DIALOG_SONG_SETTINGS_RESET_GAP.get();
        var column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        // The height of the result and its gap, so that the question and the button alone are in the center.
        column.add(Box.createVerticalStrut(gap + result.getPreferredSize().height));
        column.add(question);
        column.add(Box.createVerticalStrut(gap));
        column.add(resetButton);
        column.add(Box.createVerticalStrut(gap));
        column.add(result);
        addCentered(column);
    }

    @Override
    protected void tabWillHide() {
        result.setText(NO_RESULT);
    }
}
