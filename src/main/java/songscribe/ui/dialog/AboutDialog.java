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
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
// Disambiguates from org.w3c.dom.events.MouseEvent (java.xml module)
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.net.URI;
import java.util.Set;
import javax.swing.BoxLayout;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.checks.TestName;
import songscribe.checks.TestNames;
import songscribe.message.MessageCenter;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.ApplicationDidEnterBackgroundNotification;
import songscribe.ui.DialogWindows;
import songscribe.ui.FlatLafKey;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.component.ActivationGate;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.SplashWindow;

/**
 * The splash artwork shown on demand, with the web and acknowledgement links added below it.
 *
 * <p>Not a {@link BaseDialog}: it needs the borderless pane the splash uses, and it dismisses
 * itself on the next thing the user does, so it has no OK/Cancel lifecycle and no persisted
 * geometry.
 *
 * <p>It cannot be modal: a modal window never learns about the outside click that dismisses it.
 *
 * <p><b>It never takes focus</b>, and no part of the dismissal reads window focus: a borderless
 * window on macOS does not reliably deliver {@code windowLostFocus}, and when it does the
 * window flickers.
 */
@TestName("about")
public final class AboutDialog extends JDialog {

    private static final Logger LOG = LoggerFactory.getLogger(AboutDialog.class);

    public static final String WEB = "https://www.songscribe.org";
    private static final String ACKNOWLEDGEMENTS_URL =
        "https://github.com/vasudeva-server/SongScribe/blob/main/THIRD_PARTY_LICENSES.txt";

    /**
     * A modifier going down on its own is the first half of a shortcut, so it does not dismiss.
     */
    private static final Set<Integer> MODIFIER_KEYS = Set.of(
        KeyEvent.VK_SHIFT,
        KeyEvent.VK_CONTROL,
        KeyEvent.VK_ALT,
        KeyEvent.VK_ALT_GRAPH,
        KeyEvent.VK_META,
        KeyEvent.VK_CAPS_LOCK
    );

    private static @Nullable AboutDialog instance = null;

    private final KeyEventDispatcher keyDismisser = this::dismissOnKeyPress;
    private final AWTEventListener outsideClickDismisser = this::dismissOnOutsideClick;
    private final MessageSubscription subscription;
    private final ActivationGate activationGate;
    private boolean dismissed = false;

    private AboutDialog(MainFrame mainFrame, MessageCenter messageCenter) {
        // Nothing renders the title, but it is the window's accessible name.
        super(mainFrame, Strings.DIALOG_ABOUT_TITLE.get(), false);
        activationGate = mainFrame.getActivationGate();

        setName(TestNames.of(AboutDialog.class));
        setUndecorated(true);
        setResizable(false);
        setFocusableWindowState(false);
        setBackground(FlatLafKey.SPLASH_WINDOW_BACKGROUND.get());

        var divider = new JPanel();
        divider.setBackground(Color.LIGHT_GRAY);
        divider.setPreferredSize(new Dimension(0, 1));
        divider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        divider.setAlignmentX(Component.LEFT_ALIGNMENT);

        var linksRow = new JPanel(new BorderLayout());
        linksRow.setOpaque(false);
        linksRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        linksRow.add(createLink(new WebLink(WEB, WEB)), BorderLayout.WEST);
        linksRow.add(
            createLink(new WebLink(Strings.DIALOG_ABOUT_ACKNOWLEDGEMENTS.get(), ACKNOWLEDGEMENTS_URL)),
            BorderLayout.EAST
        );

        var extras = new JPanel();
        extras.setLayout(new BoxLayout(extras, BoxLayout.Y_AXIS));
        extras.setOpaque(false);
        extras.setAlignmentX(Component.LEFT_ALIGNMENT);
        extras.add(Gap.LARGE.vertical());
        extras.add(divider);
        extras.add(Gap.LARGE.vertical());
        extras.add(linksRow);

        var content = SplashWindow.createContentPanel(extras);

        // Swing delivers a press to the deepest component that has mouse listeners enabled,
        // so a click on a link stops there and never reaches this listener.
        content.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                dismiss();
            }
        });

        setContentPane(content);
        pack();
        DialogWindows.position(this, mainFrame);
        subscription = new MessageSubscription(messageCenter, this);
    }

    public static void show(MainFrame mainFrame, MessageCenter messageCenter) {
        var showing = instance;

        if (showing != null) {
            showing.dismiss();
        }

        var about = new AboutDialog(mainFrame, messageCenter);

        // The static field is also what keeps this subscriber strongly reachable while it is up.
        instance = about;
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(about.keyDismisser);
        Toolkit.getDefaultToolkit().addAWTEventListener(about.outsideClickDismisser, AWTEvent.MOUSE_EVENT_MASK);
        about.activationGate.armForOverlay();
        about.setVisible(true);
    }

    @Handler
    public void applicationDidEnterBackground(ApplicationDidEnterBackgroundNotification message) {
        dismiss();
    }

    /** More than one dismissal path can fire for a single click. */
    private void dismiss() {
        if (dismissed) {
            return;
        }

        dismissed = true;
        var focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        focusManager.removeKeyEventDispatcher(keyDismisser);
        Toolkit.getDefaultToolkit().removeAWTEventListener(outsideClickDismisser);
        subscription.dispose();

        if (instance == this) {
            instance = null;
        }

        // The window goes first: handlers of MouseInputDidBecomeAvailableNotification rely on it
        // no longer showing, for one in the question of what is under the pointer.
        dispose();
        activationGate.disarmForOverlay();
    }

    /**
     * The press itself is swallowed by the glass pane {@link ActivationGate#armForOverlay()}
     * raised, because consuming an event from here would not stop Swing delivering it.
     */
    private void dismissOnOutsideClick(AWTEvent e) {
        if (e.getID() != MouseEvent.MOUSE_PRESSED || !(e.getSource() instanceof Component source)) {
            return;
        }

        if (source != this && !isAncestorOf(source)) {
            dismiss();
        }
    }

    /**
     * Returns true so the key goes no further; otherwise Cmd+W would close the song on its way
     * past.
     */
    private boolean dismissOnKeyPress(KeyEvent e) {
        if (e.getID() != KeyEvent.KEY_PRESSED || MODIFIER_KEYS.contains(e.getKeyCode())) {
            return false;
        }

        dismiss();
        return true;
    }

    private record WebLink(String text, String url) {
    }

    private static JLabel createLink(WebLink link) {
        var label = new JLabel(link.text());

        if (canOpenWebPages()) {
            label.setForeground(UIManager.getColor("Component.linkColor"));
            label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            // This listener is also what keeps a link click from dismissing the window:
            // the press stops at the deepest component that has mouse listeners enabled.
            label.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    openWebPage(link.url());
                }
            });
        }

        return label;
    }

    private static boolean canOpenWebPages() {
        // getDesktop throws when the desktop is not supported.
        return Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE);
    }

    private static void openWebPage(String url) {
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (IOException | RuntimeException e) {
            LOG.error("Could not open '{}'", url, e);
            OptionDialogs.showErrorMessage(
                null, Strings.ALERT_TITLE_BROWSER_ERROR, LocalizedMessage.of(Strings.ERROR_WEBPAGE_OPEN));
        }
    }
}
