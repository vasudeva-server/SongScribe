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

package songscribe.layout.stacking;

import songscribe.dom.Direction;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.NoteElement;
import songscribe.engraving.Staff;
import songscribe.layout.AccidentalGeometry;
import songscribe.layout.Footprint;
import songscribe.layout.LayoutResult;
import songscribe.layout.StaffExtents;

/**
 * Stacks the marks of a staff line above and below it, and measures the height the line takes.
 * <p>
 * The fermata and the trill stand outside a tuplet bracket, as in LilyPond.
 */
public final class VerticalStackingCalculator {

    private VerticalStackingCalculator() {}

    /**
     * @param builder lays out a line that is in its song, and holds the beam, stem and tie layouts of
     *                the line and no decoration layout
     * @effects {@code builder} holds a layout for each mark of the line, with the user's offset
     *     applied, so the offsets must not be applied again
     * @invariant the heights reach each mark where it is drawn, after the user's offset, and a mark
     *     that the offset moves leaves no room where it stood
     * @invariant the height above the staff reaches the accidental signs of the notes
     * @invariant a key sign by itself adds nothing to the heights
     * @invariant a tuplet bracket stands clear of the articulations of its notes, before the user's
     *     offset moves the bracket
     * @invariant an annotation below the staff lies below the lyric band of its line, clear of the
     *     other annotations below the staff, also past the end of the staff
     * @invariant a hairpin, a dynamic, an ending, a tempo mark, a beat change or an annotation above
     *     the staff stands clear of the ink of every key sign under it, before the user's offset
     *     moves the mark. The key signs are those of the key changes, of the cautionary key
     *     signature and of the key signature that opens the line.
     * @invariant no mark moves to clear the clef
     * @invariant the credits do not stand clear of a key sign, only of a mark that stands higher to
     *     clear one
     */
    public static LayoutResult.LineHeights calculate(LayoutResult.Builder builder) {
        var lineColumns = builder.lineColumns();

        var noteAttachedExtents = new StaffExtents();
        var structuralExtents = new StaffExtents();
        var systemExtents = new StaffExtents();
        var keySignExtents = new KeySignExtents();

        // Tier 0: note and tie bounds
        var noteAttachedStacker = new NoteAttachedStacker(builder, noteAttachedExtents, keySignExtents);
        noteAttachedStacker.seedNotesAndTies();

        // The content that no user offset of a mark moves, for the height of the line. The other
        // layers also hold each mark where it stands before the user's offset moves it.
        var fixedContentExtents = new StaffExtents();
        fixedContentExtents.copyAboveFrom(noteAttachedExtents);
        seedNoteAccidentals(builder, fixedContentExtents);

        reserveOpeningKeySigns(builder, keySignExtents);
        reserveKeyChangeSigns(builder, keySignExtents);

        // Tier 1: the inner, priority-less scripts
        noteAttachedStacker.stackArticulations();

        structuralExtents.copyAboveFrom(noteAttachedExtents);

        var structuralStacker = new StructuralStacker(builder, structuralExtents, keySignExtents);

        // Tier 3a: tuplet brackets. The bracket derives its own ceiling from the note tips and the
        // inner scripts, which the pass above has therefore already placed. It reserves that
        // footprint here so the outer scripts below stack clear of it.
        structuralStacker.stackTuplets();

        // Tier 2: the outside-priority scripts (fermata, trill). They stack into the structural
        // layer rather than their own so that a tuplet bracket, already reserved above, pushes them
        // outside it instead of colliding with them.
        noteAttachedStacker.stackOuterScripts(structuralExtents);

        // Must run after every script has been stacked so they all ignore the accidentals and the
        // cautionary, and before the remaining structural elements, which do clear them.
        seedNoteAccidentals(builder, structuralExtents);
        reserveCautionarySigns(builder, keySignExtents);

        // Tiers 3b-d: the rest of the structural decorations (hairpins, dynamics, endings)
        structuralStacker.stackRemaining();

        // Final here: what the lyrics clear is in the note-attached layer, the structural layer
        // stacks only above the staff, and the system layer stacks below-staff annotations under the
        // lyrics. The lyrics ignore accidentals and key signs on purpose, so one on a low note can
        // enter their row. Do not reserve accidentals in the note-attached layer.
        var contentBelowStaffSs =
            noteAttachedExtents.outermostYSs(Direction.DOWN, Staff.STAFF_HALF_SS) - Staff.STAFF_HALF_SS;
        var lineWidthSs = lineColumns.line().getSong().getLineWidthSs().value();

        // On a line that is too long for the staff, the notes past the end of the staff have lyrics
        // and annotations too.
        var lyricRowRightXSs = lineColumns.rightmostXSs(lineWidthSs);
        var lyricRowFootprint = new Footprint(0, lyricRowRightXSs);
        var lyricBandBottomYSs = Staff.STAFF_HALF_SS
            + builder.lyricRowGeometry().bandBottomBelowStaffSs(contentBelowStaffSs);

        // Tiers 4-5: system-level stacking (the song's tempo mark, tempo changes, beat changes,
        // annotations), then, on the first line, the attribution block topmost. Below the staff,
        // the lyric band is the floor every below-staff annotation stacks under.
        systemExtents.copyAboveFrom(structuralExtents);
        systemExtents.reserve(Direction.DOWN, lyricRowFootprint, lyricBandBottomYSs);
        new SystemStacker(builder, systemExtents, keySignExtents).stack();

        var decorationLayouts = builder.decorationLayouts();
        decorationLayouts.applyUserOffsets();

        var highestYSs = fixedContentExtents.outermostYSs(Direction.UP, 0.0);
        var lowestYSs = lyricBandBottomYSs;

        for (var placed : decorationLayouts.placedLayouts()) {
            highestYSs = Math.min(highestYSs, placed.highestYSs());
            lowestYSs = Math.max(lowestYSs, placed.lowestYSs());
        }

        var contentAboveStaffSs = Math.max(0.0, -highestYSs - Staff.STAFF_HALF_SS);
        var markDepthBelowLyricsSs = lowestYSs - lyricBandBottomYSs;

        return new LayoutResult.LineHeights(contentAboveStaffSs, contentBelowStaffSs, markDepthBelowLyricsSs);
    }

