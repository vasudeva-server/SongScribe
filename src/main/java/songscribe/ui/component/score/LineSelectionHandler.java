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

import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.dom.ViewPx;
import songscribe.engraving.Staff;
import songscribe.hit.HitTarget;
import songscribe.layout.LayoutResult;
import songscribe.layout.SweepRange;
import songscribe.lint.LintMark;
import songscribe.lint.LintReport;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.NotePreview;
import songscribe.ui.playback.PlaybackController;

// Disambiguates from org.w3c.dom.events.MouseEvent (java.xml module)

/**
 * Handles selection, hit-testing, and drag logic for a {@link LineComponent}.
 */
class LineSelectionHandler {

    private final LineComponent lc;

    /**
     * The rubber band between one press and its release. Each x is where the mouse was, not
     * clamped to what a drag can reach.
     */
    private sealed interface BandState {

        record None() implements BandState { }

        /** A drag from here on sweeps. */
        record Armed(double startXSs) implements BandState { }

        record Dragging(double startXSs, double endXSs) implements BandState { }
    }

    private BandState bandState = new BandState.None();

    /**
     * What the last press left for its click: the element that a Shift-click extends the range to.
     * Null if that press is not an extension.
     */
    private @Nullable StaffElement extensionTarget = null;

    private final SelectionDragTracker dragTracker;

    LineSelectionHandler(LineComponent lc) {
        this.lc = lc;
        dragTracker = new SelectionDragTracker(this);
    }

    boolean isDragging() {
        return bandState instanceof BandState.Dragging;
    }

    /**
     * A band has no vertical extent of its own; it always spans the staff. Build one with
     * {@link #spanning}, which orders the two ends; the canonical constructor takes them already
     * ordered.
     */
    record SelectionBand(Ss leftSs, Ss rightSs) {

        static SelectionBand spanning(double anchorSs, double leadSs) {
            return new SelectionBand(
                new Ss(Math.min(anchorSs, leadSs)), new Ss(Math.max(anchorSs, leadSs)));
        }
    }

    /**
     * {@code null} when no drag is in progress or the line's layout went stale under it. Kept in
     * staff spaces so a zoom mid-drag re-renders the band over the same music.
     */
    @Nullable SelectionBand getSelectionBand() {
        if (!(bandState instanceof BandState.Dragging drag)) {
            return null;
        }

        var sweepRange = sweepRange();
        return sweepRange == null ? null : bandWithin(sweepRange, drag);
    }

    /**
     * @return {@code null} when the point landed on nothing clickable
     */
    @Nullable HitTarget hitTestViewPoint(Point pointViewPx) {
        var registry = lc.requireLayoutResult().getHitRegistry();
        return registry.hitTest(layoutPointSs(pointViewPx));
    }

    /**
     * Converts straight to staff spaces: rounding through whole document pixels would cost half a
     * pixel of precision, which the zoom multiplies into visible slop.
     */
    private double toSs(int viewPx) {
        return lc.getViewScale().toSs(new ViewPx(viewPx)).value();
    }

    double layoutXSs(Point pointViewPx) {
        return toSs(pointViewPx.x);
    }

    private double layoutYSs(Point pointViewPx) {
        return toSs(pointViewPx.y) - lc.getMiddleLineYSs();
    }

    private Point2D.Double layoutPointSs(Point pointViewPx) {
        return new Point2D.Double(layoutXSs(pointViewPx), layoutYSs(pointViewPx));
    }

    /**
     * @param target {@code null} means the point is on no target
     * @return {@code null} when no mark is hit
     */
    @Nullable LintMarkHit lintMarkAt(
        @Nullable HitTarget target,
        LintReport report,
        LayoutResult layoutResult
    ) {
        var mark = target == null ? null : lintMarkOf(target, report);

        if (mark == null) {
            return null;
        }

        return new LintMarkHit(mark, markBoundsSs(mark, layoutResult));
    }

    LintMarkHit lintMarkHit(LintMark mark) {
        return new LintMarkHit(mark, markBoundsSs(mark, lc.requireLayoutResult()));
    }

