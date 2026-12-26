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

package songscribe.dom;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.smufl.SMuFLGlyph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * {@link KeySignatureExtent}'s promise that what a key signature draws, and the room it takes, are
 * a function of <em>both</em> keys the change runs between — never of the new key alone.
 *
 * <p>The failure this guards is the one a caller who has only the new key to hand cannot see: a
 * change measured as though nothing preceded it omits the cancelling naturals, so the column
 * reserved for it is too narrow for the run actually drawn.
 *
 * <p>The metrics the extent is measured with are pinned here too — the run of accidentals a change
 * lays out, the kerning a natural needs to clear its neighbour, and the floor
 * {@link ElementType#KEY_CHANGE} declares for a key signature whose real width only the element
 * knows. They answer one question between them, and a caller reading any of them alone would get
 * an answer the others do not agree with.
 */
class KeySignatureExtentTest extends UnitTest {

    /** Staff spaces within which two computed widths count as the same. */
    private static final double TOLERANCE_SS = 1.0e-9;

    /** The sharp key every flat key here is reached from, so the policy calls for a cancellation. */
    private static final Key CANCELLED_SHARP_KEY = Key.TWO_SHARPS;

    /** The flat key every sharp key here is reached from, for the same reason. */
    private static final Key CANCELLED_FLAT_KEY = Key.THREE_FLATS;

    @Test
    void testRestatingTheKeyAlreadyInEffectDrawsNothing() {
        var extent = new KeySignatureExtent(Key.TWO_SHARPS, Key.TWO_SHARPS);

        assertThat(extent.accidentals().accidentals()).isEmpty();
        assertThat(extent.widthSs()).isZero();
    }

    /**
     * How much room a natural leaves after itself: none, the little a corner-to-corner touch
     * needs, or the more an overlap does. The three amounts are the engraver's, and are pinned
     * against each other rather than as numbers, because what could regress is which pair of staff
     * positions falls in which band.
     */
    private enum Kerning {
        NONE,
        TOUCHING,
        OVERLAPPING
    }

    /**
     * The kerning between the natural at {@code index} of the cancellation of {@code cancelledKey}
     * and the one after it, read off the laid out run as what separates them beyond the natural's
     * ink.
     */
    private static double kerningSs(Key cancelledKey, int index) {
        var naturals = Key.NO_ACCIDENTALS.accidentalsFrom(cancelledKey).accidentals();

        return naturals.get(index + 1).xSs() - naturals.get(index).xSs()
            - Key.DrawnAccidental.inkWidthSs(SMuFLGlyph.ACCIDENTAL_NATURAL);
    }

    private static double referenceKerningSs(Kerning band) {
        return switch (band) {
            case NONE -> kerningSs(Key.SEVEN_SHARPS, 1);
            case TOUCHING -> kerningSs(Key.SEVEN_FLATS, 0);
            case OVERLAPPING -> kerningSs(Key.SEVEN_FLATS, 1);
        };
    }

    @Test
    void testTheThreeKerningBandsWidenAsTheNeighbourClosesIn() {
        assertThat(referenceKerningSs(Kerning.NONE))
            .as("a neighbour the natural's right edge clears is not pushed away at all")
            .isCloseTo(0, within(TOLERANCE_SS));

        assertThat(referenceKerningSs(Kerning.TOUCHING))
            .as("a neighbour touching at the corners is pushed away a little")
            .isGreaterThan(TOLERANCE_SS);

        assertThat(referenceKerningSs(Kerning.OVERLAPPING))
            .as("a neighbour overlapping the natural's right edge is pushed away further")
            .isGreaterThan(referenceKerningSs(Kerning.TOUCHING) + TOLERANCE_SS);
    }

    /**
     * One pair of neighbouring naturals in a cancellation.
     *
     * @param description  the case, as the test's display name
     * @param cancelledKey the key being cancelled
     * @param index        the index of the left natural of the pair
     * @param expected     the band the pair falls in
     */
    private record KerningCase(String description, Key cancelledKey, int index, Kerning expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * Every pair of neighbours a real cancellation produces. The natural's right edge and its
     * neighbour's left edge sit at different heights on the glyph, so a neighbour a given distance
     * above the natural and one the same distance below it fall in different bands.
     */
    static Stream<KerningCase> kerningCases() {
        return Stream.of(
            new KerningCase("flats B-E: a neighbor three positions above touches",
                Key.SEVEN_FLATS, 0, Kerning.TOUCHING),
            new KerningCase("flats E-A: a neighbor four positions below overlaps",
                Key.SEVEN_FLATS, 1, Kerning.OVERLAPPING),
            new KerningCase("flats A-D: a neighbor three positions above touches",
                Key.SEVEN_FLATS, 2, Kerning.TOUCHING),
            new KerningCase("flats D-G: a neighbor four positions below overlaps",
                Key.SEVEN_FLATS, 3, Kerning.OVERLAPPING),
            new KerningCase("flats G-C: a neighbor three positions above touches",
                Key.SEVEN_FLATS, 4, Kerning.TOUCHING),
            new KerningCase("flats C-F: a neighbor four positions below overlaps",
                Key.SEVEN_FLATS, 5, Kerning.OVERLAPPING),
            new KerningCase("sharps F-C: a neighbor three positions below overlaps",
                Key.SEVEN_SHARPS, 0, Kerning.OVERLAPPING),
            new KerningCase("sharps C-G: a neighbor four positions above is clear",
                Key.SEVEN_SHARPS, 1, Kerning.NONE),
            new KerningCase("sharps G-D: a neighbor three positions below overlaps",
                Key.SEVEN_SHARPS, 2, Kerning.OVERLAPPING),
            new KerningCase("sharps D-A: a neighbor three positions below overlaps",
                Key.SEVEN_SHARPS, 3, Kerning.OVERLAPPING),
            new KerningCase("sharps A-E: a neighbor four positions above is clear",
                Key.SEVEN_SHARPS, 4, Kerning.NONE),
            new KerningCase("sharps E-B: a neighbor three positions below overlaps",
                Key.SEVEN_SHARPS, 5, Kerning.OVERLAPPING));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("kerningCases")
    void testANaturalPushesItsNeighbourAwayByTheBandTheirEdgesFallIn(KerningCase testCase) {
        assertThat(kerningSs(testCase.cancelledKey(), testCase.index()))
            .isCloseTo(referenceKerningSs(testCase.expected()), within(TOLERANCE_SS));
    }

    /**
     * One key signature, as the change into it.
     *
     * @param sourceKey the key in effect before the change
     * @param newKey    the key taking effect
     */
    private record AccidentalRunCase(Key sourceKey, Key newKey) {

        @Override
        public String toString() {
            return newKey + " from " + sourceKey;
        }
    }

    /**
     * Every key, twice: once out of {@link Key#NO_ACCIDENTALS}, which is the run a staff header
     * shows, and once out of a key of the opposite type, which is the run a cancellation makes of
     * it. Driven from {@link Key#values()} so that a key added later is measured rather than
     * skipped.
     */
    static Stream<AccidentalRunCase> accidentalRunCases() {
        return Stream.of(Key.values()).flatMap(key -> Stream.of(
            new AccidentalRunCase(Key.NO_ACCIDENTALS, key),
            new AccidentalRunCase(cancellingSourceFor(key), key)));
    }

    /** A key of the opposite type to {@code key}, so the policy calls for a cancellation of it. */
    private static Key cancellingSourceFor(Key key) {
        return key.isFlatKey() ? CANCELLED_SHARP_KEY : CANCELLED_FLAT_KEY;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("accidentalRunCases")
    void testEachAccidentalAdvancesByItsOwnInkAndTheKerningItsNeighbourNeeds(
        AccidentalRunCase testCase
    ) {
        var sourceKey = testCase.sourceKey();
        var newKey = testCase.newKey();
        var run = newKey.accidentalsFrom(sourceKey);
        var accidentals = run.accidentals();

        if (sourceKey == newKey) {
            assertThat(accidentals).as("restating the key in effect draws nothing").isEmpty();
            return;
        }

        var naturalCount = cancels(sourceKey, newKey) ? sourceKey.accidentalCount() : 0;
        var ownGlyph = newKey.isFlatKey() ? SMuFLGlyph.ACCIDENTAL_FLAT : SMuFLGlyph.ACCIDENTAL_SHARP;

        assertThat(accidentals)
            .as("the cancelling naturals, then the new key's own accidentals")
            .hasSize(naturalCount + newKey.accidentalCount());

        var penXSs = 0.0;

        for (var index = 0; index < accidentals.size(); index++) {
            var accidental = accidentals.get(index);
            var isNatural = index < naturalCount;

            assertThat(accidental.glyph())
                .as("accidental %d is drawn as %s", index, isNatural ? "a natural" : "the key's own")
                .isEqualTo(isNatural ? SMuFLGlyph.ACCIDENTAL_NATURAL : ownGlyph);

            // Only the first accidental past the cancellation is pushed off the group before it.
            if (naturalCount > 0 && index == naturalCount) {
                penXSs += Key.DrawnAccidental.CANCELLATION_TO_KEY_GAP_SS;
            }

            assertThat(accidental.xSs())
                .as("accidental %d follows the ink and the kerning of those before it", index)
                .isCloseTo(penXSs, within(TOLERANCE_SS));

            // A natural is kerned only against a neighbour inside its own group: the gap that
            // separates the two groups already holds the last natural off what follows it.
            var kerningSs = index + 1 < naturalCount ? kerningSs(sourceKey, index) : 0.0;

            penXSs += Key.DrawnAccidental.inkWidthSs(accidental.glyph()) + kerningSs;
        }

        assertThat(run.widthSs()).isCloseTo(penXSs, within(TOLERANCE_SS));
        assertThat(new KeySignatureExtent(sourceKey, newKey).widthSs())
            .as("the column reserved is the run laid out")
            .isCloseTo(penXSs, within(TOLERANCE_SS));
    }

    /**
     * Whether the change from {@code sourceKey} into {@code newKey} draws cancelling naturals:
     * the policy calls for them exactly when the two keys are of different types, and
     * {@link Key#NO_ACCIDENTALS} has nothing to cancel.
     */
    private static boolean cancels(Key sourceKey, Key newKey) {
        return sourceKey != Key.NO_ACCIDENTALS
            && Integer.signum(sourceKey.fifths()) != Integer.signum(newKey.fifths());
    }

    /** The {@link #accidentalRunCases} that change the key, and so draw something. */
    static Stream<AccidentalRunCase> drawnSignatureCases() {
        return accidentalRunCases().filter(testCase -> testCase.sourceKey() != testCase.newKey());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("drawnSignatureCases")
    void testTheKeyChangeTypeReservesAFloorNoDrawnSignatureFallsUnder(AccidentalRunCase testCase) {
        var narrowestAccidentalSs = Math.min(
            Key.DrawnAccidental.inkWidthSs(SMuFLGlyph.ACCIDENTAL_FLAT),
            Key.DrawnAccidental.inkWidthSs(SMuFLGlyph.ACCIDENTAL_SHARP));

        assertThat(ElementType.KEY_CHANGE.getElementWidthSs())
            .as("the type alone knows only the narrowest signature that draws anything")
            .isCloseTo(narrowestAccidentalSs, within(TOLERANCE_SS))
            .as("so it never over-reserves for a real one")
            .isLessThanOrEqualTo(
                new KeySignatureExtent(testCase.sourceKey(), testCase.newKey()).widthSs());
    }
}
