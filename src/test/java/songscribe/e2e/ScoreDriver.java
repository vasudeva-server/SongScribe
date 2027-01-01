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

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.jspecify.annotations.Nullable;

import songscribe.Fixtures;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.PageMargins;
import songscribe.dom.RefusedSongException;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.dom.Tempo;
import songscribe.dom.ViewPx;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.layout.CautionaryKeySignature;
import songscribe.layout.LayoutResult;
import songscribe.layout.ScorePages.Content;
import songscribe.layout.ScorePages.Placement;
import songscribe.layout.TextBlockKind;
import songscribe.ui.Mode;
import songscribe.ui.ZoomStop;
import songscribe.ui.action.ElementTypeAction;
import songscribe.ui.action.ModeAction;
import songscribe.ui.action.SelectableUIAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.SongDocument;
import songscribe.ui.component.score.LineComponent;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.component.score.PreviewElementManager.PreviewHover;
import songscribe.ui.component.score.PreviewElementOverlay;
import songscribe.ui.component.score.TitleComponent;
import songscribe.ui.component.score.TitleKind;
import songscribe.ui.edit.EntryChoices;
import songscribe.ui.selection.Selection;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.NullGuards.assertNonNull;

/**
 * Drives the score: the song it shows, its mode, the entry and the selection of elements, and the
 * positions of its lines and elements on the screen.
 * <p>
 * Call a method that answers a live window component or song object on the event thread, as
 * {@link AppDriver} states. {@link #lineComponents}, {@link #lineComponentOf} and
 * {@link #titleComponent} can be called on any thread, but read the state of the component that
 * they answer on the event thread. Every other method moves to that thread itself, except
 * {@link #barlineAction} and {@link #repeatAction}.
 */
final class ScoreDriver {

    /** How far the area of a footer row reaches past its ink, so that its corner is background. */
    private static final int FOOTER_BACKGROUND_VIEW_PX = 2;

    static final int FIRST_LINE = 0;

    static final int SECOND_LINE = 1;

    static final int THIRD_LINE = 2;

    static final int FOURTH_LINE = 3;

    static final StaffPosition MIDDLE_STAFF_LINE = new StaffPosition(0);

    /** Where a click lands on an empty line, measured from the line's left edge. */
    private static final ViewPx EMPTY_LINE_X = new ViewPx(80);

    /** How far past the last element of a line a click lands, to insert after it. */
    private static final ViewPx PAST_LAST_ELEMENT_OFFSET = new ViewPx(30);

    /**
     * Where a click lands to insert before an element, as an offset from its layout position. It is
     * negative because the click lands to the left.
     */
    private static final ViewPx BEFORE_ELEMENT_OFFSET = new ViewPx(-10);

    /**
     * How far right of an element's right edge a click lands, to insert after it. It is near enough
     * that a narrow preview, centered in the gap to the next element, does not cover the pointer.
     */
    private static final ViewPx AFTER_ELEMENT_OFFSET = new ViewPx(4);

    /** How far past the clef's left edge a click on a staff header lands. */
    private static final double INTO_CLEF_SS = 1.0;

    private static final int VIEW_WIDTHS_PER_NOTE_OFFSET = 4;

    private static final int HOST_TIMEOUT_MS = 5_000;

    private final AppDriver app;

    ScoreDriver(AppDriver app) {
        this.app = app;
    }

    AppDriver app() {
        return app;
    }

    static ScoreView scoreView() {
        return AppDriver.mainFrame().getScoreView();
    }

    static PreviewElementManager previewManager() {
        return scoreView().getPreviewManager();
    }

    Song song() {
        return scoreView().getSong();
    }

    /**
     * Starts a test on a new, empty song. No dialog or alert shows when this is called. Afterwards
     * the main window has its start size and place, as {@link AppDriver#restoreWindow} leaves it,
     * the score is in edit mode with the quarter note selected, nothing is selected, and there is
     * no undo step.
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

    private static SongDocument newDocument(@Nullable File file) throws RefusedSongException {
        return new SongDocument(SongFactory.loadSong(), file, AppDriver.MESSAGE_CENTER);
    }

    /**
     * Starts a test on the song of a fixture, in the start state of {@link #newSong}. When the load
     * changes the song, the document is modified and no Undo makes it unmodified.
     */
    void loadFixture(SongFixture fixture) {
        start(() -> fixtureDocument(fixture, null));
    }

