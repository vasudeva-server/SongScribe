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
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.binding.Bindings;
import songscribe.checks.RequiresTestName;
import songscribe.checks.TestNames;
import songscribe.lifecycle.Disposable;
import songscribe.ui.DialogWindows;
import songscribe.ui.FlatLafKey;
import songscribe.ui.UIUtils;
import songscribe.ui.UsableArea;
import songscribe.ui.VisibleDialogs;
import songscribe.ui.component.MainFrame;

/**
 * A window of the application, owned by the main frame.
 *
 * <p><strong>An instance serves one opening.</strong> The opener builds a dialog, shows it, and
 * drops it; closing the dialog disposes it. The window's geometry outlives a close; nothing else
 * may be carried from one opening to the next.
 */
@RequiresTestName
public abstract class BaseDialog implements Disposable {

    public static final String TAB_LIST = "tab-list";

    private final MainFrame mainFrame;
    private final JDialog dialog;
    private final VisibleDialogs.Membership membership;
    protected final JPanel contentPanel = new JPanel(new BorderLayout());
    private final Bindings bindings = new Bindings();

    private @Nullable TabbedContent tabbedContent = null;

    private final RepackHold repackHold = new RepackHold();

    /**
     * Every binding that the dialog declares goes on these, so that {@link #dispose()} cancels it.
     */
    protected final Bindings bindings() {
        return bindings;
    }

    @Override
    public void dispose() {
        bindings.dispose();
        Toolkit.getDefaultToolkit().removeAWTEventListener(repackHold);
    }

    protected BaseDialog(MainFrame mainFrame, String title) {
        this.mainFrame = mainFrame;
        membership = VisibleDialogs.newMembership();

        // Owned, because an unowned window carries no menu bar, so the menus would go away
        // while it is in front.
        dialog = new JDialog(mainFrame, title, true);
    }

