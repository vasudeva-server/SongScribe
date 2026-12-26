package songscribe.layout;

import org.jspecify.annotations.Nullable;

import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.engraving.LedgerLine;
import songscribe.smufl.BBox;

/**
 * The notehead of a note, its ledger lines, and what is centered over it. Unless a member says
 * otherwise, coordinates are in staff spaces from the note's origin.
 */
public final class NoteGeometry {

    private NoteGeometry() {}

    /** The X span of one ledger line. */
    public record LedgerExtentSs(double leftSs, double rightSs) {}

    /**
     * The ledger lines of one note.
     *
     * @param baseExtentSs       the span of a ledger line that no accidental shortens
     * @param accidentalBoundsSs the box of the note's drawn accidental, which shortens the ledger
     *                           lines beside it, or {@code null} when the note draws none
     */
    public record LedgerLineGeometry(
        LedgerExtentSs baseExtentSs,
        @Nullable BBox accidentalBoundsSs,
        double headLeftSs
    ) {
        /**
         * A ledger line beside the accidental is shortened so that it does not run into it, which
         * is LilyPond's per-head accidental shortening.
         *
         * @param yOffsetSs the Y of the ledger line from the note's origin
         * @return {@link #baseExtentSs}, except for a line within the height of the accidental's
         *     box, edges included: its left edge is then no further left than midway between the
         *     accidental and the notehead
         */
        public LedgerExtentSs extentAtSs(double yOffsetSs) {
            // The max is the only guard, as in LilyPond's left_shorten = max(dist - ledgerLeft, 0):
            // do not add a test that the accidental reaches past the ledger line's left edge.
            if (accidentalBoundsSs == null
                || yOffsetSs < accidentalBoundsSs.topSs()
                || yOffsetSs > accidentalBoundsSs.bottomSs()) {
                return baseExtentSs;
            }

            var accidentalRightSs = accidentalBoundsSs.rightSs();
            var ledgerLeftSs = Math.max(baseExtentSs.leftSs(), (accidentalRightSs + headLeftSs) / 2);

            return new LedgerExtentSs(ledgerLeftSs, baseExtentSs.rightSs());
        }
    }

    /**
     * @return ledger lines that reach past each side of the head as drawn by
     *     {@link LedgerLine#LENGTH_FRACTION} of its width
     */
    public static LedgerLineGeometry getLedgerLineGeometry(NoteElement note) {
        var bbox = note.headBBoxSs();
        var headLeftSs = bbox.leftSs();
        var headRightSs = bbox.rightSs();
        var extensionSs = LedgerLine.LENGTH_FRACTION * bbox.widthSs();
        var baseExtentSs = new LedgerExtentSs(headLeftSs - extensionSs, headRightSs + extensionSs);

        return new LedgerLineGeometry(baseExtentSs, AccidentalGeometry.drawnBoundsSs(note), headLeftSs);
    }

    /**
     * @return the X of the left edge of the note's head or accidental, whichever reaches further
     *     left
     */
    public static double inkLeftSs(NoteElement note) {
        var headLeftSs = note.headBBoxSs().leftSs();
        var placed = AccidentalGeometry.placedAccidental(note);

        return placed == null ? headLeftSs : Math.min(headLeftSs, placed.startXSs());
    }

    /**
     * @return the X, from the note's origin, on which anything centered over the notehead is
     *     centered; the note's origin itself is not the center
     */
    public static double getNoteheadCenterXSs(StaffElement note) {
        return noteheadCenterOffsetSs(note.getGlyphWidthSs());
    }

    /** @return the center of a head of {@code noteheadWidthSs}, from the origin of its element */
    static double noteheadCenterOffsetSs(double noteheadWidthSs) {
        return noteheadWidthSs / 2.0;
    }

    /**
     * The one place the centering is expressed, so a dynamic and an articulation over a note never
     * drift apart.
     *
     * @return the left edge of a box of {@code widthSs} centered over the notehead, as an offset
     *     from the column origin
     */
    public static double centeredOffsetSs(StaffElement element, double widthSs) {
        return getNoteheadCenterXSs(element) - widthSs / 2.0;
    }

    public static Footprint centeredOverNotehead(ElementAtColumn<?> host, double widthSs) {
        return new Footprint(host.columnXSs() + centeredOffsetSs(host.element(), widthSs), widthSs);
    }

}
