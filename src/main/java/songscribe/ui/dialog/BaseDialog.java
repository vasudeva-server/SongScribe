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
package songscribe.ui.dialog;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.binding.Bindings;
import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;
import songscribe.checks.RequiresTestName;
import songscribe.checks.TestNames;
import songscribe.lifecycle.Disposable;
import songscribe.ui.FlatLafKey;
import songscribe.ui.component.MainFrame;
import songscribe.util.UIUtils;

/**
 * The base class for all application dialogs.
 *
 * <p><strong>An instance serves one opening.</strong> The opener builds a dialog, shows it, and
 * drops it. The window's geometry outlives a close in {@link DialogGeometryStore}; nothing else
 * may be carried from one opening to the next.
 *
 * <p><strong>A non-modal dialog must not be built twice while one is up.</strong> The opener keeps
 * the dialog while {@link #isShowing()} answers true and answers a repeat invocation with
 * {@link #toFront()} — see {@link songscribe.ui.action.DialogOpenAction#open()}, which every entry
 * point to a non-modal dialog goes through.
 *
 * <p><strong>A non-modal dialog stays reachable after its opener returns</strong> through the
 * anonymous {@link WindowAdapter}s that {@link #show} registers, which the {@link JDialog}
 * holds. Removing them without an equivalent reference would make the dialog collectible
 * mid-use.
 *
 * <h2>Lifecycle</h2>
 *
 * <p>{@link #close()} calls {@link #dispose()}. An instance is not reusable afterwards.
 */
@RequiresTestName
public abstract class BaseDialog implements Disposable {

    public static final String TAB_LIST = "tab-list";

    private final MainFrame mainFrame;
    private final JDialog dialog;
    protected final JPanel contentPanel = new JPanel(new BorderLayout());
    private final Bindings bindings = new Bindings();

    // The conditions every one of which must hold for this dialog's values to be
    // committable. Held as an immutable list inside a property, and replaced rather than
    // added to, because that is what notifies: a condition contributed after `valid` is
    // already bound has to reach the binding, and a mutated list would not.
    private final ValueProperty<List<ObservableValue<Boolean>>> validityConditions =
        new ValueProperty<>(List.of());

    protected final ObservableValue<Boolean> valid =
        bindings.computed(() -> validityConditions.get().stream().allMatch(ObservableValue::get));

    private @Nullable TabbedContent tabbedContent = null;

    private @Nullable Component savedFocusOwner;

    private final RepackHold repackHold = new RepackHold();

    public boolean isShowing() {
        return dialog.isShowing();
    }

    public void toFront() {
        dialog.toFront();
        dialog.requestFocus();
    }

    /**
     * Every binding the dialog declares belongs to these, and {@link #dispose()} cancels them.
     */
    protected final Bindings bindings() {
        return bindings;
    }

    /**
     * Call it while building, not in response to an edit: a condition is a value that answers
     * over and over, not an answer.
     */
    protected final void requireValid(ObservableValue<Boolean> condition) {
        var conditions = new ArrayList<>(validityConditions.get());
        conditions.add(condition);
        validityConditions.set(List.copyOf(conditions));
    }

    @Override
    public void dispose() {
        bindings.dispose();
        Toolkit.getDefaultToolkit().removeAWTEventListener(repackHold);
    }

    protected BaseDialog(MainFrame mainFrame, String title, Modality modality) {
        this.mainFrame = mainFrame;

        // Owned even when modeless. An unowned window carries no menu bar, so the menus
        // go away for as long as it is frontmost. The cost of ownership is that AWT keeps
        // an owned window above its owner for as long as it exists, so a modeless dialog
        // cannot be pushed behind the score — that is the lesser of the two.
        dialog = new JDialog(mainFrame, title, modality.isModal());
    }

    protected Container getButtonPanelContainer() {
        return tabbedContent != null ? tabbedContent.buttonRowContainer() : contentPanel;
    }

    /**
     * The container for a tabbed dialog. Never build a {@code JTabbedPane} instead: the tab
     * lifecycle callbacks fire from this container's selection listener.
     */
    protected JComponent createTabbedContent(Tab first, Tab... rest) {
        var content = new TabbedContent(first, rest);
        tabbedContent = content;
        return content.component();
    }

    private record ShowRequest(Tab tab, @Nullable JComponent focus) {}

    /**
     * {@code focus} holds the caret, or the platform's default first focusable control when it
     * is null. A tab that always leads with the same control overrides
     * {@link Tab#getInitialFocus} instead.
     */
    protected void showTab(Tab tab, @Nullable JComponent focus) {
        open(new ShowRequest(tab, focus));
    }

