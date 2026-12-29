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

import songscribe.Strings;
import songscribe.checks.TestName;
import songscribe.dom.SongMetadata;
import songscribe.font.DocumentFonts;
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
    public static final String ANNOTATION_FONT_CHOOSE_BUTTON = "annotation-font-choose-button";
    public static final String ANNOTATION_FONT_RESET_BUTTON = "annotation-font-reset-button";

    /** A part of the song that the dialog can be opened at. */
    public enum Section {
        TITLE,
        SUBTITLE,
        ATTRIBUTION,
    }

    private final SongSettingsFontTab fontTab;
    private final SongSettingsTitleTab titleTab;
    private final SongSettingsAttributionTab attributionTab;

    private DocumentFonts shownFonts = DocumentFonts.defaultFonts();

    public SongSettingsDialog(
        MainFrame mainFrame, MessageCenter messageCenter, DialogOps<SongSettingsInput, SongSettings> ops
    ) {
        super(mainFrame, Strings.DIALOG_SONG_SETTINGS_TITLE.get(), ops);
        fontTab = new SongSettingsFontTab(this, messageCenter);
        titleTab = new SongSettingsTitleTab(this, messageCenter);
        attributionTab = new SongSettingsAttributionTab(this, messageCenter);

        var tabbedContent = createTabbedContent(titleTab, attributionTab, fontTab);

        contentPanel.add(BorderLayout.CENTER, tabbedContent);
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
        shownFonts = values.settings().fonts();
        titleTab.populate(values);
        attributionTab.populate(values);
        fontTab.populate(values);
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
        return fontTab.withChosenFonts(attributionTab.withChosenFonts(titleTab.withChosenFonts(shownFonts)));
    }
}
