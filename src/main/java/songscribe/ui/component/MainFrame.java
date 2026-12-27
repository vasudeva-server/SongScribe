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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.KeyboardFocusManager;
import java.awt.MouseInfo;
import java.awt.Toolkit;
import java.awt.desktop.AppForegroundEvent;
import java.awt.desktop.AppForegroundListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.text.JTextComponent;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.ui.FlatNativeMacLibrary;
import com.formdev.flatlaf.util.SystemFileChooser;
import com.formdev.flatlaf.util.SystemInfo;
import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.SongScribe;
import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.error.RuntimeError;
import songscribe.io.SongFileWriter;
import songscribe.io.SongFormat;
import songscribe.lifecycle.Shutdown;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.ModifiedStateDidChangeNotification;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.prefs.StartupAction;
import songscribe.ui.FlatLafKey;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.OptionDialogs;
import songscribe.ui.Output;
import songscribe.ui.UIUtils;
import songscribe.ui.action.Actions;
import songscribe.ui.action.SaveAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.toolbar.MainToolbarPanel;
import songscribe.ui.dialog.PlatformFileDialog;
import songscribe.ui.dialog.PropertiesStateStore;
import songscribe.ui.dialog.VisibleDialogs;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.menu.MenuController;
import songscribe.ui.platform.mac.MacWindowControls;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.PlaybackController;
import songscribe.util.GraphicUtils;
import songscribe.util.ModifierState;

public class MainFrame extends JFrame {

    private static final Logger LOG = LoggerFactory.getLogger(MainFrame.class);

    public static final int MIN_WINDOW_HEIGHT = 500;

    /** The component name of the label that shows the title, where the app draws its own. */
    public static final String TITLE_BAR_LABEL_NAME = "mainFrame.titleBarLabel";

    static final long MIN_SPLASH_DURATION_MS = 2_000;
    static final long MIDI_INIT_TIMEOUT_MS = 5_000;

    private static final int PREWARM_DIALOG_WIDTH_VIEW_PX = 200;
    private static final int PREWARM_DIALOG_HEIGHT_VIEW_PX = 100;

    /** Far enough off every screen that the pre-warm dialog is never seen. */
    private static final int OFFSCREEN_COORDINATE_VIEW_PX = -10000;

    private static long splashShownAtMs = 0;
    private static CountDownLatch midiReadyLatch = new CountDownLatch(0);
    private static Runnable pendingStartupAction = () -> {};

    @Nullable
    private static SplashWindow splashWindow = null;

    public String appName;

    private final ScoreView scoreView;

    @Nullable
    private JLabel titleBarLabel = null;

    private final ReportPanel reportPanel = new ReportPanel(this);

    private final VisibleDialogs visibleDialogs = new VisibleDialogs();

    private final OpenRequests openRequests = new OpenRequests(this::openFirstOf);

    // Never disposed: the frame lives for the process.
    private final Bindings bindings = new Bindings();

