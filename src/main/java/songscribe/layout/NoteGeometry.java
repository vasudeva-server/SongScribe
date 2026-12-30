package songscribe.layout;

import java.util.ArrayList;
import java.util.List;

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

    /**
     * @return each ledger line of the note as drawn, measured from the note's origin. It is empty when
     *     the note has none.
     * @invariant a line reaches past each side of the head as drawn by
     *     {@link LedgerLine#LENGTH_FRACTION} of its width, except on the left of a line within the height
     *     of the drawn accidental, edges included: that line starts no farther left than midway between
     *     the accidental and the notehead
     */
    public static List<DrawnLedgerLine> ledgerLinesSs(NoteElement note) {
        var staffPosition = note.getStaffPosition();

        if (!staffPosition.needsLedgerLines()) {
            return List.of();
        }

        var headBox = note.headBBoxSs();
        var headLeftSs = headBox.leftSs();
        var extensionSs = LedgerLine.LENGTH_FRACTION * headBox.widthSs();
        var fullLeftSs = headLeftSs - extensionSs;
        var rightSs = headBox.rightSs() + extensionSs;
        var accidentalBox = AccidentalGeometry.drawnBoundsSs(note);
        var ledgerLines = new ArrayList<DrawnLedgerLine>();

        LedgerLine.forEachOffsetSs(staffPosition, ySs -> {
            // The max is the only guard, as in LilyPond's left_shorten = max(dist - ledgerLeft, 0):
            // do not add a test that the accidental reaches past the ledger line's left edge.
            var leftSs = accidentalBox != null && isWithinHeightOf(accidentalBox, ySs)
                ? Math.max(fullLeftSs, (accidentalBox.rightSs() + headLeftSs) / 2)
                : fullLeftSs;
            ledgerLines.add(new DrawnLedgerLine(leftSs, rightSs, ySs));
        });

        return List.copyOf(ledgerLines);
    }

    private static boolean isWithinHeightOf(BBox box, double ySs) {
        return ySs >= box.topSs() && ySs <= box.bottomSs();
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

}
