/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.layout;

import java.awt.BasicStroke;
import java.awt.geom.Path2D;

import songscribe.dom.DocumentScale;

/**
 * The squiggle drawn under an annotation that a lint finding names: a sine wave stroked
 * {@value #STROKE_DOC_PX} document pixels wide with round caps, its ink top {@value #GAP_DOC_PX}
 * document pixels below the baseline of the annotation's last line. Its centerline is
 * {@value #WAVE_HEIGHT_DOC_PX} document pixels from crest to trough and covers the same distance
 * horizontally from a crest to the next trough, so one period is twice that height.
 *
 * <p>The spacing holds no room for the squiggle, so a finding never moves the score. Only a line's
 * paint extent holds it, so the squiggle under the lowest below-staff annotation is not clipped.
 */
public final class AnnotationSquiggle {

    private static final double GAP_DOC_PX = 1.0;

    private static final double STROKE_DOC_PX = 1.5;

    private static final double WAVE_HEIGHT_DOC_PX = 2.6;

    private static final int SEGMENTS_PER_PERIOD = 16;

    private static final double STROKE_WIDTH_SS = STROKE_DOC_PX / DocumentScale.PIXELS_PER_STAFF_SPACE;

    private static final double GAP_SS = GAP_DOC_PX / DocumentScale.PIXELS_PER_STAFF_SPACE;

    private static final double WAVE_HEIGHT_SS = WAVE_HEIGHT_DOC_PX / DocumentScale.PIXELS_PER_STAFF_SPACE;

    private static final double PERIOD_SS = 2.5 * WAVE_HEIGHT_SS;

    private static final double CAP_SS = STROKE_WIDTH_SS / 2;

    private static final double AMPLITUDE_SS = WAVE_HEIGHT_SS / 2;

    private static final double MIDLINE_Y_SS = GAP_SS + CAP_SS + AMPLITUDE_SS;

    private static final double SEGMENT_SS = PERIOD_SS / SEGMENTS_PER_PERIOD;

    public static final BasicStroke STROKE =
        new BasicStroke((float) STROKE_WIDTH_SS, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    private AnnotationSquiggle() {
    }

    /**
     * @return the distance from the baseline of the annotation's last line to the bottom of the
     *         squiggle's ink, in staff spaces. The baseline is never below the bottom of the box,
     *         so this distance below the box bottom holds the squiggle too.
     */
    public static double depthBelowBaselineSs() {
        return GAP_SS + WAVE_HEIGHT_SS + STROKE_WIDTH_SS;
    }

    /**
     * The centerline of the squiggle under text {@code widthSs} wide, in staff spaces, with the
     * origin at the text's left edge on its last line's baseline. Stroked with {@link #STROKE}, its
     * ink spans exactly 0 to {@code widthSs}, or one stroke width when the text is narrower than
     * that. The wave starts at its midline, rising, and stops wherever the width ends. Its ink is
     * below the baseline and never deeper than {@link #depthBelowBaselineSs()}, and it reaches that
     * depth when the wave holds a trough.
     *
     * @param widthSs the advance of the annotation's widest line
     */
    public static Path2D centerline(double widthSs) {
        var lengthSs = Math.max(0, widthSs - STROKE_WIDTH_SS);
        var segmentCount = (int) Math.ceil(lengthSs / SEGMENT_SS);
        var path = new Path2D.Double();
        path.moveTo(CAP_SS, MIDLINE_Y_SS);

        // The samples fall on a fixed grid of the period, so every crest and trough is a vertex
        // and the ink reaches its full height.
        for (var i = 1; i < segmentCount; i++) {
            var offsetSs = i * SEGMENT_SS;
            path.lineTo(CAP_SS + offsetSs, waveYSs(offsetSs));
        }

        path.lineTo(CAP_SS + lengthSs, waveYSs(lengthSs));

        return path;
    }

    private static double waveYSs(double offsetSs) {
        return MIDLINE_Y_SS - AMPLITUDE_SS * Math.sin(2 * Math.PI * offsetSs / PERIOD_SS);
    }
}
