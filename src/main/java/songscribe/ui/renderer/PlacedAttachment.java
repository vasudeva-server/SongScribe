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

import songscribe.dom.Attachment;
import songscribe.dom.StaffElement;
import songscribe.hit.HitTarget;
import songscribe.layout.LayoutResult.DecorationLayout;

/**
 * An attachment with the element that holds it and the layout it is drawn at.
 *
 * @param <A> the class of the attachment
 * @param <L> the class of its layout
 */
public record PlacedAttachment<A extends Attachment, L extends DecorationLayout>(
    StaffElement element,
    A attachment,
    L layout
) {

    public HitTarget.Attachment hitTarget() {
        return HitTarget.Attachment.of(element, attachment);
    }
}