    /**
     * The container that takes the button row. A tabbed dialog must call
     * {@link #createTabbedContent} before it asks, or the row goes beside the sidebar.
     */
    protected Container getButtonRowContainer() {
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

    /**
     * The controls that the user can use, in the order of the components. Those of a tab that is not
     * selected are among them. A disabled control is not, and neither is one that is hidden within
     * its tab.
     */
    final List<JComponent> usableControls() {
        var controls = new ArrayList<JComponent>();
        collectUsableControls(contentPanel, controls);

        return controls;
    }

    private static void collectUsableControls(Container parent, List<? super JComponent> controls) {
        for (var child : parent.getComponents()) {
            // CardLayout hides each tab that is not selected.
            if (!child.isVisible() && !(child instanceof Tab)) {
                continue;
            }

            if (child instanceof JComponent control && control.isEnabled()) {
                controls.add(control);
            }

            if (child instanceof Container container) {
                collectUsableControls(container, controls);
            }
        }
    }

    /**
     * A control outside the tabs changes nothing. A change of the tab also posts a request for the
     * focus, so a caller that wants the focus elsewhere calls {@link #requestFocusLater} afterwards.
     */
    final void selectTabOf(JComponent control) {
        if (tabbedContent != null && SwingUtilities.getAncestorOfClass(Tab.class, control) instanceof Tab tab) {
            tabbedContent.select(tab);
        }
    }

    /** What one opening on a given tab asks for. */
    private record ShowRequest(Tab tab, @Nullable JComponent focus) {}

    /**
     * Call it in place of {@link #show}; it returns as that does.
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
     * showing, and showing the window blocks.
     *
     * @param component null to ask for no focus
     */
    static void requestFocusLater(@Nullable JComponent component) {
        if (component != null) {
            SwingUtilities.invokeLater(component::requestFocusInWindow);
        }
    }

    /** Returns only when the dialog has closed. */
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
                    if (tabbedContent != null) {
                        tabbedContent.windowDidLoseFocus();
                    }
                }
            }
        );

        DialogWindows.addCloseKeys(dialog);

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

        var geometry = DialogGeometryStore.load(getClass());

        dialog.pack();
        pinSizeToPreferred(
            geometry != null ? UsableArea.at(geometry.location()) : DialogWindows.placementArea(mainFrame));

        if (geometry != null) {
            geometry.applyTo(dialog);
        } else {
            DialogWindows.position(dialog, mainFrame);
        }

        // Force layout commitment before showing to prevent flash on first display
        dialog.validate();

        membership.open();

        requestFocusLater(initialFocus);
        Toolkit.getDefaultToolkit().addAWTEventListener(repackHold, AWTEvent.MOUSE_EVENT_MASK);

        try {
            dialog.setVisible(true);
        } catch (Exception e) {
            tearDown();
            throw e;
        }
    }

    /** Call it only on a showing dialog. */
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
        // dialog no longer showing, for one in the question of what is under the pointer.
        dialog.dispose();
        membership.close();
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
     *
     * @param area the window is made no higher than this. The height must be limited here, because the
     *     size also becomes the minimum size, below which nothing can make the window smaller.
     */
    private void pinSizeToPreferred(UsableArea area) {
        var size = dialog.getPreferredSize();
        size.width += getExtraWidth();
        size.height = Math.min(size.height + getExtraHeight(), area.area().height);
        dialog.setPreferredSize(size);
        dialog.setSize(size);
        dialog.setMinimumSize(size);
    }

    /**
     * Call it when the content changes height while the dialog is up: the window's size is pinned
     * when it opens, so it does not follow the content. Before the window is up it does nothing.
     *
     * <p>The window is resized once after the current event, however often this is called before then.
     * So the content can still change after the call, and a caller cannot read the new size when it
     * returns. While a mouse button is down, the resize waits until the release has been delivered, so
     * a press still ends in a click on the control it started on.
     *
     * <p>Afterwards the window is no higher than the usable area of its screen, and lies on that
     * screen: it moves from its place only as far as it must. Content that is higher is cut off at
     * the bottom, except in a tab with a {@linkplain Tab#addYielding yielding} component.
     */
    protected void repackToContent() {
        // The window is not up while the dialog is built and filled, and content-population code
        // (document listeners on a tab's fields, say) calls this then.
        if (dialog.isShowing()) {
            repackHold.request();
        }
    }

    private void resizeToContent() {
        var location = dialog.getLocation();
        var area = UsableArea.ofScreenOf(dialog);
        dialog.setPreferredSize(null);
        dialog.setMinimumSize(null);
        dialog.pack();
        pinSizeToPreferred(area);
        dialog.setBounds(area.clamp(new Rectangle(location, dialog.getSize())));
    }

    /**
     * <strong>Window parenting only.</strong> It is not a route to the score: a dialog reaches the
     * document only through its {@link DialogOps}.
     */
    protected MainFrame getMainFrame() {
        return mainFrame;
    }

    @SuppressWarnings("NoopMethodInAbstractClass")
    protected void loadValues() {}

    /**
     * Joins the requests for a repack that one event makes, and holds the repack while a mouse button
     * is down. A repack moves the controls, so one that runs between a press and its release puts the
     * release off the pressed control, and Swing then reports no click. A text field that commits on
     * focus loss asks for a repack on exactly that press, when the press is on Cancel or OK.
     */
    private final class RepackHold implements AWTEventListener {

        private static final int ANY_BUTTON_DOWN =
            InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON2_DOWN_MASK | InputEvent.BUTTON3_DOWN_MASK;

        private boolean buttonDown = false;
        private boolean repackWaiting = false;

        void request() {
            if (!repackWaiting) {
                repackWaiting = true;
                SwingUtilities.invokeLater(this::repackIfReleased);
            }
        }

        private void repackIfReleased() {
            if (!repackWaiting || buttonDown) {
                return;
            }

            repackWaiting = false;

            // The dialog can close between the request and now.
            if (dialog.isShowing()) {
                resizeToContent();
            }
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
                // A listener sees the release before the pressed control does, so the repack is
                // queued behind the click the release completes.
                SwingUtilities.invokeLater(this::repackIfReleased);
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

        private final JPanel controls = new JPanel(new GridBagLayout());

        private final String title;

        protected Tab(String title) {
            this.title = title;
            setLayout(new BorderLayout());
            add(controls, BorderLayout.NORTH);

            setBorder(UIUtils.spacingBorder(getStandardPaddingKey()));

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
            return bindings;
        }

        protected final MainFrame getMainFrame() {
            return BaseDialog.this.getMainFrame();
        }

        protected final void repackToContent() {
            BaseDialog.this.repackToContent();
        }

        final void build() {
            initContents();
        }

        /**
         * Adds the tab's controls, with {@link #add}, {@link #addYielding} and {@link #addCentered}. It is called once, from
         * {@link BaseDialog#createTabbedContent}; the tab's constructor adds none.
         */
        protected abstract void initContents();

        protected final void addSectionGap() {
            add(TitledSection.gap());
        }

        /**
         * Puts {@code component} below all the controls that {@link #add} adds, in whatever order the
         * two are called. It has at most its preferred height. When the tab is lower than its content,
         * this component alone gets lower, and every control keeps its preferred height. Call it at
         * most once.
         *
         * @param component its maximum height must be its preferred height at every moment, and it must
         *     stay usable when it is lower than that
         */
        protected final void addYielding(JComponent component) {
            // BoxLayout keeps the component to its maximum height, which BorderLayout ignores.
            var column = new JPanel();
            column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
            column.add(component);
            add(column, BorderLayout.CENTER);
        }

        /**
         * Puts {@code component}, at its preferred size, in the center of the space below the controls
         * that {@link #add} adds. Call it at most once, and not in a tab that calls {@link #addYielding}.
         */
        protected final void addCentered(JComponent component) {
            // A GridBagLayout centers a component that has no weight and no fill.
            var space = new JPanel(new GridBagLayout());
            space.add(component);
            add(space, BorderLayout.CENTER);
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
            controls.add(comp, constraints);
            return comp;
        }
    }

}
