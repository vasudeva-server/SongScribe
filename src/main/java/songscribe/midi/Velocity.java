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

package songscribe.midi;

import songscribe.dom.DynamicAttachment.DynamicType;

/**
 * How hard a note strikes.
 *
 * @param value 0 to {@value #MAX}
 */
public record Velocity(int value) {

    private static final int MAX = 127;

    private static final int ACCENT_BOOST = 30;

    private static final double GRACE_HOST_RATIO = 0.85;

    public Velocity {
        if (value < 0 || value > MAX) {
            throw new IllegalArgumentException("MIDI has no velocity " + value);
        }
    }

    static Velocity of(DynamicType dynamic) {
        return new Velocity((int) Math.round(MAX * dynamic.getVelocityFraction()));
    }

    Velocity accented() {
        return new Velocity(Math.min(value + ACCENT_BOOST, MAX));
    }

    /**
     * The softer strike of a note that a slide from a grace note leads into.
     */
    Velocity afterGraceNote() {
        return new Velocity((int) (value * GRACE_HOST_RATIO));
    }
}
