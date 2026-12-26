/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.component.score;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Objects;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.engraving.Staff;
import songscribe.error.RuntimeError;
import songscribe.hit.HitRegistry;
import songscribe.hit.HitTarget;
import songscribe.layout.ColumnDisplacement;
import songscribe.layout.HitRegionBuilder;
import songscribe.layout.LayoutEngine;
import songscribe.layout.LayoutHitTester;
import songscribe.layout.LayoutResult;
import songscribe.layout.LyricLayoutBuilder;
import songscribe.layout.LyricMeasurement;
import songscribe.lint.LintMark;
import songscribe.lint.LintReport;
import songscribe.message.MessageCenter;
import songscribe.message.notification.LintMarkWasHoveredNotification;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.Mode;
import songscribe.ui.OptionDialogs;
import songscribe.ui.ViewScale;
import songscribe.ui.action.Actions;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.component.LyricEditor;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.dialog.AttachmentDialogController;
import songscribe.ui.dialog.KeyChangeDialogController;
import songscribe.ui.dialog.SongSettingsDialog;
import songscribe.ui.dialog.SongTempoController;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.GraceModeManager;
import songscribe.ui.edit.InsertionPointMode;
import songscribe.ui.playback.PlaybackController;
import songscribe.ui.renderer.LineHighlights;
import songscribe.ui.renderer.LineInvariants;
import songscribe.util.GraphicsState;
import songscribe.util.UIUtils;
import songscribe.util.UIUtils.ToolTipSection;

// Disambiguates from org.w3c.dom.events.MouseEvent (java.xml module)

/**
 * Component that renders a single staff line with its musical content.
 */
