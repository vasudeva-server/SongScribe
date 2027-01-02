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
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseWheelEvent;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.SystemInfo;
import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.binding.ObservableValue;
import songscribe.binding.ObservableView;
import songscribe.dom.ChangeReason;
import songscribe.dom.ChangeReport;
import songscribe.dom.Direction;
import songscribe.dom.Line;
import songscribe.dom.LyricPosition;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.error.RuntimeError;
import songscribe.font.FontKey;
import songscribe.io.SongFileLoader;
import songscribe.io.SongLoadResult;
import songscribe.layout.LyricFontMetrics;
import songscribe.layout.LyricMeasurement;
import songscribe.layout.OpeningNoteOffsetLimits;
import songscribe.layout.ScorePages;
import songscribe.lint.LintReport;
import songscribe.message.MessageCenter;
import songscribe.message.notification.ActiveScriptDidChangeNotification;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.LintInputsDidChangeNotification;
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.TextEditingDidChangeNotification.TextEditing;
import songscribe.message.notification.ZoomWillChangeNotification;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.FlatLafKey;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.Mode;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.OptionDialogs;
import songscribe.ui.Output;
import songscribe.ui.PinchZoom;
import songscribe.ui.ViewScale;
import songscribe.ui.action.ActionReflector;
import songscribe.ui.clipboard.ClipboardManager;
import songscribe.ui.component.score.LineComponent;
import songscribe.ui.component.score.LineOverlayComponent;
import songscribe.ui.component.score.LintCalloutController;
import songscribe.ui.component.score.MainPanel;
import songscribe.ui.component.score.NoteDragHandler;
import songscribe.ui.component.score.PageSpace;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.component.score.ScorePanel;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.EntryState;
import songscribe.ui.platform.mac.PinchGesture;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.renderer.LineHighlights;
import songscribe.ui.renderer.PageFooterRenderer;
import songscribe.ui.renderer.PageOutlineRenderer;
import songscribe.ui.selection.SelectionCoordinator;
import songscribe.undo.UndoHistory;
import songscribe.util.GraphicsState;
import songscribe.util.RenderingQuality;

/**
 * Manages and draws the music score and its lyrics, and handles input for editing it.
 * <p>
 * It is as large as all the pages with the gaps between them. A gap is not part of it: nothing is
 * painted there, and the pointer in a gap is on what is behind this view.
 *
 * <h2>Lifecycle</h2>
 * Process-lifetime; never disposed.
 */

public final class ScoreView extends JComponent {

    private static final Logger LOG = LoggerFactory.getLogger(ScoreView.class);

    private static final int TOPMOST_Z_ORDER = 0;

    private ViewScale viewScale = ViewScale.at(ViewScale.ZoomPercent.NATURAL);

    private final ObservableView<ViewScale.ZoomPercent> zoomPercent =
        new ObservableView<>(() -> viewScale.getZoomPercent());

    private final PageStatusTracker pageStatusTracker = new PageStatusTracker(this::readPageStatus);

    private final PinchZoom pinchZoom = new PinchZoom();

    private final PlaybackController playback;

    // Effects this view declares on its own state. Never disposed: every ScoreView lives
    // for the process, so there is no retirement to release them at.
    private final Bindings bindings = new Bindings();

    private Mode mode = Mode.EDIT;

    private SongDocument document;

    private LyricFontMetrics lyricFontMetrics;

    private final JScrollPane scrollPane;

    private final ScorePanel scorePanel;

    private final SelectionCoordinator selectionCoordinator;

    private final PreviewElementManager previewManager;

    private final ActionReflector actionReflector;

    private final ClipboardManager clipboardManager;

    private final MainPanel mainPanel;

    private final MusicEditOperations musicEditOperations;

    private final ScoreViewController controller;

    private final EditModeManager editMode;

    private final NoteDragHandler noteDragHandler = new NoteDragHandler();

    private final DeferredAlerts deferredAlerts = new DeferredAlerts(this);

    // The lyric editor among the overlays, if any, held so that getActiveLyricEditor() doesn't
    // have to scan getComponents() per paint.
    @Nullable private LyricEditor activeLyricEditor;

    private final ScoreKeyBindings keyBindings;

    private final MessageCenter messageCenter;

