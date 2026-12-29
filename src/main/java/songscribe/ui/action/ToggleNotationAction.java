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

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.ui.MusicEditOperations;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/** A command that adds a notation to the selected notes, or takes it off them. */
public final class ToggleNotationAction extends UIAction {

    // Constants, not read off the actions: the score binds the same keystrokes for its
    // last-insertion operations, and the score is built before the actions exist.
    public static final KeyStroke BEAM_KEYSTROKE = KeyStroke.getKeyStroke(KeyEvent.VK_B, 0);
    public static final KeyStroke TIE_KEYSTROKE = KeyStroke.getKeyStroke(KeyEvent.VK_T, 0);
    public static final KeyStroke GLISSANDO_KEYSTROKE =
        KeyStroke.getKeyStroke(KeyEvent.VK_G, InputEvent.SHIFT_DOWN_MASK);
    public static final KeyStroke FALL_KEYSTROKE = KeyStroke.getKeyStroke(KeyEvent.VK_F, 0);

    private final Predicate<? super MusicEditOperations> canToggle;
    private final Consumer<? super ToggleNotationAction> operation;

    public static ToggleNotationAction createBeamAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new ToggleNotationAction(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_BEAM_TOGGLE.get())
                .withSvgIcon("beam.svg", 28)
                .withCommand("toggle-beam")
                .withTooltip(Strings.ACTION_BEAM_TOGGLE_TOOLTIP.get())
                .withAccelerator(BEAM_KEYSTROKE),
            new Behavior(
                SelectionRequirement.MULTIPLE,
                MusicEditOperations::canToggleBeaming,
                action -> action.getMusicEditOperations().toggleBeaming()
            )
        );
    }

    public static ToggleNotationAction createTieAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new ToggleNotationAction(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_TIE_TOGGLE.get())
                .withGlyphIcon("\uF373", 20)
                .withCommand("toggle-tie")
                .withTooltip(Strings.ACTION_TIE_TOGGLE_TOOLTIP.get())
                .withAccelerator(TIE_KEYSTROKE),
            new Behavior(
                // One note is enough: its tie can cross a line break.
                SelectionRequirement.AT_LEAST_ONE,
                MusicEditOperations::canToggleTie,
                action -> action.getMusicEditOperations().toggleTie()
            )
        );
    }

    public static ToggleNotationAction createGlissandoAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new ToggleNotationAction(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_GLISSANDO_TOGGLE.get())
                .withSvgIcon("connecting-glissando.svg", 26)
                .withCommand("toggle-glissando")
                .withTooltip(Strings.ACTION_GLISSANDO_TOGGLE_TOOLTIP.get())
                .withAccelerator(GLISSANDO_KEYSTROKE),
            new Behavior(
                // One note is enough: it pairs with the note before it.
                SelectionRequirement.AT_LEAST_ONE,
                MusicEditOperations::canToggleGlissando,
                action -> action.getScoreViewController().toggleGlissando()
            )
        );
    }

    public static ToggleNotationAction createFallAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new ToggleNotationAction(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_FALL_TOGGLE.get())
                .withSvgIcon("fall.svg", 26)
                .withCommand("toggle-fall")
                .withTooltip(Strings.ACTION_FALL_TOGGLE_TOOLTIP.get())
                .withAccelerator(FALL_KEYSTROKE),
            new Behavior(
                // A fall applies to one note.
                SelectionRequirement.AT_LEAST_ONE,
                MusicEditOperations::canToggleFall,
                action -> action.getScoreViewController().toggleFall()
            )
        );
    }

    /** What tells one notation command from another, apart from how it is presented. */
    private record Behavior(
        SelectionRequirement selection,
        Predicate<? super MusicEditOperations> canToggle,
        Consumer<? super ToggleNotationAction> operation
    ) {}

    private ToggleNotationAction(
        MainFrame mainFrame, MessageCenter messageCenter, ActionPresentation presentation, Behavior behavior
    ) {
        super(
            mainFrame, messageCenter,
            presentation,
            AvailabilityRules.DEFAULT
                .requiring(behavior.selection())
                .onSelectedLine(LineRule.DISABLES)
                .and(
                    Flag.DISABLE_WHEN_BAR_SELECTED,
                    Flag.DISABLE_WHEN_PLAYING,
                    Flag.DISABLE_WHEN_EDITING_TEXT
                )
        );
        canToggle = behavior.canToggle();
        operation = behavior.operation();
    }

    @Override
    protected boolean enableFromOwnRule() {
        return canToggle.test(getMusicEditOperations());
    }

    @Override
    protected void performAction(ActionEvent e) {
        operation.accept(this);
    }
}
