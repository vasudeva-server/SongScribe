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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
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
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.Line;
import songscribe.dom.LyricPosition;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.error.RuntimeError;
import songscribe.font.FontKey;
import songscribe.hit.HitTarget;
import songscribe.io.SongFileLoader;
import songscribe.io.SongLoadResult;
import songscribe.layout.LyricFontMetrics;
import songscribe.layout.LyricMeasurement;
import songscribe.layout.OpeningNoteOffsetLimits;
import songscribe.layout.PageModel;
import songscribe.lint.LintReport;
import songscribe.message.MessageCenter;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.ActiveScriptDidChangeNotification;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.LintInputsDidChangeNotification;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.ZoomWillChangeNotification;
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
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.component.score.RecordedInkOverlay;
import songscribe.ui.component.score.ScorePanel;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.platform.mac.PinchGesture;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.renderer.LineHighlights;
import songscribe.ui.renderer.SelectionProvider;
import songscribe.ui.selection.SelectionCoordinator;
import songscribe.undo.UndoHistory;
import songscribe.util.GraphicsState;

/**
 * Manages and draws the music score and its lyrics, and handles input for editing it.
 *
 * <h2>Lifecycle</h2>
 * Process-lifetime; never disposed.
 */

public final class ScoreView
    extends JComponent
    implements
    InputHandlerCallback,
    SelectionProvider {

    private static final Logger LOG = LoggerFactory.getLogger(ScoreView.class);

    private static final int TOPMOST_Z_ORDER = 0;

    private static final String DISABLED_KEY_BINDING = "none";

    private ViewScale viewScale = ViewScale.at(ViewScale.ZoomPercent.NATURAL);

    private final ObservableView<ViewScale.ZoomPercent> zoomPercent =
        new ObservableView<>(() -> viewScale.getZoomPercent());

    private final PinchZoom pinchZoom = new PinchZoom();

    private final PlaybackController playback;

    // Effects this view declares on its own state. Never disposed: every ScoreView lives
    // for the process, so there is no retirement to release them at.
    private final Bindings bindings = new Bindings();

    private final ScoreViewState viewState;

    private SongDocument document;

    private LyricFontMetrics lyricFontMetrics;

    private final JScrollPane scrollPane;

    private final JPanel scorePanel;

    private final SelectionCoordinator selectionCoordinator;

    private final PreviewElementManager previewManager;

    private final ActionReflector actionReflector;

    private final ClipboardManager clipboardManager;

    private final MainPanel mainPanel;

    private final MusicEditOperations musicEditOperations;

    private final ScoreViewController controller;

    private final ScoreInputHandler inputHandler;

    private final NoteDragHandler noteDragHandler = new NoteDragHandler();

    // The lyric editor among the overlays, if any, held so that getActiveLyricEditor() doesn't
    // have to scan getComponents() per paint.
    @Nullable private LyricEditor activeLyricEditor;

    // Maps each registered KeyStroke to its action key so bindings can be toggled.
    private final Map<KeyStroke, Object> scoreKeyBindings = new LinkedHashMap<>();

    /**
     * The view shows {@code document}, but tells no subscriber: call {@link #startDocument}
     * when the subscribers exist.
     */
    public ScoreView(SongDocument document) {
        playback = new PlaybackController(this);
        this.document = document;
        lyricFontMetrics = LyricFontMetrics.forFont(document.getSong().getFonts().getFont(FontKey.LYRICS));
        viewState = new ScoreViewState();

        selectionCoordinator = new SelectionCoordinator(this);
        actionReflector = new ActionReflector(selectionCoordinator);
        clipboardManager = new ClipboardManager();

        inputHandler = new ScoreInputHandler(this);
        setLayout(new BorderLayout());
        setFocusable(true);
        addKeyListener(inputHandler);
        addFocusListener(inputHandler);
        bindings.onNotify(zoomPercent, this::fitLyricEditorToZoom);
        setName(ComponentNames.SCORE);

        scorePanel = new ScorePanel(this);
        scrollPane = new JScrollPane(scorePanel);
        // No lines of its own: the toolbar draws the line below itself, and the status bar the
        // line above itself. An empty border, not null, keeps the theme's scroll pane border off.
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        updateScoreSurroundBackground();

        mainPanel = new MainPanel(this);
        mainPanel.setVisible(true);
        add(mainPanel, BorderLayout.CENTER);

        // Not stored: the bus holds the controller strongly, and nothing else calls it.
        new LintCalloutController(this);

        addMouseListener(inputHandler);
        addMouseWheelListener(inputHandler);

        if (SystemInfo.isMacOS) {
            PinchGesture.installOn(this, this::zoomByMagnification);
        }

        scoreKeyBindings.putAll(inputHandler.installKeyBindings(this));

        previewManager = new PreviewElementManager(this);

        // Keep this below the layout and the main panel, because it also adds an overlay.
        EditModeManager.init(this);

        musicEditOperations = new MusicEditOperations(selectionCoordinator);
        controller = new ScoreViewController(
            this,
            musicEditOperations,
            selectionCoordinator,
            clipboardManager
        );

        MessageSubscription.addProcessListener(this);

        showDocument();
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

    /** Null if not found. */
    @Nullable
    public LineComponent getLineComponent(int lineIndex) {
        var linePanel = mainPanel.getLinePanel(lineIndex);
        return linePanel == null ? null : linePanel.getLineComponent();
    }

    /**
     * The line must be one the score draws; a caller that may hold a line without a component
     * asks {@link #getLineComponent} instead.
     */
    public LineComponent requireLineComponent(Line line) {
        var lineIndex = line.index();
        var lineComponent = getLineComponent(lineIndex);

        if (lineComponent == null) {
            throw RuntimeError.exit("no line component for line " + lineIndex);
        }

        return lineComponent;
    }

    /**
     * @return whether the file became the open document
     * @effects on {@code false}, one alert has told the user why the file was not opened, and the
     *     document that was open is the open document still, unmodified. A song whose line does not
     *     fit every page size ({@link PageModel#fitsEveryPageSize}) is not opened.
     * @effects a song read from a format that a save does not write becomes a document with no
     *     file, so a save asks for a new one; a song read from the save format becomes a document
     *     whose file is the one it was read from
     */
    public boolean openFile(File file) {
        return switch (SongFileLoader.load(
            file, PageModel.getSize().defaultLineWidth(), new OpeningNoteOffsetLimits())) {
            case SongLoadResult.Success(var loaded, var format) -> {
                var song = loaded.song();
                var lineWidth = song.getLineWidthSs();

                if (!PageModel.fitsEveryPageSize(lineWidth)) {
                    LOG.error("Refused to open {}: line width {} does not fit the page", file.getName(), lineWidth);
                    yield refuse(LocalizedMessage.of(Strings.ERROR_LINE_WIDTH_TOO_LARGE));
                }

                setDocument(new SongDocument(song, loaded.report(), format.isSaveFormat() ? file : null));

                LOG.info("Song loaded: {}", file.getName());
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
                    : Strings.get(Strings.ALERT_MUSICXML_FOREIGN_OTHER);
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

    private static boolean refuse(LocalizedMessage message) {
        OptionDialogs.showErrorMessage(null, Strings.ALERT_TITLE_FILE_ERROR, message);
        return false;
    }

    void setKeyBindingsEnabled(boolean enabled) {
        var inputMap = getInputMap(JComponent.WHEN_FOCUSED);

        if (enabled) {
            scoreKeyBindings.forEach(inputMap::put);
        } else {
            scoreKeyBindings.keySet().forEach(keyStroke -> inputMap.put(keyStroke, DISABLED_KEY_BINDING));
        }
    }

    public NoteDragHandler getNoteDragHandler() {
        return noteDragHandler;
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

    @Override
    public PreviewElementManager getPreviewManager() {
        return previewManager;
    }

    @Override
    public boolean isElementSelected(int elementIndex, Line line) {
        return selectionCoordinator.isElementSelected(elementIndex, line);
    }

    @Override
    public boolean isSelected(HitTarget target, Line line) {
        return selectionCoordinator.isSelected(target, line);
    }

    @Override
    public void paintComponent(Graphics g) {
        super.paintComponent(g);

        var graphics2d = (Graphics2D) g;

        try (var _ = GraphicsState.save(graphics2d)) {
            graphics2d.setColor(FlatLafKey.SCORE_PAGE_SCREEN_BACKGROUND.get());
            graphics2d.fillRect(0, 0, getWidth(), getHeight());
        }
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

    @Override
    public void clearSelection() {
        selectionCoordinator.clearSelection();
        selectionChanged();
    }

    /**
     * Does nothing for a line that is no longer in the song, because the selection of a deleted
     * line can still be cleared.
     */
    public void repaintLine(Line line) {
        if (!getSong().contains(line)) {
            return;
        }

        var lineComponent = getLineComponent(line.index());

        if (lineComponent != null) {
            lineComponent.repaint();
        }
    }

    @Override
    public void takeFocus() {
        requestFocusInWindow();
    }

    @Override
    public void cancelPlacementAndDeselect() {
        EditModeManager.getInsertionPointMode().cancel();

        if (isInSelectMode()) {
            clearSelection();
        }
    }

    @Override
    public void selectionChanged() {
        MessageCenter.post(new MusicSelectionDidChangeNotification());
    }

    @Override
    public void extendSelectionTo(int targetIndex) {
        selectionCoordinator.extendSelectionTo(targetIndex);
        selectionChanged();
    }

    @Override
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

    @Override
    public void zoomByWheel(double preciseWheelRotation, Point viewPoint) {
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

    @Override
    public void forwardWheelScroll(MouseWheelEvent e) {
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

    /** 0 when no range is selected, a selected line included. */
    public int getRangeSize() {
        return selectionCoordinator.getRangeSize();
    }

    @Override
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
        var linesReached = playing == null ? null : playing.linesReached();

        for (var linePanel : mainPanel.getStaffPanel().getLinePanels()) {
            var isReached = linesReached != null && linesReached.contains(linePanel.getLineIndex());
            linePanel.getLineComponent().setPlayingNote(isReached ? playing : null);
        }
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
        for (var linePanel : mainPanel.getStaffPanel().getLinePanels()) {
            linePanel.getLineComponent().invalidateLayout();
        }

        MessageCenter.post(new ActiveScriptDidChangeNotification());
    }

    /**
     * The view owns {@code newDocument} from here on. The score shows {@link Script#LATIN}
     * afterwards, whatever script it showed before.
     */
    public void setDocument(SongDocument newDocument) {
        // Both while the previous document is still in place: each action that hears the stop reads
        // the document, and the removal of a grace note that has no host yet changes its song.
        playback.stop();
        cancelPendingEntry();

        document = newDocument;

        showDocument();
        startDocument();
    }

    /**
     * A lyric in an open editor is committed into the song.
     *
     * @return false when the output must not be made: the user was already told why, so the caller
     *     shows nothing more
     */
    public boolean confirmOutput(Output output) {
        return finishPendingEntry() && output.confirm(this, getLintReport());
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
        EditModeManager.cancelGraceEntryAndPlacement();

        return activeLyricEditor == null || activeLyricEditor.finish();
    }

    /**
     * Discards what {@link #finishPendingEntry} ends, and records nothing. No drag of notes may be
     * open, because this does not end one.
     */
    private void cancelPendingEntry() {
        EditModeManager.cancelGraceEntryAndPlacement();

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
            controller.setMode(Mode.EDIT);
        }

        EditModeManager.getEntryState().reset();
        MessageCenter.post(new DocumentDidLoadNotification(document.getLoadReport()));
    }

    private void showDocument() {
        selectionCoordinator.clearSelection();

        // Before anything below lays the score out, so that no line of the previous song is
        // measured and no text is measured in the previous song's fonts.
        mainPanel.applySongFonts();
        mainPanel.songDidChange();
        retargetOverlays();

        zoomTo(ViewScale.ZoomPercent.NATURAL);
        relayoutPage();

        scrollPane.getViewport().setViewPosition(new Point(0, 0));
    }

    @Nullable
    public StaffElement getSingleSelectedElement() {
        return selectionCoordinator.getSingleSelectedElement();
    }

    @Override
    public SelectionCoordinator getSelectionCoordinator() {
        return selectionCoordinator;
    }

    public ActionReflector getActionReflector() {
        return actionReflector;
    }

    @Override
    public Mode getMode() {
        return viewState.getMode();
    }

    @Override
    public boolean isInSelectMode() {
        return getMode() == Mode.SELECT;
    }

    /**
     * Change the mode with {@link ScoreViewController#setMode}: a mode recorded here alone leaves the preview note
     * and the mode controls showing the old mode.
     */
    void setMode(Mode mode) {
        viewState.setMode(mode);
    }

    /**
     * Until it runs, the border and the page keep the state of the song, page size and zoom it last
     * ran for. Does not mutate the song's stored line width, so a pure view change such as zoom
     * never records a document mutation or undo entry.
     */
    void relayoutPage() {
        var verticalMarginViewPx = verticalMarginViewPx();
        var horizontalMarginViewPx = viewScale
            .toViewPx(PageModel.getHorizontalMargin(getSong().getLineWidthSs()))
            .positionPx();
        setBorder(BorderFactory.createEmptyBorder(
            verticalMarginViewPx,
            horizontalMarginViewPx,
            verticalMarginViewPx,
            horizontalMarginViewPx
        ));
        invalidate();
        scorePanel.invalidate();

        runWithoutViewportBlit(JScrollPane::validate);

        repaint();
    }

    /**
     * Derived on every ask, never stored through {@code setPreferredSize}: this view cannot be
     * told about every mutation that changes the content's height.
     */
    @Override
    public Dimension getPreferredSize() {
        // Sizes round up via sizePx() so content is never clipped at high zoom; margins round
        // to nearest via positionPx(), matching the border relayoutPage sets from the same values.
        return new Dimension(
            viewScale.toViewPx(PageModel.getSize().pageWidth()).sizePx(),
            pageHeightViewPx(mainPanel.getPreferredSize().height)
        );
    }

    private int pageHeightViewPx(int contentHeightViewPx) {
        var pageHeightViewPx = viewScale.toViewPx(PageModel.getSize().pageHeight()).sizePx();
        return Math.max(pageHeightViewPx, contentHeightViewPx + 2 * verticalMarginViewPx());
    }

    private int verticalMarginViewPx() {
        return viewScale.toViewPx(PageModel.getVerticalMargin()).positionPx();
    }

    /**
     * A zoom change alters every pixel dimension without changing any component's state, so
     * nothing below this view is marked invalid and {@code StaffPanel} keeps its cached
     * preferred size; lines then paint at the new zoom inside bounds measured at the old one.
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

        MessageCenter.post(new ZoomWillChangeNotification());
        runWithoutViewportBlit(pane -> applyZoomPercentAndReanchor(pane.getViewport(), percent, pointer));
        zoomPercent.notifyObservers();
    }

    @Handler
    public void lintInputsDidChange(LintInputsDidChangeNotification message) {
        repaint();
    }

    /**
     * The lyric editor is positioned absolutely, so on a zoom only this method moves it.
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
        var viewportInScore = SwingUtilities.convertRectangle(
            viewport,
            new Rectangle(viewport.getExtentSize()),
            this
        );
        var anchor = pointer == null
            ? ZoomAnchor.withoutPointer(viewportInScore)
            : ZoomAnchor.atPointer(pointer, viewportInScore);
        var zoomRatio = newPercent.ratioTo(viewScale.getZoomPercent());

        applyZoomPercentAndRelayout(newPercent);

        var scoreOrigin = SwingUtilities.convertPoint(this, 0, 0, viewport.getView());
        viewport.setViewPosition(anchor.scrollPositionAfterZoom(zoomRatio, scoreOrigin, scrollRange(viewport)));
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

    @Nullable
    public ElementRangeInLine getSelectedElementRange() {
        return selectionCoordinator.getSelectedElementRange();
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

        clearSelection();
        LyricEditor.openOn(this, position);
    }

    /**
     * Call only when no lyric editor is open.
     */
    void addLyricEditor(LyricEditor editor) {
        addOverlay(editor);
        activeLyricEditor = editor;
    }

    /**
     * Call only when a lyric editor is open.
     */
    void removeLyricEditor() {
        var editor = activeLyricEditor;

        if (editor == null) {
            throw new IllegalStateException("no lyric editor is open");
        }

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

        forEachLineOverlay(LineOverlayComponent.class, LineOverlayComponent::followTargetLine);
    }

    /**
     * A rebuilt layout discards the {@link LineComponent}s the overlays target, and managers
     * retarget on mouse motion only; without this the preview hides until the pointer moves.
     */
    void retargetOverlays() {
        // retarget() ends in showOn(), which recomputes the bounds itself.
        forEachLineOverlay(RecordedInkOverlay.class, RecordedInkOverlay::retarget);
    }

    private <T extends LineOverlayComponent> void forEachLineOverlay(Class<T> type, Consumer<? super T> action) {
        for (var i = 0; i < getComponentCount(); i++) {
            var component = getComponent(i);

            if (type.isInstance(component)) {
                action.accept(type.cast(component));
            }
        }
    }

}
