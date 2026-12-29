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
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.text.JTextComponent;

import songscribe.Strings;
import songscribe.binding.Property;
import songscribe.binding.ValueProperty;
import songscribe.binding.WritableValue;
import songscribe.dom.SongNumber;
import songscribe.dom.SongSubtitle;
import songscribe.dom.SongTitle;
import songscribe.dom.Ss;
import songscribe.dom.ViewPx;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.message.MessageCenter;
import songscribe.ui.FlatLafKey;
import songscribe.ui.UIUtils;
import songscribe.ui.ViewScale;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Timing;
import songscribe.ui.binding.Widgets;
import songscribe.ui.component.BaseTextField;
import songscribe.ui.component.Columns;
import songscribe.ui.component.MaxLinesFilter;
import songscribe.ui.component.NonBlankTextArea;
import songscribe.ui.component.NumericRange;
import songscribe.ui.component.NumericTextField;
import songscribe.ui.component.Rows;
import songscribe.ui.component.score.TitleKind;
import songscribe.ui.component.score.TitlePreview;

/** The Title tab: the number, the title and the subtitle of a song, and the fonts of the two texts. */
final class SongSettingsTitleTab extends StandardDialog<SongSettingsInput, SongSettings>.ValidatingTab {

    private static final Columns NUMBER_FIELD_COLUMNS = new Columns(3);

    // A song need not be numbered, so an empty field stands.
    private static final NumericRange SONG_NUMBER_RANGE =
        new NumericRange(
            new NumericRange.Bounds(SongNumber.MIN, SongNumber.MAX), NumericRange.Blank.ACCEPTED);
    private static final Columns TITLE_FIELD_COLUMNS = new Columns(47);
    private static final int TAKE_FIRST_WORDS_DEFAULT = 4;
    private static final int TAKE_FIRST_WORDS_MIN = 1;
    private static final int TAKE_FIRST_WORDS_MAX = 10;

    // Title of song panel. The controls stay fields because the layout code adds
    // them; everything read or written after the build goes through the property
    // over each one.
    private final NumericTextField numberField;
    private final NonBlankTextArea titleField;
    private final Property<String> number;
    private final Property<String> title;

    private final FontSettingRow titleFontRow;
    private final SpinnerNumberModel takeFirstWordsSpinnerModel =
        new SpinnerNumberModel(TAKE_FIRST_WORDS_DEFAULT, TAKE_FIRST_WORDS_MIN, TAKE_FIRST_WORDS_MAX, 1);

    private final JButton takeButton = new JButton(Strings.DIALOG_SONG_SETTINGS_TAKE.get());
    private final TitlePreview titlePreview = new TitlePreview(TitleKind.TITLE);

    private final BaseTextField subtitleField;
    private final Property<String> subtitle;
    private final FontSettingRow subtitleFontRow;
    private final TitlePreview subtitlePreview = new TitlePreview(TitleKind.SUBTITLE);

    // The page-colored rows the two previews sit in. Fields rather than locals in
    // initContents because their width is bound to the wrap width in the constructor,
    // which runs before the layout is built.
    private final FixedWidthPreviewRow titlePreviewRow = new FixedWidthPreviewRow(titlePreview);
    private final FixedWidthPreviewRow subtitlePreviewRow = new FixedWidthPreviewRow(subtitlePreview);

    // Whether the subtitle preview is currently collapsed (empty). A ValueProperty
    // notifies only on a real change, so the effect over it re-packs the dialog on
    // the empty <-> non-empty transition that actually changes the tab's height,
    // and on no other keystroke.
    private final ValueProperty<Boolean> subtitleEmpty = new ValueProperty<>(true);

    // The words of the song's lyrics, which the Take button derives a title from and is disabled
    // without, and the width the previews wrap at, which is the song's line width. Both are set
    // by populate on every opening.
    //
    // The words stay a plain field: nothing observes them. They cannot change while the
    // dialog is up, so populate sets the Take button's enablement once from them.
    private List<String> lyricWords = List.of();
    private final ValueProperty<Ss> wrapWidthSs = new ValueProperty<>(new Ss(0));

