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
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.InputVerifier;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatClientProperties;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.binding.Property;
import songscribe.binding.ValueProperty;
import songscribe.binding.WritableValue;
import songscribe.dom.Attribution;
import songscribe.dom.AttributionLines;
import songscribe.dom.DocumentScale;
import songscribe.dom.LyricsSource;
import songscribe.dom.MusicCredit;
import songscribe.dom.MusicSource;
import songscribe.dom.PartialDate;
import songscribe.dom.Person;
import songscribe.dom.PersonYears;
import songscribe.dom.WordsCredit;
import songscribe.font.FontDescription;
import songscribe.font.FontKey;
import songscribe.font.TextMeasurement;
import songscribe.layout.TextBlock;
import songscribe.ui.FlatLafKey;
import songscribe.ui.FlatLafProps;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.ViewScale;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Timing;
import songscribe.ui.binding.Widgets;
import songscribe.ui.component.MyJTextArea;
import songscribe.ui.component.MyJTextField;
import songscribe.ui.renderer.AttributionRenderer;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;
import songscribe.util.UIUtils;

final class SongSettingsAttributionTab extends BaseDialog.Tab {

    private static final int LYRICIST_ROWS = 2;
    private static final int LYRICIST_COLUMNS = 20;
    private static final int PLACE_FIELD_COLUMNS = 27;
    private static final int COMPOSER_FIELD_COLUMNS = 27;

    private final MyJTextField placeField = new MyJTextField(PLACE_FIELD_COLUMNS);
    private final MyJTextField composerField = new MyJTextField(COMPOSER_FIELD_COLUMNS);
    private final MyJTextArea lyricistField = new MyJTextArea(LYRICIST_ROWS, LYRICIST_COLUMNS);
    private final JComboBox<LyricsSource> lyricsSourceCombo =
        new JComboBox<>(LyricsSource.values());
    private final JComboBox<MusicSource> musicSourceCombo =
        new JComboBox<>(MusicSource.values());
    private final JCheckBox differentDateCheckbox = new JCheckBox(
        Strings.get(Strings.DIALOG_SONG_SETTINGS_DIFFERENT_DATE)
    );
    private final JPanel wordsDatePanel = new JPanel();
    private final JCheckBox unofficialTranslationCheck = new JCheckBox(
        Strings.get(Strings.DIALOG_SONG_SETTINGS_UNOFFICIAL_TRANSLATION)
    );

    // The unofficial-translation checkbox and the gap above it, as one thing that can be
    // hidden. Always built and shown only for a song that has a translation: what a dialog
    // shows arrives in populate, so which song is open is not something its construction
    // can decide — building the row conditionally would mean reaching for the document.
    private final JPanel translationRow = new JPanel();
    private final JCheckBox arrangementCheck = new JCheckBox(
        Strings.get(Strings.DIALOG_SONG_SETTINGS_ARRANGEMENT)
    );
    private final AttributionPreviewWidget attributionPreview = new AttributionPreviewWidget();

    // The controls stay fields because the layout code adds them; everything read or
    // written after the build goes through the property over each one.
    //
    // Every text property commits on focus loss rather than while typing: the preview
    // re-packs the dialog when its height changes, and a preview following each keystroke
    // would resize the window under the user mid-word.
    private final Property<String> place =
        Controls.text(placeField, Timing.ON_COMMIT, Attribution::normalizePlace);
    private final Property<String> composer =
        Controls.text(composerField, Timing.ON_COMMIT, text -> new Person(text).name());
    private final Property<String> lyricist =
        Controls.text(lyricistField, Timing.ON_COMMIT, text -> lyricistNamed(text).name());
    private final Property<LyricsSource> lyricsSource = Controls.item(lyricsSourceCombo);
    private final Property<MusicSource> musicSource = Controls.item(musicSourceCombo);
    private final Property<Boolean> differentDate = Controls.selected(differentDateCheckbox);
    private final Property<Boolean> unofficialTranslation = Controls.selected(unofficialTranslationCheck);
    private final Property<Boolean> arrangement = Controls.selected(arrangementCheck);

