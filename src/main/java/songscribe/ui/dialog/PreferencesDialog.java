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
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import java.util.List;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaEventListener;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.binding.Transform;
import songscribe.checks.TestName;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.QuarterNotesPerMinute;
import songscribe.font.MusescoreIconFont;
import songscribe.layout.PageModel;
import songscribe.midi.MidiEventFactory;
import songscribe.midi.MidiSequenceBuilder;
import songscribe.midi.PlaybackNoteDuration;
import songscribe.midi.PlaybackTempo;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.prefs.SliderStep;
import songscribe.prefs.StartupAction;
import songscribe.ui.Appearance;
import songscribe.ui.AppearanceManager;
import songscribe.ui.FlatLafKey;
import songscribe.ui.FlatLafProps;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.binding.Controls;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.TickSlider;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.MidiController.Instrument;
import songscribe.ui.playback.MidiController.InstrumentState;
import songscribe.ui.playback.MidiMetaMessageTypes;
import songscribe.ui.playback.PlayThread;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.playback.PlaybackVolume;
import songscribe.util.GraphicUtils;
import songscribe.util.LengthUnit;
import songscribe.util.UIUtils;

/**
 * The non-modal preferences window. There is no OK/Cancel cycle and nothing to revert: each
 * control is bound two-way to its {@link Prefs} key, so an edit reaches the store the moment it is
 * made. A change made by anything else while the window is open moves the control that shows it.
 */
@TestName("preferences")
public class PreferencesDialog extends BaseDialog {

    public static final String LETTER_RADIO = "letter-radio";
    public static final String A4_RADIO = "a4-radio";
    public static final String INCHES_RADIO = "inches-radio";
    public static final String CENTIMETERS_RADIO = "centimeters-radio";
    public static final String SYSTEM_APPEARANCE_RADIO = "system-appearance-radio";
    public static final String LIGHT_APPEARANCE_RADIO = "light-appearance-radio";
    public static final String DARK_APPEARANCE_RADIO = "dark-appearance-radio";
    public static final String DO_NOTHING_RADIO = "do-nothing-radio";
    public static final String SHOW_FILE_CHOOSER_RADIO = "show-file-chooser-radio";
    public static final String OPEN_MOST_RECENT_RADIO = "open-most-recent-radio";
    public static final String PLAY_INSERTED_NOTE_CHECK = "play-inserted-note-check";
    public static final String PLAY_SELECTED_NOTE_CHECK = "play-selected-note-check";
    public static final String DURATION_SLIDER = "duration-slider";
    public static final String VOLUME_SLIDER = "volume-slider";
    public static final String TEMPO_SLIDER = "tempo-slider";
    public static final String INSTRUMENT_LIST = "instrument-list";

    public PreferencesDialog(MainFrame mainFrame) {
        super(mainFrame, Strings.get(Strings.DIALOG_PREFERENCES_TITLE), Modality.MODELESS);

        var tabbedContent = createTabbedContent();
        addTab(new GeneralTab());
        addTab(new PlayTab());
        addTab(new InstrumentsTab());

        contentPanel.add(BorderLayout.CENTER, tabbedContent);
    }

    @Override
    protected int getExtraWidth() {
        return FlatLafProps.getInt(FlatLafKey.DIALOG_PREFERENCES_EXTRA_WIDTH);
    }

    private final class GeneralTab extends Tab {


        private final JRadioButton letterRadio = new JRadioButton(
            Strings.get(Strings.LABEL_PREFS_PAGE_SIZE_LETTER)
        );
        private final JRadioButton a4Radio = new JRadioButton(
            Strings.get(Strings.LABEL_PREFS_PAGE_SIZE_A4)
        );
        private final JRadioButton inchesRadio = new JRadioButton(
            Strings.get(Strings.LABEL_PREFS_UNITS_INCHES)
        );
        private final JRadioButton centimetersRadio = new JRadioButton(
            Strings.get(Strings.LABEL_PREFS_UNITS_CENTIMETERS)
        );
        private final JRadioButton systemRadio = new JRadioButton(
            Strings.get(Strings.LABEL_PREFS_APPEARANCE_SYSTEM)
        );
        private final JRadioButton lightRadio = new JRadioButton(
            Strings.get(Strings.LABEL_PREFS_APPEARANCE_LIGHT)
        );
        private final JRadioButton darkRadio = new JRadioButton(
            Strings.get(Strings.LABEL_PREFS_APPEARANCE_DARK)
        );
        private final JRadioButton doNothingRadio = new JRadioButton(
            Strings.get(Strings.LABEL_PREFS_STARTUP_ACTION_DO_NOTHING)
        );
        private final JRadioButton showFileChooserRadio = new JRadioButton(
            Strings.get(Strings.LABEL_PREFS_STARTUP_ACTION_SHOW_FILE_CHOOSER)
        );
        private final JRadioButton openMostRecentRadio = new JRadioButton(
            Strings.get(Strings.LABEL_PREFS_STARTUP_ACTION_OPEN_MOST_RECENT)
        );

