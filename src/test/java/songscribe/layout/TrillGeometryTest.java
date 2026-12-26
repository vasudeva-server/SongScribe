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

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Where the wavy line of {@link TrillGeometry#wavyLine} starts, and how many tiles it holds: the
 * number of whole tiles that fit between its start and the right edge of the extent, never
 * fewer than one, and an extent a rounding error short of a whole number holds that number.
 */
class TrillGeometryTest extends UnitTest {

    private static final double EXTENT_LEFT_XSS = 4.0;

    private static final Footprint SHORT_EXTENT = new Footprint(EXTENT_LEFT_XSS, 1);

    private static final double SIGN_ADVANCE_SS = SMuFLMetadata.advanceWidthSs(SMuFLGlyph.ORNAMENT_TRILL);

    private static final double TOLERANCE_SS = 1.0e-9;

    // Far above the rounding error of the coordinates, far below any length that shows.
    private static final double ROUNDING_SHORTFALL_TILES = 1e-12;

    /**
     * One length of line, and how many tiles it holds.
     *
     * @param description   the case, which doubles as the parameterized display name
     * @param lengthInTiles the room after the sign, in tile advances
     * @param expectedCount how many whole tiles fit, at least one
     */
    private record CountCase(String description, double lengthInTiles, int expectedCount) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<CountCase> countCases() {
        return Stream.of(
            new CountCase("room for less than one tile holds the minimum of one", 0.5, 1),
            new CountCase("room for exactly one tile holds one", 1.0, 1),
            new CountCase("room for one tile and a half holds one, the half is left over", 1.5, 1),
            new CountCase("room for exactly two tiles holds two", 2.0, 2),
            new CountCase("room for three tiles and a half holds three", 3.5, 3),
            new CountCase("room a rounding error short of two tiles holds two", 2.0 - ROUNDING_SHORTFALL_TILES, 2)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("countCases")
    void testWavyLineHoldsTheWholeTilesThatFit(CountCase testCase) {
        // Where the sign stands and which glyph the line repeats do not depend on where the extent ends.
        var tileAdvanceSs = SMuFLMetadata.advanceWidthSs(TrillGeometry.wavyLine(SHORT_EXTENT).tileGlyph());
        var lineStartXSs = TrillGeometry.signOriginXSs(SHORT_EXTENT) + SIGN_ADVANCE_SS;
        var extent = Footprint.spanning(
            EXTENT_LEFT_XSS, lineStartXSs + testCase.lengthInTiles() * tileAdvanceSs);

        var line = TrillGeometry.wavyLine(extent);

        assertThat(line.tileOriginXsSs()).hasSize(testCase.expectedCount());
    }

    @Test
    void testTheFirstTileStartsOneAdvanceOfTheSignRightOfTheOriginOfTheSign() {
        var line = TrillGeometry.wavyLine(SHORT_EXTENT);

        assertThat(line.tileOriginXsSs().getFirst())
            .isCloseTo(TrillGeometry.signOriginXSs(SHORT_EXTENT) + SIGN_ADVANCE_SS, within(TOLERANCE_SS));
    }
}
