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

import java.util.ArrayList;
import java.util.List;

import songscribe.engraving.StaffPosition;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;
import songscribe.util.Copyable;

/**
 * A key, identified by its position on the circle of fifths: negative for a flat key,
 * positive for a sharp key, zero for no accidentals.
 *
 * <p>The constants run in fifths order, so {@link #values()} is the order a key list shows the
 * user and {@link #ordinal()} tracks {@link #fifths()}.
 *
 * <p>There is no mode: every key is major, because only MusicXML SongScribe wrote is read.
 */
public enum Key implements Copyable<Key> {
    SEVEN_FLATS(-7),
    SIX_FLATS(-6),
    FIVE_FLATS(-5),
    FOUR_FLATS(-4),
    THREE_FLATS(-3),
    TWO_FLATS(-2),
    ONE_FLAT(-1),

    /**
     * A real key, not an "unset" marker; a signature is understood to be drawn <em>from</em> it
     * when nothing states what precedes it.
     */
    NO_ACCIDENTALS(0),

    ONE_SHARP(1),
    TWO_SHARPS(2),
    THREE_SHARPS(3),
    FOUR_SHARPS(4),
    FIVE_SHARPS(5),
    SIX_SHARPS(6),
    SEVEN_SHARPS(7),
    ;

    public static final int MAX_ACCIDENTAL_COUNT = 7;

    /**
     * The key a new song's line 0 starts in, and the key assumed for a document that names none.
     * Named separately from the value it holds because it states a policy rather than a key.
     */
    public static final Key DEFAULT = FIVE_FLATS;

    private static final PitchClass[] FLAT_PITCH_CLASSES =
        {PitchClass.B, PitchClass.E, PitchClass.A, PitchClass.D, PitchClass.G, PitchClass.C, PitchClass.F};
    private static final PitchClass[] SHARP_PITCH_CLASSES =
        {PitchClass.F, PitchClass.C, PitchClass.G, PitchClass.D, PitchClass.A, PitchClass.E, PitchClass.B};

    // Relative to the middle line (0 = B4), in accidental order.
    private static final int[] FLAT_STAFF_POSITIONS = {0, -3, 1, -2, 2, -1, 3};
    private static final int[] SHARP_STAFF_POSITIONS = {-4, -1, -5, -2, 1, -3, 0};

    private static final List<Key> ALL_KEYS = List.of(values());

    private static final double NATURAL_OVERLAP_KERNING_SS = 0.3;

    private static final double NATURAL_TOUCHING_KERNING_SS = 0.15;

    // LilyPond models each accidental's silhouette on a grid of half staff positions:
    // on its right side the glyph runs from its descender to its upper right corner,
    // and its left side is that same span shifted up.
    private static final int RIGHT_EDGE_DESCENDER = -6;
    private static final int RIGHT_EDGE_TOP_CORNER = 3;
    private static final int LEFT_EDGE_SHIFT = 3;

    private final int fifths;
    private final int accidentalCount;

    Key(int fifths) {
        this.fifths = fifths;
        accidentalCount = Math.abs(fifths);
    }

    /**
     * A caller reading untrusted input catches the range failure and converts it.
     */
    public static Key ofFifths(int fifths) {
        if (Math.abs(fifths) > MAX_ACCIDENTAL_COUNT) {
            throw new IllegalArgumentException(
                "fifths must be -" + MAX_ACCIDENTAL_COUNT + ".." + MAX_ACCIDENTAL_COUNT
                    + ", got " + fifths
            );
        }

        return ALL_KEYS.get(fifths + MAX_ACCIDENTAL_COUNT);
    }

    /**
     * The same immutable list is returned on every call, so a caller may keep the reference.
     */
    public static List<Key> allKeys() {
        return ALL_KEYS;
    }

    public int fifths() {
        return fifths;
    }

    @Override
    public Key copy() {
        return this;
    }

    public int accidentalCount() {
        return accidentalCount;
    }