    /**
     * The box is in the layout space of {@link songscribe.hit.HitRegistry}, before the registry's
     * inclusive edge margin.
     */
    static Rectangle2D markBoundsSs(LintMark mark, LayoutResult layoutResult) {
        return switch (mark) {
            case LintMark.Flagged flagged -> layoutResult.elementHitRectSs(flagged.element());

            case LintMark.FlaggedAnnotation flaggedAnnotation -> {
                var annotation = flaggedAnnotation.element().findAttachment(AttachmentKind.ANNOTATION);
                var annotationLayout = annotation == null
                    ? null
                    : layoutResult.decorationLayouts().getDecorationLayout(annotation);

                if (annotationLayout == null) {
                    throw new IllegalStateException("layout has no annotation for lint mark: " + mark);
                }

                yield annotationLayout.inkRectSs();
            }

            case LintMark.MissingLyric missingLyric -> {
                var placeholder = layoutResult.getLyricPlaceholder(missingLyric.element());

                if (placeholder == null) {
                    throw new IllegalStateException("layout draws no \"?\" for lint mark: " + mark);
                }

                yield layoutResult.lyricBoxRectSs(placeholder);
            }
        };
    }

    /**
     * @return {@code null} when {@code report} puts no mark on the target that the pointer can hover
     */
    private static @Nullable LintMark lintMarkOf(HitTarget target, LintReport report) {
        var element = markableElementOf(target);

        if (element == null) {
            return null;
        }

        for (var mark : report.marksOn(element)) {
            if (isHoveredAt(mark, target)) {
                return mark;
            }
        }

        return null;
    }

    /**
     * @return {@code null} when no lint mark can sit on the target
     */
    private static @Nullable StaffElement markableElementOf(HitTarget target) {
        return switch (target) {
            case HitTarget.Element(var element) -> element;
            case HitTarget.MissingLyric(var element) -> element;
            case HitTarget.Attachment(var element, var kind) when kind == AttachmentKind.ANNOTATION -> element;
            default -> null;
        };
    }

    private static boolean isHoveredAt(LintMark mark, HitTarget target) {
        return switch (mark) {
            case LintMark.Flagged _ -> target instanceof HitTarget.Element;
            case LintMark.FlaggedAnnotation _ -> target instanceof HitTarget.Attachment attachmentTarget
                && attachmentTarget.kind() == AttachmentKind.ANNOTATION;
            case LintMark.MissingLyric _ -> target instanceof HitTarget.MissingLyric;
        };
    }

    record LintMarkHit(LintMark mark, Rectangle2D boundsSs) { }

    /**
     * Covers the whole header column, since no element can be inserted anywhere in it.
     */
    boolean isWithinHeaderX(Point pointViewPx) {
        return isWithinHeaderXSs(layoutXSs(pointViewPx));
    }

    /**
     * Every press on the line starts here, whichever handler then takes it. Otherwise its click
     * could extend the selection to the element of an older press.
     */
    void beginPress() {
        extensionTarget = null;

        // Swing can fail to deliver the release of the last drag.
        endBand();
    }