    /**
     * The view shows {@code document}, but tells no subscriber: call {@link #startDocument}
     * when the subscribers exist.
     */
    public ScoreView(SongDocument document, MessageCenter messageCenter) {
        this.messageCenter = messageCenter;
        playback = new PlaybackController(this, messageCenter);
        this.document = document;
        lyricFontMetrics = LyricFontMetrics.forFont(document.getSong().getFonts().getFont(FontKey.LYRICS));

        selectionCoordinator = new SelectionCoordinator(this);
        actionReflector = new ActionReflector(selectionCoordinator, new EntryState(messageCenter), messageCenter);
        clipboardManager = new ClipboardManager(messageCenter);

        var inputHandler = new ScoreInputHandler(this);
        setLayout(new BorderLayout());
        setFocusable(true);
        addKeyListener(inputHandler);
        addFocusListener(inputHandler);
        bindings.onNotify(zoomPercent, this::fitLyricEditorToZoom);

        scorePanel = new ScorePanel(this);
        scrollPane = new JScrollPane(scorePanel);
        // No lines of its own: the toolbar draws the line below itself, and the status bar the
        // line above itself. An empty border, not null, keeps the theme's scroll pane border off.
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        updateScoreSurroundBackground();
        scrollPane.getViewport().addChangeListener(_ -> requestPageStatusRead());

        mainPanel = new MainPanel(this, messageCenter);
        mainPanel.setVisible(true);
        add(mainPanel, BorderLayout.CENTER);

        // Not stored: the bus holds the controller strongly, and nothing else calls it.
        new LintCalloutController(this, messageCenter);

        addMouseListener(inputHandler);
        addMouseWheelListener(inputHandler);

        if (SystemInfo.isMacOS) {
            PinchGesture.installOn(this, this::zoomByMagnification);
        }

        keyBindings = inputHandler.installKeyBindings(this);

        previewManager = new PreviewElementManager(this, messageCenter);

        // Keep this below the layout and the main panel, because it also adds an overlay.
        editMode = new EditModeManager(this, actionReflector, previewManager, messageCenter);

        musicEditOperations = new MusicEditOperations(selectionCoordinator);
        controller = new ScoreViewController(
            this,
            musicEditOperations,
            selectionCoordinator,
            clipboardManager
        );

        // Not stored: the bus holds it strongly, and nothing else calls it.
        new ScoreViewRefresh(this, selectionCoordinator, messageCenter);
        bindings.onNotify(Prefs.property(PrefsKey.SHOW_COPYRIGHT), this::repaint);
        bindings.onNotify(Prefs.property(PrefsKey.SHOW_MARGINS), this::repaint);
        bindings.onNotify(Prefs.property(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS), this::pageNumberingDidChange);

        messageCenter.addProcessListener(this);

        showDocument();
    }

    private void pageNumberingDidChange() {
        // The footer rows belong to the shown pages, which only a layout replaces.
        mainPanel.revalidate();
        repaint();
    }

    public PlaybackController playback() {
        return playback;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        updateScoreSurroundBackground();
    }

    private void updateScoreSurroundBackground() {
        var color = FlatLafKey.SCORE_PANEL_BACKGROUND.get();
        scrollPane.setBackground(color);
        scrollPane.getViewport().setBackground(color);
    }

    public MainPanel getMainPanel() {
        return mainPanel;
    }

    /** The pages of the song as it is now, which can differ from the pages on the screen. */
    public ScorePages pages() {
        return mainPanel.pages();
    }

    /** The line must be one the score draws. */
    public LineComponent requireLineComponent(Line line) {
        var lineComponent = mainPanel.findLineComponent(line);

        if (lineComponent == null) {
            throw RuntimeError.exit("no line component for line " + line.index());
        }

        return lineComponent;
    }

