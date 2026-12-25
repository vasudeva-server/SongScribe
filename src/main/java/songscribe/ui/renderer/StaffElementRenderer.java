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

import songscribe.dom.BarElement;
import songscribe.dom.BreathMarkElement;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.dom.StaffElement;
import songscribe.engraving.BeamMetrics;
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

public final class StaffElementRenderer {
    // Half the beam thickness in ss, used to tuck beamed stems inside the beam
    // so they don't peek past the outer edge when the beam is angled.
    private static final double HALF_BEAM_THICKNESS_SS = BeamMetrics.BEAM_THICKNESS_SS / 2.0;

    // Stem end-cap arc diameter as a fraction of stem width (from LilyPond code analysis)
    private static final double STEM_ARC_RATIO = 0.615;

    private static final StaffElementRenderer INSTANCE = new StaffElementRenderer();

    private StaffElementRenderer() {
    }

    public static StaffElementRenderer getInstance() {
        return INSTANCE;
    }

    public void render(
        LineInvariants invariants,
        ElementFrame frame,
        StaffElement element,
        Graphics2D g2
    ) {
        switch (element) {
            case RestElement rest ->
                RestRenderer.getInstance().render(invariants, frame, rest, g2);
            case BreathMarkElement breathMark -> renderBreathMark(breathMark, g2, invariants, frame);
            case BarElement bar -> BarRenderer.getInstance().render(invariants, frame, bar, g2);
            case KeyChangeElement keyChange ->
                KeySignatureRenderer.getInstance().renderMidLine(invariants, frame, keyChange, g2);
            case NoteElement note -> renderNote(note, g2, invariants, frame);
        }
    }

    private void renderNote(
        NoteElement element,
        Graphics2D g2,
        LineInvariants invariants,
        ElementFrame frame
    ) {
        // Note: Don't set color here - respect the color set by the caller
        // (e.g., blue for insertion notes, black for song notes)
        try (var _ = GraphicsState.save(g2)) {
            var noteXSs = frame.resolveElementXSs(element, invariants);
            var noteYSs = invariants.middleLineYSs() + element.getStaffPosition().toSs();

            g2.translate(noteXSs, noteYSs);

            renderNoteHead(g2, element, invariants, frame);
            renderLedgerLines(g2, element);
            renderAccidental(g2, element);
        }
    }

    private void renderBreathMark(
        BreathMarkElement element,
        Graphics2D g2,
        LineInvariants invariants,
        ElementFrame frame
    ) {
        var breathXSs = frame.resolveElementXSs(element, invariants);

        // The glyph and its seat both come from the element's type, and the hit rect is built
        // from that same staff position, so the drawn glyph and its clickable area cannot
        // disagree.
        var breathYSs = invariants.middleLineYSs() + element.seatSp().toSs();

        ScaledGlyph.atDesignSize(element.glyph())
            .draw(g2, new Point2D.Double(breathXSs, breathYSs));
    }

    private void renderNoteHead(
        Graphics2D g2,
        NoteElement note,
        LineInvariants invariants,
        ElementFrame frame
    ) {
        // Note: Don't set color here - respect the color set by the caller
        new ScaledGlyph(note.notehead().glyph(), note.getType().partScales().head())
            .draw(g2, new Point2D.Double());

        var beamLayout = frame.joiningBeamLayout(invariants);
        var beaming = beamLayout == null ? Beaming.UNBEAMED : Beaming.BEAMED;

        if (note.getType().isNoteWithStem()) {
            var stemTipSs = renderStem(g2, note, frame.stemLayoutOf(note, invariants), beamLayout);

            if (beaming == Beaming.UNBEAMED) {
                renderFlags(g2, note, stemTipSs);
            }
        }

        DotRowRenderer.draw(g2, DotGeometry.dotRow(note, beaming));
    }

