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
 * A window of the application, owned by the main frame.
 *
 * <p><strong>An instance serves one opening.</strong> The opener builds a dialog, shows it, and
 * drops it; closing the dialog disposes it. The window's geometry outlives a close in
 * {@link DialogGeometryStore}; nothing else may be carried from one opening to the next.
 *
 * <p><strong>A non-modal dialog must not be built a second time while one is showing.</strong> The
 * opener keeps the instance while {@link #isShowing()} answers true, and answers a repeat
 * invocation with {@link #toFront()}.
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

    /** True while every condition given to {@link #requireValid} holds, so also when there is none. */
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
     * Every binding that the dialog declares goes on these, so that {@link #dispose()} cancels it.
     */
    protected final Bindings bindings() {
        return bindings;
    }

    /**
     * Call it once for each rule, while the dialog or a tab is built, and not in response to an
     * edit: a condition is never removed, and it is read again each time its values change.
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

    /**
     * The container that takes the button row. A tabbed dialog must call
     * {@link #createTabbedContent} before it asks, or the row goes beside the sidebar.
     */
    protected Container getButtonPanelContainer() {
        return tabbedContent != null ? tabbedContent.buttonRowContainer() : contentPanel;
    }

    /**
     * Makes the content of a tabbed dialog, to be added to {@link #contentPanel}. Call it at most
     * once, from the constructor. Each tab's {@link Tab#initContents} runs during the call, so
     * everything that it reads must be assigned first.
     *
     * <p>Never build a {@code JTabbedPane} instead: the lifecycle methods of {@link Tab} are not
     * called for one.
     */
    protected JComponent createTabbedContent(Tab first, Tab... rest) {
        var content = new TabbedContent(first, rest);
        tabbedContent = content;
        return content.component();
    }

    /** What one opening on a given tab asks for. */
    private record ShowRequest(Tab tab, @Nullable JComponent focus) {}

    /**
     * Opens the dialog on a given tab, in place of {@link #show}, and returns as that does.
     *
     * @param tab one of the tabs given to {@link #createTabbedContent}
     * @param focus the control that holds the caret on this opening, in place of the one that
     *              {@link Tab#getInitialFocus} names; null leaves that one in charge
     */
    protected void showTab(Tab tab, @Nullable JComponent focus) {
        open(new ShowRequest(tab, focus));
    }

    /**
     * Posted because {@link JComponent#requestFocusInWindow} is a no-op while the window is not
     * showing, and showing a modal window blocks.
     *
     * @param component null to ask for no focus
     */
    static void requestFocusLater(@Nullable JComponent component) {
        if (component != null) {
            SwingUtilities.invokeLater(component::requestFocusInWindow);
        }
    }

    /**
     * A modal dialog returns from this only when it has closed; a modeless one returns at once.
     */
    public final void show() {
        open(null);
    }

    /**
     * For content that depends on a subclass's overrides, which a constructor cannot add. It is
     * called once, when the dialog is opened, before {@link #loadValues} and before the window is
     * packed.
     */
    @SuppressWarnings("NoopMethodInAbstractClass")
    protected void willShow() {}

    private void open(@Nullable ShowRequest request) {
        willShow();

        dialog.setName(TestNames.of(getClass()));
        dialog.setResizable(isResizable());

        // These anonymous listeners are also what keeps a modeless dialog reachable after its
        // opener returns: AWT holds the showing JDialog, and the JDialog holds them.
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

        loadValues();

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

    /**
     * Call it only on a showing dialog, and once: {@link VisibleDialogs} counts each close.
     */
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

    /** In pixels, beyond the width that the content asks for. */
    protected int getExtraWidth() {
        return 0;
    }

    /** In pixels, beyond the height that the content asks for. */
    protected int getExtraHeight() {
        return 0;
    }

    /**
     * The component that gets the standard padding in a dialog with no tabs. Opening the dialog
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
     * Call it when the content changes height while the dialog is up: the window's size is pinned
     * when it opens, so it does not follow the content. Before the window is up it does nothing.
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
    protected void loadValues() {}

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
     * One page of a tabbed dialog.
     *
     * <p><strong>A tab populates and displays; it does not commit and it does not validate.</strong>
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

        private final GridBagConstraints constraints =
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

        /**
         * Adds the tab's controls, with {@link #add}. It is called once, from
         * {@link BaseDialog#createTabbedContent}; the tab's constructor adds none.
         */
        protected abstract void initContents();

        protected final void addSectionGap() {
            add(Box.createVerticalStrut(FlatLafKey.DIALOG_SECTION_GAP.get()));
        }

        /**
         * Called when the tab is selected, also when the dialog opens on it, which is before the
         * window is up.
         */
        protected void tabWillShow() {}

        /**
         * Null leaves the platform's default first focusable control in charge. A control passed
         * to {@link BaseDialog#showTab} outranks this.
         */
        @Nullable
        protected JComponent getInitialFocus() {
            return null;
        }

        /**
         * It must be safe to repeat: it is also called for a tab that was never shown, and again
         * with no {@link #tabWillShow} in between.
         */
        protected void tabWillHide() {}

        /** Called for every tab, shown or not, when the dialog's window loses focus. */
        protected void windowDidLoseFocus() {}

        @Override
        public Component add(Component comp) {
            add(comp, constraints);
            return comp;
        }
    }

}
