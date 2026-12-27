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
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.binding.Property;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;
import songscribe.dom.TextRule;
import songscribe.ui.FlatLafKey;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Widgets;
import songscribe.ui.component.BeatUnitCellRenderer;
import songscribe.ui.component.NumericRange;
import songscribe.ui.component.NumericSpinner;

/**
 * The tempo controls of a dialog.
 *
 * <p>The note-type combo and the BPM spinner stay enabled while the "show only description"
 * checkbox is checked. {@link Tempo#beat()} is the beat that beams group against and that tuplets
 * are measured in, and {@link Tempo#quarterNotesPerMinute()} drives MIDI playback. Neither depends
 * on the metronome mark being drawn.
 *
 * <p>The "show only description" checkbox is disabled while the description has no
 * {@linkplain TextRule#hasVisibleText visible text}, and {@code (none)} cannot be chosen while the
 * checkbox is checked, because a tempo that shows only its description needs one.
 */
class TempoSection extends JPanel {

    static final String TEMPO_TYPE_COMBO = "tempo-type-combo";
    static final String TEMPO_SPINNER = "tempo-spinner";
    static final String TEMPO_DESCRIPTION_COMBO = "tempo-description-combo";
    static final String TEMPO_SHOW_ONLY_DESCRIPTION = "tempo-show-only-description";

    private final JComboBox<BeatUnit> tempoTypeCombo;
    private final NumericSpinner tempoSpinner = new NumericSpinner(
        new NumericRange.Bounds(BeatsPerMinute.MIN, BeatsPerMinute.MAX),
        Tempo.DEFAULT.beatsPerMinute().value()
    );
    private final OtherValueComboBox tempoDescriptionCombo;
    private final JCheckBox showOnlyDescriptionCheckBox;

    private final Property<BeatUnit> beat;
    private final Property<Integer> beatsPerMinute;
    private final Property<String> tempoDescription;
    private final Property<Boolean> showOnlyDescription;

    /**
     * @param promptOpener opens the prompt of the {@code Other…} row for the combo it is given
     * @param bindings     disposed with the dialog that shows this section
     * @param fileNames    resource file names from which to load description values
     */
    TempoSection(Consumer<OtherValueComboBox> promptOpener, Bindings bindings, List<String> fileNames) {
        tempoTypeCombo = BeatUnitCellRenderer.createCombo();
        tempoTypeCombo.setName(TEMPO_TYPE_COMBO);
        tempoSpinner.setName(TEMPO_SPINNER);

        showOnlyDescriptionCheckBox = new JCheckBox(
            Strings.get(Strings.DIALOG_TEMPO_SHOW_ONLY_DESCRIPTION)
        );
        showOnlyDescriptionCheckBox.setName(TEMPO_SHOW_ONLY_DESCRIPTION);

        tempoDescriptionCombo = new OtherValueComboBox(
            promptOpener,
            OtherValueComboBox.EmptyChoice.OFFERED,
            fileNames
        );
        tempoDescriptionCombo.setName(TEMPO_DESCRIPTION_COMBO);

        beat = Controls.selectedItem(tempoTypeCombo);
        beatsPerMinute = tempoSpinner.committedValue();
        tempoDescription = Controls.selectedItem(tempoDescriptionCombo);
        showOnlyDescription = Controls.selected(showOnlyDescriptionCheckBox);

        setLayout(new GridBagLayout());
        setAlignmentX(Component.LEFT_ALIGNMENT);

        var gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 0, FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP.get());
        gbc.anchor = GridBagConstraints.WEST;
        add(tempoTypeCombo, gbc);

        gbc.gridx += 1;
        add(new JLabel("="), gbc);

        gbc.gridx += 1;
        add(tempoSpinner, gbc);

        gbc.gridx += 1;
        add(tempoDescriptionCombo, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.gridwidth = 4;
        gbc.insets = new Insets(FlatLafKey.DIALOG_COMPONENT_VERTICAL_EXTRA_GAP.get(), 0, 0, 0);
        add(showOnlyDescriptionCheckBox, gbc);

        // The two directions of one rule: a text-only marking needs text, so neither control
        // may be moved into the state where the other one leaves it with none.
        bindings.bind(
            Widgets.enabled(showOnlyDescriptionCheckBox),
            tempoDescription,
            TempoMarking.TextOnly::accepts
        );
        bindings.bind(
            tempoDescriptionCombo::setEmptyChoiceSelectable,
            showOnlyDescription,
            textOnly -> !textOnly
        );

        // After the bindings, which settle both controls as they are declared. A cap taken
        // before them would be a cap on a layout that no longer holds.
        setMaximumSize(getPreferredSize());
    }

    void setTempo(Tempo tempo) {
        var marking = tempo.marking();

        beat.set(tempo.beat());
        beatsPerMinute.set(tempo.beatsPerMinute().value());
        tempoDescription.set(marking.description());
        showOnlyDescription.set(marking instanceof TempoMarking.TextOnly);
    }

    /**
     * @return the tempo the four controls describe. Its marking is a
     *         {@link TempoMarking.TextOnly} while the "show only description" checkbox is
     *         checked, and a {@link TempoMarking.Metronome} otherwise.
     */
    Tempo getTempo() {
        var description = tempoDescription.get();
        var marking = showOnlyDescription.get()
            ? new TempoMarking.TextOnly(description)
            : (TempoMarking) new TempoMarking.Metronome(description);

        return new Tempo(beat.get(), new BeatsPerMinute(beatsPerMinute.get()), marking);
    }
}