    // Declared after the name properties, because each row asks for the years of its person while it
    // is built. dialog.super(...) completes before any field initializer here runs, so the inherited
    // bindings() already answers.
    private final SongSettingsDateInputRow musicDate = new SongSettingsDateInputRow(
        bindings(),
        new SongSettingsDateInputRow.Names(
            SongSettingsDialog.MUSIC_YEAR_FIELD,
            SongSettingsDialog.MUSIC_MONTH_COMBO,
            SongSettingsDialog.MUSIC_DAY_COMBO
        ),
        () -> getComposer().years()
    );
    private final SongSettingsDateInputRow wordsDate = new SongSettingsDateInputRow(
        bindings(),
        new SongSettingsDateInputRow.Names(
            SongSettingsDialog.WORDS_YEAR_FIELD,
            SongSettingsDialog.WORDS_MONTH_COMBO,
            SongSettingsDialog.WORDS_DAY_COMBO
        ),
        () -> getLyricist().years()
    );

    // The attribution and sub-attribution fonts are this tab's own context: no Swing
    // component holds either, so these are where they live, and the chooser rows'
    // description labels and the preview are both written from them. Seeded with the
    // system defaults, which the chooser rows need something to answer with before
    // populate replaces them on every opening.
    private final FontSettingRow.DescriptionLabel attributionFontLabel = FontSettingRow.createFontDescriptionLabel();
    private final FontSettingRow.DescriptionLabel subAttributionFontLabel = FontSettingRow.createFontDescriptionLabel();
    private final ValueProperty<Font> attributionFont =
        new ValueProperty<>(FontSettingRow.defaultFont(FontKey.ATTRIBUTION));
    private final ValueProperty<Font> subAttributionFont =
        new ValueProperty<>(FontSettingRow.defaultFont(FontKey.SUB_ATTRIBUTION));

    // Whether the song carries a translation, which decides both whether the
    // unofficial-translation checkbox is shown at all and whether the preview renders the
    // translation credit. Set by populate on every opening.
    private final ValueProperty<Boolean> hasTranslation = new ValueProperty<>(false);

    // What the preview shows. A ValueProperty notifies only on a real change, so the
    // effect over it re-packs the dialog when the preview's height can actually have
    // moved, and on no other notification a dependency makes. Assigned in the constructor,
    // which is the first point at which the derivation it is seeded from can run.
    private final ValueProperty<AttributionPreviewWidget.PreviewState> previewState;

