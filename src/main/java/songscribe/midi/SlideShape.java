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

import songscribe.dom.NoteValue;

/**
 * How the pitch and the loudness of a note change during a slide. The two follow one curve.
 *
 * @param semitones     the pitch, as an offset from the pitch that the note strikes
 * @param expression    the loudness, as a share of {@link PlaybackChannel#NORMAL_EXPRESSION}, 0 to 1
 * @param curveExponent 1 slides evenly; a larger value starts slowly and ends fast
 */
record SlideShape(Ramp semitones, Ramp expression, double curveExponent) {

    /** A value that goes from {@code start} to {@code end}. */
    record Ramp(double start, double end) {

        private static Ramp constant(double value) {
            return new Ramp(value, value);
        }

        private double at(double share) {
            return start + share * (end - start);
        }

        boolean isConstant() {
            return start == end;
        }

        double largestMagnitude() {
            return Math.max(Math.abs(start), Math.abs(end));
        }
    }

    static final double NORMAL_EXPRESSION_SHARE = 1.0;

    private static final double EVEN = 1.0;

    private static final double FALL_CURVE_EXPONENT = 2.0;

    private static final int FALL_SEMITONES = 4;

    private static final double GRACE_START_EXPRESSION = 0.25;

    private static final int SIXTEENTH_TRIPLETS_PER_QUARTER = 6;

    private static final int LONGEST_GRACE_SLIDE_TICKS =
        NoteValue.TICKS_PER_QUARTER / SIXTEENTH_TRIPLETS_PER_QUARTER;

    private static final double CLOSING_SLIDE_SHARE = 0.5;

    /** The slide that ends a fall. */
    static final SlideShape FALL =
        new SlideShape(new Ramp(0, -FALL_SEMITONES), new Ramp(NORMAL_EXPRESSION_SHARE, 0), FALL_CURVE_EXPONENT);

    /**
     * The slide that ends a note with a glissando.
     *
     * @param interval semitones from the note up to the note that the glissando reaches, negative
     *     when that note is lower
     */
    static SlideShape glissando(int interval) {
        return new SlideShape(new Ramp(0, interval), Ramp.constant(NORMAL_EXPRESSION_SHARE), EVEN);
    }

    /**
     * The slide that starts a note from its grace note.
     *
     * @param interval semitones from the note up to its grace note, negative when the grace note
     *     is lower
     */
    static SlideShape fromGraceNote(int interval) {
        return new SlideShape(
            new Ramp(interval, 0), new Ramp(GRACE_START_EXPRESSION, NORMAL_EXPRESSION_SHARE), EVEN);
    }

    static int closingSlideTicks(int soundingTicks) {
        return (int) Math.round(soundingTicks * CLOSING_SLIDE_SHARE);
    }

    /**
     * @param steadyTicks how long the note holds its own pitch, before any slide that ends it
     */
    static int graceSlideTicks(int steadyTicks) {
        return Math.min(LONGEST_GRACE_SLIDE_TICKS, steadyTicks);
    }

    /**
     * @param time the share of the slide that is over, 0 to 1
     */
    double semitonesAt(double time) {
        return semitones.at(Math.pow(time, curveExponent));
    }

    /**
     * @param time the share of the slide that is over, 0 to 1
     */
    double expressionAt(double time) {
        return expression.at(Math.pow(time, curveExponent));
    }
}
