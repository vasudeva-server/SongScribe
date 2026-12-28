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

package songscribe.ui.component.score;

import java.util.List;

import songscribe.dom.Line;
import songscribe.dom.StaffElement;
import songscribe.layout.PreviewSlot;

/**
 * What the preview element does at a slot of a line, for the hover and the click alike.
 */
enum PreviewEffect {

    /** The slot is on the final bar, and the element cannot replace it. */
    BLOCKED_ON_FINAL_BAR,

    /** The slot is beside the elements, and the line accepts no insertion of the element there. */
    NO_INSERTION,

    /** The slot is on an element that the preview element may not replace. */
    REFUSED,

    REPLACES_FINAL_BAR,

    REPLACES,

    INSERTS;

    /**
     * The first of these that applies decides:
     * <ol>
     * <li>On the final bar: {@link #REPLACES_FINAL_BAR} when the song accepts the element's
     *     {@linkplain songscribe.dom.ElementType#terminalType() final-bar form} as its final bar,
     *     else {@link #BLOCKED_ON_FINAL_BAR}. The song-start rule does not apply to the final bar.
     * <li>A grace note: on an element, {@link #REFUSED}; beside the elements, {@link #INSERTS} where
     *     {@link Line#canInsertElementAt} accepts the slot, else {@link #NO_INSERTION}.
     * <li>Beside the elements, where {@link Line#canInsertRunAt} refuses the element:
     *     {@link #NO_INSERTION}.
     * <li>Beside the elements: {@link #INSERTS}.
     * <li>On an element: {@link #REFUSED} for a breath mark, which never replaces an element.
     *     Otherwise {@link #REPLACES} when {@link Line#canReplaceElementAt} accepts the element's
     *     type, else {@link #REFUSED}.
     * </ol>
     *
     * @param slot a slot of {@code line}
     */
    static PreviewEffect of(Line line, PreviewSlot slot, StaffElement element) {
        var index = slot.index();
        var onElement = slot instanceof PreviewSlot.OnElement;

        // The final bar is decided first, because it is exempt from the rule that
        // canReplaceElementAt applies to the first place of the song.
        if (onElement && line.isTerminalAt(index)) {
            return canReplaceFinalBar(line, element) ? REPLACES_FINAL_BAR : BLOCKED_ON_FINAL_BAR;
        }

        var type = element.getType();

        if (type.isGraceNote()) {
            // Not canInsertRunAt, which refuses a grace note in front of a breath mark: the grace note
            // and its host land as a pair that ends in a note, and a breath mark may follow a note.
            return onElement ? REFUSED : insertionEffect(line.canInsertElementAt(index));
        }

        if (!onElement) {
            return insertionEffect(line.canInsertRunAt(index, List.of(element)));
        }

        return !type.isBreathMark() && line.canReplaceElementAt(index, type) ? REPLACES : REFUSED;
    }

    private static PreviewEffect insertionEffect(boolean isAccepted) {
        return isAccepted ? INSERTS : NO_INSERTION;
    }

    private static boolean canReplaceFinalBar(Line line, StaffElement element) {
        var terminalType = element.getType().terminalType();
        return terminalType != null && line.getSong().canReplaceTerminal(terminalType);
    }
}