        GeneralTab() {
            super(Strings.get(Strings.LABEL_PREFS_TAB_GENERAL));
            build();
        }

        @Override
        protected void initContents() {
            letterRadio.setName(LETTER_RADIO);
            a4Radio.setName(A4_RADIO);
            inchesRadio.setName(INCHES_RADIO);
            centimetersRadio.setName(CENTIMETERS_RADIO);
            systemRadio.setName(SYSTEM_APPEARANCE_RADIO);
            lightRadio.setName(LIGHT_APPEARANCE_RADIO);
            darkRadio.setName(DARK_APPEARANCE_RADIO);
            doNothingRadio.setName(DO_NOTHING_RADIO);
            showFileChooserRadio.setName(SHOW_FILE_CHOOSER_RADIO);
            openMostRecentRadio.setName(OPEN_MOST_RECENT_RADIO);

            add(createPageSizeAndUnitsRow());
            addSectionSeparator(this);
            add(createAppearanceSection());
            addSectionSeparator(this);
            add(createStartupActionSection());

            var pageSizeButtons = new EnumMap<PageModel.Size, AbstractButton>(PageModel.Size.class);
            pageSizeButtons.put(PageModel.Size.LETTER, letterRadio);
            pageSizeButtons.put(PageModel.Size.A4, a4Radio);
            bindings().bindBidirectional(
                Prefs.choiceProperty(PrefsKey.PAGE_SIZE, PageModel.Size.class),
                Controls.radioGroup(pageSizeButtons)
            );

            var unitsButtons = new EnumMap<LengthUnit, AbstractButton>(LengthUnit.class);
            unitsButtons.put(LengthUnit.INCHES, inchesRadio);
            unitsButtons.put(LengthUnit.CENTIMETERS, centimetersRadio);
            bindings().bindBidirectional(
                Prefs.choiceProperty(PrefsKey.UNITS, LengthUnit.class),
                Controls.radioGroup(unitsButtons)
            );

            var startupButtons = new EnumMap<StartupAction, AbstractButton>(StartupAction.class);
            startupButtons.put(StartupAction.DO_NOTHING, doNothingRadio);
            startupButtons.put(StartupAction.SHOW_FILE_CHOOSER, showFileChooserRadio);
            startupButtons.put(StartupAction.OPEN_MOST_RECENT, openMostRecentRadio);
            bindings().bindBidirectional(
                Prefs.choiceProperty(PrefsKey.STARTUP_ACTION, StartupAction.class),
                Controls.radioGroup(startupButtons)
            );

            // Appearance is a command rather than an assignment: switchTheme applies the
            // theme, writes the preference itself, and writes the old value back when
            // applying fails. So the group drives the command and follows the preference,
            // never writing it — which also makes a failed switch move the radio back on
            // its own, because the preference it reverts to is what the group is bound to.
            var appearanceButtons = new EnumMap<Appearance, AbstractButton>(Appearance.class);
            appearanceButtons.put(Appearance.SYSTEM, systemRadio);
            appearanceButtons.put(Appearance.LIGHT, lightRadio);
            appearanceButtons.put(Appearance.DARK, darkRadio);
            var appearance = Controls.radioGroup(appearanceButtons);
            bindings().bind(appearance, Prefs.choiceProperty(PrefsKey.APPEARANCE, Appearance.class));
            bindings().onNotify(appearance, () -> AppearanceManager.switchTheme(appearance.get()));
        }