    /**
     * @return whether the file became the open document
     * @effects on {@code false}, one alert has told the user why the file was not opened, and the
     *     document that was open is the open document still, unmodified
     * @effects when the page margins that the file states are incomplete or contradictory, an alert tells
     *     the user that the default margins are used. It shows after this method returns, with the song
     *     open.
     * @effects a song read from a format that a save does not write becomes a document with no
     *     file, so a save asks for a new one; a song read from the save format becomes a document
     *     whose file is the one it was read from
     */
    public boolean openFile(File file) {
        return switch (SongFileLoader.load(
            file, Prefs.get(PrefsKey.PAGE_SIZE), new OpeningNoteOffsetLimits())) {
            case SongLoadResult.Success(var loaded, var format) -> {
                setDocument(new SongDocument(loaded, format.isSaveFormat() ? file : null, messageCenter));

                LOG.info("Song loaded: {}", file.getName());

                if (hasUnusableMargins(loaded.report())) {
                    LOG.warn("The page margins in {} are incomplete or contradictory", file.getName());
                    deferredAlerts().show(() -> OptionDialogs.showWarningMessage(
                        null, Strings.ALERT_TITLE_PAGE_MARGINS, LocalizedMessage.of(Strings.ALERT_PAGE_MARGINS_UNUSABLE)));
                }

                yield true;
            }
            case SongLoadResult.NewerVersion e -> {
                LOG.error("Could not open '{}': document version is newer than the application supports", file.getName(), e.cause());
                yield refuse(LocalizedMessage.of(Strings.ERROR_FILE_OPEN_NEWER_VERSION));
            }
            case SongLoadResult.DamagedLegacyDocument e -> {
                var fileName = file.getName();
                LOG.error("Could not open damaged file '{}'", fileName, e.cause());
                yield refuse(LocalizedMessage.of(Strings.ERROR_FILE_OPEN_DAMAGED, fileName));
            }
            case SongLoadResult.FileNotFound e -> {
                LOG.error("The load found no file", e.cause());
                reportMissingFiles(List.of(file));
                yield false;
            }
            case SongLoadResult.UnreadableFile e -> {
                var fileName = file.getName();
                LOG.error("Could not open file '{}': it cannot be read", fileName, e.cause());
                yield refuse(LocalizedMessage.of(Strings.ERROR_FILE_OPEN_NO_PERMISSION, fileName));
            }
            case SongLoadResult.WrongSoftware e -> {
                var software = e.software();
                var name = software != null
                    ? software
                    : Strings.ALERT_MUSICXML_FOREIGN_OTHER.get();
                LOG.error("Refused to open '{}': not created by SongScribe (software: {})", file.getName(), software);
                yield refuse(LocalizedMessage.of(Strings.ALERT_MUSICXML_FOREIGN, name));
            }
            case SongLoadResult.InvalidMusicXmlDocument e -> {
                var fileName = file.getName();
                LOG.error("Refused to open '{}': invalid MusicXML", fileName, e.cause());
                yield refuse(LocalizedMessage.of(Strings.ALERT_MUSICXML_INVALID, fileName));
            }
            case SongLoadResult.StrandedKeyChange e -> {
                var fileName = file.getName();
                var cause = e.cause();
                LOG.error("Refused to open '{}': {}", fileName, cause.getMessage());
                yield refuse(LocalizedMessage.of(Strings.ALERT_KEY_CHANGE_STRANDED, fileName, cause.lineNumber()));
            }
            case SongLoadResult.UnsupportedExtension e -> {
                var fileName = file.getName();
                LOG.error("Refused to open '{}': unsupported file type ({})", fileName, e.extension());
                yield refuse(LocalizedMessage.of(Strings.ALERT_FILE_TYPE_UNSUPPORTED, fileName));
            }
            case SongLoadResult.UnsupportedVersion e -> {
                var fileName = file.getName();
                LOG.error("Refused to open '{}': unsupported SongScribe version '{}'", fileName, e.version());
                yield refuse(LocalizedMessage.of(Strings.ALERT_MUSICXML_UNSUPPORTED_VERSION, fileName));
            }
        };
    }

    /** {@code files} must not be empty. */
    void reportMissingFiles(List<File> files) {
        var fileNames = files.stream().map(File::getName).toList();

        for (var fileName : fileNames) {
            LOG.error("Could not open file '{}': it does not exist", fileName);
        }

        var message = fileNames.size() == 1
            ? LocalizedMessage.of(Strings.ERROR_FILE_NOT_FOUND, fileNames.getFirst())
            : LocalizedMessage.of(Strings.ERROR_FILES_NOT_FOUND, String.join("\n", fileNames));
        refuse(message);
    }

    private static boolean hasUnusableMargins(ChangeReport report) {
        return report.changes().stream()
            .anyMatch(change -> change.reason() == ChangeReason.General.PAGE_MARGINS_UNUSABLE);
    }

    private static boolean refuse(LocalizedMessage message) {
        OptionDialogs.showErrorMessage(null, Strings.ALERT_TITLE_FILE_ERROR, message);
        return false;
    }

    void textEditingDidChange(TextEditing textEditing) {
        keyBindings.textEditingDidChange(textEditing);
    }

    public NoteDragHandler getNoteDragHandler() {
        return noteDragHandler;
    }

    public DeferredAlerts deferredAlerts() {
        return deferredAlerts;
    }

    /** True from the press on a note, before any note moves, until the drag ends. */
    public boolean isDraggingNotes() {
        return noteDragHandler.isDragActive();
    }

