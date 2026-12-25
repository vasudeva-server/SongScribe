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
import java.awt.Window;
import java.awt.event.MouseWheelEvent;
import java.io.File;
import java.util.LinkedHashMap;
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
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.error.RuntimeError;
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
import songscribe.ui.ZoomController;
import songscribe.ui.clipboard.ClipboardManager;
import songscribe.ui.component.score.LineComponent;
import songscribe.ui.component.score.LineOverlayComponent;
import songscribe.ui.component.score.LintCalloutController;
import songscribe.ui.component.score.MainPanel;
import songscribe.ui.component.score.OverlayHost;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.component.score.ScorePanel;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.ScoreActions;
import songscribe.ui.platform.mac.PinchZoomGesture;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.renderer.SelectionProvider;
import songscribe.ui.selection.ActionReflector;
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
    SelectionProvider,
    OverlayHost,
    ScoreActions {

    private static final Logger LOG = LoggerFactory.getLogger(ScoreView.class);

    /**
     * Z-order index of the active lyric editor, the topmost child. See {@link #addOverlay}.
     */
    public static final int LYRIC_EDITOR_Z_ORDER = 0;

    private static final String DISABLED_KEY_BINDING = "none";

    private ViewScale viewScale = ViewScale.at(ZoomController.DEFAULT_ZOOM_PERCENT);

    private final ObservableView<ViewScale.ZoomPercent> zoomPercent =
        new ObservableView<>(() -> viewScale.getZoomPercent());

    private final PinchZoom pinchZoom = new PinchZoom();

    // Effects this view declares on its own state. Never disposed: every ScoreView lives
    // for the process, so there is no retirement to release them at.
    private final Bindings bindings = new Bindings();

    private final ScoreViewState viewState;

    private SongDocument document;

    private LyricFontMetrics lyricFontMetrics;

    private final JScrollPane scrollPane;

    private final JPanel scorePanel;

    private final SelectionCoordinator selectionCoordinator;

    private final ActionReflector actionReflector;

    private final ClipboardManager clipboardManager;

    private final MainPanel mainPanel;

    private final MusicEditOperations musicEditOperations;

    private final ScoreViewController controller;

    private final ScoreInputHandler inputHandler;

    // The currently-open lyric editor overlay, if any. Set by LyricEditor.openOn /
    // dismiss so getActiveLyricEditor() doesn't have to scan getComponents() per paint.
    @Nullable private LyricEditor activeLyricEditor;

    // Maps each registered KeyStroke to its action key so bindings can be toggled.
    private final Map<KeyStroke, Object> scoreKeyBindings = new LinkedHashMap<>();

    /**
     * The view shows {@code document}, but tells no subscriber: call {@link #announceDocument}
     * when the subscribers exist.
     */
    public ScoreView(SongDocument document) {
        this.document = document;
        lyricFontMetrics = LyricFontMetrics.forFont(document.getSong().getFonts().getLyricsFont());
        viewState = new ScoreViewState();

        selectionCoordinator = new SelectionCoordinator(this);
        actionReflector = new ActionReflector(this, selectionCoordinator);
        clipboardManager = new ClipboardManager();
        EditModeManager.init(this, this);

        inputHandler = new ScoreInputHandler(this);
        setLayout(new BorderLayout());
        setFocusable(true);
        addKeyListener(inputHandler);
        bindings.onNotify(zoomPercent, this::refreshOverlayBounds);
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
            PinchZoomGesture.installOn(this);
        }

        scoreKeyBindings.putAll(inputHandler.installKeyBindings(this));

        // One preview overlay for this view's lifetime; it is retargeted, never recreated.
        PreviewElementManager.installOverlay(this);
        EditModeManager.getInsertionPointMode().installOverlay();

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

    @Override
    public void updateUI() {
        super.updateUI();

        // JPanel's constructor calls updateUI before this class assigns its fields, so the
        // scroll pane can be null here even though the field is final.
        //noinspection ConstantValue
        if (scrollPane != null) {
            updateScoreSurroundBackground();
        }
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
                var fileName = file.getName();
                LOG.error("Could not open file '{}': it does not exist", fileName, e.cause());
                yield refuse(LocalizedMessage.of(Strings.ERROR_FILE_NOT_FOUND, fileName));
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

    private static boolean refuse(LocalizedMessage message) {
        OptionDialogs.showErrorMessage(null, Strings.ALERT_TITLE_FILE_ERROR, message);
        return false;
    }

    @Override
    public void setKeyBindingsEnabled(boolean enabled) {
        var inputMap = getInputMap(JComponent.WHEN_FOCUSED);

        if (enabled) {
            scoreKeyBindings.forEach(inputMap::put);
        } else {
            scoreKeyBindings.keySet().forEach(keyStroke -> inputMap.put(keyStroke, DISABLED_KEY_BINDING));
        }
    }

    public JScrollPane getScrollPane() {
        return scrollPane;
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
     * {@link JLayeredPane}; any container hosting overlays must return {@code false} too. Swing
     * then repaints every child intersecting the damaged rectangle, including the
     * {@link LineComponent} beneath an overlay.
     */
    @Override
    public boolean isOptimizedDrawingEnabled() {
        return false;
    }

    @Nullable
    public StaffElement getPreviewElement() {
        return EditModeManager.getPreviewElement();
    }

    /**
     * The preview is placed under the pointer at once, so after a change of a line, discard the
     * layout of that line first.
     */
    public void setPreviewElement(@Nullable StaffElement element) {
        replacePreviewElement(element);

        // The preview overlay caches the ink the renderers produced for the previous element,
        // so a new element is a rebuild, not merely a repaint. It must also re-anchor to the
        // real mouse position rather than whatever insertion index/staff position was last
        // tracked, or the preview draws in the wrong spot until the mouse actually moves.
        PreviewElementManager.previewElementTypeDidChange();
        repaint();
    }

    @Override
    public void replacePreviewElement(@Nullable StaffElement element) {
        if (element != null && EditModeManager.getPreviewElement() instanceof NoteElement currentNote) {
            PreviewElementManager.moveToStaffPosition(element, currentNote.getStaffPosition());
        }

        EditModeManager.setPreviewElement(element);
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
        var insertionPointMode = EditModeManager.getInsertionPointMode();

        if (insertionPointMode.isInProgress()) {
            insertionPointMode.cancel();
        }

        if (isInSelectMode()) {
            clearSelection();
        }
    }

    @Override
    public void selectionChanged() {
        MessageCenter.post(new MusicSelectionDidChangeNotification(
            getSelectionSize(), selectionCoordinator.getSelectedTarget()));
    }

    @Override
    public void extendSelectionTo(int targetIndex) {
        selectionCoordinator.extendSelectionTo(targetIndex);
        selectionChanged();
    }

    @Override
    public void editLyricOnSelection() {
        // Leaving SELECT mode clears the selection, so a live selection already implies
        // the mode gate that EditLyricAction spells out; playback does not clear it.
        if (PlaybackController.isPlaying()) {
            return;
        }

        var elementRange = selectionCoordinator.getSelectedElementRange();

        if (elementRange == null) {
            return;
        }

        var bounds = elementRange.range();

        // EditLyricAction is disabled unless exactly one element is selected, and a
        // selected staff line reports itself as a selection spanning the whole line.
        // Requiring a single element keeps Return in step with the menu command rather
        // than silently picking one note out of a range the user never singled out.
        if (bounds.size() != 1) {
            return;
        }

        var line = elementRange.line();
        var targetIndex = line.syllableHolderIndex(bounds.begin());

        if (targetIndex == null) {
            return;
        }

        LyricEditor.deselectAndOpenOn(this, line, targetIndex);
    }

    @Override
    public void zoomByWheel(double preciseWheelRotation, Point viewPoint) {
        ZoomController.zoomByWheel(this, preciseWheelRotation, viewPoint);
    }

    /**
     * One step of a trackpad pinch, by the contract of {@link PinchZoom#step}. The point of the
     * score at {@code viewPoint} stays in place, as far as the edges of the page permit; null
     * means that there is no pointer.
     */
    public void zoomByMagnification(double magnification, @Nullable Point viewPoint) {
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

    public int getSelectionSize() {
        return selectionCoordinator.getSelectionSize();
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

    /**
     * The same instance until the song or the shown script changes, and a new one for a new
     * document.
     */
    public LintReport getLintReport() {
        return document.getLintReport();
    }

    public UndoHistory getUndoHistory() {
        return document.getUndoHistory();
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
        // the document, and the removal of a waiting grace note changes its song.
        PlaybackController.stop();
        cancelPendingEntry();

        document = newDocument;

        showDocument();
        announceDocument();
    }

    /**
     * The lyric in an open editor is committed first, because it changes the findings that decide
     * the answer.
     *
     * @return false when the output must not be made: the user was already told why, so the caller
     *     shows nothing more
     */
    public boolean confirmOutput(Output output) {
        return finishPendingEntry() && output.confirm(this, getLintReport());
    }

    /**
     * Commits the lyric in an open editor, removes a grace note that waits for its host, and
     * cancels a placement that waits for a click. Call it before the question whether the song is
     * modified, because the lyric changes the song.
     *
     * @return false when the lyric does not fit on its line: the user has seen the alert and the
     *     editor is still open, so the caller must stop
     */
    boolean finishPendingEntry() {
        cancelWaitingElement();

        return activeLyricEditor == null || activeLyricEditor.finish();
    }

    /** Discards what {@link #finishPendingEntry} ends, and records nothing. */
    private void cancelPendingEntry() {
        cancelWaitingElement();

        if (activeLyricEditor != null) {
            activeLyricEditor.dismiss(LyricEditor.Closing.EDITING_ENDS);
        }
    }

    private static void cancelWaitingElement() {
        EditModeManager.getGraceModeManager().cancel();
        EditModeManager.getInsertionPointMode().cancel();
    }

    void announceDocument() {
        selectionChanged();
        MessageCenter.post(new DocumentDidLoadNotification(document.getLoadReport()));
    }

    private void showDocument() {
        selectionCoordinator.clearSelection();

        // Before anything below lays the score out, so that no line of the previous song is
        // measured and no text is measured in the previous song's fonts.
        mainPanel.applySongFonts();
        mainPanel.songDidChange();
        retargetOverlays();

        ZoomController.resetZoom(this);
        relayoutPage();

        scrollPane.getViewport().setViewPosition(new Point(0, 0));

        repaint();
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

    @Override
    public @Nullable Window getWindow() {
        return SwingUtilities.getWindowAncestor(this);
    }

    public void setMode(Mode mode) {
        viewState.setMode(mode);
    }

    /**
     * Until it runs, the border and the page keep the state of the song, page size and zoom it last
     * ran for. Does not mutate the song's stored line width, so a pure view change such as zoom
     * never records a document mutation or undo entry.
     */
    @Override
    public void relayoutPage() {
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
     * {@code pointer} is in this view's coordinates before the zoom; null means no pointer.
     */
    public void zoomTo(ViewScale.ZoomPercent percent, @Nullable Point pointer) {
        if (percent.equals(viewScale.getZoomPercent())) {
            return;
        }

        MessageCenter.post(new ZoomWillChangeNotification());
        runWithoutViewportBlit(pane -> applyZoomPercentAndReanchor(pane.getViewport(), percent, pointer));
        repaint();
        zoomPercent.notifyObservers();
    }

    @Handler
    public void lintInputsDidChange(LintInputsDidChangeNotification message) {
        repaint();
    }

    /**
     * Overlay bounds are pixel-cached ({@link LineOverlayComponent#updateBounds()}), so without
     * this an overlay stays at its pre-zoom position until the mouse moves. The lyric editor is
     * absolutely positioned, so a zoom moves it only through here; its font is re-derived first
     * because its bounds come from that font.
     */
    private void refreshOverlayBounds() {
        forEachLineOverlay(LineOverlayComponent::updateBounds);

        if (activeLyricEditor != null) {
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
     * Safe to nest — each level restores the mode it found.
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

    public int getClipboardSize() {
        return clipboardManager.getSize();
    }

    public LyricFontMetrics getLyricFontMetrics() {
        var lyricsFont = getSong().getFonts().getLyricsFont();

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

    public void setActiveLyricEditor(@Nullable LyricEditor editor) {
        activeLyricEditor = editor;
    }

    /**
     * <h2>Z-order contract</h2>
     * Overlays paint above the score content and <b>below</b> the active lyric editor; an overlay
     * painting over the editor is a defect. The ordering belongs to this container, not to
     * registration order: every overlay sits directly beneath {@link #LYRIC_EDITOR_Z_ORDER},
     * and {@link LyricEditor#openOn} reclaims that index, pushing the overlays down by one.
     */
    @Override
    public void addOverlay(JComponent overlay) {
        add(overlay);

        var layout = (BorderLayout) getLayout();
        layout.removeLayoutComponent(overlay);
        layout.addLayoutComponent(mainPanel, BorderLayout.CENTER);

        // Index 0 is the topmost child; an open lyric editor owns it, so overlays start
        // immediately below it and above everything else.
        var occupiedByEditor = activeLyricEditor != null && activeLyricEditor != overlay;
        setComponentZOrder(overlay, occupiedByEditor ? LYRIC_EDITOR_Z_ORDER + 1 : LYRIC_EDITOR_Z_ORDER);
    }

    @Override
    public void removeOverlay(JComponent overlay) {
        var bounds = overlay.getBounds();
        remove(overlay);
        repaint(bounds);
    }

    @Override
    public JComponent getHostComponent() {
        return this;
    }

    /**
     * Overlay bounds go stale whenever a line moves or resizes, by causes that share no
     * mechanism; validating the tree first makes every descendant's bounds final before the
     * overlays read them.
     * <p>
     * Only {@code setBounds}/{@code setLocation} may be called on the overlays from here, never
     * {@code revalidate()}, which would re-enter layout.
     */
    @Override
    protected void validateTree() {
        super.validateTree();

        forEachLineOverlay(LineOverlayComponent::updateBounds);
    }

    /**
     * A rebuilt layout discards the {@link LineComponent}s the overlays target, and managers
     * retarget on mouse motion only; without this the preview hides until the pointer moves.
     */
    void retargetOverlays() {
        // retarget() ends in showOn(), which recomputes the bounds itself.
        forEachLineOverlay(LineOverlayComponent::retarget);
    }

    private void forEachLineOverlay(Consumer<? super LineOverlayComponent> action) {
        for (var i = 0; i < getComponentCount(); i++) {
            if (getComponent(i) instanceof LineOverlayComponent overlay) {
                action.accept(overlay);
            }
        }
    }

}
