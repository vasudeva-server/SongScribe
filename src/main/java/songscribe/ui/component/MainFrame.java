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
import java.awt.desktop.AppForegroundEvent;
import java.awt.desktop.AppForegroundListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.text.JTextComponent;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.ui.FlatNativeMacLibrary;
import com.formdev.flatlaf.util.SystemInfo;
import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.error.RuntimeError;
import songscribe.lifecycle.Shutdown;
import songscribe.message.MessageCenter;
import songscribe.message.notification.DialogVisibilityDidChangeNotification;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.ModifiedStateDidChangeNotification;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.prefs.StartupAction;
import songscribe.ui.BundledImages;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.Output;
import songscribe.ui.UIUtils;
import songscribe.ui.VisibleDialogs;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.ui.dialog.PlatformFileDialog;
import songscribe.ui.menu.MainMenuBar;
import songscribe.ui.platform.mac.MacNativeMenuController;
import songscribe.ui.platform.mac.MacWindowControls;
import songscribe.ui.playback.PlaybackActions;
import songscribe.util.ModifierState;

/**
 * The main window, in which the user works on one song.
 *
 * <p>EDT only. Build one per process: it registers with the system, the message bus and the
 * shutdown, and nothing removes those registrations.
 */
public class MainFrame extends JFrame {

    private static final Logger LOG = LoggerFactory.getLogger(MainFrame.class);

    private static final int MIN_WINDOW_HEIGHT = 500;

    private final MessageCenter messageCenter;
    private final ScoreView scoreView;
    private final MessagesSplit messagesSplit;
    private final Actions actions;

    private final PlaybackActions playbackActions;

    // Null where the system draws the title bar.
    private final @Nullable TitlePanel titlePanel;

    private final OpenRequests openRequests = new OpenRequests(this::openFirstOf);

    private final ActivationGate activationGate;

    // Never disposed: the frame lives for the process.
    private final Bindings bindings = new Bindings();

    private static final String ICON_FOLDER = "/icons/SongWriter.iconset/";

    private static final List<String> ICON_FILE_NAMES = List.of(
        "icon256x256.png",
        "icon256x256@2x.png",
        "icon512x512.png",
        "icon512x512@2x.png"
    );