    @Override
    protected void processKeyEvent(KeyEvent e) {
        // The key listener keeps the state of the Alt key, so it must see each change of it.
        var isKeyState = e.getID() == KeyEvent.KEY_RELEASED || e.getKeyCode() == KeyEvent.VK_ALT;

        // A command must not act while the notes stand at positions that undo does not know about.
        // Swing runs the bindings of the window from here too, so this stops every shortcut.
        if (isDraggingNotes() && !isKeyState) {
            e.consume();
            return;
        }

        super.processKeyEvent(e);
    }

    public JScrollPane getScrollPane() {
        return scrollPane;
    }

    public PreviewElementManager getPreviewManager() {
        return previewManager;
    }

    public EditModeManager editMode() {
        return editMode;
    }

    @Override
    public void paintComponent(Graphics g) {
        super.paintComponent(g);

        var graphics2d = (Graphics2D) g;
        var pageStack = mainPanel.shownPageStack();
        var geometry = pageStack.geometry();
        var copyrightLine = Prefs.get(PrefsKey.SHOW_COPYRIGHT)
            ? PageFooterRenderer.CopyrightLine.SHOWN
            : PageFooterRenderer.CopyrightLine.HIDDEN;
        RenderingQuality.apply(graphics2d);

        for (var i = 0; i < pageStack.pageCount(); i++) {
            var page = pageStack.pageBounds(i);

            if (!graphics2d.hitClip(page.x, page.y, page.width, page.height)) {
                continue;
            }

            try (var _ = GraphicsState.save(graphics2d)) {
                graphics2d.setColor(FlatLafKey.SCORE_PAGE_SCREEN_BACKGROUND.get());
                graphics2d.fillRect(page.x, page.y, page.width, page.height);
            }

            if (Prefs.get(PrefsKey.SHOW_MARGINS)) {
                var outlines = List.of(
                    new PageOutlineRenderer.Outline(
                        geometry.printableArea(), FlatLafKey.SCORE_PRINTABLE_AREA_COLOR.get()),
                    new PageOutlineRenderer.Outline(
                        geometry.contentArea(i), FlatLafKey.SCORE_PAGE_MARGINS_COLOR.get()));
                outlines.forEach(outline -> PageOutlineRenderer.render(outline, page, graphics2d, viewScale));
            }

            var footer = new PageFooterRenderer.Footer(pageStack.footerRowOn(i), copyrightLine);
            PageFooterRenderer.render(footer, page, graphics2d, viewScale);
        }
    }

    @Override
    public boolean contains(int x, int y) {
        return super.contains(x, y) && mainPanel.shownPageStack().pageAt(new Point(x, y)) != null;
    }

    /**
     * The line overlays are siblings that deliberately paint over the score content, as in
     * {@link JLayeredPane}. With {@code false}, Swing repaints every child intersecting the damaged
     * rectangle, including the {@link LineComponent} beneath an overlay.
     */
    @Override
    public boolean isOptimizedDrawingEnabled() {
        return false;
    }

    /**
     * Does nothing for a line with no component, because the selection of a deleted line can still
     * be cleared.
     */
    public void repaintLine(Line line) {
        var lineComponent = mainPanel.findLineComponent(line);

        if (lineComponent != null) {
            lineComponent.repaint();
        }
    }

    /**
     * A press on the score always gives the score focus, so callers do this before any mode or
     * state guard: otherwise score key bindings would be typed into the lyric editor.
     */
    public void takeFocus() {
        requestFocusInWindow();
    }

    /**
     * Does nothing when no placement is in progress and the view is not in select mode. Leaves
     * focus alone.
     */
    public void cancelPlacementAndDeselect() {
        editMode.getInsertionPointMode().cancel();

        if (isInSelectMode()) {
            selectionCoordinator.clearSelection();
        }
    }

    public void selectionChanged() {
        messageCenter.post(new MusicSelectionDidChangeNotification());
    }

    /**
     * Does nothing while a song plays, or unless the selection has a note whose lyric it edits, as
     * {@link SelectionCoordinator#getSelectedSyllableHolder} states.
     */
    public void editLyricOnSelection() {
        // Leaving SELECT mode clears the selection, so a live selection already implies
        // SELECT mode; playback does not clear it.
        if (playback.isPlaying()) {
            return;
        }

        var holder = selectionCoordinator.getSelectedSyllableHolder();

        if (holder == null) {
            return;
        }

        openLyricEditor(new LyricPosition<>(holder.requireParentLine(), holder));
    }

