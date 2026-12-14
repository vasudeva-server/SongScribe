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

import java.util.List;

import songscribe.dom.Direction;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.engraving.Staff;
import songscribe.font.DocumentFontsHolder;
import songscribe.layout.AccidentalGeometry;
import songscribe.layout.ElementColumn;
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

    private final double lineWidthSs;
    private final DocumentFontsHolder fonts;

    public VerticalStackingCalculator(double lineWidthSs, DocumentFontsHolder fonts) {
        this.lineWidthSs = lineWidthSs;
        this.fonts = fonts;
    }

    /**
     * @param columns list of element columns with X positions already set
     * @param line    must be in its song
     */
    public void calculate(
        List<ElementColumn> columns,
        Line line,
        LayoutResult.Builder builder) {

        var noteAttachedExtents = new StaffExtents(lineWidthSs);
        var structuralExtents = new StaffExtents(lineWidthSs);
        var systemExtents = new StaffExtents(lineWidthSs);

        var context = new StackingContext(columns, line, builder);

        // Tiers 0-1: seed note/tie bounds and stack the inner, priority-less scripts
        var noteAttachedStacker = new NoteAttachedStacker(context, noteAttachedExtents);
        noteAttachedStacker.stackInner();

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
        seedAccidentals(columns, structuralExtents);

        // Kept on their own too, for the height of the line: structuralExtents also holds each mark
        // where it stands before the user's offset moves it.
        var accidentalExtents = new StaffExtents(lineWidthSs);
        seedAccidentals(columns, accidentalExtents);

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
        var lineFootprint = new Footprint(0, lineWidthSs);
        var lyricBandBottomYSs = Staff.STAFF_HALF_SS
            + builder.lyricRowGeometry().bandBottomBelowStaffSs(contentBelowStaffSs);

        // Tiers 4-5: system-level stacking (the song's tempo mark, tempo changes, beat changes,
        // annotations), then, on the first line, the attribution block topmost. Below the staff,
        // the lyric band is the floor every below-staff annotation stacks under.
        systemExtents.copyTopFrom(structuralExtents);
        systemExtents.ySet(Direction.DOWN, lineFootprint, lyricBandBottomYSs);
        new SystemStacker(context, systemExtents, fonts, lineWidthSs).stack();

        var decorationLayouts = builder.decorationLayouts();
        decorationLayouts.applyUserOffsets();

        var highestYSs = Math.min(
            noteAttachedExtents.yGet(Direction.UP, lineFootprint), accidentalExtents.yGet(Direction.UP, lineFootprint));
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

    private static void seedAccidentals(
        List<ElementColumn> columns,
        StaffExtents extents) {

        for (var column : columns) {
            if (!(column.getElement() instanceof NoteElement note)) {
                continue;
            }

            var bounds = AccidentalGeometry.getAccidentalBoundsSs(note);

            if (bounds == null) {
                continue;
            }

            // The bounds are relative to the notehead, and their Y is relative to the note center.
            var accXSs = column.getXSs() + bounds.leftSs();
            var centerYSs = note.getStaffPosition().toSs();

            var accidentalFootprint = new Footprint(accXSs, bounds.widthSs());
            extents.ySet(Direction.UP, accidentalFootprint, bounds.topSs() + centerYSs);
            extents.ySet(
                Direction.DOWN, accidentalFootprint, bounds.bottomSs() + centerYSs);
        }
    }
}
