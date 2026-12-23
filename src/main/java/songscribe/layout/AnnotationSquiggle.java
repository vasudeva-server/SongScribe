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

import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;

/**
 * The wavy line drawn under the last line of an annotation that a lint finding names.
 */
public final class AnnotationSquiggle {

    private static final DocPx GAP = new DocPx(1.0);

    private static final DocPx STROKE_WIDTH = new DocPx(1.5);

    private static final DocPx WAVE_HEIGHT = new DocPx(2.6);

    private static final int SEGMENTS_PER_PERIOD = 16;

    private static final double PERIOD_PER_WAVE_HEIGHT = 2.5;

    private static final double STROKE_WIDTH_SS = DocumentScale.toSs(STROKE_WIDTH).value();

    private static final double GAP_SS = DocumentScale.toSs(GAP).value();

    private static final double WAVE_HEIGHT_SS = DocumentScale.toSs(WAVE_HEIGHT).value();

    private static final double PERIOD_SS = PERIOD_PER_WAVE_HEIGHT * WAVE_HEIGHT_SS;

    private static final double CAP_SS = STROKE_WIDTH_SS / 2;

    private static final double AMPLITUDE_SS = WAVE_HEIGHT_SS / 2;

    private static final double MIDLINE_BELOW_BASELINE_SS = GAP_SS + CAP_SS + AMPLITUDE_SS;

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
     * The centerline of the squiggle of {@code annotation}, in staff spaces, with the origin at the
     * top-left corner of the block. Stroked with {@link #STROKE}, its ink spans exactly the width of
     * the block, or one stroke width when the block is narrower than that. Its ink is below the
     * baseline of the last line and never deeper than {@link #depthBelowBaselineSs()}, and it reaches
     * that depth when the wave holds a trough.
     */
    public static Path2D centerline(TextBlock annotation) {
        var midlineYSs = annotation.lastBaselineOffsetSs() + MIDLINE_BELOW_BASELINE_SS;
        var lengthSs = Math.max(0, annotation.widthSs() - STROKE_WIDTH_SS);
        var segmentCount = (int) Math.ceil(lengthSs / SEGMENT_SS);
        var path = new Path2D.Double();
        path.moveTo(CAP_SS, midlineYSs);

        // The samples fall on a fixed grid of the period, so every crest and trough is a vertex
        // and the ink reaches its full height.
        for (var i = 1; i < segmentCount; i++) {
            var offsetSs = i * SEGMENT_SS;
            path.lineTo(CAP_SS + offsetSs, midlineYSs - waveRiseSs(offsetSs));
        }

        path.lineTo(CAP_SS + lengthSs, midlineYSs - waveRiseSs(lengthSs));

        return path;
    }

    private static double waveRiseSs(double offsetSs) {
        return AMPLITUDE_SS * Math.sin(2 * Math.PI * offsetSs / PERIOD_SS);
    }
}