    /**
     * The point of the score at {@code viewPoint}, which is in this view's coordinates, stays in
     * place, as far as the edges of the page permit.
     *
     * @param preciseWheelRotation its unit and its sign are those of
     *     {@link ViewScale.ZoomPercent#scaledByWheel}
     */
    void zoomByWheel(double preciseWheelRotation, Point viewPoint) {
        zoomTo(viewScale.getZoomPercent().scaledByWheel(preciseWheelRotation), viewPoint);
    }

    /**
     * The point of the score at {@code viewPoint}, which is in this view's coordinates, stays in
     * place, as far as the edges of the page permit. A null {@code viewPoint} means that there is
     * no pointer, and the point that stays is that of {@link #zoomTo(ViewScale.ZoomPercent)}.
     */
    private void zoomByMagnification(double magnification, @Nullable Point viewPoint) {
        zoomTo(pinchZoom.step(viewScale.getZoomPercent(), magnification), viewPoint);
    }

    /**
     * A {@code MouseWheelListener} on this view makes AWT stop its ancestor search here instead
     * of reaching the {@code JScrollPane}, so ordinary scrolling needs this forward.
     */
    void forwardWheelScroll(MouseWheelEvent e) {
        // Rebuild the event with the scroll pane as source/target so it is delivered
        // straight to JScrollPane's own listeners, bypassing AWT's ancestor search
        // (which would otherwise stop at this view, since it has its own wheel listener).
        var pointInScrollPane = SwingUtilities.convertPoint(this, e.getPoint(), scrollPane);
        var forwardedEvent = new MouseWheelEvent(
            scrollPane,
            e.getID(),
            e.getWhen(),
            e.getModifiersEx(),
            pointInScrollPane.x,
            pointInScrollPane.y,
            e.getXOnScreen(),
            e.getYOnScreen(),
            e.getClickCount(),
            e.isPopupTrigger(),
            e.getScrollType(),
            e.getScrollAmount(),
            e.getWheelRotation(),
            e.getPreciseWheelRotation()
        );

        scrollPane.dispatchEvent(forwardedEvent);
    }

    /**
     * The focused component is this view, the parent of the scroll pane, so the scroll pane's own
     * page key bindings never see a key.
     */
    void scrollByPage(Direction direction) {
        var scrollBar = scrollPane.getVerticalScrollBar();
        var pageHeight = scrollPane.getViewport().getExtentSize().height;
        var delta = (direction == Direction.UP) ? -pageHeight : pageHeight;
        scrollBar.setValue(scrollBar.getValue() + delta);
    }

    public ScoreViewController getController() {
        return controller;
    }

    public MusicEditOperations getMusicEditOperations() {
        return musicEditOperations;
    }

    /** Never store the result: {@link #setDocument} replaces the instance. */
    public SongDocument getDocument() {
        return document;
    }

    public Song getSong() {
        return document.getSong();
    }

    public Script getActiveScript() {
        return document.getActiveScript();
    }

    /** The same instance until the song, the shown script or the document changes. */
    public LintReport getLintReport() {
        return document.getLintReport();
    }

    public UndoHistory getUndoHistory() {
        return document.getUndoHistory();
    }

    /**
     * @param playing the note that plays, or null when no note plays
     */
    public void setPlayingNote(LineHighlights.@Nullable Playing playing) {
        mainPanel.setPlayingNote(playing);
    }

    /**
     * Which script is shown is a property of the session, not of the song: selecting one does
     * not mark the song modified, and it adds no undo step.
     */
    public void setActiveScript(Script activeScript) {
        if (activeScript == document.getActiveScript()) {
            return;
        }

        document.setActiveScript(activeScript);

        // Before the post: a handler can read a missing-lyric placeholder, and a lint mark does
        // not say which script it belongs to, so a layout of the old script must not survive it.
        mainPanel.invalidateLineLayouts();

        messageCenter.post(new ActiveScriptDidChangeNotification());
    }

    /**
     * The view owns {@code newDocument} from here on. The score shows {@link Script#LATIN}
     * afterwards, whatever script it showed before. A lyric in an open editor is discarded, and no
     * drag of notes may be open.
     */
    public void setDocument(SongDocument newDocument) {
        // All three while the previous document is still in place: each action that hears the stop or
        // the change of the selection reads the document, and the removal of a grace note that has no
        // host yet changes its song.
        playback.stop();
        cancelPendingEntry();
        selectionCoordinator.clearSelection();

        document = newDocument;

        showDocument();
        startDocument();
    }