    private final JSplitPane contentSplitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);

    /** The theme's divider size for a shown Messages panel. */
    private int messagesDividerSize = 0;

    private static final int MACOS_TAHOE_VERSION = 26;

    /**
     * That release left-aligns the title and makes the title bar taller; the app draws its own
     * title there, so it must follow.
     */
    private static final boolean IS_MACOS_TAHOE_OR_LATER = SystemInfo.isMacOS &&
        SystemInfo.osVersion >= SystemInfo.toVersion(MACOS_TAHOE_VERSION, 0, 0, 0);

    private static final int MAC_TITLE_BAR_HEIGHT_PRE_TAHOE = 28;
    private static final int MAC_TITLE_BAR_HEIGHT_TAHOE = 32;

    private static final int MAC_TITLE_BAR_HEIGHT = IS_MACOS_TAHOE_OR_LATER
        ? MAC_TITLE_BAR_HEIGHT_TAHOE
        : MAC_TITLE_BAR_HEIGHT_PRE_TAHOE;

    private static final int MAC_TITLE_CONTROLS_GAP = 16;

    private static final int MAC_TITLE_FONT_SIZE = 13;

    // BasicHTML in Swing reads this client property when the text of a label changes, so set it
    // before the text.
    private static final String HTML_DISABLE_PROPERTY = "html.disable";

    private static final String ICON_FOLDER = "/icons/SongWriter.iconset/";

    private static final List<String> ICON_FILE_NAMES = List.of(
        "icon256x256.png",
        "icon256x256@2x.png",
        "icon512x512.png",
        "icon512x512@2x.png"
    );

    // Static because MIDI can report an error before the frame exists.
    private static final StartupErrorQueue STARTUP_ERRORS =
        new StartupErrorQueue(MainFrame::showStartupError);

    /** Can be called on any thread. */
    public static void reportStartupError(StartupError error) {
        STARTUP_ERRORS.report(error);
    }

    private static void showStartupError(StartupError error) {
        hideSplash();

        switch (error) {
            case StartupError.Fatal(var userMessage) ->
                throw RuntimeError.exit("Fatal startup error", userMessage);
            case StartupError.Warning(var titleKey, var message) ->
                OptionDialogs.showWarningMessage(null, titleKey, message);
        }
    }

    public MainFrame() {
        if (SystemInfo.isMacOS && SystemInfo.isMacFullWindowContentSupported) {
            rootPane.putClientProperty("apple.awt.fullWindowContent", true);
            rootPane.putClientProperty("apple.awt.transparentTitleBar", true);
            rootPane.putClientProperty("apple.awt.windowTitleVisible", false);
        }

        appName = Strings.get(Strings.APP_SONGWRITER);

        if (Prefs.get(PrefsKey.FIRST_RUN)) {
            firstRun();
        }

        SystemFileChooser.setStateStore(new PropertiesStateStore());

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

        addWindowListener(
            new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    Shutdown.requestQuit();
                }
            }
        );

        installShutdownTasks();
        MessageSubscription.addProcessListener(this);

        setTitle(appName);
        setAppIcon();

        scoreView = new ScoreView(SongDocument.blank());

        // The actions reach the score view through this frame, and everything below reads the
        // actions.
        Actions.initialize(this);
        PlaybackController.initialize(this);
        PlaybackController.register(scoreView);

        initContent();
        updateTitle();

        installDesktopHandlers();
        MenuController.init(this);
        installFocusTracking();
        installBackgroundHandlers();
        setFrameSize();
    }

    public static void main(String[] args) {
        try {
            // Initialize the minimal theme (Regular font face + preferred family)
            // before showing the splash so it renders in Source Sans, not a fallback.
            SongScribe.initMinimalTheme();
            showSplash();

            // Force a synchronous first paint so the splash appears immediately.
            var rawSplashContent = splashWindow != null ? splashWindow.getContentPane() : null;

            if (rawSplashContent instanceof JComponent splashContent) {
                splashContent.paintImmediately(0, 0, splashContent.getWidth(), splashContent.getHeight());
                Toolkit.getDefaultToolkit().sync();
            }

            splashShownAtMs = System.currentTimeMillis();

            // Start MIDI init on a daemon thread so it runs in parallel with font
            // installation and window construction.
            midiReadyLatch = MidiController.openMidiAsync();

            RecentDocumentsManager.forgetMissingFiles();

            // Build the main window while MIDI initializes in the background, but do NOT
            // show it — reveal() will show it after the gate fires on the EDT.
            var instance = SongScribe.buildMainWindow();

            var recents = RecentDocumentsManager.getRecents();
            var mostRecentPath = recents.isEmpty() ? null : recents.getFirst();

            if (args.length == 0) {
                pendingStartupAction = () -> performStartupAction(mostRecentPath);
            } else {
                var namedFiles = Arrays.stream(args).map(File::new).toList();
                pendingStartupAction = () -> instance.openNamedFiles(namedFiles);
            }

            var directoryNotCreated = Prefs.directoryNotCreated();

            if (directoryNotCreated != null) {
                reportStartupError(new StartupError.Warning(
                    Strings.ALERT_TITLE_INITIALIZATION_ERROR,
                    LocalizedMessage.of(
                        Strings.ERROR_PREFERENCES_DIRECTORY_CREATE,
                        directoryNotCreated.toString()
                    )
                ));
            }

            startStartupGate();
        } catch (Exception e) {
            LOG.error("Application startup failed", e);
            reportStartupError(new StartupError.Fatal("Application startup failed"));
            SwingUtilities.invokeLater(STARTUP_ERRORS::reveal);
        }
    }

    private static void startStartupGate() {
        var thread = new Thread(MainFrame::runStartupGate, "startup-gate");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Runs on the {@code "startup-gate"} thread. The splash never flashes by, and a broken MIDI
     * device never stops the window from appearing.
     */
    private static void runStartupGate() {
        var elapsedMs = System.currentTimeMillis() - splashShownAtMs;
        var floorMs = remainingFloorMs(elapsedMs);

        if (floorMs > 0) {
            try {
                Thread.sleep(floorMs);
            } catch (InterruptedException ignored) {}
        }

        var elapsedAfterFloor = System.currentTimeMillis() - splashShownAtMs;
        var capMs = remainingCapMs(elapsedAfterFloor);

        try {
            midiReadyLatch.await(capMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ignored) {}

        SwingUtilities.invokeLater(() -> getInstance().reveal());
    }

    private void reveal() {
        STARTUP_ERRORS.reveal();

        hideSplash();
        showWindow();
        preWarmDialogPeer();
        LOG.info("Application UI ready");

        pendingStartupAction.run();
    }

    /** Shows and disposes a dialog off every screen, so the first dialog the user opens is quick. */
    private void preWarmDialogPeer() {
        SwingUtilities.invokeLater(() -> {
            try {
                var dummy = createPreWarmDialog();

                SwingUtilities.invokeLater(dummy::dispose);
            } catch (Exception e) {
                // Never let pre-warming break startup
                LOG.warn("Could not pre-warm the dialog peer", e);
            }
        });
    }

    private JDialog createPreWarmDialog() {
        var dummy = new JDialog(this, "Pre-warm", false);
        dummy.setResizable(false);
        dummy.setSize(PREWARM_DIALOG_WIDTH_VIEW_PX, PREWARM_DIALOG_HEIGHT_VIEW_PX);

        // Critical order: set location *and* make sure it's offscreen before any realization
        dummy.setLocation(OFFSCREEN_COORDINATE_VIEW_PX, OFFSCREEN_COORDINATE_VIEW_PX);

        // Optional but helps on some platforms: pack first (forces some peer init without showing)
        dummy.pack();

        dummy.setVisible(true);
        return dummy;
    }

    /**
     * Whether a text field of this window has the focus. False for one of a dialog, and for one
     * that is no longer showing, such as an editor just removed from the window.
     */
    public boolean isEditingText() {
        var focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();

        return focusOwner instanceof JTextComponent textComponent
            && textComponent.isShowing()
            && SwingUtilities.getWindowAncestor(textComponent) == this;
    }

    /**
     * @return {@code null} when this window has no focus, or the pointer is outside its root pane
     */
    public @Nullable Component componentUnderPointer() {
        if (!isFocused()) {
            return null;
        }

        var rootPane = getRootPane();
        var point = MouseInfo.getPointerInfo().getLocation();
        SwingUtilities.convertPointFromScreen(point, rootPane);

        return SwingUtilities.getDeepestComponentAt(rootPane, point.x, point.y);
    }

    /**
     * Call once per process, on the event thread. Until then the window does not ignore the click
     * that brings the application to the front. Until then no file that the system asks for opens.
     */
    public void showWindow() {
        setVisible(true);

        if (IS_MACOS_TAHOE_OR_LATER) {
            // FlatLaf publishes the bounds when full screen starts or ends. The indent changes
            // then, because full screen hides the buttons.
            rootPane.addPropertyChangeListener(
                FlatClientProperties.FULL_WINDOW_CONTENT_BUTTONS_BOUNDS,
                _ -> positionTitleAfterWindowControls()
            );
            positionTitleAfterWindowControls();
        }

        forceInitialPaint();
        ActivationGate.install(this);
        focusScore();
        openRequests.start();
    }

    /**
     * Works around a macOS bug: a window using {@code apple.awt.fullWindowContent} shown near
     * the full available screen height never presents its first frame, and only a size change
     * fixes it. Unconditional on macOS because {@link #setFrameSize()} always sizes the window
     * to the full available height.
     */
    private void forceInitialPaint() {
        if (!SystemInfo.isMacOS || !SystemInfo.isMacFullWindowContentSupported) {
            return;
        }

        SwingUtilities.invokeLater(() -> {
            var bounds = getBounds();
            setSize(bounds.width, bounds.height - 1);
            setSize(bounds.width, bounds.height);
        });
    }

    static long remainingFloorMs(long elapsedMs) {
        return Math.clamp(MIN_SPLASH_DURATION_MS - elapsedMs, 0, MIN_SPLASH_DURATION_MS);
    }

    static long remainingCapMs(long elapsedMs) {
        return Math.clamp(MIDI_INIT_TIMEOUT_MS - elapsedMs, 0, MIDI_INIT_TIMEOUT_MS);
    }

    static void performStartupAction(@Nullable Path mostRecentPath) {
        // A double-click on a song can launch the app, and the startup action would replace or
        // cover that song.
        if (getInstance().openRequests.isWaiting()) {
            return;
        }

        var startupAction = Prefs.get(PrefsKey.STARTUP_ACTION);

        if (ModifierState.isAltPressed()) {
            startupAction = StartupAction.DO_NOTHING;
        }

        switch (startupAction) {
            case DO_NOTHING -> {}
            case SHOW_FILE_CHOOSER -> getInstance().showOpenDialog();
            case OPEN_MOST_RECENT -> {
                if (mostRecentPath == null) {
                    return;
                }

                getInstance().openFile(mostRecentPath.toFile());
            }
        }
    }

    private static final class InstanceHolder {

        private static final MainFrame instance = new MainFrame();
    }

    public static MainFrame getInstance() {
        return InstanceHolder.instance;
    }

    protected static void showSplash() {
        splashWindow = new SplashWindow();
        splashWindow.showSplash();
    }

    public static void hideSplash() {
        if (splashWindow == null) {
            return;
        }

        splashWindow.closeSplash();
        splashWindow = null;
    }

    private void firstRun() {
        Prefs.put(PrefsKey.FIRST_RUN, false);
    }

    private void installBackgroundHandlers() {
        // When the application goes to the background, cancel any pending paste and activate
        // the glass pane so the reactivation click is consumed. ActivationGate.activate() posts
        // ApplicationDidEnterBackgroundNotification, which is what hides the insertion note —
        // see PreviewElementManager.applicationDidEnterBackground.
        // The Desktop API reports backgrounding on macOS; elsewhere a WindowListener does.
        var usingDesktopApi = false;

        if (Desktop.isDesktopSupported()) {
            var desktop = Desktop.getDesktop();

            if (desktop.isSupported(Desktop.Action.APP_EVENT_FOREGROUND)) {
                desktop.addAppEventListener(new AppForegroundListener() {
                    @Override
                    public void appRaisedToForeground(AppForegroundEvent e) {
                        ActivationGate.appRaisedToForeground();
                    }

                    @Override
                    public void appMovedToBackground(AppForegroundEvent e) {
                        cancelPendingPlacement();
                        ActivationGate.activate();
                    }
                });
                usingDesktopApi = true;
            }
        }

        if (!usingDesktopApi) {
            addWindowListener(new WindowAdapter() {
                @Override
                public void windowActivated(WindowEvent e) {
                    // The user can come back from another application through another window of
                    // the app, such as About, and the glass pane is still up then.
                    if (isBetweenOwnWindows(e) && !ActivationGate.backgrounded) {
                        return;
                    }

                    ActivationGate.appRaisedToForeground();
                }

                @Override
                public void windowDeactivated(WindowEvent e) {
                    if (isBetweenOwnWindows(e)) {
                        return;
                    }

                    cancelPendingPlacement();
                    ActivationGate.activate();
                }

                private static boolean isBetweenOwnWindows(WindowEvent e) {
                    // AWT gives the opposite window only when it belongs to this application.
                    return e.getOppositeWindow() != null;
                }
            });
        }
    }

    private void cancelPendingPlacement() {
        EditModeManager.getInsertionPointMode().cancel();
    }

    private void installDesktopHandlers() {
        if (!Desktop.isDesktopSupported()) {
            return;
        }

        var desktop = Desktop.getDesktop();

        if (desktop.isSupported(Desktop.Action.APP_ABOUT)) {
            desktop.setAboutHandler(_ -> performFromApplicationMenu(Actions.ABOUT_ACTION));
        }

        if (desktop.isSupported(Desktop.Action.APP_PREFERENCES)) {
            desktop.setPreferencesHandler(_ -> performFromApplicationMenu(Actions.PREFERENCES_ACTION));
        }

        if (desktop.isSupported(Desktop.Action.APP_OPEN_FILE)) {
            desktop.setOpenFileHandler(event -> openRequestedFiles(event.getFiles()));
        }

        if (desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
            desktop.setQuitHandler((_, response) -> {
                Shutdown.requestQuit();
                response.cancelQuit();
            });
        }
    }

    /**
     * Does nothing while a dialog is up: the system can queue a second request before the menu item
     * is dimmed, and a modal window still lets that request run.
     */
    private void performFromApplicationMenu(UIAction action) {
        if (!visibleDialogs.any()) {
            action.perform(this);
        }
    }

    private void setAppIcon() {
        // On macOS the JDK gives the window icon to the minimized window in the Dock
        // (CPlatformWindow.updateIconImages), which would replace the small picture of the window
        // that the Dock shows. macOS takes the icon of the app from the app itself.
        if (SystemInfo.isMacOS) {
            return;
        }

        var icons = new ArrayList<Image>();

        for (var fileName : ICON_FILE_NAMES) {
            var icon = GraphicUtils.readImageResource(ICON_FOLDER + fileName);

            if (icon != null) {
                icons.add(icon);
            }
        }

        setIconImages(icons);
    }

    private void initContent() {
        var contentPane = getContentPane();
        contentPane.setLayout(new BorderLayout());


        var toolbarPanel = new MainToolbarPanel(scoreView.getController());


        if (SystemInfo.isMacOS && SystemInfo.isMacFullWindowContentSupported) {

            var titleBar = new TitlePanel();
            titleBar.setPreferredSize(new Dimension(0, MAC_TITLE_BAR_HEIGHT));

            var alignment = IS_MACOS_TAHOE_OR_LATER
                ? SwingConstants.LEADING
                : SwingConstants.CENTER;

            titleBarLabel = new JLabel("", alignment) {
                @Override
                public void updateUI() {
                    super.updateUI();
                    updateTitle();
                }
            };
            titleBarLabel.setName(TITLE_BAR_LABEL_NAME);
            // macOS private system UI font for native title bar appearance
            titleBarLabel.setFont(new Font(".AppleSystemUIFont", Font.BOLD, MAC_TITLE_FONT_SIZE));

            titleBar.add(titleBarLabel, BorderLayout.CENTER);

            var northPanel = new JPanel(new BorderLayout());
            northPanel.add(titleBar, BorderLayout.NORTH);
            northPanel.add(toolbarPanel, BorderLayout.CENTER);
            contentPane.add(northPanel, BorderLayout.NORTH);
        } else {

            contentPane.add(toolbarPanel, BorderLayout.NORTH);
        }


        // Not in ScoreView's constructor: the load's subscribers include the actions and the
        // toolbar, which are built after the view.
        scoreView.announceDocument();

        initContentSplitPane();
        contentPane.add(contentSplitPane, BorderLayout.CENTER);

        bindings.bind(Actions.TOGGLE_MESSAGES_ACTION::setStatus, reportPanel.status());
        contentPane.add(new StatusBar(scoreView), BorderLayout.SOUTH);
    }

    private void initContentSplitPane() {
        contentSplitPane.setLeftComponent(scoreView.getScrollPane());
        contentSplitPane.setRightComponent(reportPanel);

        // A window resize goes entirely to the score, so the panel keeps its width.
        contentSplitPane.setResizeWeight(1);
        messagesDividerSize = contentSplitPane.getDividerSize();

        // A theme change installs a new UI, and with it a new divider.
        installDividerReleaseListener();
        contentSplitPane.addPropertyChangeListener("UI", _ -> installDividerReleaseListener());

        applyMessagesPanelVisible(false);
    }

    /**
     * The width is saved on release, not on each divider move: every preference write saves the
     * whole file.
     */
    private void installDividerReleaseListener() {
        if (!(contentSplitPane.getUI() instanceof BasicSplitPaneUI ui)) {
            return;
        }

        ui.getDivider().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (reportPanel.isVisible()) {
                    Prefs.put(
                        PrefsKey.MESSAGES_PANEL_WIDTH,
                        messagesPanelRight() - contentSplitPane.getDividerLocation()
                    );
                }
            }
        });
    }

    /**
     * Every visibility change goes through here, so the Messages action's selected state always
     * agrees with the panel.
     */
    private void applyMessagesPanelVisible(boolean visible) {
        reportPanel.setVisible(visible);
        Actions.TOGGLE_MESSAGES_ACTION.setPanelShown(visible);
        contentSplitPane.setDividerSize(visible ? messagesDividerSize : 0);

        if (visible) {
            placeDividerAtSavedWidth();
        }
    }

    /**
     * The place is measured from the pane's right edge, so it waits until the pane first has a
     * size.
     */
    private void placeDividerAtSavedWidth() {
        if (contentSplitPane.getWidth() <= 0) {
            contentSplitPane.addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    contentSplitPane.removeComponentListener(this);
                    placeDividerAtSavedWidth();
                }
            });
            return;
        }

        var panelWidth = Prefs.get(PrefsKey.MESSAGES_PANEL_WIDTH);
        contentSplitPane.setDividerLocation(Math.max(0, messagesPanelRight() - panelWidth));
    }

    private int messagesPanelRight() {
        return contentSplitPane.getWidth()
            - contentSplitPane.getInsets().right
            - contentSplitPane.getDividerSize();
    }

    /** Leaves keyboard focus where it is. */
    public void showMessagesPanel() {
        if (reportPanel.isVisible()) {
            return;
        }

        applyMessagesPanelVisible(true);
    }

    /** Keyboard focus stays where it is, or moves to the score when the panel holds it. */
    public void hideMessagesPanel() {
        if (!reportPanel.isVisible()) {
            return;
        }

        // A hidden component gives its focus to the next one in the traversal order, which is not
        // always the score.
        var focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        var panelHadFocus = focusOwner != null && SwingUtilities.isDescendingFrom(focusOwner, reportPanel);

        applyMessagesPanelVisible(false);

        if (panelHadFocus) {
            focusScore();
        }
    }

    public boolean isMessagesPanelVisible() {
        return reportPanel.isVisible();
    }

    /** The move happens when the focus system processes the request. */
    public void focusScore() {
        scoreView.requestFocusInWindow();
    }

    private void installFocusTracking() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager()
            .addPropertyChangeListener("permanentFocusOwner", _ -> syncScoreAction());
    }

    /**
     * Must be called after a click on the Score menu item, because the item flips its own
     * check mark also when the focus does not move.
     */
    public void syncScoreAction() {
        var owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getPermanentFocusOwner();
        Actions.FOCUS_SCORE_ACTION.setSelected(
            owner != null && SwingUtilities.isDescendingFrom(owner, scoreView.getScrollPane()));
    }

    public void toggleZoom() {
        var isZoomed = (getExtendedState() & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH;
        setExtendedState(isZoomed ? Frame.NORMAL : Frame.MAXIMIZED_BOTH);
    }

    private JLabel requireTitleBarLabel() {
        if (titleBarLabel == null) {
            throw RuntimeError.exit("the window has no title bar label");
        }

        return titleBarLabel;
    }

    /**
     * Call on the event dispatch thread, while the window is visible.
     */
    private void positionTitleAfterWindowControls() {
        // Full screen hides the controls, so the title starts at the gap alone.
        // FlatLaf answers for this window; MacWindowControls reports a system
        // metric and cannot say which window is in full screen.
        var isFullScreen = FlatNativeMacLibrary.isLoaded() &&
            FlatNativeMacLibrary.isWindowFullScreen(this);

        var controlsWidth = 0;

        if (!isFullScreen) {
            controlsWidth = (int) Math.round(MacWindowControls.zoomControlRightEdge());
        }

        requireTitleBarLabel().setBorder(
            BorderFactory.createEmptyBorder(0, controlsWidth + MAC_TITLE_CONTROLS_GAP, 0, 0)
        );
    }

    public void setFrameSize() {
        var size = getLayout().preferredLayoutSize(this);
        var scrollBarWidth = ((Integer) UIManager.get("ScrollBar.width"));
        var maxBounds = GraphicsEnvironment.getLocalGraphicsEnvironment()
            .getMaximumWindowBounds();

        var width = Math.min(size.width + scrollBarWidth, maxBounds.width);
        var height = maxBounds.height;
        var x = maxBounds.x + (maxBounds.width - width) / 2;

        setBounds(x, maxBounds.y, width, height);

        var minSize = getLayout().minimumLayoutSize(this);
        setMinimumSize(new Dimension(minSize.width, MIN_WINDOW_HEIGHT));
    }

    boolean showSaveDialog() {
        if (!scoreView.finishPendingEntry()) {
            return false;
        }

        if (!scoreView.getUndoHistory().isModified()) {
            return true;
        }

        var docName = getDisplayName();
        var choice = new OptionDialogs.Choice<>(
            Strings.CONFIRM_TITLE_SAVE_CHANGES,
            LocalizedMessage.of(Strings.CONFIRM_SAVE_MODIFIED, docName),
            OptionDialogs.MessageType.QUESTION,
            new OptionDialogs.Button<>(Strings.BUTTON_SAVE, UnsavedChanges.SAVE),
            List.of(new OptionDialogs.Button<>(Strings.BUTTON_DONT_SAVE, UnsavedChanges.DISCARD)),
            UnsavedChanges.CANCEL,
            OptionDialogs.DefaultButton.FIRST_ACTION,
            UnsavedChanges.CANCEL
        );

        return switch (OptionDialogs.showChoiceDialog(this, choice)) {
            case SAVE -> SaveAction.createAction(this).perform(this);
            case DISCARD -> true;
            case CANCEL -> false;
        };
    }

    private enum UnsavedChanges {
        SAVE,
        DISCARD,
        CANCEL
    }

    void updateTitle() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::updateTitle);
            return;
        }

        var name = getDisplayName();
        var isModified = scoreView.getUndoHistory().isModified();
        var title = isModified ? '•' + name : name;
        setTitle(title);

        if (titleBarLabel != null) {
            if (isModified) {
                var titleColor = UIManager.getColor("Label.foreground");
                var editedColor = UIManager.getColor("Label.disabledForeground");
                var hexTitleColor = UIUtils.hexRgb(titleColor);
                var hexEditedColor = UIUtils.hexRgb(editedColor);
                titleBarLabel.putClientProperty(HTML_DISABLE_PROPERTY, false);
                titleBarLabel.setText(Strings.get(
                    Strings.LABEL_TITLE_EDITED, hexTitleColor, UIUtils.plainTextHtml(name), hexEditedColor));
            } else {
                titleBarLabel.putClientProperty(HTML_DISABLE_PROPERTY, true);
                titleBarLabel.setText(name);
            }
        }
    }

    @Handler
    public void documentDidLoad(DocumentDidLoadNotification message) {
        updateTitle();
    }

    @Handler
    public void modifiedStateDidChange(ModifiedStateDidChangeNotification message) {
        updateTitle();
    }

    public ScoreView getScoreView() {
        return scoreView;
    }

    public ScoreViewController getScoreViewController() {
        return scoreView.getController();
    }

    public MusicEditOperations getMusicEditOperations() {
        return scoreView.getMusicEditOperations();
    }

    public VisibleDialogs visibleDialogs() {
        return visibleDialogs;
    }

    String getDisplayName() {
        var file = scoreView.getDocument().getFile();

        if (file == null) {
            return Strings.get(Strings.DOCUMENT_UNTITLED);
        }

        return SongFormat.nameWithoutExtension(file);
    }

    public void newFile() {
        if (!showSaveDialog()) {
            return;
        }

        scoreView.setDocument(SongDocument.blank());
        scoreView.requestFocusInWindow();
        LOG.info("New song");
    }

    private void installShutdownTasks() {
        Shutdown.registerConfirmTask("save-dirty-doc", this::showSaveDialog);
        Shutdown.registerEDTTask("disable-main-frame", () -> setEnabled(false));
    }

    private void openNamedFiles(List<File> files) {
        var existingFiles = new ArrayList<File>();
        var missingFiles = new ArrayList<File>();

        for (var file : files) {
            if (file.exists()) {
                existingFiles.add(file);
            } else {
                missingFiles.add(file);
            }
        }

        if (!missingFiles.isEmpty()) {
            scoreView.reportMissingFiles(missingFiles);
        }

        if (!existingFiles.isEmpty()) {
            openFirstOf(existingFiles);
        }
    }

    /** {@code files} must not be empty. */
    private void openFirstOf(List<File> files) {
        if (!showSaveDialog()) {
            return;
        }

        openFileAndUpdateRecents(files.getFirst());

        if (files.size() > 1) {
            OptionDialogs.showInfoMessage(
                this,
                Strings.ALERT_TITLE_FILES_NOT_OPENED,
                LocalizedMessage.of(Strings.ALERT_FILES_NOT_OPENED)
            );
        }
    }

    private static SystemFileChooser.FileNameExtensionFilter[] openFilters() {
        var formats = SongFormat.values();
        var filters = new ArrayList<SystemFileChooser.FileNameExtensionFilter>();
        var allExtensions = Arrays.stream(formats)
            .flatMap(format -> format.extensions().stream())
            .toArray(String[]::new);
        filters.add(new SystemFileChooser.FileNameExtensionFilter(
            Strings.get(Strings.FILTER_ALL_SUPPORTED),
            allExtensions
        ));

        for (var format : formats) {
            var label = switch (format) {
                case MUSICXML -> Strings.FILTER_MUSICXML;
                case LEGACY -> Strings.FILTER_SONGSCRIBE;
            };
            filters.add(new SystemFileChooser.FileNameExtensionFilter(
                Strings.get(label),
                format.extensions().toArray(String[]::new)
            ));
        }

        return filters.toArray(SystemFileChooser.FileNameExtensionFilter[]::new);
    }

    public void showOpenDialog() {
        var file = openRequests.<@Nullable File>holdWhile(() -> PlatformFileDialog.showOpenDialog(
            this,
            Strings.get(Strings.DIALOG_OPEN_TITLE),
            openFilters()
        ));

        if (file != null) {
            openFile(file);
        }
    }

    public void openFile(File file) {
        openFirstOf(List.of(file));
    }

    /**
     * For files that the system asks the app to open, which can happen while a window blocks the
     * app. They open when no window does, each request in its turn. {@code files} must not be empty.
     */
    public void openRequestedFiles(List<File> files) {
        openRequests.add(files);
    }

    /** The document must have a file: {@link SongDocument#getFile()} is not null. */
    public void revertToSaved() {
        var file = scoreView.getDocument().requireFile();
        var choice = OptionDialogs.Choice.actionOrCancel(new OptionDialogs.ActionOrCancel(
            Strings.CONFIRM_TITLE_REVERT_TO_SAVED,
            LocalizedMessage.of(Strings.CONFIRM_REVERT_TO_SAVED),
            OptionDialogs.MessageType.QUESTION,
            Strings.BUTTON_REVERT,
            false
        ));

        if (!OptionDialogs.showChoiceDialog(this, choice)) {
            return;
        }

        openFileAndUpdateRecents(file);
    }

    private void openFileAndUpdateRecents(File file) {
        var path = file.toPath();

        if (scoreView.openFile(file)) {
            RecentDocumentsManager.add(path);
        } else {
            RecentDocumentsManager.remove(path);
        }
    }

    public void saveAs() {
        if (scoreView.confirmOutput(Output.SAVE)) {
            chooseFileAndWrite();
        }
    }

    public boolean save() {
        if (!scoreView.confirmOutput(Output.SAVE)) {
            return false;
        }

        var file = scoreView.getDocument().getFile();

        return file == null ? chooseFileAndWrite() : writeSong(file);
    }

    /** A file that is written is the file of the document afterwards; a failure leaves the document alone. */
    private boolean writeSong(File file) {
        var document = scoreView.getDocument();

        try {
            SongFileWriter.write(document.getSong(), file);
        } catch (IOException e) {
            LOG.error("Failed to save {}", file.getName(), e);
            OptionDialogs.showErrorMessage(
                this,
                Strings.ALERT_TITLE_FILE_ERROR,
                LocalizedMessage.of(Strings.ERROR_FILE_SAVE)
            );
            return false;
        }

        LOG.info("Saved: {}", file.getName());
        document.markSavedTo(file);
        return true;
    }

    /**
     * The user has already confirmed the save, because a Cancel after the file chooser discards
     * the user's choice of file.
     */
    private boolean chooseFileAndWrite() {
        var document = scoreView.getDocument();
        var suggestedFileName = document.getFile() == null
            ? scoreView.getSong().getMetadata().suggestedFileName()
            : getDisplayName();
        var saveFile = openRequests.<@Nullable File>holdWhile(
            () -> PlatformFileDialog.showSaveDialog(this, suggestedFileName));

        if (saveFile == null) {
            return false;
        }

        if (!writeSong(saveFile)) {
            return false;
        }

        RecentDocumentsManager.add(saveFile.toPath());
        return true;
    }

    /**
     * The app's content covers the native title bar, so macOS never sees the clicks that zoom
     * the window; double-click-to-zoom is reimplemented here.
     */
    private final class TitlePanel extends JPanel {
        private TitlePanel() {
            super(new BorderLayout());

            addMouseListener(
                new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        if (UIUtils.isLeftDoubleClick(e)) {
                            toggleZoom();
                        }
                    }
                }
            );
        }

        @Override
        public void updateUI() {
            super.updateUI();
            setBackground(FlatLafKey.TOOLBAR_BACKGROUND.get());
        }
    }
}
