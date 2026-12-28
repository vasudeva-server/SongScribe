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
import java.util.Arrays;
import java.util.List;
import javax.sound.midi.InvalidMidiDataException;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.Box;
import javax.swing.BoxLayout;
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

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.binding.Transform;
import songscribe.checks.TestName;
import songscribe.error.RuntimeError;
import songscribe.font.MusescoreIconFont;
import songscribe.layout.PageModel;
import songscribe.midi.PlaybackNoteDuration;
import songscribe.midi.PlaybackTempo;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.prefs.StartupAction;
import songscribe.ui.Appearance;
import songscribe.ui.ComponentKeyBinding;
import songscribe.ui.FlatLafKey;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.ToolTip;
import songscribe.ui.UIUtils;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Widgets;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.TickSlider;
import songscribe.ui.component.WidestTextLabel;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.MidiController.Instrument;
import songscribe.ui.playback.MidiController.InstrumentState;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.playback.PlaybackVolume;
import songscribe.ui.playback.ScalePlayer;
import songscribe.util.GraphicUtils;
import songscribe.util.LengthUnit;

/**
 * The Settings window. There is no OK/Cancel cycle and nothing to revert: an edit is stored the
 * moment it is made. A change made by anything else while the window is open moves the control that
 * shows it.
 */
@TestName("preferences")
public class PreferencesDialog extends BaseDialog {

    private static final Logger LOG = LoggerFactory.getLogger(PreferencesDialog.class);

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
        super(mainFrame, Strings.get(Strings.DIALOG_PREFERENCES_TITLE));

        var tabbedContent = createTabbedContent(new GeneralTab(), new PlayTab(), new InstrumentsTab());

