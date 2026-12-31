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

package songscribe.engraving;

/**
 * Beam thickness and stacking geometry, in staff spaces.
 */
public final class BeamMetrics {
    /**
     * From LilyPond's {@code beam-thickness}, not the font's recommended 0.5, because beams
     * are drawn by SongScribe rather than taken from the font.
     */
    public static final double BEAM_THICKNESS_SS = 0.48;

    /**
     * From LilyPond's {@code Beam::get_beam_translation}, fewer-than-four-beams branch only:
     * SongScribe never stacks more than three beams.
     */
    public static final double BEAM_TRANSLATION_SS =
        (2 * Staff.LINE_SPACING_SS + EngravingConstants.STAFF_LINE_THICKNESS_SS - BEAM_THICKNESS_SS) / 2;

    /**
     * From LilyPond's {@code blot-diameter}.
     */
    public static final double BEAM_BLOT_DIAMETER_SS = 0.08;

    /**
     * From the center of the stem to the free end of a partial beam, from LilyPond's
     * {@code beamlet-default-length}. LilyPond's limit on that length,
     * {@code beamlet-max-length-proportion}, is not applied.
     */
    public static final double STUB_LENGTH_SS = 1.1;

    private BeamMetrics() {}

    /**
     * @param levelsIn how many beams further in than the outermost beam; 0 is the outermost beam
     * @return from the outer edge of the outermost beam to the outer edge of the beam {@code levelsIn}
     *         further in
     */
    public static double levelDistanceSs(int levelsIn) {
        return levelsIn * BEAM_TRANSLATION_SS;
    }

    /**
     * @param beamCount at least 1
     * @return from the outer edge of the first beam to the inner edge of the last; each further beam
     *         adds one {@link #BEAM_TRANSLATION_SS}
     */
    public static double beamStackHeightSs(int beamCount) {
        return BEAM_THICKNESS_SS + levelDistanceSs(beamCount - 1);
    }

    /**
     * An estimate: the beam's direction is settled before column positions exist.
     *
     * @param stackCount at least 1
     */
    public static double upwardStackBottomYSs(StaffPosition highestHead, int stackCount) {
        return highestHead.toSs() - StemMetrics.STEM_LENGTH_SS + beamStackHeightSs(stackCount);
    }
}