    public boolean isFlatKey() {
        return fifths < 0;
    }

    private boolean altersPitchClass(PitchClass pitchClass) {
        // NO_ACCIDENTALS needs no guard: its count is zero, so this loop never runs.
        var pitchClasses = isFlatKey() ? FLAT_PITCH_CLASSES : SHARP_PITCH_CLASSES;

        for (var i = 0; i < accidentalCount; i++) {
            if (pitchClasses[i] == pitchClass) {
                return true;
            }
        }

        return false;
    }

    /**
     * The alteration this key applies to {@code pitchClass}: NATURAL where the key does not
     * alter it.
     */
    public Accidental alterationFor(PitchClass pitchClass) {
        return altersPitchClass(pitchClass) ? signatureAccidental() : Accidental.NATURAL;
    }

    public Accidental alterationAt(StaffPosition position) {
        return alterationFor(PitchClass.at(position.value()));
    }

    /**
     * The accidentals a key signature draws, laid out left to right.
     *
     * @param widthSs from the left edge of the run to the end of the ink of its last accidental
     */
    public record AccidentalRun(List<DrawnAccidental> accidentals, double widthSs) {}

    /**
     * One accidental of a key signature or of its cancellation, at its place in the run.
     *
     * @param xSs from the left edge of the run
     */
    public record DrawnAccidental(SMuFLGlyph glyph, StaffPosition staffPosition, double xSs) {

        /**
         * Gap from a cancellation (the run of naturals) to the key signature that follows it,
         * after LilyPond's {@code KeyCancellation} {@code space-alist} {@code extra-space} of
         * {@value}.
         */
        public static final double CANCELLATION_TO_KEY_GAP_SS = 0.5;

        /**
         * This is deliberately the width of the ink, not the font's designed advance width that
         * {@link SMuFLMetadata#advanceWidthSs} reports and the rest of the program uses.
         * LilyPond stacks key signature accidentals ink edge to ink edge; swapping in the
         * advance width would change the spacing of every key signature.
         */
        public static double inkWidthSs(SMuFLGlyph glyph) {
            return SMuFLMetadata.bboxSs(glyph).widthSs();
        }

        /** @return the box of the ink, its X from the left edge of the run and its Y from the middle staff line */
        public BBox inkBoundsSs() {
            return SMuFLMetadata.bboxSs(glyph).translateXSs(xSs).translateYSs(staffPosition.toSs());
        }
    }

    /**
     * <b>The cancellation policy</b>, this key being the one taking effect:
     *
     * <ul>
     *   <li><b>Same type, any change of count</b> — no naturals; this signature alone, which is
     *       understood to supersede the previous one.</li>
     *   <li><b>Different type</b>, including to or from {@link #NO_ACCIDENTALS} — cancellation
     *       naturals for the <em>entire</em> previous signature, then this signature.</li>
     * </ul>
     *
     * <p>The result is a (possibly empty) group of naturals followed by a (possibly empty) group of
     * sharps or flats.
     *
     * @param sourceKey the key in effect before the change
     * @return the signs to draw, left to right. The run holds no sign exactly when {@code sourceKey}
     *         is this key. Its list is immutable.
     * @invariant each sign starts where the ink of the sign before it ends, plus only the space that
     *     the next clauses name
     * @invariant between two neighboring naturals there is no extra space, a small one or a larger
     *     one, as their facing edges clear, touch or overlap
     * @invariant no other two neighboring signs of one group have extra space
     * @invariant {@link DrawnAccidental#CANCELLATION_TO_KEY_GAP_SS} alone separates the naturals from
     *     the signs that follow them
     * @invariant the width ends at the ink of the last sign
     */
    public AccidentalRun signatureRunFrom(Key sourceKey) {
        var accidentals = new ArrayList<DrawnAccidental>();
        var penXSs = 0.0;

        if (sourceKey != this) {
            if (cancels(sourceKey)) {
                penXSs = appendGroup(accidentals, sourceKey, SMuFLGlyph.ACCIDENTAL_NATURAL, penXSs);
            }

            if (this != NO_ACCIDENTALS) {
                if (!accidentals.isEmpty()) {
                    penXSs += DrawnAccidental.CANCELLATION_TO_KEY_GAP_SS;
                }

                penXSs = appendGroup(accidentals, this, accidentalGlyph(), penXSs);
            }
        }

        return new AccidentalRun(List.copyOf(accidentals), penXSs);
    }

