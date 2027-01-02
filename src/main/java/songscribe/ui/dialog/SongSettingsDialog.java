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

import java.awt.BorderLayout;
import java.util.List;
import java.util.stream.Stream;

import songscribe.Strings;
import songscribe.checks.TestName;
import songscribe.dom.SongMetadata;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * The Song Settings dialog: the title, the attribution and the fonts of a song.
 *
 * <p>Values that the user does not edit come back from {@link #gather} equal to what
 * {@link #populate} was given, because otherwise an OK that changes nothing would add an undo step.
 */
@TestName("song-settings")
public class SongSettingsDialog extends StandardDialog<SongSettingsInput, SongSettings> {

    public static final String TITLE_FIELD = "title-field";
    public static final String NUMBER_FIELD = "number-field";
    public static final String SUBTITLE_FIELD = "subtitle-field";
    public static final String TITLE_PREVIEW = "title-preview";
    public static final String SUBTITLE_PREVIEW = "subtitle-preview";
    public static final String TITLE_FONT_LABEL = "title-font-label";
    public static final String TAKE_BUTTON = "take-button";
    public static final String SUBTITLE_FONT_LABEL = "subtitle-font-label";
    public static final String ATTRIBUTION_FONT_LABEL = "attribution-font-label";
    public static final String SUB_ATTRIBUTION_FONT_LABEL = "sub-attribution-font-label";
    public static final String LYRICS_FONT_LABEL = "lyrics-font-label";
    public static final String ANNOTATION_FONT_LABEL = "annotation-font-label";
    public static final String COMPOSER_FIELD = "composer-field";
    public static final String LYRICIST_FIELD = "lyricist-field";
    public static final String DIFFERENT_DATE_CHECK = "different-date-check";
    public static final String PLACE_FIELD = "place-field";
    public static final String MUSIC_SOURCE_COMBO = "music-source-combo";
    public static final String MUSIC_YEAR_FIELD = "music-year-field";
    public static final String MUSIC_MONTH_COMBO = "music-month-combo";
    public static final String MUSIC_DAY_COMBO = "music-day-combo";
    public static final String WORDS_YEAR_FIELD = "words-year-field";
    public static final String WORDS_MONTH_COMBO = "words-month-combo";
    public static final String WORDS_DAY_COMBO = "words-day-combo";
    public static final String ATTRIBUTION_PREVIEW = "attribution-preview";
    public static final String TITLE_FONT_CHOOSE_BUTTON = "title-font-choose-button";
    public static final String TITLE_FONT_RESET_BUTTON = "title-font-reset-button";
    public static final String SUBTITLE_FONT_CHOOSE_BUTTON = "subtitle-font-choose-button";
    public static final String SUBTITLE_FONT_RESET_BUTTON = "subtitle-font-reset-button";
    public static final String ATTRIBUTION_FONT_CHOOSE_BUTTON = "attribution-font-choose-button";
    public static final String ATTRIBUTION_FONT_RESET_BUTTON = "attribution-font-reset-button";
    public static final String SUB_ATTRIBUTION_FONT_CHOOSE_BUTTON = "sub-attribution-font-choose-button";
    public static final String SUB_ATTRIBUTION_FONT_RESET_BUTTON = "sub-attribution-font-reset-button";
    public static final String LYRICS_FONT_CHOOSE_BUTTON = "lyrics-font-choose-button";
    public static final String LYRICS_FONT_RESET_BUTTON = "lyrics-font-reset-button";
    public static final String BLOCK_TEXT_FONT_LABEL = "block-text-font-label";
    public static final String BLOCK_TEXT_FONT_CHOOSE_BUTTON = "block-text-font-choose-button";
    public static final String BLOCK_TEXT_FONT_RESET_BUTTON = "block-text-font-reset-button";
    public static final String ANNOTATION_FONT_CHOOSE_BUTTON = "annotation-font-choose-button";
    public static final String ANNOTATION_FONT_RESET_BUTTON = "annotation-font-reset-button";
    public static final String FOOTNOTES_FONT_LABEL = "footnotes-font-label";
    public static final String FOOTNOTES_FONT_CHOOSE_BUTTON = "footnotes-font-choose-button";
    public static final String FOOTNOTES_FONT_RESET_BUTTON = "footnotes-font-reset-button";
    public static final String PAGE_NUMBER_FONT_LABEL = "page-number-font-label";
    public static final String PAGE_NUMBER_FONT_CHOOSE_BUTTON = "page-number-font-choose-button";
    public static final String PAGE_NUMBER_FONT_RESET_BUTTON = "page-number-font-reset-button";
    public static final String LYRICS_PREVIEW = "lyrics-preview";
    public static final String BLOCK_TEXT_PREVIEW = "block-text-preview";
    public static final String ANNOTATION_PREVIEW = "annotation-preview";
    public static final String FOOTNOTES_PREVIEW = "footnotes-preview";
    public static final String FOOTER_PREVIEW = "footer-preview";
    public static final String RESET_ALL_BUTTON = "reset-all-button";
    public static final String RESET_ALL_RESULT_LABEL = "reset-all-result-label";

    /** A part of the song that the dialog can be opened at. */
    public enum Section {
        TITLE,
        SUBTITLE,
        ATTRIBUTION,
    }

    private final SongSettingsTitleTab titleTab;
    private final SongSettingsAttributionTab attributionTab;
    private final List<SongSettingsFontTab> fontTabs;
    private final FontSettingRows fontRows;

    private DocumentFonts shownFonts = DocumentFonts.defaultFonts();

    public SongSettingsDialog(
        MainFrame mainFrame, MessageCenter messageCenter, DialogOps<SongSettingsInput, SongSettings> ops
    ) {
        super(mainFrame, Strings.DIALOG_SONG_SETTINGS_TITLE.get(), ops);
        titleTab = new SongSettingsTitleTab(this, messageCenter);
        attributionTab = new SongSettingsAttributionTab(this, messageCenter);

        var lyricsTab = new SongSettingsTextFontTab(
            this,
            messageCenter,
            new SongSettingsFontTab.Spec(
                Strings.DIALOG_SONG_SETTINGS_TAB_LYRICS.get(),
                FontSettingRow.Spec.captionedFont(
                    FontKey.LYRICS,
                    new FontSettingRow.Names(
                        LYRICS_FONT_LABEL, LYRICS_FONT_CHOOSE_BUTTON, LYRICS_FONT_RESET_BUTTON)
                )
            ),
            new SongSettingsTextFontTab.Sample(
                LYRICS_PREVIEW, Strings.DIALOG_SONG_SETTINGS_PREVIEW_LYRICS.get())
        );
        var blockTextTab = new SongSettingsTextFontTab(
            this,
            messageCenter,
            new SongSettingsFontTab.Spec(
                Strings.DIALOG_SONG_SETTINGS_TAB_BLOCK_TEXT.get(),
                FontSettingRow.Spec.captionedFont(
                    FontKey.BLOCK_TEXT,
                    new FontSettingRow.Names(
                        BLOCK_TEXT_FONT_LABEL, BLOCK_TEXT_FONT_CHOOSE_BUTTON, BLOCK_TEXT_FONT_RESET_BUTTON)
                )
            ),
            new SongSettingsTextFontTab.Sample(
                BLOCK_TEXT_PREVIEW, Strings.DIALOG_SONG_SETTINGS_PREVIEW_BLOCK_TEXT.get())
        );
        var annotationTab = new SongSettingsTextFontTab(
            this,
            messageCenter,
            new SongSettingsFontTab.Spec(
                Strings.DIALOG_SONG_SETTINGS_TAB_ANNOTATION.get(),
                FontSettingRow.Spec.captionedFont(
                    FontKey.ANNOTATION,
                    new FontSettingRow.Names(
                        ANNOTATION_FONT_LABEL, ANNOTATION_FONT_CHOOSE_BUTTON, ANNOTATION_FONT_RESET_BUTTON)
                )
            ),
            new SongSettingsTextFontTab.Sample(
                ANNOTATION_PREVIEW, Strings.DIALOG_SONG_SETTINGS_PREVIEW_ANNOTATION.get())
        );
        var footnotesTab = new SongSettingsTextFontTab(
            this,
            messageCenter,
            new SongSettingsFontTab.Spec(
                Strings.DIALOG_SONG_SETTINGS_TAB_FOOTNOTES.get(),
                FontSettingRow.Spec.captionedFont(
                    FontKey.FOOTNOTE,
                    new FontSettingRow.Names(
                        FOOTNOTES_FONT_LABEL, FOOTNOTES_FONT_CHOOSE_BUTTON, FOOTNOTES_FONT_RESET_BUTTON)
                )
            ),
            new SongSettingsTextFontTab.Sample(
                FOOTNOTES_PREVIEW, Strings.DIALOG_SONG_SETTINGS_PREVIEW_FOOTNOTES.get())
        );
        var pageNumberTab = new SongSettingsPageNumberTab(this, messageCenter);

        fontTabs = List.of(annotationTab, lyricsTab, blockTextTab, footnotesTab, pageNumberTab);
        fontRows = FontSettingRows.joining(
            Stream.concat(Stream.<FontSettingsTab>of(titleTab, attributionTab), fontTabs.stream())
                .map(FontSettingsTab::fontRows)
                .toList());

        contentPanel.add(BorderLayout.CENTER, createTabbedContent(
            titleTab, attributionTab, annotationTab, lyricsTab, blockTextTab, footnotesTab, pageNumberTab,
            new SongSettingsResetTab(this, () -> showFonts(DocumentFonts.defaultFonts()))));

        // After the tabs, because each binds its preview to its font as it is constructed, and the
        // dialog must find the new height of the preview when it packs itself again.
        fontRows.onChange(bindings(), this::repackToContent);
    }

    public void show(Section section) {
        switch (section) {
            case TITLE -> showTab(titleTab, titleTab.getTitleField());
            case SUBTITLE -> showTab(titleTab, titleTab.getSubtitleField());

            // The tab has no single obvious field to land on, so the platform's
            // default first-focusable control is left in charge.
            case ATTRIBUTION -> showTab(attributionTab, null);
        }
    }

    @Override
    protected void populate(SongSettingsInput values) {
        titleTab.populate(values);
        attributionTab.populate(values);
        fontTabs.forEach(tab -> tab.populate(values));
        showFonts(values.settings().fonts());
    }

    private void showFonts(DocumentFonts fonts) {
        shownFonts = fonts;
        fontRows.show(fonts);
    }

    @Override
    protected SongSettings gather() {
        return new SongSettings(gatherMetadata(), gatherFonts());
    }

    private SongMetadata gatherMetadata() {
        return new SongMetadata(
            titleTab.getSongNumber(),
            titleTab.getSongTitle(),
            titleTab.getSongSubtitle(),
            attributionTab.getAttribution()
        );
    }

    private DocumentFonts gatherFonts() {
        return fontRows.applyTo(shownFonts);
    }
}