        private JPanel createPageSizeAndUnitsRow() {
            var panel = new JPanel(new GridLayout(
                1, 2, FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_EXTRA_GAP), 0
            ));
            panel.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(createPageSizeSection());
            panel.add(createMeasurementUnitsSection());
            return panel;
        }

        private JPanel createPageSizeSection() {
            var section = new TitledSection(Strings.get(Strings.LABEL_PREFS_SECTION_PAGE_SIZE));
            section.add(letterRadio);
            addSeparator(section);
            section.add(a4Radio);
            return section;
        }

        private JPanel createMeasurementUnitsSection() {
            var section = new TitledSection(
                Strings.get(Strings.LABEL_PREFS_SECTION_MEASUREMENT_UNITS)
            );
            section.add(inchesRadio);
            addSeparator(section);
            section.add(centimetersRadio);
            return section;
        }

        private JPanel createAppearanceSection() {
            var section = new TitledSection(Strings.get(Strings.LABEL_PREFS_SECTION_APPEARANCE));
            var row = new JPanel(new FlowLayout(FlowLayout.CENTER, FlatLafProps.getInt(FlatLafKey.DIALOG_PREFERENCES_GENERAL_APPEARANCE_ITEM_GAP), 0));
            row.setBorder(UIUtils.spacingBorder(FlatLafKey.DIALOG_PREFERENCES_GENERAL_APPEARANCE_PADDING));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            var iconSize = FlatLafProps.getInt(FlatLafKey.DIALOG_PREFERENCES_GENERAL_APPEARANCE_ICON_SIZE);
            row.add(createAppearanceItem(
                GraphicUtils.getScaledSVGIcon(new FlatSVGIcon("icons/appearance-system.svg"), iconSize),
                systemRadio
            ));
            row.add(createAppearanceItem(
                GraphicUtils.getScaledSVGIcon(new FlatSVGIcon("icons/appearance-light.svg"), iconSize),
                lightRadio
            ));
            row.add(createAppearanceItem(
                GraphicUtils.getScaledSVGIcon(new FlatSVGIcon("icons/appearance-dark.svg"), iconSize),
                darkRadio
            ));
            section.add(row);
            return section;
        }

        private JPanel createStartupActionSection() {
            var section = new TitledSection(Strings.get(Strings.LABEL_PREFS_SECTION_STARTUP_ACTION));
            section.add(new JLabel(Strings.get(Strings.LABEL_PREFS_STARTUP_ACTION_PROMPT)));
            addSeparator(section);
            section.add(doNothingRadio);
            addSeparator(section);
            section.add(showFileChooserRadio);
            addSeparator(section);
            section.add(openMostRecentRadio);
            return section;
        }