    private static void reserveOpeningKeySigns(LayoutResult.Builder builder, KeySignExtents keySignExtents) {
        var staffHeader = builder.staffHeader();
        keySignExtents.reserveRun(staffHeader.key().signatureRun(), staffHeader.keySignatureXSs());
    }

    private static void reserveKeyChangeSigns(LayoutResult.Builder builder, KeySignExtents keySignExtents) {
        for (var column : builder.lineColumns().columns()) {
            if (column.getElement() instanceof KeyChangeElement keyChange) {
                keySignExtents.reserveRun(keyChange.drawnRun(), column.getXSs());
            }
        }
    }

    private static void reserveCautionarySigns(LayoutResult.Builder builder, KeySignExtents keySignExtents) {
        var cautionaryPlacement = builder.cautionaryPlacement();

        if (cautionaryPlacement != null) {
            keySignExtents.reserveRun(cautionaryPlacement.run(), cautionaryPlacement.accidentalsXSs());
        }
    }

    private static void seedNoteAccidentals(LayoutResult.Builder builder, StaffExtents extents) {
        for (var column : builder.lineColumns().columns()) {
            if (!(column.getElement() instanceof NoteElement note)) {
                continue;
            }

            var bounds = AccidentalGeometry.stackingBoundsSs(note);

            if (bounds == null) {
                continue;
            }

            // The bounds are relative to the notehead, and their Y is relative to the note center.
            extents.reserveInk(
                bounds.translateXSs(column.getXSs()).translateYSs(note.getStaffPosition().toSs()));
        }
    }
}
