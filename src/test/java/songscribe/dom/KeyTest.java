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
package songscribe.dom;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.engraving.StaffPosition;
import songscribe.smufl.SMuFLGlyph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A key change draws cancellation naturals when it goes between sharps and flats, or from either
 * into the key with no accidentals, and never when it starts from the key with no accidentals.
 *
 * <p>{@link Key#alterationFor} answers the corpus's recorded accidental — or
 * {@link Accidental#NATURAL} — for every pitch class, for every key. The corpus is the fifteen key
 * signatures themselves: each names the pitch classes it alters, in the order a copyist writes them.
 * The cases cross that with the whole of {@link PitchClass}, so every key is asked about every pitch
 * class it does not alter as well as every one it does.
 *
 * <p>{@link Key#signatureRunFrom} is checked for every pair of keys: which signs the run holds, how
 * they are spaced, how wide the run is, and that {@link ElementType#KEY_CHANGE} is never wider than a
 * run that draws something. The places of the signs on the staff have a corpus of their own.
 */
class KeyTest extends UnitTest {

    /** Staff spaces within which two computed widths count as the same. */
    private static final double TOLERANCE_SS = 1.0e-9;

    /**
     * One key signature: the pitch classes it alters, in writing order, and the accidental it
     * writes on each of them. {@code accidental} is unused when nothing is altered.
     */
    private record KeySignature(Key key, Accidental accidental, List<PitchClass> altered) {

        Accidental on(PitchClass pitchClass) {
            return altered.contains(pitchClass) ? accidental : Accidental.NATURAL;
        }
    }

    private record KeyAccidentalCase(Key key, PitchClass pitchClass, Accidental expected) {}

    private static final List<KeySignature> SIGNATURES = List.of(
        new KeySignature(Key.NO_ACCIDENTALS, Accidental.NATURAL, List.of()),
        sharps(Key.ONE_SHARP, PitchClass.F),
        sharps(Key.TWO_SHARPS, PitchClass.F, PitchClass.C),
        sharps(Key.THREE_SHARPS, PitchClass.F, PitchClass.C, PitchClass.G),
        sharps(Key.FOUR_SHARPS, PitchClass.F, PitchClass.C, PitchClass.G, PitchClass.D),
        sharps(Key.FIVE_SHARPS, PitchClass.F, PitchClass.C, PitchClass.G, PitchClass.D, PitchClass.A),
        sharps(Key.SIX_SHARPS,
            PitchClass.F, PitchClass.C, PitchClass.G, PitchClass.D, PitchClass.A, PitchClass.E),
        sharps(Key.SEVEN_SHARPS,
            PitchClass.F, PitchClass.C, PitchClass.G, PitchClass.D, PitchClass.A, PitchClass.E, PitchClass.B),
        flats(Key.ONE_FLAT, PitchClass.B),
        flats(Key.TWO_FLATS, PitchClass.B, PitchClass.E),
        flats(Key.THREE_FLATS, PitchClass.B, PitchClass.E, PitchClass.A),
        flats(Key.FOUR_FLATS, PitchClass.B, PitchClass.E, PitchClass.A, PitchClass.D),
        flats(Key.FIVE_FLATS, PitchClass.B, PitchClass.E, PitchClass.A, PitchClass.D, PitchClass.G),
        flats(Key.SIX_FLATS,
            PitchClass.B, PitchClass.E, PitchClass.A, PitchClass.D, PitchClass.G, PitchClass.C),
        flats(Key.SEVEN_FLATS,
            PitchClass.B, PitchClass.E, PitchClass.A, PitchClass.D, PitchClass.G, PitchClass.C, PitchClass.F)
    );

    private record KeyChange(Key source, Key target) {

        @Override
        public String toString() {
            return source + " to " + target;
        }
    }

    static Stream<KeyChange> keyChanges() {
        return Stream.of(Key.values())
            .flatMap(source -> Stream.of(Key.values()).map(target -> new KeyChange(source, target)));
    }

    private static boolean hasSharps(Key key) {
        return key.fifths() > 0;
    }

    private static boolean hasFlats(Key key) {
        return key.fifths() < 0;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChanges")
    void testAKeyChangeCancelsWhenItLeavesSharpsOrFlatsForTheOtherSideOrForNoAccidentals(KeyChange change) {
        var source = change.source();
        var target = change.target();
        var leavesSharps = hasSharps(source) && !hasSharps(target);
        var leavesFlats = hasFlats(source) && !hasFlats(target);

        assertThat(target.cancels(source)).isEqualTo(leavesSharps || leavesFlats);
    }

    static Stream<KeyChange> changesOfKey() {
        return keyChanges().filter(change -> change.source() != change.target());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChanges")
    void testARunIsEmptyAndHasNoWidthOnlyWhenTheKeyDoesNotChange(KeyChange change) {
        var run = change.target().signatureRunFrom(change.source());
        var isEmpty = run.accidentals().isEmpty();

        assertThat(isEmpty).isEqualTo(change.source() == change.target());
        assertThat(run.widthSs() == 0).isEqualTo(isEmpty);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("changesOfKey")
    void testEachAccidentalAdvancesByItsOwnInkAndTheKerningItsNeighborNeeds(KeyChange change) {
        var sourceKey = change.source();
        var newKey = change.target();
        var run = newKey.signatureRunFrom(sourceKey);
        var accidentals = run.accidentals();
        var naturalCount = newKey.cancels(sourceKey) ? sourceKey.accidentalCount() : 0;
        var ownGlyph = hasFlats(newKey) ? SMuFLGlyph.ACCIDENTAL_FLAT : SMuFLGlyph.ACCIDENTAL_SHARP;

        assertThat(accidentals)
            .as("the canceling naturals, then the new key's own accidentals")
            .hasSize(naturalCount + newKey.accidentalCount());

        var penXSs = 0.0;

        for (var i = 0; i < accidentals.size(); i++) {
            var accidental = accidentals.get(i);
            var isNatural = i < naturalCount;

            assertThat(accidental.glyph())
                .as("accidental %d is drawn as %s", i, isNatural ? "a natural" : "the key's own")
                .isEqualTo(isNatural ? SMuFLGlyph.ACCIDENTAL_NATURAL : ownGlyph);

            // Only the first accidental past the cancellation is pushed off the group before it.
            if (naturalCount > 0 && i == naturalCount) {
                penXSs += Key.DrawnAccidental.CANCELLATION_TO_KEY_GAP_SS;
            }

            assertThat(accidental.xSs())
                .as("accidental %d follows the ink and the kerning of those before it", i)
                .isCloseTo(penXSs, within(TOLERANCE_SS));

            // A natural is kerned only against a neighbor inside its own group: the gap that
            // separates the two groups already holds the last natural off what follows it.
            var kerningSs = i + 1 < naturalCount ? kerningSs(sourceKey, i) : 0.0;

            penXSs += Key.DrawnAccidental.inkWidthSs(accidental.glyph()) + kerningSs;
        }

        assertThat(run.widthSs()).isCloseTo(penXSs, within(TOLERANCE_SS));
    }

    /** How the facing edges of two neighboring naturals stand to each other. */
    private enum FacingEdges {
        CLEAR,
        TOUCHING,
        OVERLAPPING
    }

    /**
     * The kerning between the natural at {@code index} of the cancellation of {@code canceledKey}
     * and the one after it, read off the laid out run as what separates them beyond the natural's
     * ink.
     */
    private static double kerningSs(Key canceledKey, int index) {
        var naturals = Key.NO_ACCIDENTALS.signatureRunFrom(canceledKey).accidentals();

        return naturals.get(index + 1).xSs() - naturals.get(index).xSs()
            - Key.DrawnAccidental.inkWidthSs(SMuFLGlyph.ACCIDENTAL_NATURAL);
    }

    /**
     * One pair of neighboring naturals in a cancellation.
     *
     * @param index the index of the left natural of the pair
     */
    private record KerningCase(String description, Key canceledKey, int index, FacingEdges edges) {}

    /**
     * Every pair of neighbors a real cancellation produces. The natural's right edge and its
     * neighbor's left edge sit at different heights on the glyph, so a neighbor a given distance
     * above the natural and one the same distance below it fall in different groups.
     */
    private static List<KerningCase> kerningCases() {
        return List.of(
            new KerningCase("flats B-E: a neighbor three positions above touches",
                Key.SEVEN_FLATS, 0, FacingEdges.TOUCHING),
            new KerningCase("flats E-A: a neighbor four positions below overlaps",
                Key.SEVEN_FLATS, 1, FacingEdges.OVERLAPPING),
            new KerningCase("flats A-D: a neighbor three positions above touches",
                Key.SEVEN_FLATS, 2, FacingEdges.TOUCHING),
            new KerningCase("flats D-G: a neighbor four positions below overlaps",
                Key.SEVEN_FLATS, 3, FacingEdges.OVERLAPPING),
            new KerningCase("flats G-C: a neighbor three positions above touches",
                Key.SEVEN_FLATS, 4, FacingEdges.TOUCHING),
            new KerningCase("flats C-F: a neighbor four positions below overlaps",
                Key.SEVEN_FLATS, 5, FacingEdges.OVERLAPPING),
            new KerningCase("sharps F-C: a neighbor three positions below overlaps",
                Key.SEVEN_SHARPS, 0, FacingEdges.OVERLAPPING),
            new KerningCase("sharps C-G: a neighbor four positions above is clear",
                Key.SEVEN_SHARPS, 1, FacingEdges.CLEAR),
            new KerningCase("sharps G-D: a neighbor three positions below overlaps",
                Key.SEVEN_SHARPS, 2, FacingEdges.OVERLAPPING),
            new KerningCase("sharps D-A: a neighbor three positions below overlaps",
                Key.SEVEN_SHARPS, 3, FacingEdges.OVERLAPPING),
            new KerningCase("sharps A-E: a neighbor four positions above is clear",
                Key.SEVEN_SHARPS, 4, FacingEdges.CLEAR),
            new KerningCase("sharps E-B: a neighbor three positions below overlaps",
                Key.SEVEN_SHARPS, 5, FacingEdges.OVERLAPPING));
    }

    @Test
    void testNaturalsStandFartherApartAsTheirFacingEdgesClearTouchAndOverlap() {
        var clearSs = sharedKerningSs(FacingEdges.CLEAR);
        var touchingSs = sharedKerningSs(FacingEdges.TOUCHING);
        var overlappingSs = sharedKerningSs(FacingEdges.OVERLAPPING);

        assertThat(clearSs).as("clear").isCloseTo(0, within(TOLERANCE_SS));
        assertThat(touchingSs).as("touching").isGreaterThan(clearSs + TOLERANCE_SS);
        assertThat(overlappingSs).as("overlapping").isGreaterThan(touchingSs + TOLERANCE_SS);
    }

    /** The kerning of every pair whose edges stand as {@code edges}. Fails unless they all have the same. */
    private static double sharedKerningSs(FacingEdges edges) {
        var cases = kerningCases().stream().filter(testCase -> testCase.edges() == edges).toList();
        var first = cases.getFirst();
        var sharedSs = kerningSs(first.canceledKey(), first.index());

        assertThat(cases).allSatisfy(testCase ->
            assertThat(kerningSs(testCase.canceledKey(), testCase.index()))
                .as(testCase.description())
                .isCloseTo(sharedSs, within(TOLERANCE_SS)));

        return sharedSs;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("changesOfKey")
    void testTheWidthOfTheKeyChangeTypeIsAFloorThatNoRunFallsUnder(KeyChange change) {
        assertThat(ElementType.KEY_CHANGE.getElementWidthSs())
            .isLessThanOrEqualTo(change.target().signatureRunFrom(change.source()).widthSs());
    }

    /** A place on the staff in scientific pitch notation, where octave 4 starts on middle C. */
    private record Place(PitchClass pitchClass, int octave) {

        private static final Place MIDDLE_LINE = new Place(PitchClass.B, 4);

        private int stepsAboveOctaveZero() {
            return octave * PitchClass.values().length + pitchClass.ordinal();
        }

        /** Staff positions grow downward from the middle line of the treble clef. */
        StaffPosition staffPosition() {
            return new StaffPosition(MIDDLE_LINE.stepsAboveOctaveZero() - stepsAboveOctaveZero());
        }
    }

    private static final List<Place> SHARP_PLACES = List.of(
        new Place(PitchClass.F, 5), new Place(PitchClass.C, 5), new Place(PitchClass.G, 5),
        new Place(PitchClass.D, 5), new Place(PitchClass.A, 4), new Place(PitchClass.E, 5),
        new Place(PitchClass.B, 4));

    private static final List<Place> FLAT_PLACES = List.of(
        new Place(PitchClass.B, 4), new Place(PitchClass.E, 5), new Place(PitchClass.A, 4),
        new Place(PitchClass.D, 5), new Place(PitchClass.G, 4), new Place(PitchClass.C, 5),
        new Place(PitchClass.F, 4));

    /**
     * The corpus is the standard places of the signs of a key signature in the treble clef, in writing
     * order: the sharps on F5, C5, G5, D5, A4, E5 and B4, and the flats on B4, E5, A4, D5, G4, C5 and
     * F4. The naturals that cancel a signature stand in its places.
     */
    @ParameterizedTest(name = "{0}")
    @EnumSource(Key.class)
    void testEachSignStandsAtItsStandardPlaceInTheTrebleClef(Key key) {
        var places = hasFlats(key) ? FLAT_PLACES : SHARP_PLACES;
        var expected = places.stream().limit(Math.abs(key.fifths())).map(Place::staffPosition).toList();

        assertThat(staffPositionsOf(key.signatureRun())).as("the signature").isEqualTo(expected);
        assertThat(staffPositionsOf(Key.NO_ACCIDENTALS.signatureRunFrom(key)))
            .as("the naturals that cancel it")
            .isEqualTo(expected);
    }

    private static List<StaffPosition> staffPositionsOf(Key.AccidentalRun run) {
        return run.accidentals().stream().map(Key.DrawnAccidental::staffPosition).toList();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("alterationCases")
    void testAlterationForMatchesTheCorpus(KeyAccidentalCase testCase) {
        assertThat(testCase.key().alterationFor(testCase.pitchClass())).isEqualTo(testCase.expected());
    }

    @Test
    void testCorpusCoversEveryKey() {
        assertThat(SIGNATURES.stream().map(KeySignature::key))
            .containsExactlyInAnyOrder(Key.values());
    }

    @Test
    void testCorpusCoversEveryKeyAndPitchClass() {
        assertThat(alterationCases()).hasSize(Key.values().length * PitchClass.values().length);
    }

    static Stream<KeyAccidentalCase> alterationCases() {
        return SIGNATURES.stream()
            .flatMap(signature -> Stream.of(PitchClass.values())
                .map(pitchClass -> new KeyAccidentalCase(
                    signature.key(), pitchClass, signature.on(pitchClass))));
    }

    private static KeySignature sharps(Key key, PitchClass... altered) {
        return new KeySignature(key, Accidental.SHARP, List.of(altered));
    }

    private static KeySignature flats(Key key, PitchClass... altered) {
        return new KeySignature(key, Accidental.FLAT, List.of(altered));
    }
}
