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

    /** The element may not replace what is at the slot, or it is a breath mark that may not go there. */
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
     * <li>Beside the elements, where {@link Line#canInsertRunAt} refuses the element:
     *     {@link #NO_INSERTION}.
     * <li>A breath mark on an element, or where a glissando reaches the slot: {@link #REFUSED}.
     * <li>Beside the elements: {@link #INSERTS}.
     * <li>On an element: {@link #REPLACES} when {@link Line#canReplaceElementAt} accepts the
     *     element's type, else {@link #REFUSED}.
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

        if (!onElement && !line.canInsertRunAt(index, List.of(element))) {
            return NO_INSERTION;
        }

        if (isBreathMarkBlocked(element, line, slot)) {
            return REFUSED;
        }

        if (!onElement) {
            return INSERTS;
        }

        return line.canReplaceElementAt(index, element.getType()) ? REPLACES : REFUSED;
    }

    private static boolean canReplaceFinalBar(Line line, StaffElement element) {
        var terminalType = element.getType().terminalType();
        return terminalType != null && line.getSong().canReplaceTerminal(terminalType);
    }

    /** A breath mark never replaces an element, and is not placed where a glissando reaches the slot. */
    private static boolean isBreathMarkBlocked(StaffElement element, Line line, PreviewSlot slot) {
        if (!element.getType().isBreathMark()) {
            return false;
        }

        var index = slot.index();

        return slot instanceof PreviewSlot.OnElement || line.hasGlissandoInto(index);
    }
}
