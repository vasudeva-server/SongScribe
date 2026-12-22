package songscribe.layout;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Accidental;
import songscribe.dom.NoteElement;
import songscribe.engraving.NotePartScales;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLMetadata;

/**
 * The accidental drawn left of a notehead. Coordinates are in staff spaces from the note's origin.
 */
public final class AccidentalGeometry {

    /** The gap from the ink of the accidental to the notehead, the same for a grace note. */
    public static final float ACCIDENTAL_PADDING_SS = 0.3375f; // 2.7px / 8 px/ss

    private AccidentalGeometry() {}

    /**
     * @param startXSs the X of the glyph's origin
     */
    public record PlacedAccidental(Accidental accidental, float startXSs) {}

    /**
     * The place holds for the glyph drawn at the {@link NotePartScales#accidental()} of the note's
     * type. Spacing reserves room from this place, so an accidental drawn elsewhere or at another
     * scale collides with what is in front of it.
     *
     * @return {@code null} when the note draws no accidental
     */
    public static @Nullable PlacedAccidental placedAccidental(NoteElement note) {
        var accidental = note.accidentalState().drawn();

        if (accidental == null) {
            return null;
        }

        var inkRightSs = SMuFLMetadata.bboxSs(accidental.glyph()).scale(drawnScale(note)).rightSs();

        return new PlacedAccidental(accidental, (float) -(ACCIDENTAL_PADDING_SS + inkRightSs));
    }

    /**
     * @return the box of the accidental as drawn, or {@code null} when the note draws none
     */
    public static @Nullable BBox drawnBoundsSs(NoteElement note) {
        var placed = placedAccidental(note);

        if (placed == null) {
            return null;
        }

        return SMuFLMetadata.bboxSs(placed.accidental().glyph())
            .scale(drawnScale(note))
            .translateXSs(placed.startXSs());
    }

    /**
     * @return the box of the accidental that marks stacked above or below the note keep clear of,
     *     or {@code null} when there is none: the note draws no accidental, or it is a grace note,
     *     whose accidental reserves no stacking space
     */
    public static @Nullable BBox stackingBoundsSs(NoteElement note) {
        // Grace-note accidentals do not reserve structural stacking space (by design).
        return note.getType().isGraceNote() ? null : drawnBoundsSs(note);
    }

    private static double drawnScale(NoteElement note) {
        return note.getType().partScales().accidental();
    }
}
