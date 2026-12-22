package songscribe.layout;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Direction;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.engraving.StemMetrics;
import songscribe.smufl.Anchor;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLMetadata;
import songscribe.smufl.StemmedNotehead;

/** Constants and stateless calculations for a note's stem and the flag at its tip. */
public final class StemGeometry {

    /** LilyPond's {@code shortening_step}, halved to ss. */
    private static final double FORCED_SHORTEN_PER_STEP_SS = 1.0 / 6.0;

    /** LilyPond's {@code 2·stem-shorten[0]}, halved to ss. */
    private static final double MAX_FORCED_SHORTEN_SS = 1.0;

    private StemGeometry() {}

    /**
     * A stem is forced when it {@linkplain NoteElement#stemOpposesNaturalDirection() opposes its
     * natural direction}, whoever turned it. An unbeamed auto stem is never shortened, and neither
     * is a grace stem.
     */
    private static double forcedShorteningSs(NoteElement note) {
        if (!note.stemOpposesNaturalDirection()) {
            return 0.0;
        }

        var shortenSs = FORCED_SHORTEN_PER_STEP_SS * (1 + Math.abs(note.getStaffPosition().value()));
        return Math.min(MAX_FORCED_SHORTEN_SS, shortenSs);
    }

    /** The length of a stem before a beam or the middle line lengthens it or a forced direction shortens it. */
    public static double stemLengthSs(ElementType noteType) {
        return noteType.isGraceNote()
            ? StemMetrics.GRACE_NOTE_STEM_LENGTH_SS
            : StemMetrics.STEM_LENGTH_SS;
    }

    /**
     * The length of an unbeamed stem, measured from the notehead's center: the
     * {@linkplain #stemLengthSs standard length}, plus the lengthening that brings a stem
     * pointing toward the middle line to the middle line (none for a grace note), minus the
     * {@linkplain #forcedShorteningSs forced shortening}.
     *
     * @param note must satisfy {@link ElementType#isNoteWithStem()}
     */
    public static double unbeamedStemLengthSs(NoteElement note) {
        var noteType = note.getType();
        var direction = note.direction();
        var standardLenSs = stemLengthSs(noteType);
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

        return new BaseStem(stemLeftXSs(anchor, direction), anchor.ySs(), stemLengthSs(noteType));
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
     * @return the X of the origin a flag glyph is drawn from. A grace flag is narrower than the
     *     stem it hangs on, so it is centered on it.
     */
    public static double flagOriginXSs(ElementType noteType, double stemLeftXSs) {
        if (!noteType.isGraceNote()) {
            return stemLeftXSs;
        }

        return stemLeftXSs + StemMetrics.thicknessSs() * (1 - ElementType.GRACE_NOTE_SCALE) / 2;
    }

    /**
     * The single source of truth for where the flag sits, so spacing reservation,
     * augmentation-dot clearance and column geometry never drift apart. In the note's local
     * coordinate space. The box's tip side lies at the tip of the unbeamed stem
     * ({@link #unbeamedStemLengthSs}), where the renderer attaches the flag.
     *
     * @return {@code null} when the note is beamed or its type has no flag glyph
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

        var stemLenSs = unbeamedStemLengthSs(note);
        var stemTipYSs = direction.isUp() ? -stemLenSs : stemLenSs;
        var glyphBBox = SMuFLMetadata.bboxSs(flagGlyph);
        var drawnBBox = noteType.isGraceNote()
            ? glyphBBox.scale(ElementType.GRACE_NOTE_SCALE)
            : glyphBBox;

        return drawnBBox
            .translateXSs(flagOriginXSs(noteType, computeBaseStem(note).stemLeftXSs()))
            .translateYSs(stemTipYSs);
    }

    /**
     * @param note    a non-grace note
     * @param noteXSs the X of the note's origin
     */
    public static double stemCenterXSs(NoteElement note, double noteXSs, Direction direction) {
        var stemLeftXSs = stemLeftXSs(stemSideAnchor(note.stemmedNotehead(), direction), direction);
        return noteXSs + stemLeftXSs + StemMetrics.halfWidthSs();
    }

    /**
     * @param stemLeftXSs relative to notehead origin
     * @param lengthSs    without beam lengthening
     */
    public record BaseStem(double stemLeftXSs, double anchorYSs, double lengthSs) {}
}