    SongSettingsAttributionTab(SongSettingsDialog dialog) {
        dialog.super(Strings.get(Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION));
        placeField.setName(SongSettingsDialog.PLACE_FIELD);
        composerField.setName(SongSettingsDialog.COMPOSER_FIELD);
        lyricistField.setName(SongSettingsDialog.LYRICIST_FIELD);
        differentDateCheckbox.setName(SongSettingsDialog.DIFFERENT_DATE_CHECK);

        var personVerifier = new PersonVerifier();
        composerField.setInputVerifier(personVerifier);
        lyricistField.setInputVerifier(personVerifier);

        attributionPreview.setName(SongSettingsDialog.ATTRIBUTION_PREVIEW);

        lyricsSourceCombo.setEditable(false);
        musicSourceCombo.setEditable(false);
        musicSourceCombo.setName(SongSettingsDialog.MUSIC_SOURCE_COMBO);
        composerField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, Person.SRI_CHINMOY.name());
        lyricistField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, Person.SRI_CHINMOY.name());
        lyricistField.setLineWrap(true);
        lyricistField.setWrapStyleWord(true);
        attributionPreview.setOpaque(true);
        attributionPreview.setBackground(
            FlatLafProps.getColor(FlatLafKey.SCORE_PAGE_SCREEN_BACKGROUND)
        );

        var dialogBindings = bindings();

        // The words-date panel is visible exactly when the "different date" box is
        // checked, and the unofficial-translation row exactly when the song has a
        // translation. Both settle at registration, so neither needs an initial pass.
        dialogBindings.bind(Widgets.visible(wordsDatePanel), differentDate);
        dialogBindings.bind(Widgets.visible(translationRow), hasTranslation);

        // Showing or hiding the words-date panel changes the tab's height, and the dialog
        // is packed to a fixed height at show time. Registered after the visibility
        // binding above so the panel has already taken its new state when this re-packs,
        // and on the property rather than the preview because an unchecked box with empty
        // date fields leaves what the preview draws untouched.
        dialogBindings.onNotify(differentDate, this::repackToContent);

        dialogBindings.bind(
            Widgets.labelText(attributionFontLabel), attributionFont, FontDescription::full);
        dialogBindings.bind(
            Widgets.labelText(subAttributionFontLabel), subAttributionFont, FontDescription::full);

        // The preview is one derivation over every value above, folded through a
        // ValueProperty so the re-pack below runs on a change to what is drawn rather
        // than on every notification a dependency makes. Seeding the property from the
        // same derivation makes the binding's settling write an equal one, which is
        // silent.
        previewState = new ValueProperty<>(buildPreviewState());
        WritableValue<AttributionPreviewWidget.PreviewState> preview = attributionPreview::setPreviewState;
        dialogBindings.bind(previewState, dialogBindings.computed(this::buildPreviewState));
        dialogBindings.bind(preview, previewState);

        // The preview's height changes with both the line count and the
        // attribution/sub-attribution font size. The dialog is packed to a fixed height
        // at show time, so a taller preview would be starved by the tab's GridBagLayout.
        // Registering the effect after the binding keeps the binding's settling write
        // from re-packing a dialog that is not yet shown.
        dialogBindings.onNotify(previewState, this::repackToContent);

        build();
    }

    @Override
    protected void initContents() {
        add(createWordsSection());
        BaseDialog.addSectionSeparator(this);
        add(createMusicSection());
        BaseDialog.addSectionSeparator(this);
        add(createFontsSection());
        BaseDialog.addSectionSeparator(this);

        var previewRow = new SongSettingsLayout.PreviewRow(attributionPreview);
        add(SongSettingsLayout.createPreviewSection(previewRow));
    }

    private static void addHorizontalDivider(JComponent container) {
        BaseDialog.addLargeSeparator(container);
        var separator = new JSeparator();
        separator.setAlignmentX(Component.LEFT_ALIGNMENT);
        container.add(separator);
        BaseDialog.addLargeSeparator(container);
    }

    private static JPanel createSourceRow(JLabel label, JComboBox<?> combo) {
        var horizontalGap = FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP);
        var row = new JPanel(new FlowLayout(FlowLayout.LEFT, horizontalGap, 0));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        label.setLabelFor(combo);
        row.add(label);
        row.add(combo);

        return row;
    }

    private JPanel createWordsSection() {
        var section = new BaseDialog.TitledSection(
            Strings.get(Strings.ATTRIBUTION_ROLE_WORDS)
        );

        var wordsLabel = new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_WORDS));
        var sourceLabel = new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_SOURCE));

        BaseDialog.addScrolledFieldRow(section, wordsLabel, lyricistField);

        // After the row above, which writes the label's geometry as well.
        alignLabelWidths(wordsLabel, sourceLabel);

        BaseDialog.addSeparator(section);

        var sourceRow = createSourceRow(sourceLabel, lyricsSourceCombo);
        BaseDialog.addLargeSeparator(sourceRow);
        BaseDialog.addLargeSeparator(sourceRow);
        sourceRow.add(differentDateCheckbox);
        section.add(sourceRow);

        // Collapsible words-date panel, whose visibility follows the checkbox above
        // through a binding declared in the constructor.
        wordsDatePanel.setLayout(new BoxLayout(wordsDatePanel, BoxLayout.Y_AXIS));
        wordsDatePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        addHorizontalDivider(wordsDatePanel);

        var wordsYearLabel = new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_YEAR));
        var wordsDateRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        wordsDateRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        wordsDate.addTo(wordsDateRow, wordsYearLabel);
        wordsDatePanel.add(wordsDateRow);
        section.add(wordsDatePanel);

        UIUtils.setFlexibleWidth(section);
        return section;
    }

    private JPanel createMusicSection() {
        var section = new BaseDialog.TitledSection(
            Strings.get(Strings.ATTRIBUTION_ROLE_MUSIC)
        );

        var horizontalGap = FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP);

        var composerRow = new JPanel(new BorderLayout(horizontalGap, 0));
        composerRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        var composerPanel = new JPanel(new BorderLayout(horizontalGap, 0));
        var composerLabel = new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_COMPOSER));
        composerLabel.setLabelFor(composerField);

        var sourceLabel = new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_SOURCE));
        alignLabelWidths(composerLabel, sourceLabel);

        // Match the FlowLayout leading gap of the single-field rows below. The border is on a panel
        // around the label, because the width of the label is fixed above and leaves no room for it.
        var composerLabelPanel = new JPanel(new BorderLayout());
        composerLabelPanel.setBorder(BorderFactory.createEmptyBorder(0, horizontalGap, 0, 0));
        composerLabelPanel.add(composerLabel, BorderLayout.CENTER);
        composerPanel.add(composerLabelPanel, BorderLayout.WEST);
        composerPanel.add(composerField, BorderLayout.CENTER);
        composerRow.add(composerPanel, BorderLayout.CENTER);

        // Arrangement checkbox, anchored to the right. BorderLayout.EAST
        // stretches it to the field's height; the checkbox centers its own
        // content vertically.
        composerRow.add(arrangementCheck, BorderLayout.EAST);
        section.add(composerRow);
        BaseDialog.addSeparator(section);
        section.add(createSourceRow(sourceLabel, musicSourceCombo));

        translationRow.setLayout(new BoxLayout(translationRow, BoxLayout.Y_AXIS));
        translationRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        BaseDialog.addSeparator(translationRow);
        unofficialTranslationCheck.setAlignmentX(Component.LEFT_ALIGNMENT);
        translationRow.add(unofficialTranslationCheck);
        section.add(translationRow);

        addHorizontalDivider(section);

        // addLabeledField wires setLabelFor for each row below.
        var yearLabel = new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_YEAR));
        var placeLabel = new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_PLACE));

        alignLabelWidths(yearLabel, placeLabel);

        var datePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        datePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.add(datePanel);

        musicDate.addTo(datePanel, yearLabel);

        BaseDialog.addSeparator(section);

        BaseDialog.addLabeledField(section, placeLabel, placeField);

        UIUtils.setFlexibleWidth(section);
        return section;
    }

    private JPanel createFontsSection() {
        var section = new BaseDialog.TitledSection(
            Strings.get(Strings.DIALOG_SONG_SETTINGS_SECTION_FONTS)
        );

        var wordsMusicLabel = new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_WORDS_MUSIC));
        var datePlaceLabel = new JLabel(Strings.get(Strings.DIALOG_SONG_SETTINGS_DATE_PLACE));
        alignLabelWidths(wordsMusicLabel, datePlaceLabel);

        var mainFrame = getMainFrame();

        section.add(FontSettingRow.create(
            mainFrame,
            wordsMusicLabel,
            new FontSettingRow.Spec(
                attributionFontLabel,
                FontKey.ATTRIBUTION,
                attributionFont,
                new FontSettingRow.ButtonNames(
                    SongSettingsDialog.ATTRIBUTION_FONT_CHOOSE_BUTTON,
                    SongSettingsDialog.ATTRIBUTION_FONT_RESET_BUTTON
                )
            )
        ));

        BaseDialog.addSeparator(section);

        section.add(FontSettingRow.create(
            mainFrame,
            datePlaceLabel,
            new FontSettingRow.Spec(
                subAttributionFontLabel,
                FontKey.SUB_ATTRIBUTION,
                subAttributionFont,
                new FontSettingRow.ButtonNames(
                    SongSettingsDialog.SUB_ATTRIBUTION_FONT_CHOOSE_BUTTON,
                    SongSettingsDialog.SUB_ATTRIBUTION_FONT_RESET_BUTTON
                )
            )
        ));

        UIUtils.setFlexibleWidth(section);
        return section;
    }

    Font getAttributionFont() {
        return attributionFont.get();
    }

    Font getSubAttributionFont() {
        return subAttributionFont.get();
    }

    private static void alignLabelWidths(JLabel... labels) {
        // Measure the text width with the shared screen render context, whose
        // antialiasing and fractional metrics match how FlatLaf actually
        // paints it. This runs at build time, before the labels are in a
        // realized window, where the default getPreferredSize() measures
        // without those hints and rounds down — leaving the widest label ~1px
        // short of its locked width and triggering an ellipsis ("Place:" ->
        // "Pla...").
        var width = 0;

        for (var label : labels) {
            var insets = label.getInsets();
            var textWidth = (int) Math.ceil(
                TextMeasurement.textAdvancePx(label.getFont(), label.getText())
            );
            width = Math.max(width, textWidth + insets.left + insets.right);
        }

        for (var label : labels) {
            var fixed = new Dimension(width, label.getPreferredSize().height);
            label.setPreferredSize(fixed);
            label.setMinimumSize(fixed);
        }
    }

    private Person getComposer() {
        return new Person(composer.get());
    }

    private Person getLyricist() {
        return lyricistNamed(lyricist.get());
    }

    private Person lyricistNamed(String text) {
        return Person.lyricist(text, getComposer());
    }

    /**
     * Built from the tab's own values, not the committed song, so the preview shows edits in
     * progress. Every value is read through a property; a direct control read would be invisible
     * to the framework and the preview would answer stale.
     */
    private AttributionPreviewWidget.PreviewState buildPreviewState() {
        return new AttributionPreviewWidget.PreviewState(
            attributionFont.get(),
            subAttributionFont.get(),
            getAttribution().lines(hasTranslation.get())
        );
    }

    Attribution getAttribution() {
        return new Attribution(
            place.get(),
            new MusicCredit(getComposer(), musicSource.get(), musicDate.getDate(), arrangement.get()),
            new WordsCredit(getLyricist(), lyricsSource.get(), getWordsDate()),
            unofficialTranslation.get()
        );
    }

    /**
     * An unchecked "different date" box contributes no date at all, whatever its fields still
     * hold.
     */
    private PartialDate getWordsDate() {
        if (!differentDate.get()) {
            return PartialDate.EmptyDate.INSTANCE;
        }

        return wordsDate.getDate();
    }

    /**
     * Whatever is put in comes back out, except that a words date equal to the music date
     * arrives already collapsed to {@link PartialDate.EmptyDate}, because {@link Attribution}
     * stores it that way.
     */
    void populate(SongSettingsInput input) {
        var attribution = input.metadata().attribution();
        var music = attribution.music();
        var words = attribution.words();
        var fonts = input.fonts();

        hasTranslation.set(input.lyrics().hasTranslation());
        attributionFont.set(fonts.getFont(FontKey.ATTRIBUTION));
        subAttributionFont.set(fonts.getFont(FontKey.SUB_ATTRIBUTION));
        place.set(attribution.place());
        composer.set(music.composer().name());
        lyricist.set(words.lyricist().name());

        // After the composer and the lyricist, because a date row that holds the years of another
        // person can find the year out of range, and then drops the month and the day.
        musicDate.setDate(music.date());
        lyricsSource.set(words.source());
        musicSource.set(music.source());
        arrangement.set(music.arrangement());
        unofficialTranslation.set(attribution.unofficialTranslation());

        var storedWordsDate = words.date();
        wordsDate.setDate(storedWordsDate);
        differentDate.set(storedWordsDate != PartialDate.EmptyDate.INSTANCE);
    }

    /**
     * Lets no date stand whose year is out of the range of its person.
     */
    private final class PersonVerifier extends InputVerifier {

        @Override
        public boolean verify(JComponent input) {
            return musicDate.isDateInRange() && wordsDate.isDateInRange();
        }

        @Override
        public boolean shouldYieldFocus(JComponent source, JComponent target) {
            var years = clearDateOutOfRange();

            if (years == null) {
                return true;
            }

            OptionDialogs.showWarningMessage(
                source,
                Strings.ALERT_TITLE_DATE_CLEARED,
                LocalizedMessage.of(Strings.ALERT_DATE_CLEARED, years.firstYear(), years.lastYear())
            );

            // Refusing OK lets the user see the empty date before the dialog commits it.
            return target != SwingUtilities.getRootPane(source).getDefaultButton();
        }

        /**
         * At most one date is out of range, because one name changes at a time and a lyricist that
         * the user leaves is never blank.
         *
         * @return the years of the person whose date was cleared, or {@code null} when the user has
         *     nothing to be told
         */
        private @Nullable PersonYears clearDateOutOfRange() {
            if (musicDate.clearDateOutOfRange()) {
                return getComposer().years();
            }

            if (wordsDate.clearDateOutOfRange()) {
                // An unchecked "different date" box hides this row, and the song does not take its
                // date, so a warning about it would name a date that the user cannot see.
                return differentDate.get() ? getLyricist().years() : null;
            }

            return null;
        }
    }

    /**
     * Typesets through the same {@link TextBlock} and {@link AttributionRenderer} as the
     * score, so the preview cannot depict something the score would set differently.
     */
    private static final class AttributionPreviewWidget extends JComponent {

        // Null until the first write, which the owning tab's binding makes while it is
        // being constructed — before this widget is ever laid out or painted.
        @Nullable
        private TextBlock content = null;

        /**
         * One value, so the binding can compare against what it last wrote and the tab's re-pack
         * effect fires only on a change to what is drawn.
         */
        record PreviewState(Font attributionFont, Font subAttributionFont, AttributionLines lines) {}

        /**
         * Batched so a refresh triggers one {@code revalidate}/{@code repaint}.
         */
        void setPreviewState(PreviewState state) {
            content = TextBlock.forAttributionLines(
                state.lines(), state.attributionFont(), state.subAttributionFont());
            revalidate();
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            var previewContent = content;

            if (previewContent == null) {
                return new Dimension(0, 0);
            }

            return new Dimension(
                DocumentScale.ssToPx(previewContent.widthSs()).sizePx(),
                DocumentScale.ssToPx(previewContent.heightSs()).sizePx());
        }

        @Override
        public Dimension getMaximumSize() {
            // Track the preferred size so the BoxLayout never stretches the
            // preview vertically. Computed dynamically because the preferred
            // size is zero until the first refresh writes the fonts.
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            var previewContent = content;

            if (previewContent == null) {
                return;
            }

            var g2 = (Graphics2D) g;
            GraphicUtils.setRenderingHints(g2);

            // The renderer draws in staff spaces, as it does in the score. There is no ScoreView
            // here to establish that transform, so the preview reads the shared identity scale
            // — the same one an off-score component falls back to — and shows the block at
            // natural size.
            try (var _ = GraphicsState.save(g2, GraphicsState.Property.TRANSFORM)) {
                var pixelsPerStaffSpace =
                    DocumentScale.PIXELS_PER_STAFF_SPACE * ViewScale.IDENTITY.factor();
                g2.scale(pixelsPerStaffSpace, pixelsPerStaffSpace);
                AttributionRenderer.getInstance().renderAtOrigin(g2, previewContent);
            }
        }
    }
}
