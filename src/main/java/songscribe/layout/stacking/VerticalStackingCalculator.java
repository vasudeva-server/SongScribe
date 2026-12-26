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
 * Orchestrates the vertical layout pipeline for a staff line.
 * <p>
 * The outer scripts (fermata, trill) come from {@link NoteAttachedStacker} but stack into the
 * structural layer after the tuplet brackets, mirroring LilyPond's {@code outside-staff-priority},
 * so the bracket's reserved footprint pushes them clear.
 */
public class VerticalStackingCalculator {

    /**
     * @param builder the line that its columns lay out must be in its song
     */
    public void calculate(LayoutResult.Builder builder) {
        var context = new StackingContext(builder);

        // The song's line width, not the line's content width, which varies with column count: every
        // line's extents then clamp alike.
        var lineFootprint = new Footprint(0, context.getLine().getSong().getLineWidthSs().value());
        var noteAttachedExtents = new StaffExtents(lineFootprint);
        var structuralExtents = new StaffExtents(lineFootprint);
        var systemExtents = new StaffExtents(lineFootprint);

        // Tier 0: note and tie bounds
        var noteAttachedStacker = new NoteAttachedStacker(context, noteAttachedExtents);
        noteAttachedStacker.seedNotesAndTies();

        // The content that no user offset of a mark moves, for the height of the line. The other
        // layers also hold each mark where it stands before the user's offset moves it.
        var fixedContentExtents = new StaffExtents(lineFootprint);
        fixedContentExtents.copyTopFrom(noteAttachedExtents);
        seedNoteAccidentals(builder, fixedContentExtents);

        // Key signs reserve room for marks, not for the line above: they join the layers only after
        // the height of the line has taken its content, and the credits take them out again.
        var keySignExtents = new StaffExtents(lineFootprint);
        reserveKeyChangeSigns(builder, keySignExtents);
        noteAttachedExtents.add(keySignExtents);

        // Tier 1: the inner, priority-less scripts
        noteAttachedStacker.stackArticulations();

        structuralExtents.copyTopFrom(noteAttachedExtents);

        var structuralStacker = new StructuralStacker(context, structuralExtents);

        // Tier 3a: tuplet brackets. The bracket derives its own ceiling from the note tips and the
        // inner scripts, which the pass above has therefore already placed. It reserves that
        // footprint here so the outer scripts below stack clear of it.
        structuralStacker.stackTuplets();

        // Tier 2: the outside-priority scripts (fermata, trill). They stack into the structural
        // layer rather than their own so that a tuplet bracket, already reserved above, pushes them
        // outside it instead of colliding with them.
        noteAttachedStacker.stackOuterScripts(structuralExtents);

        // Must run after every script has been stacked so they all ignore accidentals, and before
        // the remaining structural elements, which do clear them.
        seedNoteAccidentals(builder, structuralExtents);
        var cautionarySignExtents = new StaffExtents(lineFootprint);
        reserveCautionarySigns(builder, cautionarySignExtents);
        structuralExtents.add(cautionarySignExtents);
        keySignExtents.add(cautionarySignExtents);

        // Tiers 3b-d: the rest of the structural decorations (hairpins, dynamics, endings)
        structuralStacker.stackRemaining();

        // True extent of content below the staff bottom, unfloored: what the lyric band clears.
        // Only the note-attached layer writes the bottom content extent, so it is final here,
        // before the system layer stacks below-staff annotations under the band. It tracks true ink
        // (notehead and stem bottoms, downward ties, the outermost below-staff articulation) rather
        // than reserved footprints. The structural layer stacks only above the staff, and the
        // system layer places nothing between the staff and the band.
        var contentBelowStaffSs = Math.max(
            0.0,
            context.getBotContentExtentSs() - Staff.STAFF_HALF_SS);
        var lyricBandBottomYSs = Staff.STAFF_HALF_SS
            + builder.lyricRowGeometry().bandBottomBelowStaffSs(contentBelowStaffSs);

        // Tiers 4-5: system-level stacking (the song's tempo mark, tempo changes, beat changes,
        // annotations), then, on the first line, the attribution block topmost. Below the staff,
        // the lyric band is the floor every below-staff annotation stacks under.
        systemExtents.copyTopFrom(structuralExtents);
        systemExtents.ySet(Direction.DOWN, lineFootprint, lyricBandBottomYSs);
        new SystemStacker(context, systemExtents, keySignExtents).stack();

        var decorationLayouts = builder.decorationLayouts();
        decorationLayouts.applyUserOffsets();

        var highestYSs = fixedContentExtents.yGet(Direction.UP, lineFootprint, 0.0);
        var lowestYSs = lyricBandBottomYSs;

        for (var placed : decorationLayouts.placedLayouts()) {
            highestYSs = Math.min(highestYSs, placed.highestYSs());
            lowestYSs = Math.max(lowestYSs, placed.lowestYSs());
        }

        var contentAboveStaffSs = Math.max(0.0, -highestYSs - Staff.STAFF_HALF_SS);
        var markDepthBelowLyricsSs = lowestYSs - lyricBandBottomYSs;

        builder.setContentAboveStaffSs(contentAboveStaffSs);
        builder.setContentBelowStaffSs(contentBelowStaffSs);
        builder.setMarkDepthBelowLyricsSs(markDepthBelowLyricsSs);
    }

    private static void reserveKeyChangeSigns(LayoutResult.Builder builder, StaffExtents extents) {
        for (var column : builder.lineColumns().columns()) {
            if (column.getElement() instanceof KeyChangeElement keyChange) {
                StackingUtils.reserveSignatureRun(extents, keyChange.drawnRun(), column.getXSs());
            }
        }
    }

    private static void reserveCautionarySigns(LayoutResult.Builder builder, StaffExtents extents) {
        var cautionaryPlacement = builder.cautionaryPlacement();

        if (cautionaryPlacement != null) {
            StackingUtils.reserveSignatureRun(
                extents, cautionaryPlacement.run(), cautionaryPlacement.accidentalsXSs());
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
            StackingUtils.reserveInk(
                extents, bounds.translateXSs(column.getXSs()).translateYSs(note.getStaffPosition().toSs()));
        }
    }
}
