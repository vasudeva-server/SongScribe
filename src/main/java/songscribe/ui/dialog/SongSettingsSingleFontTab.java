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
import javax.swing.JComponent;

import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;
import songscribe.dom.Ss;
import songscribe.font.DocumentFont;
import songscribe.message.MessageCenter;

/** A tab that edits the font of one role, above a preview of it. */
abstract class SongSettingsSingleFontTab extends BaseDialog.Tab implements FontRowsTab {

    record Spec(String title, FontSettingRow.Spec fontRow) {}

    /**
     * A preview, and where it stands on the line of the song.
     *
     * @param shown what the preview shows, as {@link SongSettingsPreviewSection} takes it
     */
    record PlacedPreview(
        JComponent component, ObservableValue<?> shown, SongSettingsPreviewRow.Placement placement
    ) {}

    private final FontSettingRow fontRow;
    private final ValueProperty<Ss> lineWidthSs = new ValueProperty<>(new Ss(0));

    SongSettingsSingleFontTab(SongSettingsDialog dialog, MessageCenter messageCenter, Spec spec) {
        dialog.super(spec.title());
        fontRow = new FontSettingRow(getMainFrame(), messageCenter, bindings(), spec.fontRow());
    }

    /** Called once, after the constructor of the subclass. */
    abstract PlacedPreview preview();

    /**
     * The rows above the preview, in the section of the preview. Called once, after the constructor of
     * the subclass.
     */
    List<JComponent> rowsAbovePreview() {
        return List.of();
    }

    /** Fills the controls of {@link #rowsAbovePreview}, each time that the dialog is filled. */
    @SuppressWarnings("NoopMethodInAbstractClass")
    void populateRowsAbovePreview(SongSettingsInput input) {}

    final ObservableValue<DocumentFont> font() {
        return fontRow.font();
    }

    final ObservableValue<Ss> lineWidthSs() {
        return lineWidthSs;
    }

    @Override
    public final FontSettingRows fontRows() {
        return FontSettingRows.of(fontRow);
    }

    @Override
    protected final void initContents() {
        add(fontRow);
        addSectionGap();

        var preview = preview();
        var previewRow = new FixedWidthPreviewRow(preview.component(), preview.placement());
        bindings().bind(previewRow::setLineWidth, lineWidthSs);
        addYielding(new SongSettingsPreviewSection(this, rowsAbovePreview(), previewRow, preview.shown()));
    }

    final void populate(SongSettingsInput input) {
        lineWidthSs.set(input.lineWidthSs());
        populateRowsAbovePreview(input);
    }
}
