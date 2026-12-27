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

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JLabel;

import songscribe.Strings;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.TextMeasurement;
import songscribe.ui.FlatLafKey;
import songscribe.ui.UIUtils;
import songscribe.ui.binding.Widgets;
import songscribe.util.GraphicUtils;

/**
 * The Fonts tab owns the fonts that have no dedicated contextual tab: lyrics and annotation.
 * The title, attribution and sub-attribution fonts belong to the Title and Attribution tabs.
 */
final class SongSettingsFontTab extends BaseDialog.Tab {

    private final FontSettingRow lyricsFontRow = new FontSettingRow(
        getMainFrame(),
        bindings(),
        FontSettingRow.Spec.captionedFont(
            FontKey.LYRICS,
            new FontSettingRow.Names(
                SongSettingsDialog.LYRICS_FONT_LABEL,
                SongSettingsDialog.LYRICS_FONT_CHOOSE_BUTTON,
                SongSettingsDialog.LYRICS_FONT_RESET_BUTTON
            )
        )
    );
    private final ScoreTextPreview lyricsFontPreview = new ScoreTextPreview(
        "I shall bind myself at Your Feet.",
        "With this hope I have come to You",
        "   With tear-filled eyes.",
        "I shall worship You within the tumult",
        "   Of this life.",
        "I shall satisfy You on the strength",
        "   Of my surrender."
    );

    private final FontSettingRow annotationFontRow = new FontSettingRow(
        getMainFrame(),
        bindings(),
        FontSettingRow.Spec.captionedFont(
            FontKey.ANNOTATION,
            new FontSettingRow.Names(
                SongSettingsDialog.ANNOTATION_FONT_LABEL,
                SongSettingsDialog.ANNOTATION_FONT_CHOOSE_BUTTON,
                SongSettingsDialog.ANNOTATION_FONT_RESET_BUTTON
            )
        )
    );
    private final ScoreTextPreview annotationFontPreview = new ScoreTextPreview(
        "D.C. al fine (a tempo)"
    );

    SongSettingsFontTab(SongSettingsDialog dialog) {
        dialog.super(
            Strings.get(Strings.DIALOG_SONG_SETTINGS_TAB_FONTS),
            FlatLafKey.DIALOG_SONG_SETTINGS_FONT_PADDING
        );

        var dialogBindings = bindings();
        dialogBindings.bind(Widgets.font(lyricsFontPreview), lyricsFontRow.font(), DocumentFont::resolve);
        dialogBindings.bind(Widgets.font(annotationFontPreview), annotationFontRow.font(), DocumentFont::resolve);
    }

    @Override
    protected void initContents() {
        var previewPadding = FlatLafKey.DIALOG_SONG_SETTINGS_FONT_PREVIEW_PADDING.get();

        var lyricsSection = new TitledSection(
            Strings.get(Strings.DIALOG_SONG_SETTINGS_SECTION_LYRICS_TRANSLATION)
        );
        lyricsSection.add(lyricsFontRow);
        lyricsSection.add(Gap.LARGE.vertical());
        lyricsSection.add(new SongSettingsPreviewPadding(lyricsFontPreview, previewPadding));
        UIUtils.flexWidthAtPreferredHeight(lyricsSection);
        add(lyricsSection);

        addSectionGap();

        var annotationSection = new TitledSection(
            Strings.get(Strings.DIALOG_SONG_SETTINGS_SECTION_ANNOTATION)
        );
        annotationSection.add(annotationFontRow);
        annotationSection.add(Gap.LARGE.vertical());
        annotationSection.add(new SongSettingsPreviewPadding(annotationFontPreview, previewPadding));
        UIUtils.flexWidthAtPreferredHeight(annotationSection);
        add(annotationSection);
    }

    /**
     * Not a {@link JLabel}: its UI re-imposes the platform text-antialiasing hint over the hints
     * of {@link GraphicUtils#setRenderingHints}, which looks unlike the score.
     */
    private static final class ScoreTextPreview extends JComponent {

        private final List<String> lines;

        private ScoreTextPreview(String... lines) {
            this.lines = List.of(lines);
            setBackground(FlatLafKey.SCORE_PAGE_SCREEN_BACKGROUND.get());
            setForeground(Color.BLACK);
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            var g2 = (Graphics2D) g;

            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());

            GraphicUtils.setRenderingHints(g2);
            g2.setFont(getFont());
            g2.setColor(getForeground());

            var metrics = g2.getFontMetrics();
            var lineHeight = metrics.getHeight();
            var baselineY = metrics.getAscent();

            for (var line : lines) {
                g2.drawString(line, 0, baselineY);
                baselineY += lineHeight;
            }
        }

        @Override
        public Dimension getPreferredSize() {
            var metrics = getFontMetrics(getFont());
            var width = 0;

            for (var line : lines) {
                width = Math.max(width, metrics.stringWidth(line));
            }

            var height = TextMeasurement.textBlockHeight(metrics, lines.size());

            return new Dimension(width, height);
        }
    }

    /**
     * Whatever is put in comes back out of {@link #withChosenFonts}.
     */
    void populate(SongSettingsInput input) {
        var fonts = input.settings().fonts();
        lyricsFontRow.show(fonts);
        annotationFontRow.show(fonts);
    }

    DocumentFonts withChosenFonts(DocumentFonts fonts) {
        return annotationFontRow.applyTo(lyricsFontRow.applyTo(fonts));
    }
}