public class LineComponent extends ScoreComponent
    implements MouseMotionListener {

    private static final int LINT_MARK_MARGIN_VIEW_PX = 10;

    private final Line line;

    private final int lineIndex;

    /** {@code null} if none is playing. */
    private LineHighlights.@Nullable Playing playing;

    /** A committed layout and the clickable areas of it. */
    private record CommittedLayout(LayoutResult result, HitRegistry hitRegistry) {
        static CommittedLayout of(Line line, LayoutResult result) {
            return new CommittedLayout(result, HitRegionBuilder.build(line, result));
        }
    }

    private @Nullable CommittedLayout committedLayout;

    private boolean layoutDirty = true;

    private LyricLayoutBuilder.EnteringMark enteringLyricMark = LyricLayoutBuilder.EnteringMark.NONE;

    /**
     * {@code null} when the most recent press hit no element.
     */
    private @Nullable Integer pressHitIndex;

    private final LineSelectionHandler selectionHandler = new LineSelectionHandler(this);

    private final NoteDragHandler noteDragHandler = new NoteDragHandler(this);

    private final LineRenderer lineRenderer = new LineRenderer(this);

    /**
     * The stored mark answers for a point only while the point equals {@code pointViewPx} and the
     * lint report, line layout and zoom are the very instances stored. Each is replaced, never
     * mutated, so any edit, script change or zoom forces a new lookup.
     *
     * @param pointViewPx a copy, so later changes to the event's point do not reach it
     * @param hit       {@code null} when the point is on no mark
     */
    private record PointerMark(
        Point pointViewPx,
        LintReport report,
        LayoutResult layoutResult,
        ViewScale viewScale,
        LineSelectionHandler.@Nullable LintMarkHit hit
    ) { }

    /**
     * {@code null} before the first lookup and after the pointer leaves this component.
     */
    private @Nullable PointerMark pointerMark = null;

    /**
     * The displaced layout answers only while the committed layout is the very instance stored, which is
     * replaced and never mutated, and the displacement is equal.
     */
    private record DisplacedLayout(
        LayoutResult committed, ColumnDisplacement displacement, LayoutResult displaced) { }

    /** {@code null} before the first preview that displaces this line. */
    private @Nullable DisplacedLayout displacedLayout = null;

    public LineComponent(ScoreView scoreView, Line line, int lineIndex) {
        super(scoreView);
        this.line = line;
        this.lineIndex = lineIndex;
        setName(ComponentNames.line(lineIndex));

        // This listener must be added before the tooltip manager registers below, and the order
        // must stay: Swing calls motion listeners in the order they were added, so mouseMoved
        // stores the mark under the pointer (pointerMark) before the manager's listener asks
        // the tooltip methods, which read it.
        addMouseMotionListener(this);

        // getToolTipText(MouseEvent) answers per point, so no tooltip text is set; registering
        // is what makes the tooltip manager ask. It must stay after addMouseMotionListener above.
        ToolTipManager.sharedInstance().registerComponent(this);
        UIUtils.keepToolTipsOpenWhileHovered(this);
    }

    public Line getLine() {
        return line;
    }

    @Override
    public Song getSong() {
        return line.getSong();
    }

    public int getLineIndex() {
        return lineIndex;
    }

    public double getMiddleLineYSs() {
        // The painted extent: the staff must sit where StaffLinesLayout reserved room for it,
        // and that reservation is floored. Using the measured content here would draw the staff
        // above the component's own top on any line whose ink stops at the staff, clipping it and
        // overlapping the line above.
        return requireLayoutResult().paintAboveMidlineSs();
    }

    public Ss getStaffTopYSs() {
        return new Ss(getMiddleLineYSs() - Staff.STAFF_HALF_SS);
    }

    public Ss getStaffBottomYSs() {
        return new Ss(getMiddleLineYSs() + Staff.STAFF_HALF_SS);
    }

    public void setPlaying(LineHighlights.@Nullable Playing playing) {
        if (!Objects.equals(this.playing, playing)) {
            this.playing = playing;
            repaint();
        }
    }

    public LineHighlights.@Nullable Playing getPlaying() {
        return playing;
    }

    public void invalidateLayout() {
        layoutDirty = true;
        committedLayout = null;
        revalidate();
        repaint();
    }

    /** Null if layout hasn't been performed yet. */
    @Nullable
    public LayoutResult getLayoutResult() {
        return committedLayout == null ? null : committedLayout.result();
    }

    private boolean layoutMissing() {
        return committedLayout == null;
    }

    private boolean needsLayout() {
        return layoutDirty || layoutMissing();
    }

    public void ensureLayout() {
        if (needsLayout()) {
            performLayout();
        }
    }

    public LayoutResult requireLayoutResult() {
        ensureLayout();

        var result = getLayoutResult();

        if (result == null) {
            throw unexpectedNullLayout();
        }

        return result;
    }

    public HitRegistry requireHitRegistry() {
        ensureLayout();

        var committed = committedLayout;

        if (committed == null) {
            throw unexpectedNullLayout();
        }

        return committed.hitRegistry();
    }

    /**
     * @param enteringLyricMark the previous line's {@link LayoutResult#getLyricMarkIntoNextLine()}
     */
    public void setEnteringLyricMark(LyricLayoutBuilder.EnteringMark enteringLyricMark) {
        if (this.enteringLyricMark != enteringLyricMark) {
            this.enteringLyricMark = enteringLyricMark;
            layoutDirty = true;
        }
    }

    private void performLayout() {
        var layoutEngine = new LayoutEngine(scoreView.getLyricMeasurement());
        var result = layoutEngine.layout(line, enteringLyricMark);

        committedLayout = CommittedLayout.of(line, result);
        layoutDirty = false;

        if (result.overflowsStaffWidth()) {
            warnLineOverflows();
        }
    }

    /**
     * Deferred to a later EDT cycle: layout runs during paint, and a modal dialog shown
     * synchronously would re-enter painting.
     */
    private void warnLineOverflows() {
        var document = scoreView.getDocument();

        if (document.isOverflowWarningShown()) {
            return;
        }

        document.setOverflowWarningShown(true);

        SwingUtilities.invokeLater(() -> OptionDialogs.showWarningMessage(
            null, Strings.ALERT_TITLE_LINES_DO_NOT_FIT, LocalizedMessage.of(Strings.ALERT_LINES_DO_NOT_FIT)));
    }

    @Override
    protected void render(Graphics2D g2) {
        if (needsLayout()) {
            performLayout();
        }

        // Paint pipeline: the zoom is applied EXACTLY ONCE, by the g2.scale below.
        //
        //   LineRenderer and all element renderers draw in Ss; they NEVER re-multiply by
        //   viewPxPerSs (a ssToDocPx inside a renderer is a bug). The one exception is
        //   LyricTextRenderer, which strips this transform and derives its own integer-pixel
        //   coords from viewPxPerSs.
        //
        //   "EXACTLY ONCE" is per paint pass, not per process. LineOverlayComponent is a
        //   sibling component that paints the line's overlays into its OWN graphics, so it
        //   legitimately establishes a second, parallel scale-and-translate of the same
        //   scale — see LineOverlayComponent.paintComponent. The rule still holds within each
        //   pass: no renderer applies the zoom a second time.
        var scale = getViewScale().viewPxPerSs();

        // Layout always produces a result — an over-full line is placed on its collision floors
        // and drawn clipped, not abandoned — so a null here is a broken invariant,
        // not a line that would not fit.
        var result = getLayoutResult();

        if (result == null) {
            throw unexpectedNullLayout();
        }

        try (var _ = GraphicsState.save(g2)) {
            g2.scale(scale, scale);
            lineRenderer.render(g2);
        }

        // Drag rectangle is a pixel-space UI overlay — render after restoring the transform
        // so it is not affected by the staff-space scale.
        lineRenderer.renderSelectionBand(g2);
    }

    @Override
    public Dimension getPreferredSize() {
        if (needsLayout()) {
            performLayout();
        }

        var result = getLayoutResult();

        if (result == null) {
            throw unexpectedNullLayout();
        }

        // A line always spans the full document width, never just the extent of its last
        // element: LineRenderer draws the staff lines out to song.getLineWidthSs(), and
        // a narrower component would clip them, and an element-less line would collapse to zero
        // width and vanish.
        //
        // The width is the staff width even for a line whose content overflows it: the overflow
        // is meant to be clipped at the end of the staff, and these bounds are what clip it.
        //
        // The painted height, so the bounds hold everything this line draws — the measured
        // extents are the spacing input and can be shorter than the staff surround.
        var heightSs = result.paintLineHeightSs();

        return new Dimension(
            toViewPx(getSong().getLineWidthSs()).sizePx(),
            toViewPx(heightSs).sizePx());
    }

    /**
     * No minimum height, so that the line shrinks with its panel, which {@link StaffLinesLayout} can
     * make one pixel lower than the preferred height.
     */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(getPreferredSize().width, 0);
    }

    private RuntimeException unexpectedNullLayout() {
        return RuntimeError.exit("layout result is null after layout for line " + lineIndex);
    }

    public static void clearPreviewElement() {
        PreviewElementManager.clearPreviewElement();
    }

    public static void setAltPressed(boolean pressed) {
        PreviewElementManager.setAltPressed(pressed);
    }

    public boolean hasPreviewElement() {
        return PreviewElementManager.hasPreviewElement(this);
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        // Before every early return: the tooltip methods read the mark stored here in every mode.
        var pointViewPx = e.getPoint();
        var pointerHit = lookUpPointer(pointViewPx);

        if (getGraceModeManager().mouseMoved(this, e)) {
            return;
        }

        // A pending placement tracks the insertion point under the mouse and suppresses
        // the normal preview element. Returns true to consume the event.
        if (getInsertionPointMode().mouseMoved(this, e)) {
            return;
        }

        if (refusesPreview(pointViewPx, pointerHit)) {
            clearPreviewElement();
            return;
        }

        PreviewElementManager.trackMouse(this, e);
    }

    boolean refusesPreviewAt(Point pointViewPx) {
        return refusesPreview(pointViewPx, selectionHandler.hitTestViewPoint(pointViewPx));
    }

    /** @param pointerHit what is under {@code pointViewPx}, or {@code null} for no target */
    private boolean refusesPreview(Point pointViewPx, @Nullable HitTarget pointerHit) {
        // No preview anywhere in the clef/key signature column or over the lyrics, since a click
        // there selects rather than inserting an element.
        //
        // This is what makes a lyric outrank the preview rather than the other way round. The lyric
        // row is not out of the preview's reach: the row sits just below the line's laid-out content,
        // so on a line whose content stays high, a preview for a low note would be drawn right on top
        // of the lyric text. Refusing it here means the staff positions a lyric box covers cannot be
        // clicked to insert a note — the accepted price of leaving lyric text clickable wherever it
        // is drawn, and the reason a lyric is the one kind selectable in EDIT mode at all (see
        // handleEditModePress). A "?" drawn where a lyric is missing counts as lyric text: a
        // double-click on it opens the lyric editor there.
        return getScoreView().getMode() == Mode.EDIT
            && (selectionHandler.isWithinHeaderX(pointViewPx)
                || isLyricOrMissingLyric(pointerHit));
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (getGraceModeManager().mouseDragged(this, e)) {
            return;
        }

        // While a placement is pending, a drag must not change the selection. The press that would
        // start a drag is already suppressed (see pressed), but a drag can be under way when the
        // keyboard starts the placement, and any selection it made would be replaced by the
        // placement that follows anyway.
        if (getInsertionPointMode().isInProgress()) {
            return;
        }

        if (noteDragHandler.isDragActive()) {
            noteDragHandler.handleDrag(e);
            return;
        }

        if (selectionHandler.isDragging() || selectionHandler.isSelectionActive(e)) {
            selectionHandler.handleDrag(e);
        }
    }

    @Override
    protected void clicked(MouseEvent e) {
        // Grace mode handles its own click logic. Returns true to consume the event.
        if (getGraceModeManager().mouseClicked(this, e)) {
            return;
        }

        // A pending placement lands at the clicked insertion point.
        // Returns true to consume the event.
        if (getInsertionPointMode().mouseClicked(this, e)) {
            return;
        }

        // DISABLE_WHEN_PLAYING does not stop what a click does below: an action that the program
        // invokes does not consult its enabled state, and the editors, the dialogs and the
        // insertion do not all go through an action.
        if (PlaybackController.isPlaying()) {
            return;
        }

        var clickHit = selectionHandler.hitTestViewPoint(e.getPoint());

        if (isLyricOrMissingLyric(clickHit)) {
            // Consumed either way: the press already selected the lyric, or mouseMoved hid the
            // preview over the "?", and nothing below this should insert an element or
            // re-resolve the click to a note.
            if (UIUtils.isLeftDoubleClick(e) && scoreView.getActiveLyricEditor() == null) {
                var element = editableLyricElement(clickHit);

                if (element != null) {
                    LyricEditor.deselectAndOpenOn(scoreView, line, line.getElementIndex(element));
                }
            }

            return;
        }

        // All four double-click-to-edit gestures ask about the same point, so they share the
        // cascade result above.
        //
        // No modifier gates this: a double-click that gets here means "edit this," because
        // ScoreComponent drops the later clicks of a taken EntryGesture. It means that regardless
        // of which keys happen to be down, so shift+double-click on a selectable element opens
        // its editor exactly like a plain double-click would.
        //
        // isSelectionActive gates only the three that act on notation. It requires SELECT mode —
        // a plain double-click in SELECT mode, or one in EDIT mode only once pressed has
        // already switched permanently to SELECT, which Alt does anywhere and a plain click does
        // on the staff lines in the clef/key signature column. The attribution and the song's tempo
        // run outside it on purpose; see their method.
        if (UIUtils.isLeftDoubleClick(e)) {
            if (editDoubleClickedSongMark(clickHit)) {
                return;
            }

            if (selectionHandler.isSelectionActive(e)) {
                if (!e.isShiftDown() && editLyricOnDoubleClickedElement(clickHit)) {
                    return;
                }

                if (editDoubleClickedAttachment(clickHit)) {
                    return;
                }

                if (editDoubleClickedKeyChange(e)) {
                    return;
                }
            }
        }

        if (selectionHandler.handleClick(e)) {
            return;
        }

        PreviewElementManager.handleClick(this);
    }

    private static boolean isLyricOrMissingLyric(@Nullable HitTarget target) {
        return target instanceof HitTarget.Lyric || target instanceof HitTarget.MissingLyric;
    }

    /**
     * @return {@code null} when a double-click on the target opens no lyric editor: it is neither a
     *     syllable nor the "?" of a missing one
     */
    private static @Nullable StaffElement editableLyricElement(@Nullable HitTarget clickHit) {
        return switch (clickHit) {
            case HitTarget.Lyric(var element, var script) ->
                element.getLyricForScript(script) instanceof Lyric.Syllable ? element : null;
            case HitTarget.MissingLyric(var element) -> element;
            case null, default -> null;
        };
    }

    /** {@code null} when the click landed on anything other than an element. */
    static @Nullable Integer elementIndexOf(@Nullable HitTarget clickHit, Line line) {
        if (clickHit instanceof HitTarget.Element(var element)) {
            return line.getElementIndex(element);
        }

        return null;
    }

    private boolean editLyricOnDoubleClickedElement(@Nullable HitTarget clickHit) {
        if (scoreView.getActiveLyricEditor() != null) {
            return false;
        }

        // The press already hit-tested this point for every element the drag handler
        // admits; only the cases it declines (a rest, say) still need the resolved hit.
        var hitIndex = pressHitIndex != null ? pressHitIndex : elementIndexOf(clickHit, line);

        if (hitIndex == null) {
            return false;
        }

        var targetIndex = line.syllableHolderIndex(hitIndex);

        if (targetIndex == null) {
            return false;
        }

        LyricEditor.deselectAndOpenOn(scoreView, line, targetIndex);
        return true;
    }

    /**
     * For the two marks that belong to the song: the attribution and the song's tempo. Runs
     * outside the {@code isSelectionActive} test on purpose, so the gesture works in EDIT mode as
     * well as SELECT. The preview element takes precedence: both marks can reach into the
     * insertable pitch range, and claiming the click there would make those staff positions
     * unreachable in EDIT mode. A double-click whose first click made an entry never gets here; see
     * {@link EntryGesture}.
     */
    private boolean editDoubleClickedSongMark(@Nullable HitTarget clickHit) {
        if (PreviewElementManager.isPreviewClickTarget(this)) {
            return false;
        }

        return switch (clickHit) {
            case HitTarget.Attribution _ -> {
                Actions.SONG_SETTINGS_ACTION.openAt(SongSettingsDialog.Section.ATTRIBUTION);
                yield true;
            }
            case HitTarget.SongTempo _ -> {
                SongTempoController.edit(MainFrame.getInstance(), getSong());
                yield true;
            }
            case null, default -> false;
        };
    }

    /**
     * A lyric editor open elsewhere on the line must not block editing an attachment. Answering
     * false is safe: {@code handleClick} consumes every click while selection is active.
     */
    private boolean editDoubleClickedAttachment(@Nullable HitTarget clickHit) {
        if (!(clickHit instanceof HitTarget.Attachment attachmentHit)) {
            return false;
        }

        return AttachmentDialogController.edit(MainFrame.getInstance(), attachmentHit);
    }

    /**
     * The cautionary drawn at the line's end edits the <em>next</em> line's key, because that is
     * the change it renders. Answering false is safe for the reason
     * {@link #editDoubleClickedAttachment} gives.
     */
    private boolean editDoubleClickedKeyChange(MouseEvent e) {
        var hitTester = new LayoutHitTester(requireLayoutResult());
        var mouseXSs = selectionHandler.layoutXSs(e.getPoint());
        var mainFrame = MainFrame.getInstance();
        var headerTarget = hitTester.hitTestHeaderKeyEdit(mouseXSs);

        if (headerTarget != null) {
            KeyChangeDialogController.editLineKey(mainFrame, headerTarget);
            return true;
        }

        var midLineKeyChange = hitTester.hitTestMidLineKeyEdit(mouseXSs);

        if (midLineKeyChange != null) {
            KeyChangeDialogController.editKeyChange(mainFrame, midLineKeyChange);
            return true;
        }

        var cautionaryTarget = hitTester.hitTestCautionaryKeyEdit(mouseXSs);

        if (cautionaryTarget != null) {
            KeyChangeDialogController.editLineKey(mainFrame, cautionaryTarget);
            return true;
        }

        return false;
    }

    @Override
    protected void pressed(MouseEvent e) {
        selectionHandler.beginPress();

        if (getGraceModeManager().mousePressed(this, e)) {
            return;
        }

        // While a placement is pending, a press must not change the selection — it must be
        // left for the click that follows to resolve as a placement or a cancel. Without
        // this guard, a press on the staff lines in the header flips EDIT to SELECT and
        // selects the whole line, leaving the placement stuck pending with nothing placed.
        // Replacing a line means selecting it before Cmd+V.
        if (getInsertionPointMode().isInProgress()) {
            return;
        }

        // An action that the program invokes does not consult its enabled state, so
        // DISABLE_WHEN_PLAYING on the mode actions — which stops the menu item, the keyboard
        // shortcut and the toolbar button — does not stop the mode switch below. Without this
        // guard a staff-line press in the header, or any alt+click, would flip EDIT to SELECT
        // while the score plays, and a press could select or start a drag.
        if (PlaybackController.isPlaying()) {
            return;
        }

        // In EDIT mode, alt+click anywhere and a plain click on the staff lines in the clef/key
        // signature area both switch to SELECT mode, then fall through to normal handling so the
        // rest of this method acts as if we had been in SELECT mode all along.
        //
        // The cascade walks every element in the line, so it runs exactly once per press: this one
        // result feeds the mode switch, the EDIT-mode selection path, the pitch-drag handler and
        // the press dispatch, all below.
        var pressHit = selectionHandler.hitTestViewPoint(e.getPoint());

        if (scoreView.getMode() == Mode.EDIT
            && (e.isAltDown() || pressHit instanceof HitTarget.StaffLine)) {
            Actions.SELECT_MODE_ACTION.perform(this);
        }

        // A lyric is selectable in EDIT mode too, in place and without switching modes; nothing else
        // is. The mode is re-checked because an alt+click or a staff-line hit above may have just
        // switched us to SELECT, where the selection handler below handles lyrics along with
        // everything else.
        if (scoreView.getMode() == Mode.EDIT
            && selectionHandler.handleEditModePress(pressHit)) {
            return;
        }

        // In SELECT mode, a note head press starts a pitch drag. The drag handler reads this same
        // cascade result rather than hit-testing again, so a lyric that outranked an element
        // rectangle reaching into the lyric row can never be mistaken for a note to drag.
        if (noteDragHandler.handlePress(e, pressHit)) {
            return;
        }

        if (selectionHandler.isSelectionActive(e)) {
            selectionHandler.handlePress(e, pressHit);
        }
    }

    @Override
    protected void released(MouseEvent e) {
        selectionHandler.endBand();

        // Capture before handleRelease() clears it. Refreshed on every release, so
        // clicked can never read a value left over from an earlier press.
        pressHitIndex = noteDragHandler.getDragElementIndex();

        if (getGraceModeManager().mouseReleased(this, e)) {
            return;
        }

        if (noteDragHandler.isDragActive()) {
            noteDragHandler.handleRelease();
        }
    }

    @Override
    protected void entered(MouseEvent e) {
        PreviewElementManager.mouseEnteredLine(this);
    }

    @Override
    protected void exited(MouseEvent e) {
        pointerMark = null;
        getInsertionPointMode().mouseExited(this);
        PreviewElementManager.mouseExitedLine(this);
    }

    /**
     * @return {@code null} when the pointer is on no mark, so no tooltip shows
     */
    @Override
    public @Nullable String getToolTipText(MouseEvent event) {
        var lintMarkHit = lintMarkAtPointer(event.getPoint());
        return lintMarkHit == null ? null : lintToolTipText(lintMarkHit.mark());
    }

    /**
     * @return {@code null} when the pointer is on no mark
     */
    @Override
    public @Nullable Point getToolTipLocation(MouseEvent event) {
        var lintMarkHit = lintMarkAtPointer(event.getPoint());
        return lintMarkHit == null ? null : placeLintToolTip(lintMarkHit).locationInViewPx(this);
    }

    /**
     * @return {@code null} when the point is on no target
     */
    private @Nullable HitTarget lookUpPointer(Point pointViewPx) {
        var report = getScoreView().getLintReport();
        var layout = requireLayoutResult();
        var pointerHit = selectionHandler.hitTestViewPoint(pointViewPx);
        var hit = selectionHandler.lintMarkAt(pointerHit, report, layout);
        var previous = pointerMark;
        var previousHit = previous == null ? null : previous.hit();

        pointerMark = new PointerMark(new Point(pointViewPx), report, layout, getViewScale(), hit);

        if (hit != null && (previousHit == null || !previousHit.mark().equals(hit.mark()))) {
            MessageCenter.post(new LintMarkWasHoveredNotification());
        }

        return pointerHit;
    }

    /**
     * @return {@code null} when the point is on no mark
     */
    private LineSelectionHandler.@Nullable LintMarkHit lintMarkAtPointer(Point pointViewPx) {
        var stored = pointerMark;
        var layout = requireLayoutResult();

        if (stored != null
            && stored.pointViewPx().equals(pointViewPx)
            && stored.report() == getScoreView().getLintReport()
            && stored.layoutResult() == layout
            && stored.viewScale() == getViewScale()) {
            return stored.hit();
        }

        lookUpPointer(pointViewPx);

        var looked = pointerMark;
        return looked == null ? null : looked.hit();
    }

    LintToolTipPlacement.Placed revealLintMark(LintMark mark) {
        var lintMarkHit = selectionHandler.lintMarkHit(mark);
        var markBoundsViewPx = toBoundsViewPx(lintMarkHit.boundsSs());

        markBoundsViewPx.grow(LINT_MARK_MARGIN_VIEW_PX, 0);

        // A line is usually wider than the viewport, which then shows only the left end of a
        // rectangle that is the whole line, so the rectangle spans the mark's item across.
        scrollRectToVisible(new Rectangle(markBoundsViewPx.x, 0, markBoundsViewPx.width, getHeight()));

        // The placement reads where the item is on the screen, so it follows the scroll.
        return placeLintToolTip(lintMarkHit);
    }

    private LintToolTipPlacement.Placed placeLintToolTip(LineSelectionHandler.LintMarkHit lintMarkHit) {
        return LintToolTipPlacement.place(
            toBoundsViewPx(lintMarkHit.boundsSs()), this, lintToolTipText(lintMarkHit.mark()));
    }

    private Rectangle toBoundsViewPx(Rectangle2D boundsSs) {
        var viewScale = getViewScale();
        var middleLineYSs = getMiddleLineYSs();
        var leftXViewPx = viewScale.toViewPx(new Ss(boundsSs.getMinX())).positionPx();
        var rightXViewPx = viewScale.toViewPx(new Ss(boundsSs.getMaxX())).positionPx();
        var topYViewPx = viewScale.toViewPx(new Ss(boundsSs.getMinY() + middleLineYSs)).positionPx();
        var bottomYViewPx = viewScale.toViewPx(new Ss(boundsSs.getMaxY() + middleLineYSs)).positionPx();
        return new Rectangle(leftXViewPx, topYViewPx, rightXViewPx - leftXViewPx, bottomYViewPx - topYViewPx);
    }

    private String lintToolTipText(LintMark mark) {
        var sections = new ArrayList<ToolTipSection>();

        for (var finding : getScoreView().getLintReport().findingsAt(mark)) {
            sections.add(new ToolTipSection(finding.heading().text(), null, finding.description()));
        }

        return UIUtils.toolTipHtml(sections);
    }

    /**
     * Populated before any line is laid out, so a live line component always has them.
     */
    public LyricMeasurement getLyricMeasurement() {
        return getScoreView().getLyricMeasurement();
    }

    private GraceModeManager getGraceModeManager() {
        return EditModeManager.getGraceModeManager();
    }

    private InsertionPointMode getInsertionPointMode() {
        return EditModeManager.getInsertionPointMode();
    }

    /** Null if unavailable. */
    @Nullable StaffElement getPreviewElement() {
        return EditModeManager.getPreviewElement();
    }

    boolean isPreviewElementVisible() {
        return EditModeManager.isPreviewElementVisible();
    }

    boolean isGraceModeInProgress() {
        return EditModeManager.getGraceModeManager().isInProgress();
    }

    /** Null under the conditions of {@link GraceModeManager#getLockedInsertionXSs()}. */
    @Nullable Double getGraceModeLockedXSs() {
        return getGraceModeManager().getLockedInsertionXSs();
    }

    boolean isPendingCancelElement(StaffElement element) {
        return GraceModeManager.isPendingCancel(element);
    }

    boolean isPendingConnectElement(StaffElement element) {
        return GraceModeManager.isPendingConnect(element);
    }

    /**
     * The layout to draw. It is displaced while this line shows the preview of a grace note's host, so it
     * must not answer a hit test or measure an insertion.
     */
    LayoutResult drawnLayoutResult() {
        var committed = requireLayoutResult();
        var displacement = previewDisplacement(committed);

        if (displacement == null) {
            return committed;
        }

        var stored = displacedLayout;

        if (stored != null
            && stored.committed() == committed
            && stored.displacement().equals(displacement)) {
            return stored.displaced();
        }

        var displaced = LayoutEngine.displaced(committed, displacement, enteringLyricMark);
        displacedLayout = new DisplacedLayout(committed, displacement, displaced);

        return displaced;
    }

    /**
     * @param committed the layout of this line
     * @return the displacement of the grace-note insertion preview, or {@code null} when this line shows
     *     none
     */
    private @Nullable ColumnDisplacement previewDisplacement(LayoutResult committed) {
        var graceModeManager = EditModeManager.getGraceModeManager();

        if (graceModeManager.getGraceLineComponent() != this) {
            return null;
        }

        var preview = graceModeManager.getHostInsertionPreview();

        if (preview == null) {
            return null;
        }

        var line = getLine();
        var untilIndex = 0;

        // A bar that is pinned at the end of the staff keeps its place.
        while (untilIndex < line.elementCount() && !committed.isPinnedAtStaffEnd(line.getElement(untilIndex))) {
            untilIndex++;
        }

        return new ColumnDisplacement(
            graceModeManager.getHostInsertionIndex(),
            untilIndex,
            preview.shiftForSubsequentElementsSs()
        );
    }

    LineInvariants buildInvariants() {
        return lineRenderer.buildInvariants();
    }

    LineSelectionHandler getSelectionHandler() {
        return selectionHandler;
    }

    /** {@code null} when no drag is in progress. */
    LineSelectionHandler.@Nullable SelectionBand getSelectionBand() {
        return selectionHandler.getSelectionBand();
    }
}