    SongSettingsTitleTab(SongSettingsDialog dialog, MessageCenter messageCenter) {
        dialog.super(Strings.DIALOG_SONG_SETTINGS_TAB_TITLE.get());
        numberField = new NumericTextField(messageCenter, NUMBER_FIELD_COLUMNS, SONG_NUMBER_RANGE);
        titleField = new NonBlankTextArea(
            messageCenter, new Rows(SongTitle.MAX_LINES), TITLE_FIELD_COLUMNS);
        number = Controls.text(numberField, Timing.WHILE_TYPING);
        title = Controls.text(titleField, Timing.WHILE_TYPING, SongTitle::cleanedText);
        titleFontRow = new FontSettingRow(
            getMainFrame(),
            messageCenter,
            bindings(),
            FontSettingRow.Spec.captionedFont(
                FontKey.TITLE,
                new FontSettingRow.Names(
                    SongSettingsDialog.TITLE_FONT_LABEL,
                    SongSettingsDialog.TITLE_FONT_CHOOSE_BUTTON,
                    SongSettingsDialog.TITLE_FONT_RESET_BUTTON
                )
            )
        );
        subtitleField = new BaseTextField(messageCenter, TITLE_FIELD_COLUMNS);
        subtitle = Controls.text(
            subtitleField, Timing.WHILE_TYPING, text -> new SongSubtitle(text).text());
        subtitleFontRow = new FontSettingRow(
            getMainFrame(),
            messageCenter,
            bindings(),
            FontSettingRow.Spec.captionedFont(
                FontKey.SUBTITLE,
                new FontSettingRow.Names(
                    SongSettingsDialog.SUBTITLE_FONT_LABEL,
                    SongSettingsDialog.SUBTITLE_FONT_CHOOSE_BUTTON,
                    SongSettingsDialog.SUBTITLE_FONT_RESET_BUTTON
                )
            )
        );
        titleField.setName(SongSettingsDialog.TITLE_FIELD);
        numberField.setName(SongSettingsDialog.NUMBER_FIELD);
        subtitleField.setName(SongSettingsDialog.SUBTITLE_FIELD);
        titlePreview.setName(SongSettingsDialog.TITLE_PREVIEW);
        subtitlePreview.setName(SongSettingsDialog.SUBTITLE_PREVIEW);
        takeButton.setName(SongSettingsDialog.TAKE_BUTTON);
        takeButton.addActionListener(_ -> takeTitleFromLyrics());

        // Line wrap stays off so the area's visible rows map one-to-one onto the title's
        // logical lines: the notator sees where the break they typed actually falls,
        // where a wrapped row would look like a break they did not take. The filter is
        // what holds the area to that many lines.
        MaxLinesFilter.install(titleField, SongTitle.LINE_BUDGET);

        // A song has to have a title, so OK is unavailable while the field is blank. The
        // condition reads the property, which follows the document, so it answers to a
        // paste or a cut as readily as to typing — where titleField's own guard speaks
        // only once focus leaves.
        requireValid(bindings().computed(() -> !cleanedTitle().isEmpty()));

        // Each preview sizes itself to its text and is centered in a FixedWidthPreviewRow, which
        // carries the page colour and is one score line wide.

        // Both previews read the title and the subtitle as the song would hold them, and not what
        // the property answers: the property normalizes on focus loss, so a preview reading it raw
        // would show straight quotes while the user types where the score renders curly ones.
        var dialogBindings = bindings();
        dialogBindings.bind(titlePreview::setContent, dialogBindings.computed(() -> new TitlePreview.Content(
            getSongNumber().numberedTitle(cleanedTitle()),
            wrapWidthSs.get()
        )));
        dialogBindings.bind(subtitlePreview::setContent, dialogBindings.computed(() -> new TitlePreview.Content(
            getSongSubtitle().text(),
            wrapWidthSs.get()
        )));

        // The subtitle preview collapses to zero height when empty and expands when
        // non-empty. The dialog is packed to a fixed height at show time, so re-pack
        // when it crosses that line. Registering the effect after the binding keeps
        // the binding's settling write from re-packing a dialog that is not yet shown.
        dialogBindings.bind(subtitleEmpty, dialogBindings.computed(() -> getSongSubtitle().text().isEmpty()));
        dialogBindings.onNotify(subtitleEmpty, this::repackToContent);

        // Both rows are as wide as the line the previews wrap at, so the wrap the user
        // sees is the wrap the page performs. Bound rather than set once, because the
        // width is the song's and arrives with populate.
        WritableValue<ViewPx> titleRowWidth = titlePreviewRow::setLineWidth;
        WritableValue<ViewPx> subtitleRowWidth = subtitlePreviewRow::setLineWidth;
        dialogBindings.bind(titleRowWidth, wrapWidthSs, SongSettingsTitleTab::lineWidth);
        dialogBindings.bind(subtitleRowWidth, wrapWidthSs, SongSettingsTitleTab::lineWidth);

        dialogBindings.bind(Widgets.font(titlePreview), titleFontRow.font(), DocumentFont::resolve);
        dialogBindings.bind(Widgets.font(subtitlePreview), subtitleFontRow.font(), DocumentFont::resolve);
    }

    @Override
    protected void initContents() {
        add(createTitleSection());
        addSectionGap();
        add(createSubtitleSection());
        addSectionGap();

        // The background must match the page color so the preview section's matte
        // border bleeds correctly into the section border.
        var stackedPreview = new JPanel();
        stackedPreview.setLayout(new BoxLayout(stackedPreview, BoxLayout.Y_AXIS));
        stackedPreview.setOpaque(true);
        stackedPreview.setBackground(FlatLafKey.SCORE_PAGE_SCREEN_BACKGROUND.get());
        stackedPreview.add(titlePreviewRow);
        stackedPreview.add(subtitlePreviewRow);

        add(new SongSettingsPreviewSection(stackedPreview));
    }

