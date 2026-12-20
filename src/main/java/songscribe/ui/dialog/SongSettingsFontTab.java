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
import songscribe.binding.ValueProperty;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.TextMeasurement;
import songscribe.ui.FlatLafKey;
import songscribe.ui.FlatLafProps;
import songscribe.ui.binding.Widgets;
import songscribe.util.GraphicUtils;
import songscribe.util.UIUtils;

/**
 * The Fonts tab owns the fonts that have no dedicated contextual tab: lyrics and annotation.
 * The title, attribution and sub-attribution fonts belong to the Title and Attribution tabs.
 */
final class SongSettingsFontTab extends BaseDialog.Tab {

    private final FontSettingRow.DescriptionLabel lyricsFontLabel = FontSettingRow.createFontDescriptionLabel();
    private final ScoreTextPreview lyricsFontPreview = new ScoreTextPreview(
        "I shall bind myself at Your Feet.",
        "With this hope I have come to You",
        "   With tear-filled eyes.",
        "I shall worship You within the tumult",
        "   Of this life.",
        "I shall satisfy You on the strength",
        "   Of my surrender."
    );

    private final FontSettingRow.DescriptionLabel annotationFontLabel = FontSettingRow.createFontDescriptionLabel();
    private final ScoreTextPreview annotationFontPreview = new ScoreTextPreview(
        "D.C. al fine (a tempo)"
    );

    // The two stated fonts are this tab's own context: no Swing component holds either,
    // so these are where they live, and each one's description label and sample are
    // derived from it. Seeded with the built-in defaults, which the chooser rows need
    // something to answer with before populate replaces them on every opening.
    private final ValueProperty<DocumentFont> lyricsFont =
        new ValueProperty<>(DocumentFonts.defaultFont(FontKey.LYRICS));
    private final ValueProperty<DocumentFont> annotationFont =
        new ValueProperty<>(DocumentFonts.defaultFont(FontKey.ANNOTATION));

    SongSettingsFontTab(SongSettingsDialog dialog) {
        dialog.super(
            Strings.get(Strings.DIALOG_SONG_SETTINGS_TAB_FONTS),
            FlatLafKey.DIALOG_SONG_SETTINGS_FONT_PADDING
        );

        var pageBackground = FlatLafProps.getColor(FlatLafKey.SCORE_PAGE_SCREEN_BACKGROUND);

        for (var preview : new ScoreTextPreview[]{ lyricsFontPreview, annotationFontPreview }) {
            preview.setBackground(pageBackground);
            preview.setForeground(Color.BLACK);
            preview.setOpaque(true);
        }

        // Each chosen font drives both a sample rendered in it and a label describing it.
        // Declared here rather than in initContents because the font rows built there read
        // the properties these bindings settle.
        var dialogBindings = bindings();
        dialogBindings.bind(Widgets.font(lyricsFontPreview), lyricsFont, DocumentFont::resolve);
        dialogBindings.bind(Widgets.labelText(lyricsFontLabel), lyricsFont, FontSettingRow::describe);
        dialogBindings.bind(Widgets.font(annotationFontPreview), annotationFont, DocumentFont::resolve);
        dialogBindings.bind(Widgets.labelText(annotationFontLabel), annotationFont, FontSettingRow::describe);

        build();
    }

    @Override
    protected void initContents() {
        var mainFrame = getMainFrame();

        var previewPadding = FlatLafProps.getInsets(FlatLafKey.DIALOG_SONG_SETTINGS_FONT_PREVIEW_PADDING);

        var lyricsSection = new BaseDialog.TitledSection(
            Strings.get(Strings.DIALOG_SONG_SETTINGS_SECTION_LYRICS_TRANSLATION)
        );
        lyricsSection.add(FontSettingRow.create(
            mainFrame,
            new FontSettingRow.Spec(
                lyricsFontLabel,
                FontKey.LYRICS,
                lyricsFont,
                new FontSettingRow.ButtonNames(
                    SongSettingsDialog.LYRICS_FONT_CHOOSE_BUTTON,
                    SongSettingsDialog.LYRICS_FONT_RESET_BUTTON
                )
            )
        ));
        BaseDialog.addLargeSeparator(lyricsSection);
        lyricsSection.add(SongSettingsLayout.createPreviewWrapper(lyricsFontPreview, previewPadding));
        UIUtils.setFlexibleWidth(lyricsSection);
        add(lyricsSection);

        BaseDialog.addSectionSeparator(this);

        var annotationSection = new BaseDialog.TitledSection(
            Strings.get(Strings.DIALOG_SONG_SETTINGS_SECTION_ANNOTATION)
        );
        annotationSection.add(FontSettingRow.create(
            mainFrame,
            new FontSettingRow.Spec(
                annotationFontLabel,
                FontKey.ANNOTATION,
                annotationFont,
                new FontSettingRow.ButtonNames(
                    SongSettingsDialog.ANNOTATION_FONT_CHOOSE_BUTTON,
                    SongSettingsDialog.ANNOTATION_FONT_RESET_BUTTON
                )
            )
        ));
        BaseDialog.addLargeSeparator(annotationSection);
        annotationSection.add(SongSettingsLayout.createPreviewWrapper(annotationFontPreview, previewPadding));
        UIUtils.setFlexibleWidth(annotationSection);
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
        }

        @Override
        protected void paintComponent(Graphics g) {
            var g2 = (Graphics2D) g;

            if (isOpaque()) {
                g2.setColor(getBackground());
                g2.fillRect(0, 0, getWidth(), getHeight());
            }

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
            var font = getFont();

            if (font == null) {
                return new Dimension(0, 0);
            }

            var metrics = getFontMetrics(font);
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
        var fonts = input.fonts();
        lyricsFont.set(fonts.get(FontKey.LYRICS));
        annotationFont.set(fonts.get(FontKey.ANNOTATION));
    }

    DocumentFonts withChosenFonts(DocumentFonts fonts) {
        return fonts
            .withFont(FontKey.LYRICS, lyricsFont.get())
            .withFont(FontKey.ANNOTATION, annotationFont.get());
    }
}