    /**
     * Starts a test as {@link #loadFixture(SongFixture)}, on a document whose file is {@code file}.
     * Nothing is written. Forget the file with {@link AppDriver#forgetCurrentFile} after the test.
     */
    void loadFixture(SongFixture fixture, File file) {
        start(() -> fixtureDocument(fixture, file));
    }

    private static SongDocument fixtureDocument(SongFixture fixture, @Nullable File file) throws Exception {
        var loaded = Fixtures.load(fixture.fileName());

        return new SongDocument(loaded, file, AppDriver.MESSAGE_CENTER);
    }

    private void start(Callable<SongDocument> source) {
        app.restoreWindow();
        GuiActionRunner.execute(() -> scoreView().setDocument(source.call()));
        app.pause();
    }

    /** The center of the block above the score that shows the text of {@code kind}. */
    Point titleScreenPoint(TitleKind kind) {
        return AppDriver.readOnEventThread(() -> {
            var block = titleComponent(kind);
            var location = block.getLocationOnScreen();

            return new Point(location.x + block.getWidth() / 2, location.y + block.getHeight() / 2);
        });
    }

    /** The block above the score that shows the text of {@code kind}. */
    static TitleComponent titleComponent(TitleKind kind) {
        return (TitleComponent) textBlock(ComponentNames.title(kind));
    }

    /** The block below the staves that shows the lyrics. Its size is zero when the song has none there. */
    static Component lyricBlocks() {
        return textBlock(ComponentNames.textBlock(TextBlockKind.UNDER_LYRICS));
    }

    /** @return the place of a page of the screen, in the score view */
    static Rectangle pageBounds(int pageIndex) {
        return AppDriver.readOnEventThread(() -> scoreView().getMainPanel().shownPageStack().pageBounds(pageIndex));
    }

    /** @return the place of each line of the song on the pages, in the order of the lines */
    static List<Placement<Content.StaffLine>> linePlacements() {
        return AppDriver.readOnEventThread(() -> scoreView().pages().lines());
    }

    static int firstLineOn(int pageIndex) {
        var placements = linePlacements();

        for (var i = 0; i < placements.size(); i++) {
            if (placements.get(i).pageIndex() == pageIndex) {
                return i;
            }
        }

        throw new AssertionError("no line is on page " + pageIndex);
    }

    /**
     * @return the strip of a page, in the score view, between the least bottom margin and the printable
     *     margin. It holds the footer row, with background around it.
     */
    static Rectangle footerRow(int pageIndex) {
        return AppDriver.readOnEventThread(() -> {
            var view = scoreView();
            var viewScale = view.getViewScale();
            var page = view.getMainPanel().shownPageStack().pageBounds(pageIndex);
            var margin = viewScale.toViewPx(PageMargins.PRINTABLE_MARGIN).positionPx();
            var leastBottom = viewScale.toViewPx(PageMargins.LEAST_BOTTOM_MARGIN).positionPx();

            return new Rectangle(
                page.x + margin - FOOTER_BACKGROUND_VIEW_PX,
                page.y + page.height - leastBottom,
                page.width - 2 * margin + 2 * FOOTER_BACKGROUND_VIEW_PX,
                leastBottom - margin + FOOTER_BACKGROUND_VIEW_PX);
        });
    }

    /**
     * @return the bounds, in the score view, of what is drawn in {@code area} of the footer row;
     *     empty when nothing is
     */
    static Rectangle footerInk(Rectangle area) {
        return PixelCapture.inkBounds(PixelCapture.capture(scoreView()), area);
    }