    /**
     * Whether a change from {@code sourceKey} into this key draws cancellation naturals: true when
     * the change goes from a key with sharps to one with flats or the reverse, or from either to
     * {@link #NO_ACCIDENTALS}. {@link #NO_ACCIDENTALS} has nothing to cancel, so it is only ever
     * the target of a cancellation, never its source.
     *
     * @param sourceKey the key in effect before the change
     */
    public boolean cancels(Key sourceKey) {
        return sourceKey != NO_ACCIDENTALS && Integer.signum(sourceKey.fifths) != Integer.signum(fifths);
    }

    public AccidentalRun signatureRun() {
        return signatureRunFrom(NO_ACCIDENTALS);
    }

    /**
     * Undefined for {@link #NO_ACCIDENTALS}, which draws no accidental.
     */
    private SMuFLGlyph accidentalGlyph() {
        return signatureAccidental().glyph();
    }

    private Accidental signatureAccidental() {
        return isFlatKey() ? Accidental.FLAT : Accidental.SHARP;
    }

    /**
     * Appends the signature of {@code key}, drawn in {@code glyph}.
     *
     * @return the pen after the group
     */
    private static double appendGroup(
        List<DrawnAccidental> accidentals, Key key, SMuFLGlyph glyph, double startXSs
    ) {
        var staffPositions = key.isFlatKey() ? FLAT_STAFF_POSITIONS : SHARP_STAFF_POSITIONS;
        var penXSs = startXSs;

        for (var i = 0; i < key.accidentalCount; i++) {
            accidentals.add(new DrawnAccidental(glyph, new StaffPosition(staffPositions[i]), penXSs));
            penXSs += DrawnAccidental.inkWidthSs(glyph);

            // Only a natural has a vertical right edge to clear, and only within its own group:
            // the gap between two groups already holds them apart.
            if (glyph == SMuFLGlyph.ACCIDENTAL_NATURAL && i + 1 < key.accidentalCount) {
                penXSs += naturalKerningSs(new NaturalPair(
                    new StaffPosition(staffPositions[i]), new StaffPosition(staffPositions[i + 1])));
            }
        }

        return penXSs;
    }

    /** Two neighboring naturals of one cancellation. */
    private record NaturalPair(StaffPosition left, StaffPosition right) {}

    private static double naturalKerningSs(NaturalPair pair) {
        // SongScribe staff positions grow downward, LilyPond's grow upward.
        var upwardSp = -pair.left().value();
        var nextUpwardSp = -pair.right().value();

        var rightEdgeBottom = 2 * upwardSp + RIGHT_EDGE_DESCENDER;
        var rightEdgeTop = 2 * upwardSp + RIGHT_EDGE_TOP_CORNER;
        var nextLeftEdgeBottom = 2 * nextUpwardSp + RIGHT_EDGE_DESCENDER + LEFT_EDGE_SHIFT;
        var nextLeftEdgeTop = 2 * nextUpwardSp + RIGHT_EDGE_TOP_CORNER + LEFT_EDGE_SHIFT;

        var overlapBottom = Math.max(rightEdgeBottom, nextLeftEdgeBottom);
        var overlapTop = Math.min(rightEdgeTop, nextLeftEdgeTop);

        if (overlapTop < overlapBottom) {
            return 0;
        }

        return overlapTop > overlapBottom
            ? NATURAL_OVERLAP_KERNING_SS
            : NATURAL_TOUCHING_KERNING_SS;
    }
}
