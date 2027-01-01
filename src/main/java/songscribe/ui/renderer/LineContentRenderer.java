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

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;

import songscribe.dom.NoteElement;
import songscribe.engraving.EngravingConstants;
import songscribe.engraving.Staff;
import songscribe.layout.ContentFit;
import songscribe.util.GraphicsState;

/** Draws everything that one line of a song holds, on the screen or on paper. */
public final class LineContentRenderer {

    private LineContentRenderer() {
    }

    /**
     * @param g2 scaled so that one unit is one staff space, with its origin at the top left of the line
     */
    public static void render(LineInvariants invariants, Graphics2D g2) {
        // Render in proper order (back to front)
        renderStaffLines(invariants, g2);
        StaffHeaderRenderer.render(invariants, invariants.layoutResult().staffHeader(), g2);
        SongTempoMarkRenderer.render(invariants, g2);
        renderElements(invariants, g2);
        SlideRenderer.render(invariants, g2);
        renderPendingConnectGlissando(invariants, g2);
        BeamGroupRenderer.render(invariants, g2);
        TieRenderer.render(invariants, g2);
        TupletRenderer.render(invariants, g2);
        renderCautionaryKeyChange(invariants, g2);
        HairpinRenderer.render(invariants, g2);
        EndingRenderer.render(invariants, g2);
        renderAttachments(invariants, g2);
        TrillRenderer.render(invariants, g2);
        LyricConnectorRenderer.render(invariants, g2);
        AttributionRenderer.render(invariants, g2);
    }

    private static void renderStaffLines(LineInvariants invariants, Graphics2D g2) {
        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(staffLineColor(invariants));

            var lineWidthSs = invariants.getSong().getLineWidthSs().value();
            var middleLine = invariants.middleLine();

            for (var staffLineYSs = -Staff.STAFF_HALF_SS;
                 staffLineYSs <= Staff.STAFF_HALF_SS;
                 staffLineYSs += Staff.LINE_SPACING_SS
            ) {
                var centerYSs = middleLine.toComponentYSs(staffLineYSs);
                var staffLine = new Line2D.Double(0, centerYSs, lineWidthSs, centerYSs);
                RoundStrokes.drawRoundedLine(g2, staffLine, EngravingConstants.STAFF_LINE_THICKNESS_SS);
            }
        }
    }

    private static Color staffLineColor(LineInvariants invariants) {
        // The overflow color says this line holds more than the staff or the page can show, so a part
        // of it is clipped. Selection still wins: it is the transient state the user is acting on,
        // and the overflow color returns the moment the line is deselected.
        if (invariants.highlights().isStaffLineSelected()) {
            return ScoreColors.getSelectionColor();
        } else if (invariants.staffLineFit() == ContentFit.CUT) {
            return ScoreColors.getOverflowColor();
        } else {
            return ScoreColors.STAFF_LINE_COLOR;
        }
    }

    private static void renderElements(LineInvariants invariants, Graphics2D g2) {
        var line = invariants.line();

        try (var _ = GraphicsState.save(g2)) {
            for (var i = 0; i < line.elementCount(); i++) {
                var highlight = invariants.highlights().elementHighlight(i);
                g2.setColor(highlight == null ? ScoreColors.ELEMENT_COLOR : highlight);

                StaffElementRenderer.render(invariants, new ElementFrame.InLine(i), line.getElement(i), g2);
            }
        }
    }

    private static void renderPendingConnectGlissando(LineInvariants invariants, Graphics2D g2) {
        if (!(invariants.highlights().pendingGrace() instanceof LineHighlights.PendingGrace.Connect(var graceNote))) {
            return;
        }

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.getPreviewElementColor());
            SlideRenderer.renderPreviewGlissando(invariants, invariants.line().getElementIndex(graceNote), g2);
        }
    }

    private static void renderCautionaryKeyChange(LineInvariants invariants, Graphics2D g2) {
        var cautionaryPlacement = invariants.layoutResult().cautionaryPlacement();

        if (cautionaryPlacement != null) {
            KeySignatureRenderer.renderCautionary(invariants, cautionaryPlacement, g2);
        }
    }

    private static void renderAttachments(LineInvariants invariants, Graphics2D g2) {
        var line = invariants.line();

        for (var i = 0; i < line.elementCount(); i++) {
            var frame = new ElementFrame.InLine(i);

            if (line.getElement(i) instanceof NoteElement note) {
                ArticulationRenderer.render(invariants, frame, note, g2);
            }

            AttachmentRenderer.render(invariants, frame, g2);
            LyricTextRenderer.render(invariants, frame, g2);
            LyricLineBarIconRenderer.render(invariants, frame, g2);
        }
    }
}