    /**
     * A lyric in an open editor is committed into the song.
     *
     * @return false when the output must not be made, because of the song's lint findings or
     *     because the output cannot take a song whose pages cut some of it: the user was already
     *     told why, so the caller shows nothing more
     */
    public boolean confirmOutput(Output output) {
        return finishPendingEntry() && output.confirm(this, getLintReport(), pages().contentFit());
    }

    /**
     * Ends an open drag of notes and records its move, commits the lyric in an open editor, removes
     * a grace note that has no host yet, and cancels a placement that waits for a click. Call it
     * before the question whether the song is modified, because the move and the lyric change the
     * song.
     *
     * @return false when the lyric does not fit on its line: the user has seen the alert and the
     *     editor is still open, so the caller must stop
     */
    boolean finishPendingEntry() {
        noteDragHandler.end();
        editMode.cancelGraceEntryAndPlacement();

        return activeLyricEditor == null || activeLyricEditor.finish();
    }

    /**
     * Discards what {@link #finishPendingEntry} ends, and records nothing. No drag of notes may be
     * open, because this does not end one.
     */
    private void cancelPendingEntry() {
        editMode.cancelGraceEntryAndPlacement();

        if (activeLyricEditor != null) {
            activeLyricEditor.endEditing();
        }
    }

    /**
     * The view is in edit mode with the default entry choices afterwards, and every subscriber has
     * been told of the document.
     */
    void startDocument() {
        selectionChanged();

        if (getMode() != Mode.EDIT) {
            setMode(Mode.EDIT);
        }

        editMode.getEntryState().reset();
        messageCenter.post(new DocumentDidLoadNotification(document.getLoadReport()));
    }

    private void showDocument() {
        // Before anything below lays the score out, so that no line of the previous song is
        // measured.
        mainPanel.songDidChange();

        zoomTo(ViewScale.ZoomPercent.NATURAL);
        relayoutPage();

        scrollPane.getViewport().setViewPosition(new Point(0, 0));
    }

    public SelectionCoordinator getSelectionCoordinator() {
        return selectionCoordinator;
    }

    public ActionReflector getActionReflector() {
        return actionReflector;
    }

    public Mode getMode() {
        return mode;
    }

    public boolean isInSelectMode() {
        return getMode() == Mode.SELECT;
    }

    public void setMode(Mode newMode) {
        mode = newMode;

        // Select mode takes the preview element away.
        if (newMode == Mode.EDIT) {
            selectionCoordinator.clearSelection();
            previewManager.rebuildPreviewElement();
        }

        repaint();
        messageCenter.post(new ModeDidChangeNotification(newMode));
    }

    private void relayoutPage() {
        // A new line width moves the lines and can leave the size of the main panel as it was, and
        // Swing then lays out the panel only when it is invalid.
        mainPanel.invalidate();
        invalidate();
        scorePanel.invalidate();

        runWithoutViewportBlit(JScrollPane::validate);

        repaint();
    }

    /**
     * Derived on every ask, never stored through {@code setPreferredSize}: this view cannot be
     * told about every mutation that changes the number of pages.
     */
    @Override
    public Dimension getPreferredSize() {
        return mainPanel.pageStack().size();
    }

    /** The size of one page, whatever the number of pages. */
    public Dimension preferredPageSize() {
        return mainPanel.pageStack().pageSize();
    }

    /**
     * A zoom change alters every pixel dimension without changing any component's state, so
     * nothing below this view is marked invalid, and {@link MainPanel} can keep the bounds of its
     * children; lines then paint at the new zoom inside bounds measured at the old one.
     */
    private static void invalidateTree(Component component) {
        component.invalidate();

        if (component instanceof Container container) {
            for (var child : container.getComponents()) {
                invalidateTree(child);
            }
        }
    }

    /**
     * Never store the result: a zoom change replaces the instance.
     */
    public ViewScale getViewScale() {
        return viewScale;
    }

    /**
     * Notifies after the zoom is applied and the view is laid out again.
     */
    public ObservableValue<ViewScale.ZoomPercent> zoomPercent() {
        return zoomPercent;
    }

    /**
     * The current page is the shown page nearest to the center of the viewport. Notifies some time
     * after a layout or a scroll changes the status.
     */
    public ObservableValue<PageStatus> pageStatus() {
        return pageStatusTracker.status();
    }

    /** Call after anything that can change {@link #pageStatus}. */
    public void requestPageStatusRead() {
        pageStatusTracker.requestRead();
    }