        contentPanel.add(BorderLayout.CENTER, tabbedContent);
    }

    @Override
    protected int getExtraWidth() {
        return FlatLafKey.DIALOG_PREFERENCES_EXTRA_WIDTH.get();
    }

    /** The preferences of the page, of the look of the app and of its start. */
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
            addSectionGap();
            add(createAppearanceSection());
            addSectionGap();
            add(createStartupActionSection());

            bindings().bindBidirectional(
                Prefs.property(PrefsKey.PAGE_SIZE),
                Controls.radioGroup(PageModel.Size.class, size -> switch (size) {
                    case LETTER -> letterRadio;
                    case A4 -> a4Radio;
                })
            );

            bindings().bindBidirectional(
                Prefs.property(PrefsKey.UNITS),
                Controls.radioGroup(LengthUnit.class, unit -> switch (unit) {
                    case INCHES -> inchesRadio;
                    case CENTIMETERS -> centimetersRadio;
                })
            );

            bindings().bindBidirectional(
                Prefs.property(PrefsKey.STARTUP_ACTION),
                Controls.radioGroup(StartupAction.class, action -> switch (action) {
                    case DO_NOTHING -> doNothingRadio;
                    case SHOW_FILE_CHOOSER -> showFileChooserRadio;
                    case OPEN_MOST_RECENT -> openMostRecentRadio;
                })
            );

            bindings().bindBidirectional(
                Prefs.property(PrefsKey.APPEARANCE),
                Controls.radioGroup(Appearance.class, appearance -> switch (appearance) {
                    case SYSTEM -> systemRadio;
                    case LIGHT -> lightRadio;
                    case DARK -> darkRadio;
                })
            );
        }

        private JPanel createPageSizeAndUnitsRow() {
            var panel = new JPanel(new GridLayout(
                1, 2, FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_EXTRA_GAP.get(), 0
            ));
            panel.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(createPageSizeSection());
            panel.add(createMeasurementUnitsSection());
            return panel;
        }

        private JPanel createPageSizeSection() {
            var section = new TitledSection(Strings.get(Strings.LABEL_PREFS_SECTION_PAGE_SIZE));
            section.add(letterRadio);
            section.add(Gap.NORMAL.vertical());
            section.add(a4Radio);
            return section;
        }

        private JPanel createMeasurementUnitsSection() {
            var section = new TitledSection(
                Strings.get(Strings.LABEL_PREFS_SECTION_MEASUREMENT_UNITS)
            );
            section.add(inchesRadio);
            section.add(Gap.NORMAL.vertical());
            section.add(centimetersRadio);
            return section;
        }

        private JPanel createAppearanceSection() {
            var section = new TitledSection(Strings.get(Strings.LABEL_PREFS_SECTION_APPEARANCE));
            var row = new JPanel(new FlowLayout(FlowLayout.CENTER, FlatLafKey.DIALOG_PREFERENCES_GENERAL_APPEARANCE_ITEM_GAP.get(), 0));
            row.setBorder(UIUtils.spacingBorder(FlatLafKey.DIALOG_PREFERENCES_GENERAL_APPEARANCE_PADDING));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.add(createAppearanceItem("appearance-system.svg", systemRadio));
            row.add(createAppearanceItem("appearance-light.svg", lightRadio));
            row.add(createAppearanceItem("appearance-dark.svg", darkRadio));
            section.add(row);
            return section;
        }

        private JPanel createStartupActionSection() {
            var section = new TitledSection(Strings.get(Strings.LABEL_PREFS_SECTION_STARTUP_ACTION));
            section.add(new JLabel(Strings.get(Strings.LABEL_PREFS_STARTUP_ACTION_PROMPT)));
            section.add(Gap.NORMAL.vertical());
            section.add(doNothingRadio);
            section.add(Gap.NORMAL.vertical());
            section.add(showFileChooserRadio);
            section.add(Gap.NORMAL.vertical());
            section.add(openMostRecentRadio);
            return section;
        }

        private JPanel createAppearanceItem(String iconFile, JRadioButton radio) {
            var panel = new JPanel();
            panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
            var iconSize = FlatLafKey.DIALOG_PREFERENCES_GENERAL_APPEARANCE_ICON_SIZE.get();
            var iconLabel = new JLabel(GraphicUtils.getScaledSVGIcon(iconFile, iconSize));
            iconLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            iconLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            iconLabel.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (UIUtils.isLeftButton(e)) {
                        radio.doClick();
                    }
                }
            });
            radio.setAlignmentX(Component.CENTER_ALIGNMENT);
            panel.add(iconLabel);
            panel.add(Gap.NORMAL.vertical());
            panel.add(radio);
            return panel;
        }
    }

    /** The preferences of the sound of note entry, selection and playback. */
    private final class PlayTab extends Tab {

        private final JCheckBox playInsertingNoteCheck = new JCheckBox(
            Strings.get(Strings.LABEL_PREFS_PLAY_INSERTED_NOTE)
        );
        private final JCheckBox playSelectedNoteCheck = new JCheckBox(
            Strings.get(Strings.LABEL_PREFS_PLAY_SELECTED_NOTE)
        );

        private final TickSlider<PlaybackNoteDuration> durationSlider = new TickSlider<>(PlaybackNoteDuration.class);
        private final TickSlider<PlaybackVolume> volumeSlider = new TickSlider<>(PlaybackVolume.class);
        private final TickSlider<PlaybackTempo> tempoSlider = new TickSlider<>(PlaybackTempo.class);

        PlayTab() {
            super(Strings.get(Strings.LABEL_PREFS_TAB_PLAY));
        }

        @Override
        protected void initContents() {
            playInsertingNoteCheck.setName(PLAY_INSERTED_NOTE_CHECK);
            playSelectedNoteCheck.setName(PLAY_SELECTED_NOTE_CHECK);
            durationSlider.setName(DURATION_SLIDER);
            volumeSlider.setName(VOLUME_SLIDER);
            tempoSlider.setName(TEMPO_SLIDER);

            add(createFeedbackSection());
            addSectionGap();
            add(createPlaybackSection());

            bindings().bindBidirectional(
                Prefs.property(PrefsKey.PLAY_INSERTED_NOTE),
                Controls.selected(playInsertingNoteCheck)
            );

            bindings().bindBidirectional(
                Prefs.property(PrefsKey.PLAY_SELECTED_NOTE),
                Controls.selected(playSelectedNoteCheck)
            );

            bindings().bindBidirectional(
                Prefs.property(PrefsKey.PLAYBACK_NOTE_DURATION),
                durationSlider.step()
            );

            bindings().bindBidirectional(
                Prefs.property(PrefsKey.PLAYBACK_TEMPO),
                tempoSlider.step()
            );

            bindings().bindBidirectional(
                Prefs.property(PrefsKey.PLAYBACK_VOLUME),
                volumeSlider.step()
            );
        }

        private JPanel createFeedbackSection() {
            var section = new TitledSection(
                Strings.get(Strings.LABEL_PREFS_SECTION_FEEDBACK)
            );

            section.add(playInsertingNoteCheck);
            section.add(Gap.NORMAL.vertical());
            section.add(playSelectedNoteCheck);

            return section;
        }

        private JPanel createPlaybackSection() {
            var section = new TitledSection(
                Strings.get(Strings.LABEL_PREFS_SECTION_PLAYBACK),
                FlatLafKey.DIALOG_PREFERENCES_PLAY_PLAYBACK_PADDING.get()
            );

            addSliderRow(section, Strings.LABEL_PREFS_PLAYBACK_DURATION, durationSlider);
            addSliderRow(section, Strings.LABEL_PREFS_PLAYBACK_VOLUME, volumeSlider);
            addSliderRow(section, Strings.LABEL_PREFS_PLAYBACK_TEMPO, tempoSlider);

            return section;
        }

        private void addSliderRow(TitledSection section, String labelKey, TickSlider<?> slider) {
            var gap = FlatLafKey.DIALOG_PREFERENCES_PLAY_SLIDER_GAP.get();

            if (section.getComponentCount() > 0) {
                section.add(Box.createVerticalStrut(gap));
                section.add(new JSeparator());
                section.add(Box.createVerticalStrut(gap));
            }

            section.add(LabeledField.stacked(Strings.get(labelKey), slider));
        }

    }

    /** Where the user chooses the instrument and hears it. */
    private final class InstrumentsTab extends Tab {

        /** How the scale button presents itself while the scale is stopped and while it plays. */
        private enum ScaleState {
            STOPPED(new Keys(
                "Button.background",
                Strings.LABEL_PREFS_PLAY_SCALE,
                Strings.TOOLTIP_PLAY_INSTRUMENT_TITLE,
                Strings.TOOLTIP_PLAY_INSTRUMENT
            )),
            PLAYING(new Keys(
                "ToggleButton.toolbar.selectedBackground",
                Strings.LABEL_PREFS_STOP_SCALE,
                Strings.TOOLTIP_STOP_INSTRUMENT_TITLE,
                Strings.TOOLTIP_STOP_INSTRUMENT
            ));

            /** The lookup keys of one presentation. */
            private record Keys(String backgroundColor, String label, String tooltipTitle, String tooltipBody) {}

            private final Keys keys;

            ScaleState(Keys keys) {
                this.keys = keys;
            }

            static ScaleState of(boolean playing) {
                return playing ? PLAYING : STOPPED;
            }

            Color background() {
                return UIManager.getColor(keys.backgroundColor());
            }

            String labelText() {
                return Strings.get(keys.label());
            }

            String tooltipTitle() {
                return Strings.get(keys.tooltipTitle());
            }

            String tooltip() {
                return Strings.get(keys.tooltipBody());
            }
        }

        private static final KeyStroke SCALE_KEY = KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0);
        private static final double EQUAL_COLUMN_WEIGHT = 0.5;

        private final JList<String> instrumentList = new JList<>();
        private InstrumentState.@Nullable Loaded loadedState = null;
        private final ScaleAction scaleAction = new ScaleAction();
        private final JButton scaleButton = new JButton(scaleAction) {
            @Override
            public void updateUI() {
                super.updateUI();

                // Swing puts the stock background back at each change of the look and feel. The
                // constructor of JButton calls this too, so read no instance field of the tab.
                setBackground(ScaleState.of(ScalePlayer.playing().get()).background());
            }
        };

        InstrumentsTab() {
            super(Strings.get(Strings.LABEL_PREFS_TAB_INSTRUMENTS));
        }

        @Override
        protected void initContents() {
            var panel = new JPanel(new GridBagLayout());
            var gc = new GridBagConstraints();

            var selectHintLabel = new JLabel(Strings.get(Strings.LABEL_PREFS_INSTRUMENT_SELECT_HINT));
            gc.gridx = 0;
            gc.gridy = 0;
            gc.weightx = EQUAL_COLUMN_WEIGHT;
            gc.weighty = 0;
            gc.fill = GridBagConstraints.NONE;
            gc.anchor = GridBagConstraints.WEST;
            var horizontalGap = FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get();
            gc.insets = new Insets(0, horizontalGap, FlatLafKey.DIALOG_COMPONENT_VERTICAL_GAP.get(), 0);
            panel.add(selectHintLabel, gc);

            instrumentList.setName(INSTRUMENT_LIST);
            instrumentList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            showInstruments();
            bindings().onNotify(MidiController.instruments(), this::instrumentsDidLoad);

            gc.gridx = 0;
            gc.gridy = 1;
            gc.weighty = 0;
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.insets = new Insets(0, 0, 0, 0);
            panel.add(new JScrollPane(instrumentList), gc);

            scaleButton.setName(SCALE_BUTTON);

            // Before the icon is set, because Swing clears the text here, and otherwise replaces it
            // at each change of the action's name.
            scaleButton.setHideActionText(true);
            scaleButton.setText("\uEF4E");
            scaleButton.setFont(MusescoreIconFont.font().deriveFont(FlatLafKey.DIALOG_PREFERENCES_INSTRUMENTS_PLAY_BUTTON_SIZE.get()));
            scaleButton.setMargin(FlatLafKey.DIALOG_PREFERENCES_INSTRUMENTS_PLAY_BUTTON_PADDING.get());
            var scaleState = bindings().computed(() -> ScaleState.of(ScalePlayer.playing().get()));
            bindings().bind(this::describeScaleAction, scaleState);
            bindings().bind(Widgets.background(scaleButton), scaleState, ScaleState::background);

            var scaleLabel = new WidestTextLabel(
                ScaleState.STOPPED.labelText(),
                Arrays.stream(ScaleState.values()).map(ScaleState::labelText).toList()
            );
            scaleLabel.setName(SCALE_LABEL);
            bindings().bind(Widgets.labelText(scaleLabel), scaleState, ScaleState::labelText);

            new ComponentKeyBinding(
                ComponentKeyBinding.Scope.IN_FOCUSED_WINDOW, SCALE_KEY, "playScale", scaleAction
            ).bindTo(scaleButton);

            var scaleButtonRow = new JPanel();
            scaleButtonRow.setLayout(new BoxLayout(scaleButtonRow, BoxLayout.X_AXIS));
            scaleButtonRow.add(scaleButton);
            scaleButtonRow.add(Gap.LARGE.horizontal());
            scaleButtonRow.add(scaleLabel);

            gc.gridx = 1;
            gc.fill = GridBagConstraints.NONE;
            gc.anchor = GridBagConstraints.WEST;
            var buttonGap = FlatLafKey.DIALOG_PREFERENCES_INSTRUMENTS_BUTTON_GAP.get();
            gc.insets = new Insets(0, buttonGap, 0, 0);
            panel.add(scaleButtonRow, gc);

            add(panel);
        }

        private void showInstruments() {
            switch (MidiController.instruments().get()) {
                case InstrumentState.Loading _ -> showUnselectable(
                    new String[] {Strings.get(Strings.LABEL_PREFS_INSTRUMENTS_LOADING)});
                case InstrumentState.Unavailable _ -> showUnselectable(new String[0]);
                case InstrumentState.Loaded loaded -> showLoaded(loaded);
            }
        }

        private void showUnselectable(String[] rows) {
            instrumentList.setEnabled(false);
            instrumentList.setListData(rows);
            scaleAction.setEnabled(false);
        }

        /**
         * A stored program that no loaded instrument has shows the default instrument, and stays
         * stored until the user selects another row.
         *
         * <p>Call at most once: a second call sounds each preview twice.
         */
        private void showLoaded(InstrumentState.Loaded state) {
            loadedState = state;
            var loaded = state.instruments();
            instrumentList.setEnabled(true);
            instrumentList.setListData(loaded.stream().map(Instrument::name).toArray(String[]::new));
            instrumentList.setVisibleRowCount(loaded.size());
            scaleAction.setEnabled(true);

            var programs = loaded.stream().map(Instrument::program).toList();
            var instrument = Prefs.property(PrefsKey.INSTRUMENT);
            bindings().bindBidirectional(
                instrument,
                Controls.selectedIndex(instrumentList),
                new Transform<>(
                    chosen -> programs.indexOf(state.programFor(chosen)),
                    programs::get)
            );

            // Previewing the instrument is a consequence of the change. Bound to the preference
            // rather than to the selection so it runs after the store has it.
            bindings().onNotify(instrument, this::previewChangedInstrument);
            previewOnClickOfStoredInstrument(loaded);
        }

        private InstrumentState.Loaded requireLoaded() {
            var state = loadedState;

            if (state == null) {
                throw RuntimeError.exit("The Instruments tab played a sound before the instruments were loaded");
            }

            return state;
        }

        private void instrumentsDidLoad() {
            showInstruments();
            repackToContent();
        }

        @Override
        protected void tabWillShow() {
            PlaybackController.stop();
        }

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

        private void previewOnClickOfStoredInstrument(List<Instrument> loaded) {
            instrumentList.addMouseListener(new MouseAdapter() {

                private boolean pressedStoredInstrument = false;

                @Override
                public void mousePressed(MouseEvent e) {
                    var pressed = loaded.get(instrumentList.locationToIndex(e.getPoint()));

                    // Compared with the preference and not with the selection of the list: Swing's
                    // own listener has already selected the pressed row, but Controls.selectedIndex
                    // stores nothing until the mouse button is released.
                    pressedStoredInstrument = UIUtils.isLeftButton(e)
                        && pressed.program().equals(MidiController.chosenProgram());
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    // A click that chooses another instrument needs no preview here, because the
                    // change of the preference previews it. A scale that plays is already heard on
                    // the stored instrument.
                    if (UIUtils.isLeftButton(e) && pressedStoredInstrument && !ScalePlayer.playing().get()) {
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

        private void previewNote() {
            requireLoaded().preview().play(ScalePlayer.FIRST_PITCH, MidiController.chosenProgram());
        }

        private void startScale() {
            try {
                ScalePlayer.start(requireLoaded().player());
            } catch (InvalidMidiDataException e) {
                LOG.error("Failed to play the scale", e);
                OptionDialogs.showErrorMessage(
                    getMainFrame(),
                    Strings.ALERT_TITLE_PLAYBACK_ERROR,
                    LocalizedMessage.of(Strings.ERROR_SCALE_PLAY)
                );
            }
        }

        private void describeScaleAction(ScaleState scaleState) {
            scaleAction.putValue(Action.NAME, scaleState.tooltipTitle());
            scaleAction.putValue(Action.SHORT_DESCRIPTION, scaleState.tooltip());

            // Last, because Swing puts the bare description in the tooltip when it changes.
            ToolTip.describe(scaleButton, scaleAction);
        }

        /** What the user does to hear the scale and to silence it. */
        private class ScaleAction extends AbstractAction {

            ScaleAction() {
                putValue(ACCELERATOR_KEY, SCALE_KEY);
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