    private static Component textBlock(String name) {
        return AppDriver.readOnEventThread(() -> {
            var blocks = Arrays.stream(scoreView().getMainPanel().getComponents())
                .filter(component -> name.equals(component.getName()))
                .toList();
            assertThat(blocks).as("the blocks named " + name).hasSize(1);

            return blocks.getFirst();
        });
    }

    /** Every staff line that the score view draws, from the top. */
    static List<LineComponent> lineComponents() {
        return AppDriver.readOnEventThread(() -> {
            var lineComponents = new ArrayList<LineComponent>();
            collectLineComponents(scoreView(), lineComponents);

            return lineComponents;
        });
    }

    private static void collectLineComponents(Container container, List<LineComponent> lineComponents) {
        for (var component : container.getComponents()) {
            if (component instanceof LineComponent lineComponent) {
                lineComponents.add(lineComponent);
            } else if (component instanceof Container child) {
                collectLineComponents(child, lineComponents);
            }
        }
    }

    LineComponent lineComponentOf(int lineIndex) {
        return AppDriver.readOnEventThread(() -> {
            var line = song().getLine(lineIndex);
            var matching = lineComponents().stream()
                .filter(lineComponent -> lineComponent.getLine() == line)
                .toList();
            assertThat(matching).as("the components of line %d", lineIndex).hasSize(1);

            return matching.getFirst();
        });
    }

    LayoutResult layoutResultOf(int lineIndex) {
        return AppDriver.readOnEventThread(() -> lineComponentOf(lineIndex).requireLayoutResult());
    }

    void enterEditMode() {
        if (currentModeAction() != AppDriver.actions().modeActions.of(Mode.EDIT)) {
            clickModeCycleButton();
        }
    }

    void enterSelectMode() {
        if (currentModeAction() != AppDriver.actions().modeActions.of(Mode.SELECT)) {
            clickModeCycleButton();
        }
    }

    private static ModeAction currentModeAction() {
        return AppDriver.readOnEventThread(AppDriver.actions().cycleModeAction::getCurrentAction);
    }

    private void clickModeCycleButton() {
        app.click(modeCycleButton());
    }

    boolean isModeCycleButtonEnabled() {
        return AppDriver.readOnEventThread(modeCycleButton()::isEnabled);
    }

    String modeCycleButtonToolTip() {
        return AppDriver.readOnEventThread(modeCycleButton()::getToolTipText);
    }

    private AbstractButton modeCycleButton() {
        return app.requireButtonOf(AppDriver.actions().cycleModeAction);
    }

    void enterRestMode() {
        var restAction = AppDriver.actions().restAction;

        if (!isSelected(restAction)) {
            app.clickToolbarButton(restAction);
        }
    }

    void leaveRestMode() {
        var restAction = AppDriver.actions().restAction;

        if (isSelected(restAction)) {
            app.clickToolbarButton(restAction);
        }
    }

    void selectNote(ElementLocation location) {
        enterSelectMode();
        app.clickAt(elementScreenPoint(location));
    }

    void selectRange(ElementLocation first, ElementLocation last) {
        selectNote(first);
        app.shiftClickAt(elementScreenPoint(last));
    }

    void selectLine(int lineIndex) {
        enterSelectMode();
        app.clickAt(staffHeaderPoint(lineIndex));
    }

    /** Leaves nothing selected. */
    void copyWithShortcut(ElementLocation location) {
        selectNote(location);
        app.pressShortcut(AppDriver.actions().copyAction);
        deselectAll();
    }

    /** The paste is left waiting for its place. */
    void startPaste() {
        app.clickMenuItem(AppDriver.actions().pasteAction);
        assertThat(isPlacementPending()).as("the paste starts paste mode").isTrue();
    }

    void cancelPendingPlacement() {
        if (isPlacementPending()) {
            app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
        }
    }

    /** @param stop one that has a keyboard shortcut */
    void zoomTo(ZoomStop stop) {
        app.pressShortcut(AppDriver.actions().zoomStopAction(stop));
    }

    int lineCount() {
        return AppDriver.readOnEventThread(() -> song().lineCount());
    }