    private PageStatus readPageStatus() {
        var pageStack = mainPanel.shownPageStack();
        var visible = visibleArea(scrollPane.getViewport());

        return new PageStatus(
            pageStack.pageNearestTo(visible.y + visible.height / 2),
            pageStack.pageCount()
        );
    }

    /**
     * The top of the gap above the page goes to the top of the viewport, as far as the end of the score
     * permits. For the first page, the view goes to the start of the score.
     */
    void scrollToPage(int pageIndex) {
        var pageStack = mainPanel.shownPageStack();
        scrollToPage(pageStack.pageBounds(pageIndex), pageStack.gap());
    }

    private void scrollToPage(Rectangle page, int spaceAboveViewPx) {
        var viewport = scrollPane.getViewport();
        var y = SwingUtilities.convertPoint(this, 0, page.y - spaceAboveViewPx, viewport.getView()).y;

        // The space above the first page can be less than spaceAboveViewPx, and then Y is negative.
        viewport.setViewPosition(
            new Point(viewport.getViewPosition().x, Math.clamp(y, 0, scrollRange(viewport).height))
        );
    }

    /**
     * Shows the whole current page, as large as the window permits, with equal space above and below it
     * as far as the edges of the score permit. When the page does not fit even at the lowest zoom, the
     * view goes to that zoom. A page that is then too high for the window is shown from the gap above
     * it, as after {@link #scrollToPage(int)}.
     */
    public void fitPageInWindow() {
        // Before the zoom, which can put another page at the center of the viewport.
        var pageIndex = readPageStatus().pageIndex();

        runWithoutViewportBlit(pane -> {
            zoomTo(pageSpace().highestPercentFor(mainPanel.shownPageStack()));

            var pageStack = mainPanel.shownPageStack();
            var page = pageStack.pageBounds(pageIndex);
            var spareHeightViewPx = pane.getViewport().getExtentSize().height - page.height;
            scrollToPage(page, spareHeightViewPx < 0 ? pageStack.gap() : spareHeightViewPx / 2);
        });
    }

    private PageSpace pageSpace() {
        // Not the extent of the viewport, which is smaller while a scroll bar shows.
        var size = scrollPane.getSize();
        var insets = scrollPane.getInsets();
        var padding = scorePanel.padding();

        return new PageSpace(
            new Dimension(
                size.width - insets.left - insets.right - padding.width,
                size.height - insets.top - insets.bottom - padding.height
            ),
            scrollPane.getVerticalScrollBar().getPreferredSize().width
        );
    }

    /** The part of this view that {@code viewport} shows, which can reach past its edges. */
    private Rectangle visibleArea(JViewport viewport) {
        return SwingUtilities.convertRectangle(viewport, new Rectangle(viewport.getExtentSize()), this);
    }

    /**
     * The point of the score at the viewport's horizontal center and top edge stays in place, as
     * far as the edges of the page permit. A {@code percent} that the view has now changes nothing
     * and notifies nothing.
     */
    public void zoomTo(ViewScale.ZoomPercent percent) {
        zoomTo(percent, null);
    }

    /**
     * {@code pointer} is in this view's coordinates before the zoom; null means no pointer.
     */
    private void zoomTo(ViewScale.ZoomPercent percent, @Nullable Point pointer) {
        if (percent.equals(viewScale.getZoomPercent())) {
            return;
        }

        messageCenter.post(new ZoomWillChangeNotification());
        runWithoutViewportBlit(pane -> applyZoomPercentAndReanchor(pane.getViewport(), percent, pointer));
        zoomPercent.notifyObservers();
    }

    @Handler
    public void lintInputsDidChange(LintInputsDidChangeNotification message) {
        repaint();
    }

    /**
     * The lyric editor follows its line to the new zoom, but only this method gives it the font of that
     * zoom.
     */
    private void fitLyricEditorToZoom() {
        if (activeLyricEditor != null) {
            // The font comes first, because the bounds of the editor come from it.
            activeLyricEditor.refreshForZoom();
            activeLyricEditor.recomputeBounds();
        }
    }

    /**
     * Leaves the scroll position alone.
     */
    private void applyZoomPercentAndRelayout(ViewScale.ZoomPercent newPercent) {
        viewScale = ViewScale.at(newPercent);

        // Drop every cached pixel size in the score tree first: the layout reads
        // mainPanel's preferred size, and that read must already reflect the new zoom.
        invalidateTree(this);
        relayoutPage();
    }

