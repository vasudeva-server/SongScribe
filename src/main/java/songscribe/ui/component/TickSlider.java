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

package songscribe.ui.component;

import java.util.Hashtable;
import javax.swing.JLabel;
import javax.swing.JSlider;

import songscribe.binding.Property;
import songscribe.binding.ViewProperty;
import songscribe.binding.ViewProperty.WriteNotification;
import songscribe.prefs.SliderStep;

/**
 * A {@link JSlider} with labeled, evenly spaced stops, one for each step of a {@link SliderStep}
 * enum.
 */
public class TickSlider<E extends Enum<E> & SliderStep> extends JSlider {

    private static final int TICK_SPACING = 1;

    private final E[] steps;

    private int lastReportedValue;

    private final ViewProperty<E> step = new ViewProperty<>(
        this::currentStep,
        this::moveTo,
        WriteNotification.FROM_SOURCE
    );

    public TickSlider(Class<E> stepType) {
        this(stepType.getEnumConstants());
    }

    private TickSlider(E[] steps) {
        super(0, steps.length - 1);
        this.steps = steps;

        setMajorTickSpacing(TICK_SPACING);
        setSnapToTicks(true);
        setPaintTicks(true);

        //noinspection UseOfObsoleteCollectionType -- Swing's setLabelTable uses Hashtable, so we have to use it too.
        var labelTable = new Hashtable<Integer, JLabel>();

        for (var sliderStep : steps) {
            var label = sliderStep.label();

            if (label != null) {
                labelTable.put(sliderStep.ordinal(), new JLabel(label));
            }
        }

        setLabelTable(labelTable);
        // Enabled first, JSlider would build number labels that stay registered as its listeners.
        setPaintLabels(true);
        lastReportedValue = getValue();

        addChangeListener(_ -> {
            var value = getValue();

            // Swing also reports the end of a drag, when the value is unchanged.
            if (value != lastReportedValue) {
                lastReportedValue = value;
                step.notifyObservers();
            }
        });
    }

    /** Notifies at each stop that a drag reaches, not only at the end of the drag. */
    public Property<E> step() {
        return step;
    }

    private E currentStep() {
        return steps[getValue()];
    }

    private void moveTo(E target) {
        setValue(target.ordinal());
    }
}