    /** The types on the line, without the final barline that the song maintains. */
    List<ElementType> elementTypes(int lineIndex) {
        return elementsOf(lineIndex).stream()
            .limit(elementCount(lineIndex))
            .map(StaffElement::getType)
            .toList();
    }

    /** Null when no element is selected. */
    @Nullable ElementRangeInLine selection() {
        return GuiActionRunner.execute(() -> scoreView().getSelectionCoordinator().getSelectedElementRange());
    }

    /**
     * Null when nothing is selected. {@link #selection} is null also for a selected line that holds
     * no element, and this is not.
     */
    @Nullable Selection wholeSelection() {
        return GuiActionRunner.execute(() -> scoreView().getSelectionCoordinator().selection());
    }

    void deselectAll() {
        GuiActionRunner.execute(() -> AppDriver.actions().deselectAction.actionPerformed(
            new ActionEvent(AppDriver.actions().deselectAction, ActionEvent.ACTION_PERFORMED, "")));
    }

    /**
     * Nothing is selected on the score when this is called, because a duration chosen then goes to
     * the selected elements. The toolbar button of {@code action} is enabled.
     */
    void selectDuration(ElementTypeAction action) {
        selectWith(app::clickToolbarButton, action);
    }

    /**
     * Nothing is selected on the score when this is called, because a barline chosen then goes to
     * the selected elements. The toolbar button of the barlines is enabled.
     */
    void selectBarline(ElementType type) {
        selectWith(app::clickBarlineButton, barlineAction(type));
    }

    /**
     * Nothing is selected on the score when this is called, because a repeat chosen then goes to
     * the selected elements. The toolbar button of the repeat is enabled.
     */
    void selectRepeat(ElementType type) {
        selectWith(app::clickToolbarButton, repeatAction(type));
    }

    private static void selectWith(Consumer<UIAction> click, ElementTypeAction action) {
        // A click on the button of a selected action can turn the action off.
        if (!isSelected(action)) {
            assertThat(AppDriver.readOnEventThread(action::isEnabled))
                .as(action.getValue(Action.NAME) + " is enabled before the click")
                .isTrue();
            click.accept(action);
        }

        assertThat(isSelected(action)).as(action.getValue(Action.NAME) + " is selected").isTrue();
    }

    private static boolean isSelected(SelectableUIAction action) {
        return AppDriver.readOnEventThread(action::isSelected);
    }

    static ElementTypeAction barlineAction(ElementType type) {
        return AppDriver.chosenIn(AppDriver.actions().drawableBarlineActions, EntryChoices.DEFAULT.withType(type));
    }

    static ElementTypeAction repeatAction(ElementType type) {
        return AppDriver.chosenIn(AppDriver.actions().repeatActions, EntryChoices.DEFAULT.withType(type));
    }

    void buildNotes(ElementTypeAction durationAction, StaffPosition... staffPositions) {
        buildNotes(FIRST_LINE, durationAction, staffPositions);
    }

    void buildNotes(int lineIndex, ElementTypeAction durationAction, StaffPosition... staffPositions) {
        selectDuration(durationAction);

        for (var staffPosition : staffPositions) {
            app.clickAt(insertionPoint(lineIndex, staffPosition));
        }
    }

    /**
     * The screen point lies on a line.
     */
    void insertQuarterRestAt(Point screenPoint) {
        enterEditMode();
        selectDuration(AppDriver.quarterNoteAction());
        enterRestMode();
        app.clickAt(screenPoint);
        leaveRestMode();
    }

    /** The count excludes the final barline that the song maintains. */
    int elementCount(int lineIndex) {
        return AppDriver.readOnEventThread(() -> song().getLine(lineIndex).effectiveElementCount());
    }

    List<StaffElement> elementsOf(int lineIndex) {
        return AppDriver.readOnEventThread(() -> List.copyOf(song().getLine(lineIndex).getElements()));
    }