    /**
     * Safe to nest.
     * <p>
     * A relayout invalidates every viewport pixel, but blit scrolling copies the stale
     * on-screen pixels to the new offset first, flashing a shifted frame of the previous
     * rendering on a large zoom jump.
     */
    private void runWithoutViewportBlit(Consumer<? super JScrollPane> body) {
        var viewport = scrollPane.getViewport();
        var previousScrollMode = viewport.getScrollMode();
        viewport.setScrollMode(JViewport.SIMPLE_SCROLL_MODE);

        try {
            body.accept(scrollPane);
        } finally {
            viewport.setScrollMode(previousScrollMode);
        }
    }

    private void applyZoomPercentAndReanchor(
        JViewport viewport,
        ViewScale.ZoomPercent newPercent,
        @Nullable Point pointer
    ) {
        var viewportInScore = visibleArea(viewport);
        var anchor = pointer == null
            ? ZoomAnchor.withoutPointer(viewportInScore)
            : ZoomAnchor.atPointer(pointer, viewportInScore);
        var oldPageStack = mainPanel.shownPageStack();

        applyZoomPercentAndRelayout(newPercent);

        var zoomedPoint = oldPageStack.placeIn(mainPanel.shownPageStack(), anchor.scorePoint());
        var scoreOrigin = SwingUtilities.convertPoint(this, 0, 0, viewport.getView());
        viewport.setViewPosition(anchor.scrollPositionAfterZoom(zoomedPoint, scoreOrigin, scrollRange(viewport)));
    }

    /**
     * Valid only until the next layout, which can show or hide a scroll bar and so resize the
     * viewport.
     */
    private static Dimension scrollRange(JViewport viewport) {
        var viewSize = viewport.getViewSize();
        var extentSize = viewport.getExtentSize();

        return new Dimension(
            Math.max(0, viewSize.width - extentSize.width),
            Math.max(0, viewSize.height - extentSize.height)
        );
    }

    public boolean hasClipboardContent() {
        return clipboardManager.hasFragment();
    }

    public LyricFontMetrics getLyricFontMetrics() {
        var lyricsFont = getSong().getFonts().getFont(FontKey.LYRICS);

        if (!lyricFontMetrics.lyricsFont().equals(lyricsFont)) {
            lyricFontMetrics = LyricFontMetrics.forFont(lyricsFont);
        }

        return lyricFontMetrics;
    }

    public LyricMeasurement getLyricMeasurement() {
        return new LyricMeasurement(getLyricFontMetrics(), getActiveScript());
    }

    @Nullable
    public LyricEditor getActiveLyricEditor() {
        return activeLyricEditor;
    }

    /**
     * Does nothing while a lyric editor is open. Call it only on an element that can take a
     * syllable.
     */
    public void openLyricEditor(LyricPosition<Line> position) {
        if (activeLyricEditor != null) {
            return;
        }

        selectionCoordinator.clearSelection();
        LyricEditor.openOn(this, position, messageCenter);
    }

    /**
     * Call only when no lyric editor is open.
     */
    void addLyricEditor(LyricEditor editor) {
        addOverlay(editor);
        activeLyricEditor = editor;
    }

    /**
     * {@code editor} must be the open one.
     */
    void removeLyricEditor(LyricEditor editor) {
        var bounds = editor.getBounds();
        remove(editor);
        activeLyricEditor = null;
        repaint(bounds);
    }

    /**
     * The component shows only at the bounds that the caller gives it. The component added last is
     * on top.
     * <p>
     * Call only when the view has its border layout and its main panel.
     */
    public void addOverlay(JComponent overlay) {
        add(overlay);

        var layout = (BorderLayout) getLayout();
        layout.removeLayoutComponent(overlay);
        layout.addLayoutComponent(mainPanel, BorderLayout.CENTER);

        setComponentZOrder(overlay, TOPMOST_Z_ORDER);
    }

    /**
     * Overlay bounds go stale whenever a line moves or resizes, by causes that share no
     * mechanism; validating the tree first makes every descendant's bounds final before the
     * overlays read them.
     * <p>
     * Call nothing from here that asks for a new layout of this view or of a line. An overlay can be
     * shown from here because it is its own validate root
     * ({@link LineOverlayComponent#isValidateRoot}).
     */
    @Override
    protected void validateTree() {
        super.validateTree();

        for (var i = 0; i < getComponentCount(); i++) {
            if (getComponent(i) instanceof LineOverlayComponent overlay) {
                overlay.followTargetLine();
            }
        }

        if (activeLyricEditor != null) {
            activeLyricEditor.followLine();
        }
    }

}
