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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Script;
import songscribe.dom.StaffElement;
import songscribe.engraving.Staff;
import songscribe.hit.HitTarget;
import songscribe.layout.SweepRange;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.playback.NoteFeedback;

/** What a press, a rubber band or a click on one line selects. */
class LineSelectionHandler {

    private final LineComponent lineComponent;

    /**
     * The rubber band between one press and its release. Each x is where the mouse was, not
     * clamped to what a drag can reach. It is in staff spaces, so that a zoom during a drag keeps
     * the band over the same music.
     */
    private sealed interface BandState {

        record None() implements BandState { }

        /** A drag from here on sweeps. */
        record Armed(double startXSs) implements BandState { }

        record Dragging(double startXSs, double endXSs) implements BandState { }
    }

    private BandState bandState = new BandState.None();

    private final SelectionDragTracker dragTracker;

    LineSelectionHandler(LineComponent lineComponent) {
        this.lineComponent = lineComponent;
        dragTracker = new SelectionDragTracker(this);
    }

    boolean isDragging() {
        return bandState instanceof BandState.Dragging;
    }

    /**
     * {@code null} when no drag is in progress, or when the line holds nothing that a drag can
     * select.
     */
    SweepRange.@Nullable Band getSelectionBand() {
        if (!(bandState instanceof BandState.Dragging drag)) {
            return null;
        }

        var sweepRange = sweepRange();
        return sweepRange == null ? null : sweepRange.band(drag.startXSs(), drag.endXSs());
    }

    /**
     * Every press on the line starts here, whichever handler then takes it. Otherwise its drag
     * could sweep a band that an older press left.
     */
    void beginPress() {
        // Swing can fail to deliver the release of the last drag.
        endBand();
    }

    /**
     * A press with Shift down on an element of the line that holds the selected range keeps the
     * selection. Every other press replaces it. {@link #beginPress} must have run for this press.
     */
    Press.Ordinary handlePress(MouseEvent e, @Nullable HitTarget hitTarget) {
        var scoreView = lineComponent.getScoreView();
        var range = scoreView.getSelectionCoordinator().getRange();

        // Only an element supports an extension, so Shift over any other target would keep a
        // selection that nothing extends. An index of this line means something else on the line
        // that the range names.
        if (e.isShiftDown()
            && hitTarget instanceof HitTarget.Element(var element)
            && range != null
            && range.line() == lineComponent.getLine()) {

            // The click that follows extends the range. The band stays unarmed, so this gesture
            // never sweeps.
            return new Press.Extension(element);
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
            bandState = new BandState.Armed(lineComponent.layoutXSs(e.getX()));
        }

        return new Press.Plain();
    }

    /**
     * A lyric is the <b>only</b> thing selectable in Edit mode.
     * <p>
     * The score does not play when this is called.
     *
     * @param target {@code null} when the press landed on nothing
     * @return whether the press selected a lyric
     */
    boolean handleEditModePress(@Nullable HitTarget target) {
        // A layout can change with no song change and put lyric text under the preview, and
        // insertion wins there.
        if (lineComponent.getScoreView().getPreviewManager().isPreviewPlacedOn(lineComponent)) {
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
        var endXSs = lineComponent.layoutXSs(Math.clamp(e.getX(), 0, lineComponent.getWidth() - 1));
        var drag = new BandState.Dragging(startXSs, endXSs);
        bandState = drag;

        var sweepRange = sweepRange();

        if (sweepRange != null) {
            selectSweptColumns(sweepRange.band(drag.startXSs(), drag.endXSs()));
        }

        lineComponent.repaint();
    }

    /** @return whether the click belongs to selection, so that it inserts nothing */
    boolean handleClick(MouseEvent e, Press.Ordinary press) {
        if (!maySelect(e)) {
            return false;
        }

        var scoreView = lineComponent.getScoreView();

        if (press instanceof Press.Extension(var target)
            && e.isShiftDown()
            && scoreView.getSelectionCoordinator().getRange() != null) {

            // A keyboard command such as Redo can remove the element between the press and its click.
            var elementIndex = lineComponent.getLine().findElementIndex(target);

            if (elementIndex != null) {
                scoreView.extendSelectionTo(elementIndex);
                playSelectionFeedback(elementIndex);
            }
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
            lineComponent.getScoreView().selectionChanged();
            lineComponent.repaint();
        }
    }

    boolean maySelect(MouseEvent e) {
        // A press is refused while the score plays, but playback can start between a press and the
        // drag that follows it.
        return !lineComponent.getScoreView().playback().isPlaying()
            && (lineComponent.getScoreView().isInSelectMode() || e.isAltDown());
    }

    @SuppressWarnings("SameReturnValue")
    private boolean selectLyric(StaffElement element, Script script) {
        var scoreView = lineComponent.getScoreView();
        scoreView.getSelectionCoordinator().selectLyric(element, script);
        scoreView.selectionChanged();
        return true;
    }

    @SuppressWarnings("SameReturnValue")
    private boolean selectLine() {
        var scoreView = lineComponent.getScoreView();
        scoreView.getSelectionCoordinator().selectLine(lineComponent.getLine());
        scoreView.selectionChanged();
        return true;
    }

    @SuppressWarnings("SameReturnValue")
    private boolean selectTarget(HitTarget.Selectable target) {
        var scoreView = lineComponent.getScoreView();
        scoreView.getSelectionCoordinator().select(lineComponent.getLine(), target);
        scoreView.selectionChanged();
        return true;
    }

    void selectElementAtIndex(int elementIndex) {
        var scoreView = lineComponent.getScoreView();
        scoreView.getSelectionCoordinator().selectSingleElement(lineComponent.getLine(), elementIndex);
        scoreView.selectionChanged();
    }

    void selectAndPlayElement(int elementIndex) {
        selectElementAtIndex(elementIndex);
        playSelectionFeedback(elementIndex);
    }

    @SuppressWarnings("SameReturnValue")
    private boolean selectAndPlayElement(StaffElement element) {
        selectAndPlayElement(lineComponent.getLine().getElementIndex(element));
        return true;
    }

    void playSelectionFeedback(int elementIndex) {
        NoteFeedback.SELECTED.play(lineComponent.getLine().getElement(elementIndex));
    }

    /**
     * The band sweeps by horizontal position alone, so a gesture starting off the staff could
     * not be aimed. Both staff lines count as on it.
     */
    private boolean isWithinStaffY(Point pointViewPx) {
        return Math.abs(lineComponent.layoutYSs(pointViewPx.y)) <= Staff.STAFF_HALF_SS;
    }

    private boolean hasSweepableColumns() {
        return sweepRange() != null;
    }

    /**
     * Rebuilt on every ask, since a line's content can change under a live drag.
     *
     * @return {@code null} when the line holds nothing a drag could select
     */
    private @Nullable SweepRange sweepRange() {
        return SweepRange.from(lineComponent.requireLayoutResult());
    }

    /**
     * The anchor is the first column whichever direction the band was drawn in. It is the fixed
     * point every later Shift+click and Shift+arrow extends from; only a new plain click or drag
     * may move it.
     */
    private void selectSweptColumns(SweepRange.Band band) {
        var coordinator = lineComponent.getScoreView().getSelectionCoordinator();
        var touched = band.overlapping();

        if (touched == null) {
            coordinator.activateLine(lineComponent.getLine());
            return;
        }

        coordinator.selectRange(lineComponent.getLine(), touched);
    }
}