    /** @param location the place of a note */
    StaffPosition staffPositionOf(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> ((NoteElement) song().elementAt(location)).getStaffPosition());
    }

    boolean isTiedToNext(ElementLocation location) {
        return AppDriver.readOnEventThread(
            () -> song().elementAt(location) instanceof NoteElement note && note.isTiedToNext());
    }

    /** @param last on the line of {@code first} */
    boolean isOneBeamOver(ElementLocation first, ElementLocation last) {
        return AppDriver.readOnEventThread(() -> {
            var spans = song().getLine(first.lineIndex()).spanRegistry();
            var beam = spans.findBeamAt(first.elementIndex());

            return beam != null && beam == spans.findBeamAt(last.elementIndex());
        });
    }

    Tempo songTempo() {
        return AppDriver.readOnEventThread(() -> song().getTempo());
    }

    /** View pixels are the regime a robot click lands in. */
    private ViewPx toViewPx(double distanceSs) {
        return scoreView().getViewScale().toViewPx(new Ss(distanceSs));
    }

    private int positionViewPx(double distanceSs) {
        return toViewPx(distanceSs).positionPx();
    }

    /**
     * It reads a live line component, so call it on the event thread.
     *
     * @param x measured from the line's left edge
     */
    private Point screenPointOnLine(LineComponent lineComponent, ViewPx x, StaffPosition staffPosition) {
        var yViewPx = positionViewPx(lineComponent.getMiddleLine().toComponentYSs(staffPosition));
        var locationOnScreen = lineComponent.getLocationOnScreen();

        return new Point(locationOnScreen.x + x.positionPx(), locationOnScreen.y + yViewPx);
    }

    /**
     * @param staffPositionDelta a count of staff positions, as {@link StaffPosition#value()} counts
     * @return {@code from} moved up or down by that many staff positions
     */
    Point pointStaffPositionsAway(Point from, int staffPositionDelta) {
        var deltaYViewPx = AppDriver.readOnEventThread(
            () -> positionViewPx(staffPositionDelta * Staff.HALF_SPACE_SS));

        return new Point(from.x, from.y + deltaYViewPx);
    }

    StaffPosition staffPositionAt(int lineIndex, Point screenPoint) {
        var staffPosition = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);
            var yViewPx = screenPoint.y - lineComponent.getLocationOnScreen().y;
            var distanceSs = scoreView().getViewScale().toSs(new ViewPx(yViewPx)).value();

            return StaffPosition.atSs(lineComponent.getMiddleLine().toLayoutYSs(distanceSs));
        });
        assertThat(staffPosition).as("the point is within the pitch range of line %d", lineIndex).isNotNull();

        return staffPosition;
    }

    /**
     * The position is measured from the line's left edge. It reads a live line component, so call
     * it on the event thread.
     */
    private ViewPx offsetFromElement(LineComponent lineComponent, int elementIndex, ViewPx offset) {
        var element = lineComponent.getLine().getElement(elementIndex);
        var elementXSs = lineComponent.requireLayoutResult().getElementXSs(element);

        return new ViewPx(toViewPx(elementXSs).value() + offset.value());
    }

    /** The box around the hit region of the element, in the pixels of its line component. */
    Rectangle elementBoundsInLine(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> {
            var lineComponent = lineComponentOf(location.lineIndex());

            return layoutRectInLine(lineComponent, elementHitRectSs(lineComponent, location.elementIndex()));
        });
    }

    Point elementScreenPoint(ElementLocation location) {
        var result = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(location.lineIndex());

            return layoutCenterOnScreen(lineComponent, elementHitRectSs(lineComponent, location.elementIndex()));
        });
        assertThat(result).isNotNull();

        return result;
    }

    /**
     * It reads a live line component, so call it on the event thread.
     *
     * @param rectSs a rectangle in the layout's line-local, midline-relative staff spaces, as
     *     {@link LayoutResult#elementHitRectSs} answers one
     */
    Rectangle layoutRectInLine(LineComponent lineComponent, Rectangle2D rectSs) {
        // The layout's Y origin is the staff midline; the component's is its top edge.
        var leftViewPx = positionViewPx(rectSs.getMinX());
        var topViewPx = positionViewPx(lineComponent.getMiddleLine().toComponentYSs(rectSs.getMinY()));
        var rightViewPx = positionViewPx(rectSs.getMaxX());
        var bottomViewPx = positionViewPx(lineComponent.getMiddleLine().toComponentYSs(rectSs.getMaxY()));

        return new Rectangle(leftViewPx, topViewPx, rightViewPx - leftViewPx, bottomViewPx - topViewPx);
    }

    /**
     * It reads a live line component, so call it on the event thread.
     *
     * @param rectSs as {@link #layoutRectInLine} takes it
     */
    Point layoutCenterOnScreen(LineComponent lineComponent, Rectangle2D rectSs) {
        var rect = layoutRectInLine(lineComponent, rectSs);
        var locationOnScreen = lineComponent.getLocationOnScreen();

        return new Point(locationOnScreen.x + (int) rect.getCenterX(), locationOnScreen.y + (int) rect.getCenterY());
    }

    /**
     * The point lies past the last element, or at a fixed offset when the line is empty.
     */
    Point insertionPoint(int lineIndex, StaffPosition staffPosition) {
        var result = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);
            var elementCount = lineComponent.getLine().effectiveElementCount();
            var x = elementCount == 0
                ? EMPTY_LINE_X
                : offsetFromElement(lineComponent, elementCount - 1, PAST_LAST_ELEMENT_OFFSET);

            return screenPointOnLine(lineComponent, x, staffPosition);
        });
        assertThat(result).isNotNull();

        return result;
    }

    /**
     * The point lies inside the line's clef on its middle staff line, where a click in select mode
     * selects the whole line.
     */
    Point staffHeaderPoint(int lineIndex) {
        var result = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);
            var x = toViewPx(lineComponent.requireLayoutResult().staffHeader().clefXSs() + INTO_CLEF_SS);

            return screenPointOnLine(lineComponent, x, MIDDLE_STAFF_LINE);
        });
        assertThat(result).isNotNull();

        return result;
    }

    /**
     * The point lies on the barline that the cautionary key signature at the end of the line draws,
     * which the line must not hold itself.
     */
    Point cautionaryBarlinePoint(int lineIndex) {
        var result = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(lineIndex);
            var cautionaryPlacement = (CautionaryKeySignature.Placement.WithBarLine) assertNonNull(
                lineComponent.requireLayoutResult().cautionaryPlacement());

            return screenPointOnLine(lineComponent, toViewPx(cautionaryPlacement.barLineXSs()), MIDDLE_STAFF_LINE);
        });
        assertThat(result).isNotNull();

        return result;
    }

    /**
     * The point lies a few pixels left of the element's layout position.
     */
    Point insertionPointBefore(ElementLocation location, StaffPosition staffPosition) {
        var result = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(location.lineIndex());
            var x = offsetFromElement(lineComponent, location.elementIndex(), BEFORE_ELEMENT_OFFSET);

            return screenPointOnLine(lineComponent, x, staffPosition);
        });
        assertThat(result).isNotNull();

        return result;
    }

    /**
     * The point lies a few pixels right of the element's right edge.
     */
    Point insertionPointAfter(ElementLocation location, StaffPosition staffPosition) {
        var result = GuiActionRunner.execute(() -> {
            var lineComponent = lineComponentOf(location.lineIndex());
            var element = lineComponent.getLine().getElement(location.elementIndex());
            var column = assertNonNull(lineComponent.requireLayoutResult().getElementColumn(element));
            var x = new ViewPx(toViewPx(column.getRightEdgeXSs()).value() + AFTER_ELEMENT_OFFSET.value());

            return screenPointOnLine(lineComponent, x, staffPosition);
        });
        assertThat(result).isNotNull();

        return result;
    }

    /** Null when the preview has no place. A placed preview can draw no ghost. */
    @Nullable PreviewHover previewHover() {
        return GuiActionRunner.execute(() -> previewManager().hover());
    }

    /** Whether the faint note of the preview is drawn. */
    boolean isGhostShowing() {
        return AppDriver.readOnEventThread(() -> Arrays.stream(scoreView().getComponents())
            .anyMatch(component -> component instanceof PreviewElementOverlay && component.isShowing()));
    }

    /** Whether a placement, such as a paste, waits for a click on its insertion point. */
    boolean isPlacementPending() {
        return AppDriver.readOnEventThread(
            () -> scoreView()
                .editMode()
                .getInsertionPointMode()
                .isInProgress());
    }

    /**
     * True from the press that places a grace note, so also while the button is still down. Use
     * {@link #awaitHostCanBePlaced} before a step that needs the grace note to wait for its host.
     */
    boolean isGraceEntryInProgress() {
        return AppDriver.readOnEventThread(
            () -> scoreView().editMode().getGraceEntry().isInProgress());
    }

    /**
     * Returns once a grace note waits for its host, and fails if none does in time. Until the
     * application gets the release of the button that placed the grace note, no host can be placed
     * and no host preview shows.
     */
    void awaitHostCanBePlaced() {
        Pause.pause(new Condition("the grace note waits for its host") {
            @Override
            public boolean test() {
                return AppDriver.readOnEventThread(ScoreDriver.this::canPlaceHost);
            }
        }, Timeout.timeout(HOST_TIMEOUT_MS));
    }

    /** It reads live line components, so call it on the event thread. */
    private boolean canPlaceHost() {
        var graceEntry = scoreView().editMode().getGraceEntry();

        return lineComponents().stream()
            .anyMatch(lineComponent -> graceEntry.hostPreviewOn(lineComponent) != null);
    }

    String describePreview() {
        return AppDriver.readOnEventThread(() -> "a host can be placed: %s, preview visible: %s, hover: %s".formatted(
            canPlaceHost(), isGhostShowing(), previewManager().hover()));
    }

    Point midpoint(ElementLocation first, ElementLocation second) {
        var firstPoint = elementScreenPoint(first);
        var secondPoint = elementScreenPoint(second);

        return new Point((firstPoint.x + secondPoint.x) / 2, (firstPoint.y + secondPoint.y) / 2);
    }

    JViewport viewport() {
        return scoreView().getScrollPane().getViewport();
    }

    Rectangle viewRect() {
        return AppDriver.readOnEventThread(() -> viewport().getViewRect());
    }

    void scrollViewTo(Point position) {
        GuiActionRunner.execute(() -> viewport().setViewPosition(position));
        app.pause();
    }

    /** Vertically, the element goes to the center of the view. */
    void scrollToAQuarterOfTheViewWidth(ElementLocation location) {
        var bounds = elementBoundsInView(location);
        var view = viewRect();
        scrollViewTo(new Point(
            Math.max(0, (int) bounds.getCenterX() - view.width / VIEW_WIDTHS_PER_NOTE_OFFSET),
            Math.max(0, (int) bounds.getCenterY() - view.height / 2)));
    }

    /** The bounds are in the coordinates of the viewport's view. */
    Rectangle lineBoundsInView(int lineIndex) {
        return AppDriver.readOnEventThread(() -> {
            var lineComponent = lineComponentOf(lineIndex);

            return SwingUtilities.convertRectangle(lineComponent.getParent(), lineComponent.getBounds(), viewport().getView());
        });
    }

    /** The bounds are in the coordinates of the viewport's view. */
    Rectangle elementBoundsInView(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> {
            var lineComponent = lineComponentOf(location.lineIndex());
            var hitRectSs = elementHitRectSs(lineComponent, location.elementIndex());

            return SwingUtilities.convertRectangle(
                lineComponent, layoutRectInLine(lineComponent, hitRectSs), viewport().getView());
        });
    }

    /** It reads a live line component, so call it on the event thread. */
    private static Rectangle2D elementHitRectSs(LineComponent lineComponent, int elementIndex) {
        return lineComponent.requireLayoutResult()
            .elementHitRectSs(lineComponent.getLine().getElement(elementIndex));
    }
}