    /** {@link #beginPress} must have run for this press. */
    void handlePress(MouseEvent e, @Nullable HitTarget hitTarget) {
        var scoreView = lc.getScoreView();
        var range = scoreView.getSelectionCoordinator().getRange();

        // Extend is the sole reason to keep an existing selection through a press, so it is
        // the sole exception to clearing: every press that is not one starts over. It needs
        // all three conditions. Shift alone is not enough because only HitTarget.Element
        // supports extend, so shift over any other target, Attribution included, would
        // otherwise preserve a selection nothing could extend, leaving the press with no
        // visible effect. And the range must belong to the line just clicked, since an index
        // computed against this line's elements means something different on the line the range
        // actually names.
        if (e.isShiftDown()
            && hitTarget instanceof HitTarget.Element(var element)
            && range != null
            && range.line() == lc.getLine()) {

            // The click that follows extends the range. The band stays unarmed, so this gesture
            // never sweeps.
            extensionTarget = element;
            return;
        }

        scoreView.clearSelection();

        // Selecting the hit element on press keeps a rubber-band drag from starting on it.
        // Every variant is spelled out rather than defaulted: what a click does to a newly
        // selectable kind of notation is a decision, and a default arm would make it silently.
        var pressHandled = switch (hitTarget) {
            case null -> false;

            case HitTarget.Lyric(var element, var script) -> selectLyric(element, script);

            case HitTarget.Element(var element) -> selectAndPlayElement(element);

            case HitTarget.GraceGlissando _ -> {
                OptionDialogs.showWarningMessage(
                    null,
                    Strings.ALERT_TITLE_GRACE_NOTE_WARNING,
                    LocalizedMessage.of(Strings.WARNING_GRACE_GLISSANDO_NOT_SELECTABLE)
                );
                yield true;
            }

            case HitTarget.StaffLine _ -> selectLine();

            case HitTarget.Slide slide -> selectTarget(slide);
            case HitTarget.Hairpin hairpin -> selectTarget(hairpin);
            case HitTarget.Ending ending -> selectTarget(ending);
            case HitTarget.Articulation articulation -> selectTarget(articulation);
            case HitTarget.Attachment attachment -> selectTarget(attachment);
            case HitTarget.Tie tie -> selectTarget(tie);
            case HitTarget.Beam beam -> selectTarget(beam);
            case HitTarget.Trill trill -> selectTarget(trill);
            case HitTarget.Tuplet tuplet -> selectTarget(tuplet);

            // Double-click targets only, never selected: a press over one does exactly what a
            // press over the empty space above the staff does. Yielding false is also what leaves
            // the rubber band free to arm there.
            case HitTarget.MissingLyric _, HitTarget.Attribution _, HitTarget.SongTempo _ -> false;
        };

        // A band is possible only after a genuine miss — a stem, the space around a glyph,
        // anywhere the registry has no region — and only where there is something to sweep.
        //
        // The staff test is what confines a sweep to the music. The component is much taller than
        // the staff, and the regions inside it are only as tall as what they draw, so a press in
        // the empty space above the staff or down in the lyric row misses everything however far
        // left or right it is. Without this, such a press over the header or over the terminal
        // would arm a band anchored where a drag is not allowed to reach.
        if (!pressHandled && isWithinStaffY(e.getPoint()) && hasSweepableColumns()) {
            // Only the press x matters: the band's vertical extent is the staff, not the mouse.
            bandState = new BandState.Armed(toSs(e.getX()));
        }
    }

    /**
     * A lyric is the <b>only</b> thing selectable in Edit mode.
     * <p>
     * The score does not play when this is called.
     *
     * @param target {@code null} when the press landed on nothing
     */
    boolean handleEditModePress(@Nullable HitTarget target) {
        // A layout can change with no song change and put lyric text under the preview, and
        // insertion wins there.
        if (lc.hasPreviewElement()) {
            return false;
        }

        return target instanceof HitTarget.Lyric(var element, var script)
            && selectLyric(element, script);
    }

    void handleDrag(MouseEvent e) {
        double startXSs;

        switch (bandState) {
            case BandState.None _ -> {
                return;
            }

            case BandState.Armed(var pressXSs) -> {
                startXSs = pressXSs;
                dragTracker.dragDidStart();
            }

            case BandState.Dragging(var pressXSs, _) -> startXSs = pressXSs;
        }

        // X is clamped to the component, which is exactly the staff's width, so columns clipped
        // off an overflowing line stay unreachable — matching what the user can actually see.
        // Y is not clamped because it is not consulted: the band survives the mouse leaving the
        // line vertically and keeps tracking x until release.
        var endXSs = toSs(Math.clamp(e.getX(), 0, lc.getWidth() - 1));
        var drag = new BandState.Dragging(startXSs, endXSs);
        bandState = drag;

        var sweepRange = sweepRange();

        if (sweepRange != null) {
            selectSweptColumns(sweepRange, bandWithin(sweepRange, drag));
        }

        lc.repaint();
    }

    boolean handleClick(MouseEvent e) {
        if (!isSelectionActive(e)) {
            return false;
        }

        var scoreView = lc.getScoreView();

        if (extensionTarget != null
            && e.isShiftDown()
            && scoreView.getSelectionCoordinator().getRange() != null) {

            var elementIndex = lc.getLine().getElementIndex(extensionTarget);
            scoreView.extendSelectionTo(elementIndex);
            playNoteIfPitched(elementIndex);
        }

        return true;
    }