    /**
     * @param g2         the graphics, translated to the note's origin
     * @param note       its type satisfies {@link songscribe.dom.ElementType#isNoteWithStem()}
     * @param beamLayout {@code null} when no beam joins the note
     * @return the flag attachment point (x = stem left edge, y = stem tip)
     */
    private Point2D.Double renderStem(
        Graphics2D g2,
        NoteElement note,
        LayoutResult.StemLayout stemLayout,
        LayoutResult.@Nullable BeamLayout beamLayout
    ) {
        var direction = note.direction();

        var upper = direction.isUp();
        var geom = StemGeometry.computeBaseStem(note);
        var stemWidthSs = StemMetrics.thicknessSs();

        // Both stem directions keep their exact (sub-pixel) position. The score draws glyphs with
        // FRACTIONALMETRICS_ON (GraphicUtils.setRenderingHints), so the notehead's origin is NOT
        // snapped to an integer device pixel; rounding the stem to one would shift it off the
        // notehead edge it is meant to sit flush with, and drag beam ends — derived from the same
        // stem center — out of alignment with it.
        var stemLeftXSs = geom.stemLeftXSs();

        var stemTipYSs = stemLayout.tipYSs(direction) - note.getStaffPosition().toSs();

        // The tip is measured from the notehead's center (y=0); the anchor only sets where the
        // drawn stem attaches to the notehead.
        var anchorYSs = geom.anchorYSs();

        // For beamed notes, shorten the rendered stem by half the (thickened) beam
        // so it tucks inside the beam rather than peeking past the outer edge
        // when the beam is angled. The logical stem tip retains the full length
        // for beam positioning.
        //
        // French beaming pulls an inner stem back by one further beam translation
        // per beam that passes straight through it, so it stops at the center of
        // the innermost beam it carries instead of running out to the outer one.
        // The translation comes from the same helper BeamGroupRenderer steps its
        // inner beams by, so the stem lands on the beam at any thickening.
        var beamInsetSs = 0.0;

        if (beamLayout != null) {
            var beamThickeningSs = beamLayout.thickeningSs();
            beamInsetSs = HALF_BEAM_THICKNESS_SS + beamThickeningSs / 2.0
                + stemLayout.frenchShorteningLevels() * BeamMetrics.beamTranslationSs(beamThickeningSs);
        }

        double drawTopYSs;
        double drawBottomYSs;
        var arcDiameterSs = stemWidthSs * STEM_ARC_RATIO;

        if (upper) {
            drawTopYSs = stemTipYSs + beamInsetSs;
            drawBottomYSs = anchorYSs;
        } else {
            drawTopYSs = anchorYSs;
            drawBottomYSs = stemTipYSs - beamInsetSs;
        }

        g2.fill(new RoundRectangle2D.Double(
            stemLeftXSs, drawTopYSs, stemWidthSs, drawBottomYSs - drawTopYSs,
            arcDiameterSs, arcDiameterSs
        ));
        return new Point2D.Double(stemLeftXSs, stemTipYSs);
    }

    /**
     * @param g2        the graphics, translated to the note's origin
     * @param note      in no beam
     * @param stemTipSs the stem's flag attachment point as {@link #renderStem} answered it (x = stem
     *                  left edge, y = stem tip)
     */
    private void renderFlags(Graphics2D g2, NoteElement note, Point2D.Double stemTipSs) {
        var noteType = note.getType();
        var flagGlyph = noteType.getFlagGlyph(note.direction());

        if (flagGlyph == null) {
            return;
        }

        // SMuFL flag glyphs have their origin at the left edge of the stem, so stemTipSs.x is
        // already the left edge.
        var flagXSs = StemGeometry.flagOriginXSs(noteType, stemTipSs.x);

        new ScaledGlyph(flagGlyph, noteType.partScales().flag())
            .draw(g2, new Point2D.Double(flagXSs, stemTipSs.y));
    }

    private void renderLedgerLines(Graphics2D g2, NoteElement note) {
        if (!note.getStaffPosition().needsLedgerLines()) {
            return;
        }

        // The geometry is identical for all of a note's ledger lines; compute it once and apply only
        // the per-line accidental clamp inside the loop.
        var geometry = NoteGeometry.getLedgerLineGeometry(note);

        LedgerLine.forEachOffsetSs(note.getStaffPosition(), yOffsetSs ->
            drawLedgerLine(g2, geometry.extentAtSs(yOffsetSs), yOffsetSs));
    }

    private void drawLedgerLine(Graphics2D g2, NoteGeometry.LedgerExtentSs extent, double ySs) {
        // Color is intentionally not set — inherited from caller so insertion notes
        // draw ledger lines in their own color.
        var line = new Line2D.Double(extent.leftSs(), ySs, extent.rightSs(), ySs);
        GraphicUtils.drawRoundedLine(g2, line, LedgerLine.THICKNESS_SS);
    }

    private void renderAccidental(Graphics2D g2, NoteElement note) {
        var placed = AccidentalGeometry.placedAccidental(note);

        if (placed == null) {
            return;
        }

        new ScaledGlyph(placed.accidental().glyph(), note.getType().partScales().accidental())
            .draw(g2, new Point2D.Double(placed.startXSs(), 0));
    }
}