    public MainFrame(MessageCenter messageCenter) {
        this.messageCenter = messageCenter;

        // Before anything can open a dialog, so that no change of the count goes unannounced.
        bindings.onNotify(
            VisibleDialogs.dialogs(),
            () -> messageCenter.post(new DialogVisibilityDidChangeNotification(VisibleDialogs.dialogs().get()))
        );

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

        addWindowListener(
            new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    Shutdown.requestQuit();
                }
            }
        );

        setTitle(Strings.APP_SONGWRITER.get());
        setAppIcon();

        scoreView = new ScoreView(SongDocument.blank(messageCenter), messageCenter);

        if (SystemInfo.isMacOS && SystemInfo.isMacFullWindowContentSupported) {
            rootPane.putClientProperty("apple.awt.fullWindowContent", true);
            rootPane.putClientProperty("apple.awt.transparentTitleBar", true);
            rootPane.putClientProperty("apple.awt.windowTitleVisible", false);
            titlePanel = new TitlePanel();
        } else {
            titlePanel = null;
        }

        messagesSplit = new MessagesSplit(scoreView, messageCenter);

        // The actions reach the score view through this frame, and everything below reads the
        // actions.
        actions = new Actions(this, messageCenter);
        playbackActions = new PlaybackActions(this, messageCenter);

        initContent();
        updateTitle();

        installDesktopHandlers();
        // Desktop.setDefaultMenuBar is broken on macOS. There, apple.laf.useScreenMenuBar
        // (set in SongScribe.main) puts the menu bar of the window at the top of the screen.
        setJMenuBar(new MainMenuBar(this, messageCenter, actions));
        dimApplicationMenuUnderDialogs(messageCenter);
        installFocusTracking();
        activationGate = new ActivationGate(messageCenter);
        installBackgroundHandlers();
        setFrameSize();

        // Last, because a shutdown task and a message handler reach a window that must be complete.
        installShutdownTasks();
        messageCenter.addProcessListener(this);
    }

    private static void dimApplicationMenuUnderDialogs(MessageCenter messageCenter) {
        if (SystemInfo.isMacOS) {
            try {
                MacNativeMenuController.install(messageCenter);
            } catch (Throwable e) {
                throw RuntimeError.exit("MacNativeMenuController not available", e);
            }
        }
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
     * Call once per process, on the event thread. Until then the window does not ignore the click
     * that brings the application to the front. Until then no file that the system asks for opens.
     */
    void showWindow() {
        setVisible(true);

        if (titlePanel != null) {
            titlePanel.followWindowControls();
        }

        forceInitialPaint();
        activationGate.install(rootPane);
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
        if (titlePanel == null) {
            return;
        }

        SwingUtilities.invokeLater(() -> {
            var bounds = getBounds();
            setSize(bounds.width, bounds.height - 1);
            setSize(bounds.width, bounds.height);
        });
    }

    /**
     * Call once, after {@link #showWindow} and in the same event. A double-click on a song can
     * launch the app, and that song opens in a later event: this method must find it still waiting,
     * so that the startup action does not replace or cover it.
     */
    void performStartupAction() {
        if (openRequests.isWaiting()) {
            return;
        }

        var startupAction = Prefs.get(PrefsKey.STARTUP_ACTION);

        if (ModifierState.isAltPressed()) {
            startupAction = StartupAction.DO_NOTHING;
        }

        switch (startupAction) {
            case DO_NOTHING -> {}
            case SHOW_FILE_CHOOSER -> showOpenDialog();
            case OPEN_MOST_RECENT -> {
                var recents = RecentDocumentsManager.getRecents().paths();

                if (recents.isEmpty()) {
                    return;
                }

                openFile(recents.getFirst().toFile());
            }
        }
    }

    /** {@code component} must be in a main window. */
    public static MainFrame of(Component component) {
        if (SwingUtilities.getWindowAncestor(component) instanceof MainFrame mainFrame) {
            return mainFrame;
        }

        throw RuntimeError.exit("the component is not in a main window");
    }

    private void installBackgroundHandlers() {
        // When the application goes to the background, cancel any pending paste and activate
        // the glass pane so the reactivation click is consumed. ActivationGate.appMovedToBackground()
        // posts ApplicationDidEnterBackgroundNotification, which is what hides the insertion note —
        // see PreviewFollower.applicationDidEnterBackground.
        // The Desktop API reports backgrounding on macOS; elsewhere a WindowListener does.
        var usingDesktopApi = false;

        if (Desktop.isDesktopSupported()) {
            var desktop = Desktop.getDesktop();

            if (desktop.isSupported(Desktop.Action.APP_EVENT_FOREGROUND)) {
                desktop.addAppEventListener(new AppForegroundListener() {
                    @Override
                    public void appRaisedToForeground(AppForegroundEvent e) {
                        activationGate.appRaisedToForeground();
                    }

                    @Override
                    public void appMovedToBackground(AppForegroundEvent e) {
                        applicationMovedToBackground();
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
                    if (isBetweenOwnWindows(e) && !activationGate.isBackgrounded()) {
                        return;
                    }

                    activationGate.appRaisedToForeground();
                }

                @Override
                public void windowDeactivated(WindowEvent e) {
                    if (isBetweenOwnWindows(e)) {
                        return;
                    }

                    applicationMovedToBackground();
                }

                private static boolean isBetweenOwnWindows(WindowEvent e) {
                    // AWT gives the opposite window only when it belongs to this application.
                    return e.getOppositeWindow() != null;
                }
            });
        }
    }

    private void applicationMovedToBackground() {
        cancelPendingPlacement();
        activationGate.appMovedToBackground();
    }

    private void cancelPendingPlacement() {
        scoreView.editMode().getInsertionPointMode().cancel();
    }

    private void installDesktopHandlers() {
        if (!Desktop.isDesktopSupported()) {
            return;
        }

        var desktop = Desktop.getDesktop();

        if (desktop.isSupported(Desktop.Action.APP_ABOUT)) {
            desktop.setAboutHandler(_ -> performFromApplicationMenu(actions.aboutAction));
        }

        if (desktop.isSupported(Desktop.Action.APP_PREFERENCES)) {
            desktop.setPreferencesHandler(_ -> performFromApplicationMenu(actions.preferencesAction));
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
        if (!VisibleDialogs.any()) {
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
            icons.add(BundledImages.read(ICON_FOLDER + fileName));
        }

        setIconImages(icons);
    }

    private void initContent() {
        var contentPane = getContentPane();
        contentPane.setLayout(new BorderLayout());

        var toolbarPanel = new MainToolbarPanel(actions, playbackActions, messageCenter);

        if (titlePanel != null) {
            var northPanel = new JPanel(new BorderLayout());
            northPanel.add(titlePanel, BorderLayout.NORTH);
            northPanel.add(toolbarPanel, BorderLayout.CENTER);
            contentPane.add(northPanel, BorderLayout.NORTH);
        } else {
            contentPane.add(toolbarPanel, BorderLayout.NORTH);
        }

        // Not in ScoreView's constructor: the load's subscribers include the actions and the
        // toolbar, which are built after the view.
        scoreView.startDocument();

        contentPane.add(messagesSplit.splitPane(), BorderLayout.CENTER);

        bindings.bind(actions.toggleMessagesAction::setPanelShown, messagesSplit.panelShown());
        bindings.bind(actions.toggleMessagesAction::setStatus, messagesSplit.status());
        contentPane.add(new StatusBar(scoreView, actions, messageCenter),BorderLayout.SOUTH);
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
        actions.focusScoreAction.setSelected(
            owner != null && SwingUtilities.isDescendingFrom(owner, scoreView.getScrollPane()));
    }

    public void minimize() {
        setExtendedState(getExtendedState() | Frame.ICONIFIED);
    }

    public void toggleZoom() {
        var isZoomed = (getExtendedState() & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH;
        setExtendedState(isZoomed ? Frame.NORMAL : Frame.MAXIMIZED_BOTH);
    }

    private void setFrameSize() {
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

    /**
     * @return whether the caller may replace or close the song: false when a pending entry cannot be
     *     finished, when the user cancels, or when the save that the user asks for does not happen
     */
    private boolean resolveUnsavedChanges() {
        if (!scoreView.finishPendingEntry()) {
            return false;
        }

        if (!scoreView.getUndoHistory().isModified()) {
            return true;
        }

        var docName = scoreView.getDocument().displayName();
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
            case SAVE -> save();
            case DISCARD -> true;
            case CANCEL -> false;
        };
    }

    private enum UnsavedChanges {
        SAVE,
        DISCARD,
        CANCEL
    }

    private void updateTitle() {
        var name = scoreView.getDocument().displayName();

        if (scoreView.getUndoHistory().isModified()) {
            setTitle('•' + name);

            if (titlePanel != null) {
                titlePanel.showEditedTitle(name);
            }
        } else {
            setTitle(name);

            if (titlePanel != null) {
                titlePanel.showSavedTitle(name);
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

    public Actions getActions() {
        return actions;
    }

    public ActivationGate getActivationGate() {
        return activationGate;
    }

    public MessagesSplit getMessagesSplit() {
        return messagesSplit;
    }

    PlaybackActions playbackActions() {
        return playbackActions;
    }

    /** Asks about unsaved changes first, so the caller does not. */
    public void newFile() {
        if (!resolveUnsavedChanges()) {
            return;
        }

        scoreView.setDocument(SongDocument.blank(messageCenter));
        scoreView.requestFocusInWindow();
        LOG.info("New song");
    }

    private void installShutdownTasks() {
        Shutdown.registerConfirmTask("save-dirty-doc", this::resolveUnsavedChanges);
        Shutdown.registerEDTTask("disable-main-frame", () -> setEnabled(false));
    }

    /** {@code files} can name files that do not exist: the user is told of them. */
    void openNamedFiles(List<File> files) {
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
        if (!resolveUnsavedChanges()) {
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

    public void showOpenDialog() {
        var file = PlatformFileDialog.showOpenDialog(this);

        if (file != null) {
            openFile(file);
        }
    }

    /**
     * Asks about unsaved changes first. A file that opens joins the recent files, and one that does
     * not open leaves them, so the caller does not check first that the file exists.
     */
    public void openFile(File file) {
        openFirstOf(List.of(file));
    }

    /**
     * For files that the system asks the app to open, which can happen while a window blocks the
     * app. They open when no window does, each request in its turn. {@code files} must not be empty.
     */
    void openRequestedFiles(List<File> files) {
        openRequests.add(files);
    }

    /** The files that the system asks the app to open wait while {@code chooser} runs. */
    public <T extends @Nullable Object> T holdOpenRequests(Supplier<T> chooser) {
        return openRequests.holdWhile(chooser);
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

    /**
     * Do not refuse a save during playback, although the Save command is off then: the question
     * about unsaved changes saves through this method before a quit, a new song or another file.
     *
     * @return whether the song was written; on false, the user has canceled or has been told of the
     *     failure
     */
    public boolean save() {
        if (!scoreView.confirmOutput(Output.SAVE)) {
            return false;
        }

        var file = scoreView.getDocument().getFile();

        return file == null ? chooseFileAndWrite() : writeSong(file);
    }

    private boolean writeSong(File file) {
        try {
            scoreView.getDocument().saveTo(file);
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
        return true;
    }

    /**
     * The user has already confirmed the save, because a Cancel after the file chooser discards
     * the user's choice of file.
     */
    private boolean chooseFileAndWrite() {
        var suggestedFileName = scoreView.getDocument().suggestedFileName();
        var saveFile = PlatformFileDialog.showSaveDialog(this, suggestedFileName);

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
    private final class TitlePanel extends ToolbarSurfacePanel {

        private static final int MAC_TITLE_BAR_HEIGHT_PRE_TAHOE = 28;
        private static final int MAC_TITLE_BAR_HEIGHT_TAHOE = 32;

        private static final int MAC_TITLE_BAR_HEIGHT = MacWindowControls.alignsTitleAfterControls()
            ? MAC_TITLE_BAR_HEIGHT_TAHOE
            : MAC_TITLE_BAR_HEIGHT_PRE_TAHOE;

        private static final int MAC_TITLE_CONTROLS_GAP = 16;

        private static final int MAC_TITLE_FONT_SIZE = 13;

        // BasicHTML in Swing reads this client property when the text of a label changes, so set it
        // before the text.
        private static final String HTML_DISABLE_PROPERTY = "html.disable";

        private final JLabel titleBarLabel;

        private TitlePanel() {
            super(new BorderLayout());
            setPreferredSize(new Dimension(0, MAC_TITLE_BAR_HEIGHT));

            var alignment = MacWindowControls.alignsTitleAfterControls()
                ? SwingConstants.LEADING
                : SwingConstants.CENTER;

            titleBarLabel = new JLabel("", alignment) {
                @Override
                public void updateUI() {
                    super.updateUI();
                    updateTitle();
                }
            };
            titleBarLabel.setName(ComponentNames.TITLE_BAR_LABEL);
            // macOS private system UI font for native title bar appearance
            titleBarLabel.setFont(new Font(".AppleSystemUIFont", Font.BOLD, MAC_TITLE_FONT_SIZE));
            add(titleBarLabel, BorderLayout.CENTER);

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

        private void showEditedTitle(String name) {
            var titleColor = UIManager.getColor("Label.foreground");
            var editedColor = UIManager.getColor("Label.disabledForeground");
            var hexTitleColor = UIUtils.hexRgb(titleColor);
            var hexEditedColor = UIUtils.hexRgb(editedColor);
            titleBarLabel.putClientProperty(HTML_DISABLE_PROPERTY, false);
            titleBarLabel.setText(Strings.LABEL_TITLE_EDITED.format( hexTitleColor, UIUtils.plainTextHtml(name), hexEditedColor));
        }

        private void showSavedTitle(String name) {
            titleBarLabel.putClientProperty(HTML_DISABLE_PROPERTY, true);
            titleBarLabel.setText(name);
        }

        /** Call once, on the event dispatch thread, after the window is visible. */
        private void followWindowControls() {
            if (!MacWindowControls.alignsTitleAfterControls()) {
                return;
            }

            // FlatLaf publishes the bounds when full screen starts or ends. The indent changes
            // then, because full screen hides the buttons.
            rootPane.addPropertyChangeListener(
                FlatClientProperties.FULL_WINDOW_CONTENT_BUTTONS_BOUNDS,
                _ -> positionTitleAfterWindowControls()
            );
            positionTitleAfterWindowControls();
        }

        /** Call on the event dispatch thread, while the window is visible. */
        private void positionTitleAfterWindowControls() {
            // Full screen hides the controls, so the title starts at the gap alone.
            // FlatLaf answers for this window; MacWindowControls reports a system
            // metric and cannot say which window is in full screen.
            var isFullScreen = FlatNativeMacLibrary.isLoaded() &&
                FlatNativeMacLibrary.isWindowFullScreen(MainFrame.this);

            var controlsWidth = 0;

            if (!isFullScreen) {
                controlsWidth = (int) Math.round(MacWindowControls.zoomControlRightEdge());
            }

            titleBarLabel.setBorder(
                BorderFactory.createEmptyBorder(0, controlsWidth + MAC_TITLE_CONTROLS_GAP, 0, 0)
            );
        }
    }
}
