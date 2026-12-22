/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.ui.renderer;

import java.awt.Graphics2D;

import songscribe.dom.RestElement;
import songscribe.layout.DotGeometry;
import songscribe.smufl.SMuFLGlyph;
import songscribe.util.GraphicsState;

import static songscribe.util.GraphicsState.Property.FONT;
import static songscribe.util.GraphicsState.Property.TRANSFORM;

public final class RestRenderer implements ElementRenderer<RestElement> {

    private static final RestRenderer INSTANCE = new RestRenderer();

    private RestRenderer() {
    }

    public static RestRenderer getInstance() {
        return INSTANCE;
    }

    @Override
    public void render(
        LineInvariants invariants,
        ElementFrame frame,
        RestElement element,
        Graphics2D g2
    ) {
        var restX = frame.resolveElementXSs(element, invariants);
        var restY = calculateRestYSs(element, invariants.getMiddleLineYSs());

        try (var _ = GraphicsState.save(g2, TRANSFORM, FONT)) {
            g2.translate(restX, restY);
            g2.setFont(RenderingUtils.MUSIC_FONT);
            // Note: Don't set color here - respect the color set by the caller
            // (e.g., blue for insertion notes, black for song notes)
            g2.drawString(element.glyph().asString(), 0f, 0f);
            renderDots(g2, element);
        }
    }

    double calculateRestYSs(RestElement rest, double middleLineYSs) {
        return middleLineYSs + rest.seatSp().toSs();
    }

    private void renderDots(Graphics2D g2, RestElement rest) {
        try (var _ = GraphicsState.save(g2, FONT)) {
            g2.setFont(RenderingUtils.MUSIC_FONT);
            var dotStr = SMuFLGlyph.AUGMENTATION_DOT.asString();
            DotGeometry.forEachDotPosition(
                rest, (dotX, yOffset) -> g2.drawString(dotStr, dotX.floatValue(), yOffset.floatValue()));
        }
    }
}
