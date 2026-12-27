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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.OpName;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.component.MainFrame;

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
    private final @Nullable OpName undoOpName;

    public static ToggleNotationAction createBeamAction(MainFrame mainFrame) {
        return new ToggleNotationAction(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_BEAM_TOGGLE))
                .withSvgIcon("beam.svg", 28)
                .withCommand("toggle-beam")
                .withTooltip(Strings.get(Strings.ACTION_BEAM_TOGGLE_TOOLTIP))
                .withAccelerator(BEAM_KEYSTROKE),
            new Behavior(
                SelectionRequirement.MULTIPLE,
                MusicEditOperations::canToggleBeaming,
                action -> action.getMusicEditOperations().toggleBeaming(),
                OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_BEAM)
            )
        );
    }

    /**
     * Takes {@link SelectionRequirement#AT_LEAST_ONE}, not {@link SelectionRequirement#MULTIPLE}: a tie
     * across a line break is offered on a single selected note, and the size requirement is
     * checked before {@code canToggle}.
     */
    public static ToggleNotationAction createTieAction(MainFrame mainFrame) {
        return new ToggleNotationAction(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_TIE_TOGGLE))
                .withGlyphIcon("\uF373", 20)
                .withCommand("toggle-tie")
                .withTooltip(Strings.get(Strings.ACTION_TIE_TOGGLE_TOOLTIP))
                .withAccelerator(TIE_KEYSTROKE),
            new Behavior(
                SelectionRequirement.AT_LEAST_ONE,
                MusicEditOperations::canToggleTie,
                action -> action.getMusicEditOperations().toggleTie(),
                OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_TIE)
            )
        );
    }

    /**
     * Takes {@link SelectionRequirement#AT_LEAST_ONE}, not {@link SelectionRequirement#MULTIPLE}: a
     * single selected note pairs with the note before it.
     * <p>
     * The undo-op-name key is {@code null}: {@code MusicEditOperations} labels its own bracket, so
     * the action must not impose a static label.
     */
    public static ToggleNotationAction createGlissandoAction(MainFrame mainFrame) {
        return new ToggleNotationAction(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_GLISSANDO_TOGGLE))
                .withSvgIcon("connecting-glissando.svg", 26)
                .withCommand("toggle-glissando")
                .withTooltip(Strings.get(Strings.ACTION_GLISSANDO_TOGGLE_TOOLTIP))
                .withAccelerator(GLISSANDO_KEYSTROKE),
            new Behavior(
                SelectionRequirement.AT_LEAST_ONE,
                MusicEditOperations::canToggleGlissando,
                action -> action.getScoreViewController().toggleGlissando(),
                null
            )
        );
    }

    /**
     * Takes {@link SelectionRequirement#AT_LEAST_ONE}, not {@link SelectionRequirement#MULTIPLE}: a
     * fall applies to a single note.
     * <p>
     * The undo-op-name key is {@code null}: {@code MusicEditOperations} labels its own bracket, so
     * the action must not impose a static label.
     */
    public static ToggleNotationAction createFallAction(MainFrame mainFrame) {
        return new ToggleNotationAction(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_FALL_TOGGLE))
                .withSvgIcon("fall.svg", 26)
                .withCommand("toggle-fall")
                .withTooltip(Strings.get(Strings.ACTION_FALL_TOGGLE_TOOLTIP))
                .withAccelerator(FALL_KEYSTROKE),
            new Behavior(
                SelectionRequirement.AT_LEAST_ONE,
                MusicEditOperations::canToggleFall,
                action -> action.getScoreViewController().toggleFall(),
                null
            )
        );
    }

    /**
     * @param undoOpName {@code null} when the operation labels its own bracket
     */
    private record Behavior(
        SelectionRequirement selection,
        Predicate<? super MusicEditOperations> canToggle,
        Consumer<? super ToggleNotationAction> operation,
        @Nullable OpName undoOpName
    ) {}

    private ToggleNotationAction(MainFrame mainFrame, ActionPresentation presentation, Behavior behavior) {
        super(
            mainFrame,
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
        undoOpName = behavior.undoOpName();
    }

    @Override
    public @Nullable OpName getUndoOpName() {
        return undoOpName;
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
