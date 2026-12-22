package songscribe.layout;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Direction;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.engraving.GraceNoteMetrics;
import songscribe.engraving.StemMetrics;
import songscribe.smufl.Anchor;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLMetadata;
import songscribe.smufl.StemmedNotehead;

/**
 * The stem of a note and the flag at its tip. Unless a member says otherwise, coordinates are in
 * staff spaces from the note's origin, at the center of its notehead, with Y growing downward.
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
        return noteType.isGraceNote()
            ? StemMetrics.GRACE_NOTE_STEM_LENGTH_SS
            : StemMetrics.STEM_LENGTH_SS;
    }

    /**
     * The Y of the tip of a note's stem. An {@link Beaming#UNBEAMED} note's stem is drawn to this
     * tip, and has the standard length of its type with two exceptions, neither of which applies to
     * a grace note. A {@link Beaming#BEAMED} note gets the tip of a stem of standard length, because
     * spacing needs a tip before the beam pass sets the stem; its drawn ends are those of its
     * {@link LayoutResult.StemLayout}.
     *
     * @param note must satisfy {@link ElementType#isNoteWithStem()}
     * @invariant an unbeamed stem that points toward the middle line reaches at least to the middle
     *     line
     * @invariant an unbeamed stem that
     *     {@linkplain NoteElement#stemOpposesNaturalDirection() opposes its natural direction} is
     *     shorter than standard by {@value #FORCED_SHORTEN_PER_STEP_SS} for each staff position the
     *     note is from the middle line, plus one more such step, and by no more than
     *     {@value #MAX_FORCED_SHORTEN_SS}
     */
    public static double stemTipYSs(NoteElement note, Beaming beaming) {
        var lengthSs = beaming == Beaming.BEAMED
            ? standardStemLengthSs(note.getType())
            : unbeamedStemLengthSs(note);

        return note.direction().isUp() ? -lengthSs : lengthSs;
    }

    private static double unbeamedStemLengthSs(NoteElement note) {
        var noteType = note.getType();
        var direction = note.direction();
        var standardLenSs = standardStemLengthSs(noteType);
        var lengtheningSs = 0.0;

        if (!noteType.isGraceNote()) {
            var noteYSs = note.getStaffPosition().toSs();
            var distanceTowardCenterSs = direction.isUp() ? noteYSs : -noteYSs;
            lengtheningSs = Math.max(0.0, distanceTowardCenterSs - standardLenSs);
        }

        return standardLenSs + lengtheningSs - forcedShorteningSs(note);
    }

    /**
     * @param note must satisfy {@link ElementType#isNoteWithStem()}
     */
    public static BaseStem computeBaseStem(NoteElement note) {
        var noteType = note.getType();
        var direction = note.direction();
        var isGrace = noteType.isGraceNote();
        var anchor = isGrace
            ? ElementType.graceStemUpSE(note.stemmedNotehead())
            : stemSideAnchor(note.stemmedNotehead(), direction);

        return new BaseStem(stemLeftXSs(anchor, direction), anchor.ySs());
    }

    private static double stemLeftXSs(Anchor anchor, Direction direction) {
        var anchorXSs = anchor.xSs();

        // The anchor marks the stem's RIGHT edge for up-stems (back off a full stem width) and its
        // LEFT edge for down-stems (use the anchor directly). Both leave the stem's outer edge
        // flush with the notehead's outer edge, overlapping inward by its width.
        return direction.isUp() ? anchorXSs - StemMetrics.thicknessSs() : anchorXSs;
    }

    private static Anchor stemSideAnchor(StemmedNotehead notehead, Direction direction) {
        var anchors = SMuFLMetadata.stemAnchors(notehead);

        return direction.isUp() ? anchors.stemUpSE() : anchors.stemDownNW();
    }

    /**
     * A grace flag is drawn scaled down while its stem keeps the full width, so the flag's origin
     * is moved inward to center its stem edge on the stem.
     *
     * @param stemLeftXSs the X of the stem's left edge
     * @return the X of the origin a flag glyph is drawn from, in the coordinates of
     *     {@code stemLeftXSs}
     */
    public static double flagOriginXSs(ElementType noteType, double stemLeftXSs) {
        if (!noteType.isGraceNote()) {
            return stemLeftXSs;
        }

        return stemLeftXSs + StemMetrics.thicknessSs() * (1 - GraceNoteMetrics.FLAG_SCALE) / 2;
    }

    /**
     * Spacing and dot clearance reserve this box, so the drawn flag must lie in it.
     *
     * @return the box of the flag as drawn, at {@link GraceNoteMetrics#FLAG_SCALE} for a grace
     *     note, hanging from the {@linkplain #stemTipYSs tip of the unbeamed stem}; {@code null}
     *     when the note is beamed or has no flag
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

        var glyphBBox = SMuFLMetadata.bboxSs(flagGlyph);
        var drawnBBox = noteType.isGraceNote()
            ? glyphBBox.scale(GraceNoteMetrics.FLAG_SCALE)
            : glyphBBox;

        return drawnBBox
            .translateXSs(flagOriginXSs(noteType, computeBaseStem(note).stemLeftXSs()))
            .translateYSs(stemTipYSs(note, beaming));
    }

    /**
     * @param note      must satisfy {@link ElementType#isNoteWithStem()} and not be a grace note
     * @param noteXSs   the X of the note's origin
     * @param direction the direction the stem is drawn in, which for a beamed note is the beam's
     * @return the X of the center of the stem, in the coordinates of {@code noteXSs}
     */
    public static double stemCenterXSs(NoteElement note, double noteXSs, Direction direction) {
        var stemLeftXSs = stemLeftXSs(stemSideAnchor(note.stemmedNotehead(), direction), direction);
        return noteXSs + stemLeftXSs + StemMetrics.halfWidthSs();
    }

    /**
     * @param stemLeftXSs the X of the stem's left edge
     * @param anchorYSs   the Y where the drawn stem joins the notehead
     */
    public record BaseStem(double stemLeftXSs, double anchorYSs) {}
}
