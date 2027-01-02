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

import java.util.List;
import java.util.Vector;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;

import songscribe.Strings;
import songscribe.binding.ObservableValue;
import songscribe.font.FontKey;
import songscribe.layout.TextBlockKind;
import songscribe.message.MessageCenter;
import songscribe.ui.binding.Controls;
import songscribe.ui.component.score.MeasuredTextPreview;

/**
 * The Footnotes tab: the font of the footnotes, above a preview of the footnotes of the song or of a
 * sample.
 */
final class SongSettingsFootnotesTab extends SongSettingsSingleFontTab {

    /** A text that the preview can show. */
    private record Source(Strings.PlainKey label, String text) {

        /** The combo box shows this. */
        @Override
        public String toString() {
            return label.get();
        }
    }

    private static final List<Source> SAMPLES = List.of(
        new Source(
            Strings.DIALOG_SONG_SETTINGS_FOOTNOTES_SOURCE_SHORT,
            Strings.DIALOG_SONG_SETTINGS_PREVIEW_FOOTNOTES_SHORT.get()),
        new Source(
            Strings.DIALOG_SONG_SETTINGS_FOOTNOTES_SOURCE_MEDIUM,
            Strings.DIALOG_SONG_SETTINGS_PREVIEW_FOOTNOTES_MEDIUM.get()),
        new Source(
            Strings.DIALOG_SONG_SETTINGS_FOOTNOTES_SOURCE_LONG,
            Strings.DIALOG_SONG_SETTINGS_PREVIEW_FOOTNOTES_LONG.get()));

    private final LabeledField sourceRow;
    private final JComboBox<Source> sourceCombo = new JComboBox<>(new Vector<>(SAMPLES));
    private final ObservableValue<Source> source = Controls.selectedItem(sourceCombo);
    private final MeasuredTextPreview preview;

    SongSettingsFootnotesTab(SongSettingsDialog dialog, MessageCenter messageCenter) {
        super(dialog, messageCenter, new Spec(
            Strings.DIALOG_SONG_SETTINGS_TAB_FOOTNOTES.get(),
            new FontSettingRow.Spec(
                new JLabel(Strings.DIALOG_SONG_SETTINGS_FONT.get()),
                FontKey.FOOTNOTE,
                new FontSettingRow.Names(
                    SongSettingsDialog.FOOTNOTES_FONT_LABEL,
                    SongSettingsDialog.FOOTNOTES_FONT_CHOOSE_BUTTON,
                    SongSettingsDialog.FOOTNOTES_FONT_RESET_BUTTON
                )
            )
        ));
        sourceCombo.setName(SongSettingsDialog.FOOTNOTES_SOURCE_COMBO);
        sourceRow = LabeledField.beside(Strings.DIALOG_SONG_SETTINGS_PREVIEW_SOURCE.get(), sourceCombo);

        preview = MeasuredTextPreview.following(bindings(), () -> TextBlockKind.footnotes(
            source.get().text(), font().get().resolve(), lineWidthSs().get()));
        preview.setName(SongSettingsDialog.FOOTNOTES_PREVIEW);
    }

    @Override
    PlacedPreview preview() {
        return new PlacedPreview(preview, preview.text(), SongSettingsPreviewRow.Placement.LEFT);
    }

    @Override
    List<JComponent> rowsAbovePreview() {
        return List.of(sourceRow);
    }

    @Override
    void populateRowsAbovePreview(SongSettingsInput input) {
        var sources = new Vector<Source>();
        var footnotes = input.footnotes();

        if (!footnotes.isEmpty()) {
            sources.add(new Source(Strings.DIALOG_SONG_SETTINGS_FOOTNOTES_SOURCE_CURRENT, footnotes));
        }

        sources.addAll(SAMPLES);
        sourceCombo.setModel(new DefaultComboBoxModel<>(sources));
    }
}
