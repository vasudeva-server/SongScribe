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

package songscribe.shape;

import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import org.jspecify.annotations.Nullable;

/**
 * A level row of at least one wave of a glissando. The waves have one fixed size, and are never
 * scaled to fit a length.
 *
 * <p>The outline of the wave is the glyph {@code wiggleVibratoSmallestFast} (U+EAD0) of the font
 * Finale Maestro, Copyright (c) 2021 MakeMusic, Inc., licensed under the SIL Open Font License,
 * Version 1.1. The outline stays under that license, and not under the license in the header of this
 * file. That license requires this notice to stay.
 */
public final class WaveRow {

    private static final double FONT_UNITS_PER_EM = 1000;
    private static final double STAFF_SPACES_PER_EM = 4;
    private static final double FONT_UNITS_PER_SS = FONT_UNITS_PER_EM / STAFF_SPACES_PER_EM;

    private static final double ADVANCE_FONT_UNITS = 167;

    private static final Path2D RAW_WAVE_FONT_UNITS = buildRawWave();
    private static final Rectangle2D RAW_WAVE_BOUNDS_FONT_UNITS = RAW_WAVE_FONT_UNITS.getBounds2D();

    private static final TileAdvance ADVANCE = new TileAdvance(ADVANCE_FONT_UNITS / FONT_UNITS_PER_SS);

    /** How far the ink of a wave runs past its advance. */
    private static final double OVERHANG_SS =
        (RAW_WAVE_BOUNDS_FONT_UNITS.getWidth() - ADVANCE_FONT_UNITS) / FONT_UNITS_PER_SS;

    /** The ink starts at x = 0 and is centered on y = 0. */
    private static final Path2D.Double WAVE = buildWave();

    private final int waveCount;

    private WaveRow(int waveCount) {
        this.waveCount = waveCount;
    }

    /** @param waveCount at least 1 */
    public static WaveRow of(int waveCount) {
        return new WaveRow(waveCount);
    }

    /**
     * @param lengthSs can be negative
     * @return the row of the most waves whose ink fits in the length, or null when not one wave fits
     */
    public static @Nullable WaveRow longestIn(double lengthSs) {
        var waveCount = ADVANCE.wholeIn(lengthSs - OVERHANG_SS);

        return waveCount == 0 ? null : new WaveRow(waveCount);
    }

    /**
     * How far the ink of a turned row reaches horizontally past the two ends of the line that it is
     * centered on.
     */
    public record Overshoots(double pastStartSs, double pastEndSs) {}

    /**
     * @param direction points to the right
     * @return the overshoots of a row of any number of waves
     */
    public static Overshoots overshootsSs(UnitVector direction) {
        // Each further wave stands farther right, so the first wave alone reaches past the start and the
        // last one alone past the end. One wave is both.
        var wave = new WaveRow(1);
        var boundsSs = wave.outlineSs(new Point2D.Double(), direction).getBounds2D();

        return new Overshoots(
            -boundsSs.getMinX(), boundsSs.getMaxX() - wave.lengthSs() * direction.cosine());
    }

    /** @return the length of the ink */
    public double lengthSs() {
        return waveCount * ADVANCE.ss() + OVERHANG_SS;
    }

    /**
     * @return the outline of the row, whose ink starts at {@code start} and is centered on the line from
     *     there along {@code direction}. Consecutive waves overlap at their ends, so a shape made from it
     *     must keep its winding rule, {@link Path2D#WIND_NON_ZERO}, or the overlaps become holes.
     */
    public Path2D.Double outlineSs(Point2D.Double start, UnitVector direction) {
        var cosine = direction.cosine();
        var sine = direction.sine();

        return new Path2D.Double(
            levelOutlineSs(), new AffineTransform(cosine, sine, -sine, cosine, start.x, start.y));
    }

    private Path2D.Double levelOutlineSs() {
        var outline = new Path2D.Double(Path2D.WIND_NON_ZERO);

        for (var i = 0; i < waveCount; i++) {
            var toWave = AffineTransform.getTranslateInstance(i * ADVANCE.ss(), 0);
            outline.append(WAVE.getPathIterator(toWave), false);
        }

        return outline;
    }

    private static Path2D.Double buildWave() {
        var toStaffSpaces = new AffineTransform();
        toStaffSpaces.scale(1 / FONT_UNITS_PER_SS, 1 / FONT_UNITS_PER_SS);
        toStaffSpaces.translate(
            -RAW_WAVE_BOUNDS_FONT_UNITS.getMinX(),
            -RAW_WAVE_BOUNDS_FONT_UNITS.getCenterY());

        return new Path2D.Double(RAW_WAVE_FONT_UNITS, toStaffSpaces);
    }

    private static Path2D buildRawWave() {
        var path = new Path2D.Double(Path2D.WIND_NON_ZERO);

        path.moveTo(20, -37);
        path.curveTo(52, -37, 59, 0, 95, 0);
        path.curveTo(144, 0, 162, -25, 186, -47);
        path.lineTo(178, -62);
        path.curveTo(159, -52, 155, -52, 145, -52);
        path.curveTo(119, -52, 104, -92, 65, -92);
        path.curveTo(37, -92, 6, -74, -30, -29);
        path.lineTo(-17, -20);
        path.curveTo(-3, -31, 5, -37, 20, -37);
        path.closePath();

        return path;
    }
}
