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

import java.util.HashSet;
import java.util.Hashtable;
import java.util.Set;
import javax.swing.JLabel;
import javax.swing.JSlider;

import org.jspecify.annotations.Nullable;

import songscribe.binding.Property;
import songscribe.binding.ViewProperty;
import songscribe.binding.ViewProperty.WriteNotification;

/**
 * A {@link JSlider} that reports a change only when its value lands on a tick stop, during drag
 * too, since {@code mouseReleased} is not delivered when the mouse is released outside the
 * parent window.
 *
 * <p>The reporting route is {@link #tickValue}. A {@link #setValue} made straight to the slider
 * notifies that property only when the value is a stop.
 */
public class TickSlider extends JSlider {

    private final Set<Integer> stopSet;
    private final int[] stops;
    private int lastCommittedValue;

    // FROM_WRITE, because setSnappedValue suppresses the report of the change listener.
    private final ViewProperty<Integer> tickValue = new ViewProperty<>(
        this::getValue,
        this::setSnappedValue,
        WriteNotification.FROM_WRITE
    );

    /**
     * @param stops valid tick positions: at least two, ascending, and evenly spaced.
     *     None of that is checked, and a violation misdraws the slider rather than
     *     failing. A domain with unevenly spaced values is bound through the stop
     *     <i>positions</i> and a conversion.
     * @param labels null entries have no label
     */
    public TickSlider(int[] stops, @Nullable String[] labels) {
        super(stops[0], stops[stops.length - 1]);

        this.stops = stops;
        stopSet = new HashSet<>();

        for (var stop : stops) {
            stopSet.add(stop);
        }

        var tickSpacing = stops[1] - stops[0];
        setMajorTickSpacing(tickSpacing);
        setSnapToTicks(true);
        setPaintTicks(true);
        setPaintLabels(true);

        //noinspection UseOfObsoleteCollectionType -- Swing's setLabelTable uses Hashtable, so we have to use it too.
        var labelTable = new Hashtable<Integer, JLabel>();

        for (var i = 0; i < stops.length; i++) {
            if (labels[i] != null) {
                labelTable.put(stops[i], new JLabel(labels[i]));
            }
        }

        setLabelTable(labelTable);
        lastCommittedValue = getValue();

        addChangeListener(_ -> {
            var value = getValue();

            if (stopSet.contains(value) && value != lastCommittedValue) {
                lastCommittedValue = value;
                tickValue.notifyObservers();
            }
        });
    }

    /**
     * Notifies on a landing on a stop, not on every pixel of a drag. A value that is not a stop
     * lands on the nearest one, by {@link #nearestStopIndex}.
     */
    public Property<Integer> tickValue() {
        return tickValue;
    }

    private void setSnappedValue(int value) {
        var closest = stops[nearestStopIndex(stops, value)];

        // Suppresses the report the change listener would otherwise make when setValue
        // moves the slider.
        lastCommittedValue = closest;
        setValue(closest);
    }

    /**
     * Static because a stored preference on a different scale is mapped to a stop index without
     * a slider; {@link #tickValue} uses the same snap.
     *
     * <p>A value below the first stop or above the last answers that end's position, so the
     * result is always a real index.
     *
     * <p><strong>A tie goes to the lower position.</strong>
     *
     * @param stops ascending and non-empty
     */
    public static int nearestStopIndex(int[] stops, int value) {
        var closestIndex = 0;
        var minDist = Math.abs(value - stops[0]);

        for (var i = 1; i < stops.length; i++) {
            var dist = Math.abs(value - stops[i]);

            if (dist < minDist) {
                minDist = dist;
                closestIndex = i;
            }
        }

        return closestIndex;
    }
}
