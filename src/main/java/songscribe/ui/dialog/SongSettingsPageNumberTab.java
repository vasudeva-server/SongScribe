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

import songscribe.Strings;
import songscribe.binding.ObservableValue;
import songscribe.font.FontKey;
import songscribe.layout.PageFooter;
import songscribe.message.MessageCenter;
import songscribe.ui.component.score.FooterPreview;

/** The Page number tab: the font of the page number, above the whole footer row of a page. */
final class SongSettingsPageNumberTab extends SongSettingsSingleFontTab {

    private final ObservableValue<FooterPreview.Content> content;
    private final FooterPreview preview;

    SongSettingsPageNumberTab(SongSettingsDialog dialog, MessageCenter messageCenter) {
        super(dialog, messageCenter, new Spec(
            Strings.DIALOG_SONG_SETTINGS_TAB_PAGE_NUMBER.get(),
            FontSettingRow.Spec.captionedFont(
                FontKey.PAGE_NUMBER,
                new FontSettingRow.Names(
                    SongSettingsDialog.PAGE_NUMBER_FONT_LABEL,
                    SongSettingsDialog.PAGE_NUMBER_FONT_CHOOSE_BUTTON,
                    SongSettingsDialog.PAGE_NUMBER_FONT_RESET_BUTTON
                )
            )
        ));

        content = bindings().computed(() -> new FooterPreview.Content(
            PageFooter.withNumbersIn(font().get().resolve()), lineWidthSs().get()));
        preview = new FooterPreview(content.get());
        preview.setName(SongSettingsDialog.FOOTER_PREVIEW);
        bindings().bind(preview::setContent, content);
    }

    @Override
    PlacedPreview preview() {
        return new PlacedPreview(preview, content, SongSettingsPreviewRow.Placement.CENTERED);
    }
}
