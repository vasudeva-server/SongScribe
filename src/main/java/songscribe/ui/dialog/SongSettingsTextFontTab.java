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

import songscribe.font.DocumentFont;
import songscribe.layout.MeasuredText;
import songscribe.message.MessageCenter;
import songscribe.ui.component.score.MeasuredTextPreview;

/** A tab that edits the font of one role, above a sample text in that font. */
final class SongSettingsTextFontTab extends SongSettingsSingleFontTab {

    /** @param previewName the component name of the preview, unique within the dialog */
    record Sample(String previewName, String text) {

        private MeasuredText in(DocumentFont font) {
            return MeasuredText.of(text, font.resolve());
        }
    }

    private final MeasuredTextPreview preview;

    SongSettingsTextFontTab(SongSettingsDialog dialog, MessageCenter messageCenter, Spec spec, Sample sample) {
        super(dialog, messageCenter, spec);
        preview = new MeasuredTextPreview(sample.in(font().get()));
        preview.setName(sample.previewName());
        bindings().bind(preview::setText, font(), sample::in);
    }

    @Override
    PlacedPreview preview() {
        return new PlacedPreview(preview, SongSettingsPreviewRow.Placement.LEFT);
    }
}
