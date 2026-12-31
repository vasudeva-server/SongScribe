package songscribe.layout;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Direction;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.engraving.NotePartScales;
import songscribe.engraving.StemMetrics;
import songscribe.smufl.Anchor;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLMetadata;

/**
 * The stem of a note and the flag at its tip. Unless a member says otherwise, coordinates are in
 * staff spaces from the note's origin.
 */
public final class StemGeometry {

    /** LilyPond's {@code shortening_step}, halved to staff spaces. */
    public static final double FORCED_SHORTEN_PER_STEP_SS = 1.0 / 6.0;

    /** LilyPond's {@code 2·stem-shorten[0]}, halved to staff spaces. */
    public static final double MAX_FORCED_SHORTEN_SS = 1.0;

    private StemGeometry() {}

    private static double forcedShorteningSs(NoteElement note) {
        if (!note.stemOpposesNaturalDirection()) {
            return 0.0;
        }

        var shortenSs = FORCED_SHORTEN_PER_STEP_SS * (1 + Math.abs(note.getStaffPosition().value()));
        return Math.min(MAX_FORCED_SHORTEN_SS, shortenSs);
    }

    private static double standardStemLengthSs(ElementType noteType) {
        return StemMetrics.standardLengthSs(noteType.partScales());
    }

    /**
     * The Y of the tip of the stem of a note that no beam joins, where the stem is drawn to. The
     * stem has the standard length of the note's type with two exceptions, neither of which applies
     * to a grace note.
     *
     * @param note must satisfy {@link ElementType#isNoteWithStem()}
     * @invariant a stem that points toward the middle line reaches at least to the middle line
     * @invariant a stem that
     *     {@linkplain NoteElement#stemOpposesNaturalDirection() opposes its natural direction} is
     *     shorter than standard by {@value #FORCED_SHORTEN_PER_STEP_SS} for each staff position the
     *     note is from the middle line, plus one more such step, and by no more than
     *     {@value #MAX_FORCED_SHORTEN_SS}
     */
    public static double unbeamedStemTipYSs(NoteElement note) {
        return tipYSs(note, unbeamedStemLengthSs(note));
    }

    /**
     * The tip of a stem of the standard length of the note's type. No beam has set the stem yet, so
     * this is not where a beamed stem is drawn.
     *
     * @param note must satisfy {@link ElementType#isNoteWithStem()}
     */
    public static double standardStemTipYSs(NoteElement note) {
        return tipYSs(note, standardStemLengthSs(note.getType()));
    }

    private static double tipYSs(NoteElement note, double lengthSs) {
        return note.direction().ySign() * lengthSs;
    }

    private static double unbeamedStemLengthSs(NoteElement note) {
        var noteType = note.getType();
        var direction = note.direction();
        var standardLenSs = standardStemLengthSs(noteType);
        var lengtheningSs = 0.0;

        if (!noteType.isGraceNote()) {
            var noteYSs = note.getStaffPosition().toSs();
            var distanceTowardCenterSs = -direction.ySign() * noteYSs;
            lengtheningSs = Math.max(0.0, distanceTowardCenterSs - standardLenSs);
        }

        return standardLenSs + lengtheningSs - forcedShorteningSs(note);
    }

    /**
     * @param note must satisfy {@link ElementType#isNoteWithStem()}
     */
    public static BaseStem computeBaseStem(NoteElement note) {
        var direction = note.direction();
        var anchor = stemSideAnchor(note, direction);

        return new BaseStem(stemLeftXSs(anchor, direction), anchor.ySs());
    }

    private static double stemLeftXSs(Anchor anchor, Direction direction) {
        var anchorXSs = anchor.xSs();

        // The anchor marks the stem's RIGHT edge for up-stems (back off a full stem width) and its
        // LEFT edge for down-stems (use the anchor directly). Both leave the stem's outer edge
        // flush with the notehead's outer edge, overlapping inward by its width.
        return direction.isUp() ? anchorXSs - StemMetrics.thicknessSs() : anchorXSs;
    }

    private static Anchor stemSideAnchor(NoteElement note, Direction direction) {
        var anchors = SMuFLMetadata.stemAnchors(note.stemmedNotehead());
        var anchor = direction.isUp() ? anchors.stemUpSE() : anchors.stemDownNW();

        return anchor.scale(note.getType().partScales().head());
    }

    /**
     * @param note its type satisfies {@link ElementType#isNoteWithStem()}
     * @return the X of the origin the note's flag glyph is drawn from, from the note's origin
     */
    public static double flagOriginXSs(NoteElement note) {
        return flagOriginXSs(note.getType(), computeBaseStem(note).stemLeftXSs());
    }

    private static double flagOriginXSs(ElementType noteType, double stemLeftXSs) {
        // The flag is drawn at its share of the full size but the stem keeps the full width, so the
        // stem edge of the flag is centered on the stem.
        return stemLeftXSs + StemMetrics.thicknessSs() * (1 - noteType.partScales().flag()) / 2;
    }

    /**
     * Spacing and dot clearance reserve this box, so the drawn flag must lie in it.
     *
     * @return the box of the flag as drawn, at the {@link NotePartScales#flag()} of the note's type,
     *     hanging from the {@linkplain #unbeamedStemTipYSs tip of the unbeamed stem}; {@code null} when the
     *     note is beamed or has no flag
     */
    @Nullable
    public static BBox flagBBoxLocalSs(NoteElement note, Beaming beaming) {
        var noteType = note.getType();

        if (beaming == Beaming.BEAMED) {
            return null;
        }

        var direction = note.direction();
        var flagGlyph = noteType.getFlagGlyph(direction);

        if (flagGlyph == null) {
            return null;
        }

        return SMuFLMetadata.bboxSs(flagGlyph)
            .scale(noteType.partScales().flag())
            .translateXSs(flagOriginXSs(note))
            .translateYSs(unbeamedStemTipYSs(note));
    }

    /**
     * @param note      must satisfy {@link ElementType#isNoteWithStem()}
     * @param noteXSs   the X of the note's origin
     * @param direction the direction the stem is drawn in, which for a beamed note is the beam's
     * @return the X of the center of the stem, in the coordinates of {@code noteXSs}
     */
    public static double stemCenterXSs(NoteElement note, double noteXSs, Direction direction) {
        return stemFootprint(note, noteXSs, direction).xSs() + StemMetrics.halfWidthSs();
    }

    /**
     * @param note      must satisfy {@link ElementType#isNoteWithStem()}
     * @param noteXSs   the X of the note's origin
     * @param direction the direction the stem is drawn in, which for a beamed note is the beam's
     * @return from the left to the right edge of the stem, in the coordinates of {@code noteXSs}
     */
    static Footprint stemFootprint(NoteElement note, double noteXSs, Direction direction) {
        var stemLeftXSs = stemLeftXSs(stemSideAnchor(note, direction), direction);

        return new Footprint(noteXSs + stemLeftXSs, StemMetrics.thicknessSs());
    }

    /**
     * @param stemLeftXSs the X of the stem's left edge
     * @param anchorYSs   the Y where the drawn stem joins the notehead
     */
    public record BaseStem(double stemLeftXSs, double anchorYSs) {}
}