    /**
     * Every release ends the band, whichever handler takes the release: the later press of a taken
     * {@link EntryGesture} is dropped, and a band still armed would let its drag sweep. Does
     * nothing if there is no band.
     */
    void endBand() {
        var ended = bandState;
        bandState = new BandState.None();

        if (ended instanceof BandState.Dragging) {
            lc.getScoreView().selectionChanged();
            lc.repaint();
        }
    }

    boolean isSelectionActive(MouseEvent e) {
        // A press is refused while the score plays, but playback can start between a press and the
        // drag that follows it.
        return !PlaybackController.isPlaying()
            && (lc.getScoreView().isInSelectMode() || e.isAltDown());
    }

    @SuppressWarnings("SameReturnValue")
    private boolean selectLyric(StaffElement element, Script script) {
        var scoreView = lc.getScoreView();
        scoreView.getSelectionCoordinator().selectLyric(element, script);
        scoreView.selectionChanged();
        return true;
    }

    @SuppressWarnings("SameReturnValue")
    private boolean selectLine() {
        var scoreView = lc.getScoreView();
        scoreView.getSelectionCoordinator().selectLine(lc.getLine());
        scoreView.selectionChanged();
        return true;
    }

    @SuppressWarnings("SameReturnValue")
    private boolean selectTarget(HitTarget.Selectable target) {
        var scoreView = lc.getScoreView();
        scoreView.getSelectionCoordinator().select(lc.getLine(), target);
        scoreView.selectionChanged();
        return true;
    }

    void selectElementAtIndex(int elementIndex) {
        var scoreView = lc.getScoreView();
        scoreView.getSelectionCoordinator().selectSingleElement(lc.getLine(), elementIndex);
        scoreView.selectionChanged();
    }

    void selectAndPlayElement(int elementIndex) {
        selectElementAtIndex(elementIndex);
        playNoteIfPitched(elementIndex);
    }

    private boolean selectAndPlayElement(StaffElement element) {
        var line = lc.getLine();

        if (!line.contains(element)) {
            return false;
        }

        selectAndPlayElement(line.getElementIndex(element));
        return true;
    }

    void playNoteIfPitched(int elementIndex) {
        if (!Prefs.getBoolean(PrefsKey.PLAY_SELECTED_NOTE)) {
            return;
        }

        if (lc.getLine().getElement(elementIndex) instanceof NoteElement note) {
            new NotePreview(note.getPitch(), MidiController.chosenProgram()).start();
        }
    }

    private boolean isWithinHeaderXSs(double xSs) {
        return lc.requireLayoutResult().staffHeader().containsXSs(xSs);
    }

    /**
     * The band sweeps by horizontal position alone, so a gesture starting off the staff could
     * not be aimed. Both staff lines count as on it.
     */
    private boolean isWithinStaffY(Point pointViewPx) {
        return Math.abs(layoutYSs(pointViewPx)) <= Staff.STAFF_HALF_SS;
    }

    /** An empty line and a line holding only the song's auto-maintained terminal answer false. */
    private boolean hasSweepableColumns() {
        return sweepRange() != null;
    }

    /**
     * Rebuilt on every ask, since a line's content can change under a live drag.
     *
     * @return {@code null} when this component has no layout, or the line holds nothing a drag
     *         could select
     */
    private @Nullable SweepRange sweepRange() {
        var layoutResult = lc.getLayoutResult();

        if (layoutResult == null) {
            return null;
        }

        return SweepRange.from(lc.getLine(), layoutResult);
    }

    /**
     * Each end is a bare mouse position, never widened to its column, so the edge follows the
     * mouse continuously.
     */
    private static SelectionBand bandWithin(SweepRange sweepRange, BandState.Dragging drag) {
        return SelectionBand.spanning(
            sweepRange.clamp(drag.startXSs()), sweepRange.clamp(drag.endXSs()));
    }

    /**
     * The anchor is the first column whichever direction the band was drawn in. It is the fixed
     * point every later Shift+click and Shift+arrow extends from; only a new plain click or drag
     * may move it.
     */
    private void selectSweptColumns(SweepRange sweepRange, SelectionBand band) {
        var coordinator = lc.getScoreView().getSelectionCoordinator();
        var touched = sweepRange.overlapping(band.leftSs().value(), band.rightSs().value());

        if (touched == null) {
            coordinator.activateLine(lc.getLine());
            return;
        }

        coordinator.selectRange(lc.getLine(), touched);
    }
}
