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

package songscribe.ui.action;

import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.DottableElement;
import songscribe.dom.Dots;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.edit.EntryChoices;

/** The toggle that gives notes and rests one number of augmentation dots. */
// Widens: each dot is drawn to the right of the notehead, inside the note's column.
public final class DotAction extends ElementModifierAction<DottableElement>
    implements UIAction.WidensColumn<DottableElement>, UIAction.EntryChooser<DottableElement> {

    private static final int ICON_SIZE = 18;

    private final Dots dots;

    public static DotAction createDotAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new DotAction(
            mainFrame, messageCenter,
            Dots.ONE,
            ActionPresentation.named(Strings.ACTION_DOT_SINGLE.get())
                .withGlyphIcon("\uF372", ICON_SIZE)
                .withCommand("add-dot")
                .withTooltip(Strings.ACTION_DOT_SINGLE_TOOLTIP.get())
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_PERIOD, 0)),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_DOT)
        );
    }

    public static DotAction createDoubleDotAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new DotAction(
            mainFrame, messageCenter,
            Dots.TWO,
            ActionPresentation.named(Strings.ACTION_DOT_DOUBLE.get())
                .withGlyphIcon("\uF395", ICON_SIZE)
                .withCommand("add-double-dot")
                .withTooltip(Strings.ACTION_DOT_DOUBLE_TOOLTIP.get()),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_DOUBLE_DOT)
        );
    }

    /**
     * @param dots never {@link Dots#NONE}: deselecting already means "no dots"
     */
    private DotAction(
        MainFrame mainFrame, MessageCenter messageCenter,
        Dots dots,
        ActionPresentation presentation,
        OpName undoOpName
    ) {
        super(
            mainFrame, messageCenter,
            presentation,
            AvailabilityRules.DEFAULT
                .onSelectedLine(LineRule.DISABLES)
                .and(
                    Flag.DISABLE_WHEN_PLAYING,
                    Flag.DISABLE_WHEN_BAR_SELECTED,
                    Flag.DISABLE_WHEN_EDITING_TEXT,
                    Flag.DISABLE_WHEN_GRACE_DURATION_SELECTED,
                    // With no staff selection possible during a grace note entry this only decorates the
                    // preview, which becomes the host note the user is placing.
                    Flag.ENABLED_DURING_GRACE_ENTRY
                ),
            undoOpName
        );
        this.dots = dots;
    }

    @Override
    public @Nullable DottableElement admit(StaffElement element) {
        return element.asDurationElement();
    }

    @Override
    public boolean matchesElement(DottableElement element) {
        return element.dots() == dots;
    }

    @Override
    public boolean isChosenIn(EntryChoices choices) {
        return choices.dots() == dots;
    }

    @Override
    public EntryChoices chosenIn(EntryChoices choices, Toggle toggle) {
        return choices.withDots(dotsAfter(toggle));
    }

    @Override
    public ElementWrite<DottableElement> writeFor(Line line, int index, DottableElement element, Toggle toggle) {
        return new ElementWrite.SetDots(dotsAfter(toggle));
    }

    private Dots dotsAfter(Toggle toggle) {
        return toggle == Toggle.APPLY ? dots : Dots.NONE;
    }
}