    private static ViewPx lineWidth(Ss lineWidthSs) {
        return ViewScale.NATURAL.toViewPx(lineWidthSs);
    }

    /**
     * One score line wide plus a gap at each end, so the preview wraps at an edge the user can
     * see and cannot run wider than the dialog, which does not re-pack while the user types. The
     * height stays the preview's own, so an empty preview collapses the row instead of leaving a
     * colored band.
     */
    static final class FixedWidthPreviewRow extends SongSettingsPreviewRow {

        private final int horizontalPaddingViewPx =
            FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_EXTRA_GAP.get();

        private ViewPx lineWidth = new ViewPx(0);

        private FixedWidthPreviewRow(JComponent preview) {
            super(preview);
            setBorder(BorderFactory.createEmptyBorder(
                0,
                horizontalPaddingViewPx,
                0,
                horizontalPaddingViewPx
            ));
        }

        private int paddedWidthViewPx() {
            return lineWidth.sizePx() + 2 * horizontalPaddingViewPx;
        }

        private void setLineWidth(ViewPx lineWidth) {
            this.lineWidth = lineWidth;
            revalidate();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(paddedWidthViewPx(), super.getPreferredSize().height);
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(paddedWidthViewPx(), super.getMinimumSize().height);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(paddedWidthViewPx(), super.getMaximumSize().height);
        }
    }

    private JPanel createTitleSection() {
        var section = new TitledSection(
            Strings.DIALOG_SONG_SETTINGS_SECTION_TITLE_OF_SONG.get()
        );
        section.add(LabeledField.scrolled(
            new JLabel(Strings.DIALOG_SONG_SETTINGS_SONG_TITLE.get()),
            titleField
        ));

        section.add(Gap.NORMAL.vertical());

        section.add(LabeledField.beside(Strings.DIALOG_SONG_SETTINGS_NUMBER.get(), numberField));

        section.add(Gap.NORMAL.vertical());

        section.add(titleFontRow);

        section.add(Gap.LARGE.vertical());
        section.add(createTakePanel());

        UIUtils.flexWidthAtPreferredHeight(section);
        return section;
    }

    private JPanel createSubtitleSection() {
        var section = new TitledSection(
            Strings.DIALOG_SONG_SETTINGS_SECTION_SUBTITLE.get()
        );

        section.add(LabeledField.filled(
            new JLabel(Strings.DIALOG_SONG_SETTINGS_SUBTITLE.get()),
            subtitleField
        ));

        section.add(Gap.NORMAL.vertical());
        section.add(subtitleFontRow);

        UIUtils.flexWidthAtPreferredHeight(section);
        return section;
    }

    DocumentFonts withChosenFonts(DocumentFonts fonts) {
        return subtitleFontRow.applyTo(titleFontRow.applyTo(fonts));
    }

    SongSubtitle getSongSubtitle() {
        return new SongSubtitle(subtitle.get());
    }

    JTextComponent getTitleField() {
        return titleField;
    }

    JTextField getSubtitleField() {
        return subtitleField;
    }

    private JPanel createTakePanel() {
        var panel = new JPanel(new FlowLayout(FlowLayout.LEFT, FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get(), 0));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        panel.add(takeButton);

        panel.add(new JLabel(
            Strings.DIALOG_SONG_SETTINGS_THE_FIRST.get()
        ));

        var spinner = new JSpinner(takeFirstWordsSpinnerModel);
        var editor = (JSpinner.DefaultEditor) spinner.getEditor();
        var textField = editor.getTextField();
        textField.setEditable(false);
        textField.setFocusable(false);

        panel.add(spinner);
        panel.add(new JLabel(
            Strings.DIALOG_SONG_SETTINGS_WORDS_FROM_LYRICS.get()
        ));

        return panel;
    }

    /** Empty while the title field shows nothing, which no {@link SongTitle} can be. */
    private String cleanedTitle() {
        return SongTitle.cleanedText(title.get());
    }

    /** Call it only while the title field shows visible text, as it does whenever OK is available. */
    SongTitle getSongTitle() {
        return new SongTitle(title.get());
    }

    SongNumber getSongNumber() {
        return SongNumber.from(number.get());
    }

    void populate(SongSettingsInput input) {
        var settings = input.settings();
        var metadata = settings.metadata();
        var fonts = settings.fonts();

        // First: the Take button's enablement at the end of this method reads it.
        lyricWords = input.lyricWords();
        wrapWidthSs.set(input.lineWidthSs());
        titleFontRow.show(fonts);
        subtitleFontRow.show(fonts);
        number.set(metadata.number().text());
        title.set(metadata.title().text());
        subtitle.set(metadata.subtitle().text());
        // The button takes its words from the lyrics, so it is meaningless without them.
        takeButton.setEnabled(!lyricWords.isEmpty());
    }

    private void takeTitleFromLyrics() {
        var maxWords = takeFirstWordsSpinnerModel.getNumber().intValue();
        title.set(SongTitle.textFromLyricWords(lyricWords, maxWords));
    }
}
