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

import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.OpName;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.edit.EntryChoices;

/** The toggle of one articulation on notes. */
public final class ArticulationAction extends NoteOnlyAction implements UIAction.EntryChooser<NoteElement> {

    private static final int ICON_SIZE = 22;

    private final ArticulationType articulationType;

    public static ArticulationAction createAccentAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new ArticulationAction(
            mainFrame, messageCenter,
            ArticulationType.ACCENT,
            ActionPresentation.named(Strings.ACTION_ACCENT.get())
                .withGlyphIcon("\uF38C", ICON_SIZE)
                .withCommand("accent")
                .withTooltip(Strings.ACTION_ACCENT_TOOLTIP.get())
                .withAccelerator(KeyStroke.getKeyStroke('>')),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_ACCENT)
        );
    }

    public static ArticulationAction createStaccatoAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new ArticulationAction(
            mainFrame, messageCenter,
            ArticulationType.STACCATO,
            ActionPresentation.named(Strings.ACTION_STACCATO.get())
                .withGlyphIcon("\uF38E", ICON_SIZE)
                .withCommand("staccato")
                .withTooltip(Strings.ACTION_STACCATO_TOOLTIP.get())
                .withAccelerator(KeyStroke.getKeyStroke('<')),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_STACCATO)
        );
    }

    /**
     * @param presentation its accelerator is built from the character, not a virtual key code,
     *     because {@code <} and {@code >} have no virtual key code that is reliably reported. Do
     *     not "fix" it to one.
     */
    private ArticulationAction(
        MainFrame mainFrame, MessageCenter messageCenter,
        ArticulationType articulationType,
        ActionPresentation presentation,
        OpName undoOpName
    ) {
        super(
            mainFrame, messageCenter,
            presentation,
            // With no staff selection possible during a grace note entry this only decorates the preview,
            // which becomes the host note the user is placing.
            NoteOnlyAction.RULES.and(Flag.ENABLED_DURING_GRACE_ENTRY),
            undoOpName
        );
        this.articulationType = articulationType;
    }

    @Override
    public boolean matchesElement(NoteElement element) {
        return element.hasArticulation(articulationType);
    }

    @Override
    public boolean isChosenIn(EntryChoices choices) {
        return choices.articulations().contains(articulationType);
    }

    @Override
    public EntryChoices chosenIn(EntryChoices choices, Toggle toggle) {
        return switch (toggle) {
            case APPLY -> choices.withArticulation(articulationType);
            case REMOVE -> choices.withoutArticulation(articulationType);
        };
    }

    @Override
    public ElementWrite<NoteElement> writeFor(Line line, int index, NoteElement element, Toggle toggle) {
        return toggle == Toggle.REMOVE
            ? new ElementWrite.RemoveArticulation(articulationType)
            : new ElementWrite.PutArticulation(new Articulation(articulationType));
    }
}
