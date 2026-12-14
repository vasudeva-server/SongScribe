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

package songscribe.e2e;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import javax.swing.AbstractButton;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;

import songscribe.Fixtures;
import songscribe.dom.ChangeReport;
import songscribe.dom.ElementType;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.dom.Tempo;
import songscribe.engraving.Staff;
import songscribe.layout.LayoutResult;
import songscribe.ui.action.Actions;
import songscribe.ui.action.ElementTypeAction;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.SongDocument;
import songscribe.ui.component.score.LineComponent;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives the score: the song it shows, its mode, the entry and the selection of elements, and the
 * positions of its lines and elements on the screen.
 */
final class ScoreDriver {

    /** The line that the drivers of a single-line fixture read and build. */
    static final int FIRST_LINE = 0;

    /** The staff position of the middle staff line. */
    static final int MIDDLE_STAFF_LINE = 0;

    /** The fixture of three notes, which a test loads when it needs notes and no more. */
    static final String THREE_NOTES = "three-notes";

    /** Where a click lands on an empty line, measured from the line's left edge. */
    private static final int EMPTY_LINE_X_VIEW_PX = 80;

    /** How far past the last element of a line a click lands, to insert after it. */
    private static final int PAST_LAST_ELEMENT_X_VIEW_PX = 30;

    /** How far left of an element's layout position a click lands, to insert before it. */
    private static final int BEFORE_ELEMENT_X_VIEW_PX = 10;

    /** How far past the clef's left edge a click on a staff header lands. */
    private static final double INTO_CLEF_SS = 1.0;

    private final AppDriver app;

    ScoreDriver(AppDriver app) {
        this.app = app;
    }

    /** The application whose score this is, for a driver of an area of the score. */
    AppDriver app() {
        return app;
    }

    ScoreView scoreView() {
        return MainFrame.getInstance().getScoreView();
    }

    Song song() {
        return scoreView().getSong();
    }

    /**
     * Starts a test on a new, empty song. No dialog or alert shows when this is called. Whatever
     * else the previous test left, the score is afterwards in the start state below.
     *
     * @effects the score shows the new song, with every line laid out
     * @effects the mode is edit mode, rest mode is off, the quarter note is the selected duration,
     *     and nothing is selected
     * @effects there is no undo step, and the document is unmodified
     */
    void newSong() {
        start(() -> newDocument(null));
    }

    /**
     * Starts a test as {@link #newSong()}, on a document whose file is {@code file}. Nothing is
     * written. Forget the file with {@link AppDriver#forgetCurrentFile} after the test.
     */
    void newSong(File file) {
        start(() -> newDocument(file));
    }

    private static SongDocument newDocument(@Nullable File file) {
        return new SongDocument(new Song(SongFactory.TEST_LINE_WIDTH), ChangeReport.EMPTY, file);
    }

    /**
     * Starts a test on the song of a fixture, in the start state of {@link #newSong}. When the load
     * changes the song, the document is modified and no Undo makes it unmodified.
     *
     * @param fixtureName a name that {@link Fixtures#load} takes
     */
    void loadFixture(String fixtureName) {
        start(() -> {
            var loaded = Fixtures.load(fixtureName);

            return new SongDocument(loaded.song(), loaded.report(), null);
        });
    }

    private void start(Callable<SongDocument> source) {
        endPendingEntry();

        GuiActionRunner.execute(() -> scoreView().setDocument(source.call()));
        app.pause();

        layOutEveryLine();
    }

    /**
     * An open lyric editor, a grace note without its host and a pending placement outlive the song
     * they belong to, and each one keeps commands disabled on the next song.
     */
    private void endPendingEntry() {
        GuiActionRunner.execute(() -> {
            var editor = scoreView().getActiveLyricEditor();

            if (editor != null) {
                editor.dismiss(true);
            }
        });

        app.pressKey(KeyEvent.VK_ESCAPE, 0);
    }

    LineComponent lineComponentOf(int lineIndex) {
        var lineComponent = scoreView().getLineComponent(lineIndex);
        assertThat(lineComponent).isNotNull();

        return lineComponent;
    }

