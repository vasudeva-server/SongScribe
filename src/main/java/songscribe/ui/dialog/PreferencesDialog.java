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
import java.util.List;
import javax.sound.midi.InvalidMidiDataException;
import javax.swing.AbstractAction;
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
import javax.swing.UIManager;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import songscribe.Strings;
import songscribe.binding.Transform;
import songscribe.checks.TestName;
import songscribe.font.MusescoreIconFont;
import songscribe.layout.PageModel;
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
import songscribe.ui.binding.Widgets;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.TickSlider;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.MidiController.Instrument;
import songscribe.ui.playback.MidiController.InstrumentState;
import songscribe.ui.playback.NotePreview;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.playback.PlaybackVolume;
import songscribe.ui.playback.ScalePlayer;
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
    public static final String SCALE_BUTTON = "scale-button";
    public static final String SCALE_LABEL = "scale-label";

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

            bindings().bindBidirectional(
                Prefs.choiceProperty(PrefsKey.PAGE_SIZE, PageModel.Size.class),
                Controls.radioGroup(PageModel.Size.class, size -> switch (size) {
                    case LETTER -> letterRadio;
                    case A4 -> a4Radio;
                })
            );

            bindings().bindBidirectional(
                Prefs.choiceProperty(PrefsKey.UNITS, LengthUnit.class),
                Controls.radioGroup(LengthUnit.class, unit -> switch (unit) {
                    case INCHES -> inchesRadio;
                    case CENTIMETERS -> centimetersRadio;
                })
            );

            bindings().bindBidirectional(
                Prefs.choiceProperty(PrefsKey.STARTUP_ACTION, StartupAction.class),
                Controls.radioGroup(StartupAction.class, action -> switch (action) {
                    case DO_NOTHING -> doNothingRadio;
                    case SHOW_FILE_CHOOSER -> showFileChooserRadio;
                    case OPEN_MOST_RECENT -> openMostRecentRadio;
                })
            );

            // Appearance is a command rather than an assignment: switchTheme applies the
            // theme, writes the preference itself, and writes the old value back when
            // applying fails. So the group drives the command and follows the preference,
            // never writing it — which also makes a failed switch move the radio back on
            // its own, because the preference it reverts to is what the group is bound to.
            var appearance = Controls.radioGroup(Appearance.class, choice -> switch (choice) {
                case SYSTEM -> systemRadio;
                case LIGHT -> lightRadio;
                case DARK -> darkRadio;
            });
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

        private final TickSlider durationSlider = new TickSlider(SliderStep.labels(PlaybackNoteDuration.class));
        private final TickSlider volumeSlider = new TickSlider(SliderStep.labels(PlaybackVolume.class));
        private final TickSlider tempoSlider = new TickSlider(SliderStep.labels(PlaybackTempo.class));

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
                durationSlider.tickValue(),
                new Transform<>(
                    PlaybackNoteDuration::ordinal,
                    position -> SliderStep.atPosition(PlaybackNoteDuration.class, position))
            );

            bindings().bindBidirectional(
                Prefs.choiceProperty(PrefsKey.PLAYBACK_TEMPO, PlaybackTempo.class),
                tempoSlider.tickValue(),
                new Transform<>(PlaybackTempo::ordinal, position -> SliderStep.atPosition(PlaybackTempo.class, position))
            );

            bindings().bindBidirectional(
                Prefs.choiceProperty(PrefsKey.PLAYBACK_VOLUME, PlaybackVolume.class),
                volumeSlider.tickValue(),
                new Transform<>(PlaybackVolume::ordinal, position -> SliderStep.atPosition(PlaybackVolume.class, position))
            );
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

        InstrumentsTab() {
            super(Strings.get(Strings.LABEL_PREFS_TAB_INSTRUMENTS));
            build();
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
            showInstruments();
            bindings().onNotify(MidiController.instruments(), this::instrumentsDidLoad);

            gc.gridx = 0;
            gc.gridy = 1;
            gc.weightx = 0.5;
            gc.weighty = 0;
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.insets = new Insets(0, 0, 0, 0);
            panel.add(new JScrollPane(instrumentList), gc);

            scaleButton.setName(SCALE_BUTTON);

            // Before the icon is set, because Swing clears the text here, and otherwise replaces it
            // at each change of the action's name.
            scaleButton.setHideActionText(true);
            scaleButton.setText("\uEF4E");
            scaleButton.setFont(MusescoreIconFont.font().deriveFont(FlatLafProps.getFloat(FlatLafKey.DIALOG_PREFERENCES_INSTRUMENTS_PLAY_BUTTON_SIZE)));
            scaleButton.setMargin(FlatLafProps.getInsets(FlatLafKey.DIALOG_PREFERENCES_INSTRUMENTS_PLAY_BUTTON_PADDING));
            bindings().bind(this::describeScaleAction, ScalePlayer.playing());
            bindings().bind(
                Widgets.background(scaleButton),
                ScalePlayer.playing(),
                InstrumentsTab::scaleButtonBackground
            );

            var scaleLabel = new JLabel();
            scaleLabel.setName(SCALE_LABEL);
            bindings().bind(
                Widgets.labelText(scaleLabel),
                ScalePlayer.playing(),
                InstrumentsTab::scaleLabelText
            );
            UIUtils.fixWidthToWidest(scaleLabel, List.of(scaleLabelText(true), scaleLabelText(false)));

            // BoxLayout gives a component no more than its maximum width, which follows the text
            // shown until it is set.
            scaleLabel.setMaximumSize(scaleLabel.getPreferredSize());

            var spaceKey = (KeyStroke) scaleAction.getValue(Action.ACCELERATOR_KEY);
            scaleButton.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(spaceKey, "playScale");
            scaleButton.getActionMap().put("playScale", scaleAction);

            var scaleButtonRow = new JPanel();
            scaleButtonRow.setLayout(new BoxLayout(scaleButtonRow, BoxLayout.X_AXIS));
            scaleButtonRow.add(scaleButton);
            var extraGap = FlatLafProps.getInt(FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_EXTRA_GAP);
            scaleButtonRow.add(Box.createHorizontalStrut(extraGap));
            scaleButtonRow.add(scaleLabel);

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

            // A stored number that no loaded instrument has shows the default instrument, and stays
            // stored until the user selects another row.
            var programs = loaded.stream().map(Instrument::program).toList();
            var instrument = Prefs.intProperty(PrefsKey.INSTRUMENT);
            bindings().bindBidirectional(
                instrument,
                Controls.selectedIndex(instrumentList),
                new Transform<>(
                    storedNumber -> programs.indexOf(MidiController.programFor(storedNumber)),
                    index -> programs.get(index).number())
            );

            // Previewing the instrument is a consequence of the change. Bound to the preference
            // rather than to the selection so it runs after the store has it.
            bindings().onNotify(instrument, this::previewChangedInstrument);
            previewOnClickOfStoredInstrument(loaded);
        }

        private void instrumentsDidLoad() {
            showInstruments();
            repackToContent();
            instrumentList.ensureIndexIsVisible(instrumentList.getSelectedIndex());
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
            ScalePlayer.stop();
        }

        @Override
        protected void windowDidLoseFocus() {
            ScalePlayer.stop();
        }

        /**
         * A click that chooses another instrument is left to the binding of the preference, which
         * previews it, because it would otherwise play twice.
         */
        private void previewOnClickOfStoredInstrument(List<Instrument> loaded) {
            instrumentList.addMouseListener(new MouseAdapter() {

                private boolean pressedStoredInstrument = false;

                @Override
                public void mousePressed(MouseEvent e) {
                    var pressed = loaded.get(instrumentList.locationToIndex(e.getPoint()));

                    // Compared with the preference and not with the selection of the list: Swing's
                    // own listener has already selected the pressed row, but Controls.selectedIndex
                    // stores nothing until the mouse button is released.
                    pressedStoredInstrument = pressed.program().equals(MidiController.chosenProgram());
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    // A scale that plays is already heard on the stored instrument.
                    if (pressedStoredInstrument && !ScalePlayer.playing().get()) {
                        previewNote();
                    }
                }
            });
        }

        private void previewChangedInstrument() {
            if (ScalePlayer.playing().get()) {
                startScale();
            } else {
                previewNote();
            }
        }

        private static void previewNote() {
            new NotePreview(ScalePlayer.FIRST_PITCH, MidiController.chosenProgram()).start();
        }

        private void startScale() {
            try {
                ScalePlayer.start(MidiController.chosenProgram());
            } catch (InvalidMidiDataException e) {
                OptionDialogs.showErrorMessage(
                    getMainFrame(),
                    Strings.ALERT_TITLE_PLAYBACK_ERROR,
                    new LocalizedMessage(Strings.ERROR_SCALE_PLAY)
                );
            }
        }

        private static Color scaleButtonBackground(boolean scalePlaying) {
            return UIManager.getColor(
                scalePlaying ? "ToggleButton.toolbar.selectedBackground" : "Button.background");
        }

        private static String scaleLabelText(boolean scalePlaying) {
            return Strings.get(scalePlaying ? Strings.LABEL_PREFS_STOP_SCALE : Strings.LABEL_PREFS_PLAY_SCALE);
        }

        private void describeScaleAction(boolean scalePlaying) {
            scaleAction.putValue(Action.NAME, Strings.get(
                scalePlaying ? Strings.TOOLTIP_STOP_INSTRUMENT_TITLE : Strings.TOOLTIP_PLAY_INSTRUMENT_TITLE));
            scaleAction.putValue(Action.SHORT_DESCRIPTION, Strings.get(
                scalePlaying ? Strings.TOOLTIP_STOP_INSTRUMENT : Strings.TOOLTIP_PLAY_INSTRUMENT));

            // Last, because Swing puts the bare description in the tooltip when it changes.
            UIUtils.setToolTipText(scaleButton, scaleAction);
        }

        private class ScaleAction extends AbstractAction {

            ScaleAction() {
                putValue(ACCELERATOR_KEY, KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0));
            }

            @Override
            public void actionPerformed(ActionEvent e) {
                if (ScalePlayer.playing().get()) {
                    ScalePlayer.stop();
                } else {
                    startScale();
                }
            }
        }
    }
}