    /**
     * Posted because {@link JComponent#requestFocusInWindow} is a no-op while the window is not
     * showing, and showing a modal window blocks.
     */
    static void requestFocusLater(@Nullable JComponent component) {
        if (component != null) {
            SwingUtilities.invokeLater(component::requestFocusInWindow);
        }
    }

    public final void show() {
        open(null);
    }

    /**
     * For content that depends on a subclass's overrides, which a constructor cannot add. It runs
     * once, before the window is packed.
     */
    @SuppressWarnings("NoopMethodInAbstractClass")
    protected void willShow() {}

    private void open(@Nullable ShowRequest request) {
        willShow();

        dialog.setName(TestNames.of(getClass()));
        dialog.setResizable(isResizable());
        dialog.addWindowListener(
            new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    close();
                }
            }
        );
        dialog.addWindowFocusListener(
            new WindowAdapter() {
                @Override
                public void windowLostFocus(WindowEvent e) {
                    savedFocusOwner = dialog.getFocusOwner();

                    if (tabbedContent != null) {
                        tabbedContent.windowDidLoseFocus();
                    }
                }

                @Override
                public void windowGainedFocus(WindowEvent e) {
                    if (savedFocusOwner != null) {
                        savedFocusOwner.requestFocusInWindow();
                        savedFocusOwner = null;
                    }
                }
            }
        );

        UIUtils.addStandardDialogKeyBindings(dialog);

        dialog.setContentPane(contentPanel);

        var defaultButton = getDefaultButton();

        if (defaultButton != null) {
            dialog.getRootPane().setDefaultButton(defaultButton);
        }

        getData();

        // The caller asked for this control on this particular open, so it outranks the
        // shown tab's standing choice of leading control.
        var initialFocus = request == null ? null : request.focus();
        var content = tabbedContent;

        if (content == null) {
            getPaddedComponent().setBorder(UIUtils.spacingBorder(getStandardPaddingKey()));
        } else {
            var tab = request == null ? content.firstTab() : request.tab();
            content.select(tab);

            if (initialFocus == null) {
                initialFocus = content.initialFocus(tab);
            }
        }

        dialog.pack();
        pinSizeToPreferred();

        var geometry = DialogGeometryStore.load(getClass());

        if (geometry != null) {
            geometry.applyTo(dialog);
        } else {
            UIUtils.positionDialog(dialog, mainFrame);
        }

        // Force layout commitment before showing to prevent flash on first display
        dialog.validate();

        mainFrame.visibleDialogs().shown();

        requestFocusLater(initialFocus);
        Toolkit.getDefaultToolkit().addAWTEventListener(repackHold, AWTEvent.MOUSE_EVENT_MASK);

        try {
            dialog.setVisible(true);
        } catch (Exception e) {
            tearDown();
            throw e;
        }
    }

    protected final void close() {
        try {
            if (tabbedContent != null) {
                tabbedContent.tabsWillHide();
            }

            DialogGeometryStore.save(getClass(), DialogGeometry.of(dialog));
        } finally {
            tearDown();
        }
    }

    private void tearDown() {
        // The window goes first: handlers of DialogVisibilityDidChangeNotification rely on the
        // dialog being gone (Component.getMousePosition() on a component that the dialog covered
        // returns a real value only once the window is removed).
        dialog.dispose();
        mainFrame.visibleDialogs().hidden();
        dispose();
    }

    /**
     * {@code null} if there is no default button.
     */
    protected @Nullable JButton getDefaultButton() {
        return null;
    }

    protected boolean isResizable() {
        return false;
    }

    protected int getExtraWidth() {
        return 0;
    }

    protected int getExtraHeight() {
        return 0;
    }

    /**
     * The component that gets the standard padding in a dialog with no sidebar. Showing the dialog
     * replaces the border of this component.
     */
    protected JComponent getPaddedComponent() {
        return contentPanel;
    }

    private FlatLafKey<Insets> getStandardPaddingKey() {
        return hasButtons() ? FlatLafKey.DIALOG_STD_BUTTONS_PADDING : FlatLafKey.DIALOG_STD_PADDING;
    }

    protected boolean hasButtons() {
        return false;
    }

    /**
     * Must be called immediately after {@link JDialog#pack()}.
     */
    private void pinSizeToPreferred() {
        var size = dialog.getPreferredSize();
        size.width += getExtraWidth();
        size.height += getExtraHeight();
        dialog.setPreferredSize(size);
        dialog.setSize(size);
        dialog.setMinimumSize(size);
    }

    /**
     * For a tab whose content changes height at runtime, which the size pinned at show time
     * would otherwise starve.
     *
     * <p>While a mouse button is down, the repack waits until the release has been delivered, so
     * a press still ends in a click on the control it started on.
     */
    protected void repackToContent() {
        // The window is not up while the dialog is built and filled, and content-population code
        // (document listeners on a tab's fields, say) calls this then.
        if (!isShowing() || repackHold.deferWhileButtonDown()) {
            return;
        }

        var location = dialog.getLocation();
        dialog.setPreferredSize(null);
        dialog.setMinimumSize(null);
        dialog.pack();
        pinSizeToPreferred();
        dialog.setLocation(location);
    }

    /**
     * <strong>Window parenting only.</strong> It is not a route to the score: the document is
     * reached only through a {@link DocumentDialogController}.
     */
    protected MainFrame getMainFrame() {
        return mainFrame;
    }

    @SuppressWarnings("NoopMethodInAbstractClass")
    protected void getData() {}

    /**
     * Holds a repack while a mouse button is down. A repack moves the controls, so
     * one that runs between a press and its release puts the release off the pressed control, and
     * Swing then reports no click. A text field that commits on focus loss repacks on exactly that
     * press, when the press is on Cancel or OK.
     */
    private final class RepackHold implements AWTEventListener {

        private static final int ANY_BUTTON_DOWN =
            InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON2_DOWN_MASK | InputEvent.BUTTON3_DOWN_MASK;

        private boolean buttonDown = false;
        private boolean repackWaiting = false;

        /**
         * @return whether the repack must wait; when it must, it runs once the release has been
         *     delivered
         */
        boolean deferWhileButtonDown() {
            if (buttonDown) {
                repackWaiting = true;
            }

            return buttonDown;
        }

        @Override
        public void eventDispatched(AWTEvent event) {
            if (!(event instanceof MouseEvent mouseEvent)) {
                return;
            }

            // Read from every window's events, not only this dialog's: a press on a combo box
            // opens a popup window, and the release then goes to that window.
            buttonDown = (mouseEvent.getModifiersEx() & ANY_BUTTON_DOWN) != 0;

            if (!buttonDown && repackWaiting) {
                repackWaiting = false;

                // A listener sees the release before the pressed control does, so the repack is
                // queued behind the click the release completes.
                SwingUtilities.invokeLater(BaseDialog.this::repackToContent);
            }
        }
    }

    /**
     * <strong>A tab populates and displays; it does not commit and it does not validate.</strong>
     * A rule that spans tabs cannot be checked from inside one, and a commit split across tabs is
     * several undo steps for one edit. See {@link StandardDialog}.
     *
     * <p><strong>A button inside a tab is a plain {@code JButton}, never a
     * {@code UIAction}</strong>: a {@code UIAction} registers with the message bus in its
     * constructor and needs an owner to release it, and a tab has no disposal point beyond the
     * dialog's bindings.
     */
    @SuppressWarnings("NoopMethodInAbstractClass")
    protected abstract class Tab extends JPanel {

        protected final GridBagConstraints constraints =
            new GridBagConstraints();

        private final String title;

        protected Tab(String title) {
            this(title, getStandardPaddingKey());
        }

        protected Tab(String title, FlatLafKey<Insets> paddingKey) {
            this.title = title;
            setLayout(new GridBagLayout());

            setBorder(UIUtils.spacingBorder(paddingKey));

            constraints.gridx = 0;
            constraints.gridy = GridBagConstraints.RELATIVE;
            constraints.anchor = GridBagConstraints.NORTHWEST;
            constraints.fill = GridBagConstraints.HORIZONTAL;
            constraints.weightx = 1.0;
            constraints.weighty = 0;
        }

        String getTitle() {
            return title;
        }

        protected final Bindings bindings() {
            return BaseDialog.this.bindings;
        }

        protected final void requireValid(ObservableValue<Boolean> condition) {
            BaseDialog.this.requireValid(condition);
        }

        protected final MainFrame getMainFrame() {
            return BaseDialog.this.getMainFrame();
        }

        protected final void repackToContent() {
            BaseDialog.this.repackToContent();
        }

        final void build() {
            initContents();

            constraints.gridx = 0;
            constraints.weightx = 1.0;
            constraints.weighty = 1.0;
            constraints.fill = GridBagConstraints.BOTH;
            add(Box.createGlue(), constraints);
        }

        protected abstract void initContents();

        protected final void addSectionGap() {
            add(Box.createVerticalStrut(FlatLafKey.DIALOG_SECTION_GAP.get()));
        }

        protected void tabWillShow() {}

        /**
         * Null leaves the platform's default first focusable control in charge. A control passed
         * to {@link BaseDialog#showTab} outranks this.
         */
        @Nullable
        protected JComponent getInitialFocus() {
            return null;
        }

        protected void tabWillHide() {}

        protected void windowDidLoseFocus() {}

        @Override
        public Component add(Component comp) {
            add(comp, constraints);
            return comp;
        }
    }

}
