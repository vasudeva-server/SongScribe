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

package songscribe.ui.component;

import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

import songscribe.dom.Direction;
import songscribe.ui.Mode;
import songscribe.ui.UIUtils;
import songscribe.ui.action.ToggleNotationAction;
import songscribe.ui.selection.Selection;

/**
 * Handles mouse and keyboard input that lands on the {@link ScoreView} itself rather
 * than on any score component.
 */
final class ScoreInputHandler extends KeyAdapter
    implements FocusListener, MouseListener, MouseWheelListener {

    private final ScoreView score;

    ScoreInputHandler(ScoreView score) {
        this.score = score;
    }

    @Override
    public void mouseClicked(MouseEvent e) {
        if (!UIUtils.isLeftButton(e)) {
            return;
        }

        // A click that reaches the view landed on no score component; each score
        // component handles its own.
        score.cancelPlacementAndDeselect();
    }

    @Override
    public void mousePressed(MouseEvent e) {
        if (!UIUtils.isLeftButton(e)) {
            return;
        }

        score.takeFocus();
    }

    @Override
    public void mouseReleased(MouseEvent e) {
    }

    @Override
    public void mouseEntered(MouseEvent e) {
        // Nothing to do: a preview exists only over a line, and a mouse move there places it.
    }

    @Override
    public void mouseExited(MouseEvent e) {
        // Belt and braces: leaving the score normally exits the owning line first, which takes
        // its own preview down. This covers the cursor leaving without that exit being
        // delivered, where the preview would otherwise be left painted.
        score.getPreviewManager().takeDownPreview();
    }

    @Override
    public void focusGained(FocusEvent e) {
    }

    @Override
    public void focusLost(FocusEvent e) {
        score.getPreviewManager().forgetAlt();
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        if ((e.getModifiersEx() & UIUtils.MENU_SHORTCUT_MASK) != UIUtils.MENU_SHORTCUT_MASK) {
            score.forwardWheelScroll(e);
            return;
        }

        // The menu-shortcut modifier held during a wheel/two-finger-scroll gesture is the
        // platform zoom convention (Cmd+scroll on macOS, Ctrl+scroll elsewhere).
        e.consume();
        score.zoomByWheel(e.getPreciseWheelRotation(), e.getPoint());
    }

    @Override
    public void keyPressed(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_ALT) {
            score.getPreviewManager().altDidChange(true);
        } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
            if (score.editMode().getGraceEntry().isInProgress()) {
                score.editMode().getGraceEntry().cancel();
            } else if (score.editMode().getInsertionPointMode().isInProgress()) {
                // First Escape cancels the pending placement and leaves any selection intact;
                // a second Escape then falls through to the deselect below.
                score.editMode().getInsertionPointMode().cancel();
            } else if (score.isInSelectMode()) {
                score.clearSelection();
            }
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_ALT) {
            score.getPreviewManager().altDidChange(false);
        }
    }

    ScoreKeyBindings installKeyBindings(JComponent component) {
        var keyBindings = new ScoreKeyBindings(component);

        bind(keyBindings, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), this::placeOrEditLyric);
        bind(keyBindings, KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), () -> shiftSelectionPitch(Direction.UP));
        bind(keyBindings, KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), () -> shiftSelectionPitch(Direction.DOWN));
        bind(keyBindings, KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), () -> moveSelection(Selection.Step.PREVIOUS));
        bind(keyBindings, KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), () -> moveSelection(Selection.Step.NEXT));
        bind(
            keyBindings,
            KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, InputEvent.SHIFT_DOWN_MASK),
            () -> extendSelection(Selection.Step.PREVIOUS));
        bind(
            keyBindings,
            KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, InputEvent.SHIFT_DOWN_MASK),
            () -> extendSelection(Selection.Step.NEXT));

        // The keystroke is the constant the action the binding falls through to also uses, not a
        // literal repeated here: the fall-through only reaches the right action while the two
        // agree, and nothing else would notice if they stopped agreeing.
        registerLastInsertionBinding(
            keyBindings, ToggleNotationAction.BEAM_KEYSTROKE, ScoreViewController::toggleBeamWithPrevious);
        registerLastInsertionBinding(
            keyBindings, ToggleNotationAction.GLISSANDO_KEYSTROKE, ScoreViewController::toggleGlissandoWithPrevious);
        registerLastInsertionBinding(
            keyBindings, ToggleNotationAction.FALL_KEYSTROKE, ScoreViewController::toggleFallOnLastInsertion);
        registerLastInsertionBinding(
            keyBindings, ToggleNotationAction.TIE_KEYSTROKE, ScoreViewController::toggleTieWithPrevious);

        return keyBindings;
    }

    /**
     * The binding lives on the focused score, not on the target action: that action stays
     * disabled in edit mode, and a disabled action in the window's input map is skipped, so it
     * could never report failure.
     * <p>
     * The mode guard is an {@code isEnabled} override, not an early return from
     * {@code actionPerformed}: Swing stops at an enabled binding, so a guard that did nothing
     * would swallow the key and leave select mode with no working shortcut. Reporting it as
     * disabled lets the search reach the target action's own accelerator in the root pane.
     */
    private void registerLastInsertionBinding(
        ScoreKeyBindings keyBindings,
        KeyStroke keyStroke,
        Consumer<? super ScoreViewController> operation
    ) {
        keyBindings.register(keyStroke,
            new AbstractAction() {
                @Override
                public boolean isEnabled() {
                    // A grace note entry and a pending placement own the keyboard while they are in
                    // progress, matching the precedence the Escape branch establishes above.
                    return score.getMode() == Mode.EDIT
                        && !score.editMode().getGraceEntry().isInProgress()
                        && !score.editMode().getInsertionPointMode().isInProgress();
                }

                @Override
                public void actionPerformed(ActionEvent e) {
                    operation.accept(score.getController());
                }
            });
    }

    private static void bind(ScoreKeyBindings keyBindings, KeyStroke keyStroke, Runnable body) {
        keyBindings.register(keyStroke,
            new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    body.run();
                }
            });
    }

    /**
     * A pending placement is made at its tracked insertion point, and stays pending with no tracked
     * point. With none pending, the lyric editor opens on the selection.
     */
    private void placeOrEditLyric() {
        var insertionPointMode = score.editMode().getInsertionPointMode();

        if (insertionPointMode.isInProgress()) {
            insertionPointMode.place();
        } else {
            score.editLyricOnSelection();
        }
    }

    private void shiftSelectionPitch(Direction direction) {
        var elementRange = score.getSelectionCoordinator().getSelectedElementRange();

        if (elementRange != null) {
            score.getController().shiftSelectionPitch(elementRange, direction);
        }
    }

    private void moveSelection(Selection.Step step) {
        if (score.getSelectionCoordinator().moveSelection(step)) {
            score.selectionChanged();
        }
    }

    private void extendSelection(Selection.Step step) {
        var range = score.getSelectionCoordinator().getRange();

        if (range == null) {
            return;
        }

        var target = range.extensionTarget(step);

        if (target != null) {
            score.extendSelectionTo(target);
        }
    }
}
