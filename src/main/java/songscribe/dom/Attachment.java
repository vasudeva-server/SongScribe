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

package songscribe.dom;

/**
 * A mark that a staff element holds: a fermata, a dynamic, an annotation, a tempo change or a beat
 * change.
 * <p>
 * An attachment does not know the element that holds it. Vertical placement belongs to layout,
 * not to the attachment.
 */
public abstract sealed class Attachment extends LineElement implements LineContent
    permits FermataAttachment, DynamicAttachment, AnnotationAttachment, MetronomeAttachment {

    public abstract AttachmentKind<?> kind();

    /**
     * @return an attachment of the same kind and state, with the same hand-placed offsets
     */
    public final Attachment copy() {
        var copy = createCopy();

        copy.copyBaseStateFrom(this);

        return copy;
    }

    /**
     * An implementation copies its own state only; {@link #copy} layers the shared state on.
     */
    protected abstract Attachment createCopy();
}
