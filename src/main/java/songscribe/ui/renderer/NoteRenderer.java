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

package songscribe.ui.renderer;

import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.NoteElement;
import songscribe.engraving.LedgerLine;
import songscribe.engraving.StemMetrics;
import songscribe.layout.AccidentalGeometry;
import songscribe.layout.Beaming;
import songscribe.layout.DotGeometry;
import songscribe.layout.LayoutResult;
import songscribe.layout.NoteGeometry;
import songscribe.layout.StemGeometry;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

/**
 * Renders a note: its head, stem, flags, dots, ledger lines and accidental. All of it is painted in
 * the color the caller set.
 */
public final class NoteRenderer {
    // Stem end-cap arc diameter as a fraction of stem width (from LilyPond code analysis)
    private static final double STEM_ARC_RATIO = 0.615;

    private NoteRenderer() {
    }

    public static void render(
        LineInvariants invariants,
        ElementFrame frame,
        NoteElement note,
        Graphics2D g2
    ) {
        try (var _ = GraphicsState.save(g2)) {
            var noteXSs = frame.resolveElementXSs(note, invariants);
            var noteYSs = invariants.staffPositionToComponentYSs(note.getStaffPosition());

            g2.translate(noteXSs, noteYSs);

            renderNoteHead(invariants, frame, note, g2);
            renderLedgerLines(g2, note);
            renderAccidental(g2, note);
        }
    }

    private static void renderNoteHead(
        LineInvariants invariants,
        ElementFrame frame,
        NoteElement note,
        Graphics2D g2
    ) {
        new ScaledGlyph(note.notehead().glyph(), note.getType().partScales().head())
            .draw(g2, new Point2D.Double());

        var beamLayout = frame.joiningBeamLayout(invariants);
        var beaming = beamLayout == null ? Beaming.UNBEAMED : Beaming.BEAMED;

        if (note.getType().isNoteWithStem()) {
            var stemLayout = frame.stemLayoutOf(note, invariants);
            renderStem(g2, note, stemLayout, beamLayout);

            if (beaming == Beaming.UNBEAMED) {
                renderFlags(g2, note, stemLayout);
            }
        }

        DotRowRenderer.draw(g2, DotGeometry.dotRow(note, beaming));
    }

    /**
     * @param g2         the graphics, translated to the note's origin
     * @param note       its type satisfies {@link songscribe.dom.ElementType#isNoteWithStem()}
     * @param beamLayout {@code null} when no beam joins the note
     */
    private static void renderStem(
        Graphics2D g2,
        NoteElement note,
        LayoutResult.StemLayout stemLayout,
        LayoutResult.@Nullable BeamLayout beamLayout
    ) {
        var upper = note.direction().isUp();
        var geom = StemGeometry.computeBaseStem(note);
        var stemWidthSs = StemMetrics.thicknessSs();

        // Both stem directions keep their exact (sub-pixel) position. The score draws glyphs with
        // FRACTIONALMETRICS_ON (GraphicUtils.setRenderingHints), so the notehead's origin is NOT
        // snapped to an integer device pixel; rounding the stem to one would shift it off the
        // notehead edge it is meant to sit flush with, and drag beam ends — derived from the same
        // stem center — out of alignment with it.
        var stemLeftXSs = geom.stemLeftXSs();

        var tipYSs = stemTipYSs(note, stemLayout);

        // The tip is measured from the notehead's center (y=0); the anchor only sets where the
        // drawn stem attaches to the notehead.
        var anchorYSs = geom.anchorYSs();

        var beamInsetSs = beamLayout == null ? 0 : beamLayout.stemInsetSs(stemLayout);

        double drawTopYSs;
        double drawBottomYSs;
        var arcDiameterSs = stemWidthSs * STEM_ARC_RATIO;

        if (upper) {
            drawTopYSs = tipYSs + beamInsetSs;
            drawBottomYSs = anchorYSs;
        } else {
            drawTopYSs = anchorYSs;
            drawBottomYSs = tipYSs - beamInsetSs;
        }

        g2.fill(new RoundRectangle2D.Double(
            stemLeftXSs, drawTopYSs, stemWidthSs, drawBottomYSs - drawTopYSs,
            arcDiameterSs, arcDiameterSs
        ));
    }

    /** @return the Y of the stem's tip from the note's origin */
    private static double stemTipYSs(NoteElement note, LayoutResult.StemLayout stemLayout) {
        return stemLayout.tipYSs(note.direction()) - note.getStaffPosition().toSs();
    }

    /**
     * @param g2   the graphics, translated to the note's origin
     * @param note in no beam
     */
    private static void renderFlags(Graphics2D g2, NoteElement note, LayoutResult.StemLayout stemLayout) {
        var noteType = note.getType();
        var flagGlyph = noteType.getFlagGlyph(note.direction());

        if (flagGlyph == null) {
            return;
        }

        var originSs = new Point2D.Double(
            StemGeometry.flagOriginXSs(note), stemTipYSs(note, stemLayout));

        new ScaledGlyph(flagGlyph, noteType.partScales().flag()).draw(g2, originSs);
    }

    private static void renderLedgerLines(Graphics2D g2, NoteElement note) {
        if (!note.getStaffPosition().needsLedgerLines()) {
            return;
        }

        // The geometry is identical for all of a note's ledger lines; compute it once and apply only
        // the per-line accidental clamp inside the loop.
        var geometry = NoteGeometry.getLedgerLineGeometry(note);

        LedgerLine.forEachOffsetSs(note.getStaffPosition(), yOffsetSs ->
            drawLedgerLine(g2, geometry.extentAtSs(yOffsetSs), yOffsetSs));
    }

    private static void drawLedgerLine(Graphics2D g2, NoteGeometry.LedgerExtentSs extent, double ySs) {
        var line = new Line2D.Double(extent.leftSs(), ySs, extent.rightSs(), ySs);
        GraphicUtils.drawRoundedLine(g2, line, LedgerLine.THICKNESS_SS);
    }

    private static void renderAccidental(Graphics2D g2, NoteElement note) {
        var placed = AccidentalGeometry.placedAccidental(note);

        if (placed == null) {
            return;
        }

        new ScaledGlyph(placed.accidental().glyph(), note.getType().partScales().accidental())
            .draw(g2, new Point2D.Double(placed.startXSs(), 0));
    }
}
