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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

import songscribe.dom.Direction;
import songscribe.ui.ComponentKeyBinding;
import songscribe.ui.Mode;
import songscribe.ui.UIUtils;
import songscribe.ui.action.ToggleNotationAction;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.selection.Selection;
import songscribe.ui.selection.SelectionCoordinator;

/**
 * Handles mouse and keyboard input that lands on the {@link ScoreView} itself rather
 * than on any score component.
 */
public final class ScoreInputHandler extends KeyAdapter
    implements FocusListener, MouseListener, MouseWheelListener {

    private final InputHandlerCallback callback;

    public ScoreInputHandler(InputHandlerCallback callback) {
        this.callback = callback;
    }

    @Override
    public void mouseClicked(MouseEvent e) {
        if (!UIUtils.isLeftButton(e)) {
            return;
        }

        // A click that reaches the view landed on no score component; each score
        // component handles its own.
        callback.cancelPlacementAndDeselect();
    }

    @Override
    public void mousePressed(MouseEvent e) {
        if (!UIUtils.isLeftButton(e)) {
            return;
        }

        callback.takeFocus();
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
        callback.getPreviewManager().takeDownPreview();
    }

    @Override
    public void focusGained(FocusEvent e) {
    }

    @Override
    public void focusLost(FocusEvent e) {
        callback.getPreviewManager().forgetAlt();
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        if ((e.getModifiersEx() & UIUtils.MENU_SHORTCUT_MASK) != UIUtils.MENU_SHORTCUT_MASK) {
            callback.forwardWheelScroll(e);
            return;
        }

        // The menu-shortcut modifier held during a wheel/two-finger-scroll gesture is the
        // platform zoom convention (Cmd+scroll on macOS, Ctrl+scroll elsewhere).
        e.consume();
        callback.zoomByWheel(e.getPreciseWheelRotation(), e.getPoint());
    }

    @Override
    public void keyPressed(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_ALT) {
            callback.getPreviewManager().altDidChange(true);
        } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
            if (EditModeManager.getGraceEntry().isInProgress()) {
                EditModeManager.getGraceEntry().cancel();
            } else if (EditModeManager.getInsertionPointMode().isInProgress()) {
                // First Escape cancels the pending placement and leaves any selection intact;
                // a second Escape then falls through to the deselect below.
                EditModeManager.getInsertionPointMode().cancel();
            } else if (callback.isInSelectMode()) {
                callback.clearSelection();
            }
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_ALT) {
            callback.getPreviewManager().altDidChange(false);
        }
    }

    private static final int[] KEY_CODES = {
        KeyEvent.VK_UP,
        KeyEvent.VK_DOWN,
        KeyEvent.VK_LEFT,
        KeyEvent.VK_RIGHT,
        KeyEvent.VK_PAGE_UP,
        KeyEvent.VK_PAGE_DOWN,
        KeyEvent.VK_ENTER,
    };

    Map<KeyStroke, Object> installKeyBindings(JComponent component) {
        var bindings = new LinkedHashMap<KeyStroke, Object>();
        var keyBindings = new KeyBindings(bindings, component);

        for (var keyCode : KEY_CODES) {
            registerBinding(keyBindings, KeyStroke.getKeyStroke(keyCode, 0));
        }

        // Shift+Left/Right extend or shrink an existing selection.
        registerBinding(keyBindings, KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, InputEvent.SHIFT_DOWN_MASK));
        registerBinding(keyBindings, KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, InputEvent.SHIFT_DOWN_MASK));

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

        return bindings;
    }

    /**
     * @param bindings every keystroke bound, with the key that the input map and the action map
     *     share for it
     */
    private record KeyBindings(Map<? super KeyStroke, Object> bindings, JComponent component) {

        void register(KeyStroke keyStroke, Action action) {
            var actionKey = new Object();
            bindings.put(keyStroke, actionKey);
            new ComponentKeyBinding(ComponentKeyBinding.Scope.FOCUSED, keyStroke, actionKey, action).bindTo(component);
        }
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
        KeyBindings keyBindings,
        KeyStroke keyStroke,
        Consumer<? super ScoreViewController> operation
    ) {
        keyBindings.register(keyStroke,
            new AbstractAction() {
                @Override
                public boolean isEnabled() {
                    // A grace note entry and a pending placement own the keyboard while they are in
                    // progress, matching the precedence the Escape branch establishes above.
                    // The mode test comes first so the manager is not consulted outside edit mode.
                    return callback.getMode() == Mode.EDIT
                        && !EditModeManager.getGraceEntry().isInProgress()
                        && !EditModeManager.getInsertionPointMode().isInProgress();
                }

                @Override
                public void actionPerformed(ActionEvent e) {
                    operation.accept(callback.getController());
                }
            });
    }

    private void registerBinding(KeyBindings keyBindings, KeyStroke keyStroke) {
        var shift = (keyStroke.getModifiers() & InputEvent.SHIFT_DOWN_MASK) != 0;
        keyBindings.register(keyStroke, new KeyAction(callback, keyStroke.getKeyCode(), shift));
    }

    private static class KeyAction extends AbstractAction {

        private final InputHandlerCallback callback;
        private final int code;
        private final boolean shift;

        KeyAction(InputHandlerCallback callback, int code, boolean shift) {
            this.callback = callback;
            this.code = code;
            this.shift = shift;
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            // Return/Enter completes a pending placement at the tracked insertion point;
            // with no tracked point it is a no-op and the placement stays pending. With no
            // placement pending it opens the lyric editor on the current selection.
            if (code == KeyEvent.VK_ENTER) {
                var insertionPointMode = EditModeManager.getInsertionPointMode();

                if (insertionPointMode.isInProgress()) {
                    insertionPointMode.place();
                } else {
                    callback.editLyricOnSelection();
                }

                return;
            }

            var coordinator = callback.getSelectionCoordinator();
            var elementRange = coordinator.getSelectedElementRange();

            // Shift+Left/Right extend the active selection; with no selection there is
            // nothing to extend.
            if (shift) {
                if (elementRange != null) {
                    extendSelection(coordinator);
                }

                return;
            }

            // With an active selection, arrow keys control that selection.
            if (elementRange != null) {
                handleSelectionArrow(coordinator);
            }
        }

        private void extendSelection(SelectionCoordinator coordinator) {
            var range = coordinator.getRange();

            if (range == null) {
                return;
            }

            var target = range.extensionTarget(
                (code == KeyEvent.VK_LEFT) ? Selection.Step.PREVIOUS : Selection.Step.NEXT);

            if (target != null) {
                callback.extendSelectionTo(target);
            }
        }

        private void handleSelectionArrow(SelectionCoordinator coordinator) {
            switch (code) {
                case KeyEvent.VK_UP -> callback.getController().shiftSelectionPitch(Direction.UP);
                case KeyEvent.VK_DOWN -> callback.getController().shiftSelectionPitch(Direction.DOWN);
                case KeyEvent.VK_LEFT -> moveSelection(coordinator, Selection.Step.PREVIOUS);
                case KeyEvent.VK_RIGHT -> moveSelection(coordinator, Selection.Step.NEXT);
                default -> { }
            }

            // Up/Down repaint via the SongDidChangeNotification the pitch shift commits;
            // Left/Right repaint through the selection coordinator.
        }

        private void moveSelection(SelectionCoordinator coordinator, Selection.Step step) {
            if (coordinator.moveSelection(step)) {
                callback.selectionChanged();
            }
        }
    }
}
