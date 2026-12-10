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
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.FermataAttachment;
import songscribe.dom.StaffElement;
import songscribe.dom.TempoChangeAttachment;
import songscribe.layout.MetronomeContent;
import songscribe.layout.TextBlock;

/**
 * The one place that maps an attachment to its renderer, so that a new kind fails to compile
 * here.
 */
public final class AttachmentRenderer {

    private static final AttachmentRenderer INSTANCE = new AttachmentRenderer();

    private AttachmentRenderer() {
    }

    public static AttachmentRenderer getInstance() {
        return INSTANCE;
    }

    /**
     * @param element an element of the line that {@code invariants} lays out, whose layout holds a
     *                decoration layout for each of the element's attachments
     */
    public void render(
        LineInvariants invariants,
        ElementFrame frame,
        StaffElement element,
        Graphics2D g2
    ) {
        var decorationLayouts = frame.decorationLayoutsFor(element, invariants);

        for (var attachment : element.getAttachments()) {
            switch (attachment) {
                case FermataAttachment fermata -> FermataRenderer.getInstance().render(
                    invariants,
                    frame,
                    new PlacedAttachment<>(
                        element, fermata, decorationLayouts.requireDecorationLayout(fermata)),
                    g2);

                case DynamicAttachment dynamic -> DynamicMarkingRenderer.getInstance().render(
                    invariants,
                    frame,
                    new PlacedAttachment<>(
                        element, dynamic, decorationLayouts.requireDecorationLayout(dynamic)),
                    g2);

                case AnnotationAttachment annotation -> AnnotationRenderer.getInstance().render(
                    invariants,
                    frame,
                    new PlacedAttachment<>(
                        element,
                        annotation,
                        decorationLayouts.requireTypeset(annotation, TextBlock.class)),
                    g2);

                case TempoChangeAttachment tempo -> TempoChangeRenderer.getInstance().render(
                    invariants,
                    frame,
                    new PlacedAttachment<>(
                        element, tempo, decorationLayouts.requireTypeset(tempo, MetronomeContent.class)),
                    g2);

                case BeatChangeAttachment beatChange -> BeatChangeRenderer.getInstance().render(
                    invariants,
                    frame,
                    new PlacedAttachment<>(
                        element,
                        beatChange,
                        decorationLayouts.requireTypeset(beatChange, MetronomeContent.class)),
                    g2);
            }
        }
    }
}