        private JPanel createAppearanceItem(Icon icon, JRadioButton radio) {
            var panel = new JPanel();
            panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
            var iconLabel = new JLabel(icon);
            iconLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            iconLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            iconLabel.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    radio.doClick();
                }
            });
            radio.setAlignmentX(Component.CENTER_ALIGNMENT);
            panel.add(iconLabel);
            panel.add(Box.createVerticalStrut(FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_VERTICAL_GAP)));
            panel.add(radio);
            return panel;
        }
    }

    private final class PlayTab extends Tab {

        private final JCheckBox playInsertingNoteCheck = new JCheckBox(
            Strings.get(Strings.LABEL_PREFS_PLAY_INSERTED_NOTE)
        );
        private final JCheckBox playSelectedNoteCheck = new JCheckBox(
            Strings.get(Strings.LABEL_PREFS_PLAY_SELECTED_NOTE)
        );

        private final TickSlider durationSlider = new TickSlider(
            SliderStep.positions(PlaybackNoteDuration.class), SliderStep.labels(PlaybackNoteDuration.class));
        private final TickSlider volumeSlider = new TickSlider(
            SliderStep.positions(PlaybackVolume.class), SliderStep.labels(PlaybackVolume.class));
        private final TickSlider tempoSlider = new TickSlider(
            SliderStep.positions(PlaybackTempo.class), SliderStep.labels(PlaybackTempo.class));

        PlayTab() {
            super(Strings.get(Strings.LABEL_PREFS_TAB_PLAY));
            build();
        }

        @Override
        protected void initContents() {
            playInsertingNoteCheck.setName(PLAY_INSERTED_NOTE_CHECK);
            playSelectedNoteCheck.setName(PLAY_SELECTED_NOTE_CHECK);
            durationSlider.setName(DURATION_SLIDER);
            volumeSlider.setName(VOLUME_SLIDER);
            tempoSlider.setName(TEMPO_SLIDER);

            add(createFeedbackSection());
            addSectionSeparator(this);
            add(createPlaybackSection());

            bindings().bindBidirectional(
                Prefs.booleanProperty(PrefsKey.PLAY_INSERTED_NOTE),
                Controls.selected(playInsertingNoteCheck)
            );

            bindings().bindBidirectional(
                Prefs.booleanProperty(PrefsKey.PLAY_SELECTED_NOTE),
                Controls.selected(playSelectedNoteCheck)
            );

            bindings().bindBidirectional(
                Prefs.choiceProperty(PrefsKey.PLAYBACK_NOTE_DURATION, PlaybackNoteDuration.class),
                Controls.tick(durationSlider),
                new Transform<>(
                    PlaybackNoteDuration::ordinal,
                    position -> SliderStep.atPosition(PlaybackNoteDuration.class, position))
            );

            bindings().bindBidirectional(
                Prefs.choiceProperty(PrefsKey.PLAYBACK_TEMPO, PlaybackTempo.class),
                Controls.tick(tempoSlider),
                new Transform<>(PlaybackTempo::ordinal, position -> SliderStep.atPosition(PlaybackTempo.class, position))
            );

            // The sliders run over step positions rather than percentages, because TickSlider
            // draws evenly spaced ticks and the volume steps are not evenly spaced. The
            // transform is that mapping, and it round-trips because the steps and the
            // positions are the same closed set counted two ways.
            var volume = Prefs.choiceProperty(PrefsKey.PLAYBACK_VOLUME, PlaybackVolume.class);
            bindings().bindBidirectional(
                volume,
                Controls.tick(volumeSlider),
                new Transform<>(PlaybackVolume::ordinal, position -> SliderStep.atPosition(PlaybackVolume.class, position))
            );

            // Applying the volume is a consequence of the change, not a second copy of it.
            bindings().onNotify(volume, () -> MidiController.setPlaybackVolume(volume.get()));
        }

        private JPanel createFeedbackSection() {
            var section = new TitledSection(
                Strings.get(Strings.LABEL_PREFS_SECTION_FEEDBACK)
            );

            section.add(playInsertingNoteCheck);
            addSeparator(section);
            section.add(playSelectedNoteCheck);

            return section;
        }

        private JPanel createPlaybackSection() {
            var section = new TitledSection(
                Strings.get(Strings.LABEL_PREFS_SECTION_PLAYBACK)
            );

            var border = (StandardTitledBorder) section.getBorder();
            border.setInsets(FlatLafProps.getInsets(FlatLafKey.DIALOG_PREFERENCES_PLAY_PLAYBACK_PADDING));

            addSliderRow(section, Strings.LABEL_PREFS_PLAYBACK_DURATION, durationSlider);
            addSliderRow(section, Strings.LABEL_PREFS_PLAYBACK_VOLUME, volumeSlider);
            addSliderRow(section, Strings.LABEL_PREFS_PLAYBACK_TEMPO, tempoSlider);

            return section;
        }

        private void addSliderRow(TitledSection section, String labelKey, TickSlider slider) {
            var gap = FlatLafProps.getInt(FlatLafKey.DIALOG_PREFERENCES_PLAY_SLIDER_GAP);

            if (section.getComponentCount() > 0) {
                section.add(Box.createVerticalStrut(gap));
                section.add(new JSeparator());
                section.add(Box.createVerticalStrut(gap));
            }

            addLabeledField(section, Strings.get(labelKey), slider, LabelPosition.TOP);
        }

    }

    private final class InstrumentsTab extends Tab {

        private final JList<String> instrumentList = new JList<>();
        private final ScaleAction scaleAction = new ScaleAction();
        private final JButton scaleButton = new JButton(scaleAction);

        // Set by the selection listener on a real selection change, so the click
        // listener below knows the bound INSTRUMENT preference already previewed
        // this click and does not preview it again.
        private boolean previewedOnSelectionChange = false;

        InstrumentsTab() {
            super(Strings.get(Strings.LABEL_PREFS_TAB_INSTRUMENTS));
            build();

            addClickListener();
        }

        @Override
        protected void initContents() {
            var panel = new JPanel(new GridBagLayout());
            var gc = new GridBagConstraints();

            var selectHintLabel = new JLabel(Strings.get(Strings.LABEL_PREFS_INSTRUMENT_SELECT_HINT));
            gc.gridx = 0;
            gc.gridy = 0;
            gc.weightx = 0.5;
            gc.weighty = 0;
            gc.fill = GridBagConstraints.NONE;
            gc.anchor = GridBagConstraints.WEST;
            var horizontalGap = FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP);
            gc.insets = new Insets(0, horizontalGap, FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_VERTICAL_GAP), 0);
            panel.add(selectHintLabel, gc);

            instrumentList.setName(INSTRUMENT_LIST);
            instrumentList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            keepSelectionNonEmpty();
            showInstruments();
            bindings().onNotify(MidiController.instruments(), this::instrumentsDidLoad);

            gc.gridx = 0;
            gc.gridy = 1;
            gc.weightx = 0.5;
            gc.weighty = 0;
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.insets = new Insets(0, 0, 0, 0);
            panel.add(new JScrollPane(instrumentList), gc);

            scaleButton.setText("\uEF4E");
            scaleButton.setFont(MusescoreIconFont.font().deriveFont(FlatLafProps.getFloat(FlatLafKey.DIALOG_PREFERENCES_INSTRUMENTS_PLAY_BUTTON_SIZE)));
            scaleButton.setMargin(FlatLafProps.getInsets(FlatLafKey.DIALOG_PREFERENCES_INSTRUMENTS_PLAY_BUTTON_PADDING));
            UIUtils.setToolTipText(scaleButton, scaleAction);

            var spaceKey = (KeyStroke) scaleAction.getValue(Action.ACCELERATOR_KEY);
            scaleButton.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(spaceKey, "playScale");
            scaleButton.getActionMap().put("playScale", scaleAction);

            var scaleButtonRow = new JPanel();
            scaleButtonRow.setLayout(new BoxLayout(scaleButtonRow, BoxLayout.X_AXIS));
            scaleButtonRow.add(scaleButton);
            var extraGap = FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_EXTRA_GAP);
            scaleButtonRow.add(Box.createHorizontalStrut(extraGap));
            scaleButtonRow.add(new JLabel(Strings.get(Strings.LABEL_PREFS_PLAY_SCALE)));

            gc.gridx = 1;
            gc.weightx = 0.5;
            gc.fill = GridBagConstraints.NONE;
            gc.anchor = GridBagConstraints.WEST;
            var buttonGap = FlatLafProps.getInt(FlatLafKey.DIALOG_PREFERENCES_INSTRUMENTS_BUTTON_GAP);
            gc.insets = new Insets(0, buttonGap, 0, 0);
            panel.add(scaleButtonRow, gc);

            add(panel, constraints);
        }

        private void showInstruments() {
            switch (MidiController.instruments().get()) {
                case InstrumentState.Loading _ -> showUnselectable(
                    new String[] {Strings.get(Strings.LABEL_PREFS_INSTRUMENTS_LOADING)});
                case InstrumentState.Unavailable _ -> showUnselectable(new String[0]);
                case InstrumentState.Loaded loaded -> showLoaded(loaded.instruments());
            }
        }

        private void showUnselectable(String[] rows) {
            instrumentList.setEnabled(false);
            instrumentList.setListData(rows);
            scaleAction.setEnabled(false);
        }

        /**
         * Reached once only, because the instrument state moves forward only.
         */
        private void showLoaded(List<Instrument> loaded) {
            instrumentList.setEnabled(true);
            instrumentList.setListData(loaded.stream().map(Instrument::name).toArray(String[]::new));
            instrumentList.setVisibleRowCount(loaded.size());
            scaleAction.setEnabled(true);

            // The list holds row numbers and the preference holds MIDI programs, so the transform
            // is that mapping. It round-trips: every stored program has a row, and the list always
            // has a selection.
            var instrument = Prefs.intProperty(PrefsKey.INSTRUMENT);
            bindings().bindBidirectional(
                instrument,
                Controls.selectedIndex(instrumentList),
                new Transform<>(
                    program -> programToIndex(loaded, program),
                    index -> indexToProgram(loaded, index))
            );

            // Previewing the instrument is a consequence of the change. Bound to the preference
            // rather than to the selection so it runs after the store has it.
            bindings().onNotify(instrument, this::previewInstrument);
        }

        private void instrumentsDidLoad() {
            showInstruments();
            repackToContent();
            instrumentList.ensureIndexIsVisible(instrumentList.getSelectedIndex());
        }

        /**
         * Every program the store can hold is a loaded one, so a program with no row is a broken
         * store, and answering row 0 would hide the disagreement.
         */
        private static int programToIndex(List<Instrument> loaded, int program) {
            for (var i = 0; i < loaded.size(); i++) {
                if (loaded.get(i).program() == program) {
                    return i;
                }
            }

            throw new IllegalStateException("No loaded instrument uses MIDI program " + program);
        }

        /**
         * @param index nullable only because the selection binding's type is, and never
         *     {@code null} while the list keeps its selection
         */
        private static int indexToProgram(List<Instrument> loaded, @Nullable Integer index) {
            if (index == null || index < 0) {
                throw new IllegalStateException("The instrument list has no selection");
            }

            return loaded.get(index).program();
        }

        /**
         * The instrument preference, which the list's selection is bound to once the instruments
         * have loaded.
         */
        private static int selectedProgram() {
            return Prefs.intProperty(PrefsKey.INSTRUMENT).get();
        }

        /**
         * Sets {@link PlaybackController}'s instrument to the clicked row's program first:
         * {@link PlayThread} reads that field, and the sync that
         * {@code PrefsDidChangeNotification} drives runs after bound views (see
         * {@code prefs.md}).
         */
        private void playSingleNoteIfNotScalePlaying() {
            if (scaleAction.isPlaying()) {
                return;
            }

            PlaybackController.setInstrument(selectedProgram());
            new PlayThread(ScaleAction.SINGLE_NOTE_PITCH).start();
        }

        @Override
        protected void tabWillShow() {
            PlaybackController.stop();

            // The selection itself is bound, so it already holds the stored instrument;
            // only scrolling it into view waits for the tab to be shown, because a list
            // that has never been laid out cannot scroll.
            instrumentList.ensureIndexIsVisible(instrumentList.getSelectedIndex());
        }

        /**
         * Declared rather than requested from {@link #tabWillShow}, which runs before the window
         * exists when the dialog is opening, where {@code requestFocusInWindow} is a no-op.
         */
        @Override
        protected JComponent getInitialFocus() {
            return instrumentList;
        }

        @Override
        protected void tabWillHide() {
            scaleAction.stop();
        }

        /**
         * Handles only a click on the already-selected row, which fires no
         * {@code ListSelectionListener}; a changed-selection click already plays through
         * {@link #previewInstrument}, and would play twice.
         */
        private void addClickListener() {
            instrumentList.addListSelectionListener(event -> previewedOnSelectionChange = true);

            instrumentList.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    var index = instrumentList.locationToIndex(e.getPoint());

                    if (index >= 0 && index == instrumentList.getSelectedIndex() && !previewedOnSelectionChange) {
                        previewInstrument();
                    }

                    previewedOnSelectionChange = false;
                }
            });
        }

        private void previewInstrument() {
            if (scaleAction.isPlaying()) {
                // Restart the scale so it is heard on the newly chosen instrument.
                scaleAction.stop();
                scaleAction.play();
            } else {
                playSingleNoteIfNotScalePlaying();
            }
        }

        /**
         * A modifier-click can deselect the chosen row, but an instrument is always chosen and no
         * program number can stand for "none".
         */
        private void keepSelectionNonEmpty() {
            instrumentList.addListSelectionListener(new ListSelectionListener() {
                private int lastSelected = 0;

                @Override
                public void valueChanged(ListSelectionEvent event) {
                    var selected = instrumentList.getSelectedIndex();

                    if (selected >= 0) {
                        lastSelected = selected;
                    } else if (instrumentList.isEnabled() && instrumentList.getModel().getSize() > 0) {
                        instrumentList.setSelectedIndex(lastSelected);
                    }
                }
            });
        }

        private class ScaleAction extends AbstractAction {

            private @Nullable MetaEventListener endListener = null;

            private static final int SCALE_VELOCITY = 70;
            private static final int SCALE_BEATS_PER_MINUTE = 120;
            private static final QuarterNotesPerMinute SCALE_TEMPO =
                QuarterNotesPerMinute.of(new BeatsPerMinute(SCALE_BEATS_PER_MINUTE), BeatUnit.CROTCHET);

            static final int SINGLE_NOTE_PITCH = 61;

            // Db major scale: Db4, Eb4, F4, Gb4, Ab4, Bb4, C5, Db5
            private static final int[] SCALE = new int[] {
                SINGLE_NOTE_PITCH, 63, 65, 66, 68, 70, 72, 73,
            };

            private @Nullable Color defaultButtonBackground;

            private boolean playing = false;

            ScaleAction() {
                putValue(NAME, Strings.get(Strings.TOOLTIP_PLAY_INSTRUMENT_TITLE));
                putValue(SHORT_DESCRIPTION, Strings.get(Strings.TOOLTIP_PLAY_INSTRUMENT));
                putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0));
            }

            boolean isPlaying() {
                return playing;
            }

            void stop() {
                if (!playing) {
                    return;
                }

                var seq = MidiController.sequencer;

                if (seq != null && seq.isRunning()) {
                    seq.stop();
                }

                if (seq != null && endListener != null) {
                    seq.removeMetaEventListener(endListener);
                    endListener = null;
                }

                setScalePlaying(false);
            }

            @Override
            public void actionPerformed(ActionEvent e) {
                var seq = MidiController.sequencer;

                if (seq == null) {
                    return;
                }

                if (seq.isRunning()) {
                    stop();
                    return;
                }

                play();
            }

            void play() {
                var seq = MidiController.sequencer;

                if (seq == null) {
                    return;
                }

                PlaybackController.applyVolumeFromPrefs();

                // Stop score playback if it's running. Waiting matters here: stopping a
                // sequencer is asynchronous, and this method loads and starts a sequence of
                // its own on that same sequencer a few lines below.
                if (PlaybackController.isPlaying()) {
                    PlaybackController.stopAndAwaitSequencer();
                }

                try {
                    seq.setSequence(buildScaleSequence(selectedProgram()));
                    seq.setTickPosition(0);

                    setScalePlaying(true);

                    endListener = message -> {
                        if (message.getType() == MidiMetaMessageTypes.END_OF_TRACK) {
                            SwingUtilities.invokeLater(() -> {
                                seq.setTickPosition(0);
                                seq.start();
                            });
                        }
                    };

                    seq.addMetaEventListener(endListener);
                    seq.start();
                } catch (InvalidMidiDataException ex) {
                    OptionDialogs.showErrorMessage(
                        getMainFrame(),
                        Strings.ALERT_TITLE_PLAYBACK_ERROR,
                        new LocalizedMessage(Strings.ERROR_SCALE_PLAY)
                    );
                }
            }

            private static Sequence buildScaleSequence(int program) throws InvalidMidiDataException {
                var sequence = new Sequence(Sequence.PPQ, MidiSequenceBuilder.PPQ, 0);
                var track = sequence.createTrack();
                var programChange = new ShortMessage();
                programChange.setMessage(
                    ShortMessage.PROGRAM_CHANGE,
                    program,
                    0
                );
                track.add(new MidiEvent(programChange, 0));
                MidiEventFactory.addTempoEvent(track, 0, SCALE_TEMPO, PlaybackTempo.PERCENT_100);

                var ticks = 0;

                for (var pitch : SCALE) {
                    var down = new ShortMessage();
                    down.setMessage(
                        ShortMessage.NOTE_ON,
                        pitch,
                        SCALE_VELOCITY
                    );
                    track.add(new MidiEvent(down, ticks));

                    ticks += MidiSequenceBuilder.PPQ / 2;
                    var up = new ShortMessage();
                    up.setMessage(
                        ShortMessage.NOTE_OFF,
                        pitch,
                        0
                    );
                    track.add(new MidiEvent(up, ticks));
                }

                return sequence;
            }

            private void setScalePlaying(boolean scalePlaying) {
                playing = scalePlaying;

                if (defaultButtonBackground == null) {
                    defaultButtonBackground = scaleButton.getBackground();
                }

                scaleButton.setBackground(
                    scalePlaying
                        ? UIManager.getColor("ToggleButton.toolbar.selectedBackground")
                        : defaultButtonBackground
                );
                scaleButton.repaint();
            }
        }
    }
}
