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

import songscribe.dom.AnnotationAttachment;
import songscribe.dom.GlyphAttachment;
import songscribe.dom.MetronomeAttachment;

/**
 * The one place that maps an attachment to its renderer, so that a new kind fails to compile
 * here.
 */
public final class AttachmentRenderer {

    private AttachmentRenderer() {
    }

    /**
     * Each attachment takes its own color, not the one that is set on {@code g2}.
     *
     * @param frame an element of the line that {@code invariants} lays out, whose layout holds a
     *              decoration layout for each of the element's attachments
     */
    public static void render(LineInvariants invariants, ElementFrame.InLine frame, Graphics2D g2) {
        var element = frame.element(invariants);
        var decorationLayouts = invariants.layoutResult().decorationLayouts();

        for (var attachment : element.getAttachments()) {
            switch (attachment) {
                case GlyphAttachment mark -> GlyphAttachmentRenderer.render(
                    invariants,
                    frame,
                    new PlacedAttachment<>(element, mark, decorationLayouts.requirePlain(mark)),
                    g2);

                case AnnotationAttachment annotation -> AnnotationRenderer.render(
                    invariants,
                    frame,
                    new PlacedAttachment<>(
                        element, annotation, decorationLayouts.requireAnnotation(annotation)),
                    g2);

                case MetronomeAttachment metronome -> MetronomeRenderer.render(
                    invariants,
                    frame,
                    new PlacedAttachment<>(
                        element, metronome, decorationLayouts.requireMetronome(metronome)),
                    g2);
            }
        }
    }
}