    /** Forces the layout of a line by painting it. Call it after a model change that a test reads. */
    void performLayout(int lineIndex) {
        GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);
            lineComponent.invalidateLayout();
            lineComponent.paintImmediately(lineComponent.getBounds());
        });
        app.pause();
    }

    /** {@code null} while the line's layout is invalid and not yet redone. */
    @Nullable LayoutResult layoutResultOf(int lineIndex) {
        return GuiActionRunner.execute(() -> lineComponentOf(lineIndex).getLayoutResult());
    }

    /** The line's layout, laid out again first so that it reflects the model. */
    LayoutResult freshLayoutOf(int lineIndex) {
        performLayout(lineIndex);

        return Objects.requireNonNull(layoutResultOf(lineIndex));
    }

    void layOutEveryLine() {
        var lineCount = Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLines().size()));

        for (var i = 0; i < lineCount; i++) {
            performLayout(i);
        }
    }

    /** Switches to edit mode by clicking the mode cycle button, unless the score is in it. */
    void enterEditMode() {
        if (Actions.CYCLE_MODE_ACTION.getCurrentAction() != Actions.EDIT_MODE_ACTION) {
            clickModeCycleButton();
        }
    }

    /** Switches to select mode by clicking the mode cycle button, unless the score is in it. */
    void enterSelectMode() {
        if (Actions.CYCLE_MODE_ACTION.getCurrentAction() != Actions.SELECT_MODE_ACTION) {
            clickModeCycleButton();
        }
    }

    /**
     * Clicks the mode cycle button, whose component name is the action command of the current
     * mode.
     */
    private void clickModeCycleButton() {
        var button = app.robot().finder().find(new GenericTypeMatcher<>(AbstractButton.class) {
            @Override
            protected boolean isMatching(AbstractButton candidate) {
                var name = candidate.getName();
                return "edit-mode".equals(name) || "select-mode".equals(name);
            }
        });
        app.robot().click(button);
        app.pause();
    }

    void enableRestMode() {
        if (!Actions.REST_ACTION.isSelected()) {
            app.clickToolbarButton(Actions.REST_ACTION);
        }
    }

    void deselectRestMode() {
        if (Actions.REST_ACTION.isSelected()) {
            app.clickToolbarButton(Actions.REST_ACTION);
        }
    }

    /** Selects the note with a click in select mode. */
    void selectNote(int lineIndex, int elementIndex) {
        enterSelectMode();
        app.clickAt(noteScreenPosition(lineIndex, elementIndex));
    }

    static void deselectSelection() {
        GuiActionRunner.execute(() -> Actions.DESELECT_ACTION.actionPerformed(
            new ActionEvent(Actions.DESELECT_ACTION, ActionEvent.ACTION_PERFORMED, "")));
    }

    /**
     * Nothing is selected on the score when this is called, because a duration chosen then goes to
     * the selected elements. The toolbar button of {@code action} is enabled.
     *
     * @effects {@code action} is selected, also when it was selected before
     */
    void selectDuration(ElementTypeAction action) {
        // A click on the button of a selected action can turn the action off.
        if (!isSelected(action)) {
            app.clickToolbarButton(action);
        }

        assertThat(isSelected(action)).as(action.getName() + " is selected").isTrue();
    }

    private static boolean isSelected(ElementTypeAction action) {
        return Boolean.TRUE.equals(GuiActionRunner.execute(action::isSelected));
    }

    /** The action in {@code actions} that inserts an element of {@code type}. */
    static ElementTypeAction actionFor(ElementTypeAction[] actions, ElementType type) {
        return Arrays.stream(actions)
            .filter(action -> action.getType() == type)
            .findFirst()
            .orElseThrow();
    }

    /** Selects {@code durationAction} and inserts notes at the staff positions on line 0. */
    void buildNotes(ElementTypeAction durationAction, int... staffPositions) {
        buildNotes(0, durationAction, staffPositions);
    }

    /** Selects {@code durationAction} and inserts notes at the staff positions on a line. */
    void buildNotes(int lineIndex, ElementTypeAction durationAction, int... staffPositions) {
        selectDuration(durationAction);

        for (var staffPosition : staffPositions) {
            app.clickAt(insertionPoint(lineIndex, staffPosition));
            performLayout(lineIndex);
        }
    }

    /**
     * Inserts a quarter rest at the screen point, which lies on the line at {@code lineIndex}. A
     * click on a duration turns rest mode off, so the duration is chosen first.
     */
    void insertQuarterRestAt(int lineIndex, Point screenPoint) {
        enterEditMode();
        selectDuration(Actions.QUARTER_NOTE_ACTION);
        enableRestMode();
        app.clickAt(screenPoint);
        performLayout(lineIndex);
        deselectRestMode();
    }

    /** The number of elements of a line, without the final barline that the song maintains. */
    int elementCount(int lineIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getLine(lineIndex).effectiveElementCount()));
    }

    /** The elements of a line, in order. */
    List<StaffElement> elementsOf(int lineIndex) {
        return Objects.requireNonNull(
            GuiActionRunner.execute(() -> List.copyOf(song().getLine(lineIndex).getElements())));
    }

    Tempo songTempo() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> song().getTempo()));
    }

    /**
     * Converts a distance in staff spaces to a position in view pixels, the regime a robot
     * click lands in.
     */
    private int positionViewPx(double distanceSs) {
        return scoreView().getViewScale().toViewPx(new Ss(distanceSs)).positionPx();
    }

    /** The Y coordinate of a staff position on a line, in view pixels from the top of the line. */
    private int staffPositionYViewPx(LineComponent lineComponent, int staffPositionSp) {
        return positionViewPx(lineComponent.getMiddleLineYSs() + staffPositionSp * Staff.HALF_SPACE_SS);
    }

    /** The screen position of an existing note, where a robot click selects it. */
    Point noteScreenPosition(int lineIndex, int noteIndex) {
        var result = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);
            var layoutResult = lineComponent.getLayoutResult();
            assertThat(layoutResult).isNotNull();

            return layoutCenterOnScreen(
                lineComponent, layoutResult.elementHitRectSs(lineComponent.getLine().getElement(noteIndex)));
        });
        assertThat(result).isNotNull();

        return result;
    }

    /**
     * Converts a rectangle of a line's layout to the line component's own pixels. Call it on the
     * event thread.
     *
     * @param rectSs a rectangle in the layout's line-local, midline-relative staff spaces, as
     *     {@link songscribe.layout.LayoutResult#elementHitRectSs} answers one
     */
    Rectangle layoutRectInLine(LineComponent lineComponent, Rectangle2D rectSs) {
        // The layout's Y origin is the staff midline; the component's is its top edge.
        var leftPx = positionViewPx(rectSs.getMinX());
        var topPx = positionViewPx(rectSs.getMinY() + lineComponent.getMiddleLineYSs());
        var rightPx = positionViewPx(rectSs.getMaxX());
        var bottomPx = positionViewPx(rectSs.getMaxY() + lineComponent.getMiddleLineYSs());

        return new Rectangle(leftPx, topPx, rightPx - leftPx, bottomPx - topPx);
    }

    /**
     * The screen point at the center of a rectangle of a line's layout, where a robot click or
     * hover lands on what the rectangle bounds. Call it on the event thread.
     *
     * @param rectSs as {@link #layoutRectInLine} takes it
     */
    Point layoutCenterOnScreen(LineComponent lineComponent, Rectangle2D rectSs) {
        var rect = layoutRectInLine(lineComponent, rectSs);
        var locationOnScreen = lineComponent.getLocationOnScreen();

        return new Point(locationOnScreen.x + (int) rect.getCenterX(), locationOnScreen.y + (int) rect.getCenterY());
    }

    /**
     * The screen point for inserting a note at a staff position of a line. It lies past the last
     * element, or at a fixed offset when the line is empty.
     */
    Point insertionPoint(int lineIndex, int staffPositionSp) {
        var result = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);
            var line = lineComponent.getLine();

            int xViewPx;

            if (line.effectiveElementCount() == 0) {
                xViewPx = EMPTY_LINE_X_VIEW_PX;
            } else {
                var lastNote = line.getElement(line.effectiveElementCount() - 1);
                var layoutResult = lineComponent.getLayoutResult();
                var lastXSs = layoutResult != null ? layoutResult.getElementXSs(lastNote) : 0.0;
                xViewPx = positionViewPx(lastXSs) + PAST_LAST_ELEMENT_X_VIEW_PX;
            }

            var yViewPx = staffPositionYViewPx(lineComponent, staffPositionSp);
            var locationOnScreen = lineComponent.getLocationOnScreen();

            return new Point(locationOnScreen.x + xViewPx, locationOnScreen.y + yViewPx);
        });
        assertThat(result).isNotNull();

        return result;
    }

    /**
     * The screen point inside a line's clef on its middle staff line, where a click in select mode
     * selects the whole line.
     */
    Point staffHeaderPoint(int lineIndex) {
        var result = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);
            var layoutResult = lineComponent.getLayoutResult();
            assertThat(layoutResult).isNotNull();

            var xViewPx = positionViewPx(layoutResult.staffHeader().clefXSs() + INTO_CLEF_SS);
            var yViewPx = staffPositionYViewPx(lineComponent, 0);
            var locationOnScreen = lineComponent.getLocationOnScreen();

            return new Point(locationOnScreen.x + xViewPx, locationOnScreen.y + yViewPx);
        });
        assertThat(result).isNotNull();

        return result;
    }

    /**
     * The screen point for inserting an element at a staff position just before an element, a few
     * pixels left of the element's layout position.
     */
    Point insertionPointBefore(int lineIndex, int elementIndex, int staffPositionSp) {
        var result = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);
            var layoutResult = lineComponent.getLayoutResult();

            var element = lineComponent.getLine().getElement(elementIndex);
            var elementXSs = layoutResult != null ? layoutResult.getElementXSs(element) : 0.0;
            var xViewPx = positionViewPx(elementXSs) - BEFORE_ELEMENT_X_VIEW_PX;

            var yViewPx = staffPositionYViewPx(lineComponent, staffPositionSp);
            var locationOnScreen = lineComponent.getLocationOnScreen();

            return new Point(locationOnScreen.x + xViewPx, locationOnScreen.y + yViewPx);
        });
        assertThat(result).isNotNull();

        return result;
    }

    /** The screen midpoint between two elements of a line. */
    Point midpoint(int lineIndex, int index1, int index2) {
        var first = noteScreenPosition(lineIndex, index1);
        var second = noteScreenPosition(lineIndex, index2);

        return new Point((first.x + second.x) / 2, (first.y + second.y) / 2);
    }

    JViewport viewport() {
        return scoreView().getScrollPane().getViewport();
    }

    Rectangle viewRect() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> viewport().getViewRect()));
    }

    void scrollViewTo(Point position) {
        GuiActionRunner.execute(() -> viewport().setViewPosition(position));
        app.pause();
    }

    /** The bounds of a line, in the coordinates of the viewport's view. */
    Rectangle lineBoundsInView(int lineIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);

            return SwingUtilities.convertRectangle(lineComponent.getParent(), lineComponent.getBounds(), viewport().getView());
        }));
    }

    /** The bounds of an element's hit area, in the coordinates of the viewport's view. */
    Rectangle elementBoundsInView(int lineIndex, int elementIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);

            return SwingUtilities.convertRectangle(
                lineComponent, layoutRectInLine(lineComponent, elementHitRectSs(lineComponent, elementIndex)), viewport().getView());
        }));
    }

    /** Call it on the event thread. */
    private static Rectangle2D elementHitRectSs(LineComponent lineComponent, int elementIndex) {
        var layoutResult = Objects.requireNonNull(lineComponent.getLayoutResult());

        return layoutResult.elementHitRectSs(lineComponent.getLine().getElement(elementIndex));
    }
}
