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

import org.jspecify.annotations.Nullable;

import songscribe.binding.Property;
import songscribe.binding.ViewProperty;
import songscribe.binding.ViewProperty.WriteNotification;

/**
 * A {@link JSlider} with labeled, evenly spaced stops, whose value is the index of a stop.
 *
 * <p>{@link #tickValue} notifies at each stop that a drag reaches, not only at the end of the drag.
 */
public class TickSlider extends JSlider {

    private static final int TICK_SPACING = 1;

    private int lastReportedValue;

    private final ViewProperty<Integer> tickValue = new ViewProperty<>(
        this::getValue,
        this::setValue,
        WriteNotification.FROM_SOURCE
    );

    /**
     * @param labels one element for each stop, at least two. A {@code null} element is a stop with
     *     no label.
     */
    public TickSlider(@Nullable String[] labels) {
        super(0, labels.length - 1);

        setMajorTickSpacing(TICK_SPACING);
        setSnapToTicks(true);
        setPaintTicks(true);
        setPaintLabels(true);

        //noinspection UseOfObsoleteCollectionType -- Swing's setLabelTable uses Hashtable, so we have to use it too.
        var labelTable = new Hashtable<Integer, JLabel>();

        for (var i = 0; i < labels.length; i++) {
            if (labels[i] != null) {
                labelTable.put(i, new JLabel(labels[i]));
            }
        }

        setLabelTable(labelTable);
        lastReportedValue = getValue();

        addChangeListener(_ -> {
            var value = getValue();

            // Swing also reports the end of a drag, when the value is unchanged.
            if (value != lastReportedValue) {
                lastReportedValue = value;
                tickValue.notifyObservers();
            }
        });
    }

    public Property<Integer> tickValue() {
        return tickValue;
    }
}
