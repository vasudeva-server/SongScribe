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

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.Optional;
import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import songscribe.dom.ElementType;
import songscribe.dom.TupletGrade;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.Appearance;
import songscribe.ui.component.BarlinePopupButton;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.component.StaffAnnotationPopupButton;
import songscribe.ui.component.Toolbar;
import songscribe.ui.component.TupletPopupButton;
import songscribe.ui.dialog.AnnotationDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The buttons that show a menu: clicks open and close the menu in turn, a click opens it again after
 * Escape, a menu that is closed during a theme change takes the colors of the new theme, the menu of
 * the zoom button and that of the staff annotation button start at the left edge of the visible face
 * of the button, and the barline button is selected while its menu is open and stays selected over a
 * chosen barline after it closes. A choice from the tuplet menu or the staff annotation menu runs
 * its command.
 */
class MenuButtonTest extends E2ETest {

    private static final int MENU_TIMEOUT_MS = 5_000;

    /** A menu that a click wrongly opens again is on the screen before this ends. */
    private static final int REOPENING_MS = 500;

    private final AppearanceDriver appearance = new AppearanceDriver(app);
    private final DialogDriver dialogs = new DialogDriver(app);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));
    private final UndoDriver undo = new UndoDriver(app);

    @BeforeEach
    void loadASong() {
        score.loadFixture(SongFixture.THREE_NOTES);
    }

    @AfterEach
    void restoreTheWindow() {
        app.restoreWindow();
    }

    @Test
    void testClicksOnTheBarlineButtonOpenAndCloseItsMenuInTurn() {
        var button = barlineButton();

        openMenuOf(button);
        assertSelected(button, "the button is selected while its menu is open");

        closeMenuOf(button);
        assertNotSelected(button, "the button is not selected after a click closes its menu");

        openAndCloseMenuOf(button);
    }

    @Test
    void testClicksOnTheZoomButtonOpenAndCloseItsMenuInTurn() {
        makeRoomBelowTheMainWindow();

        assertClicksOpenAndCloseTheMenuInTurn(zoomButton());
    }

    @Test
    void testClicksOnTheAnnotationPresetsButtonOpenAndCloseItsMenuInTurn() {
        var dialog = attachments.openDialog(
            AttachmentDialogDriver.ANNOTATION, SongFixture.THREE_NOTES.at(Place.BARE_NOTE));

        assertClicksOpenAndCloseTheMenuInTurn(dialog.button(AnnotationDialog.PRESETS_BUTTON).target());

        dialogs.pressCancel(dialog);
    }

    @Test
    void testAClickOpensTheMenuAgainAfterEscapeClosesItWithTheMouseOnTheButton() {
        var button = barlineButton();
        openMenuOf(button);

        app.robot().pressAndReleaseKey(KeyEvent.VK_ESCAPE);
        assertNoMenuOf(button, "Escape closes the menu");
        assertNotSelected(button, "the button is not selected after Escape closes its menu");

        openMenuOf(button);
        closeMenuOf(button);
    }

    @Test
    void testAClosedMenuTakesTheColorsOfANewTheme() {
        makeRoomBelowTheMainWindow();

        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.LIGHT);
            var zoomMenu = openAndCloseMenuOf(zoomButton());
            var barlineMenu = openAndCloseMenuOf(barlineButton());

            appearance.switchTo(Appearance.DARK);

            assertThat(AppDriver.readOnEventThread(zoomMenu::getBackground))
                .as("the background of the zoom menu")
                .isEqualTo(AppDriver.readOnEventThread(() -> new JPopupMenu().getBackground()));
            assertThat(AppDriver.readOnEventThread(barlineMenu::getBackground))
                .as("the background of the barline menu")
                .isEqualTo(AppDriver.readOnEventThread(() -> new Toolbar().getBackground()));
        });
    }

    @Test
    void testTheBarlineButtonStaysSelectedOverAChosenBarlineWhileItsMenuOpensAndCloses() {
        score.selectBarline(ElementType.DOUBLE_BARLINE);
        var button = barlineButton();
        assertSelected(button, "a chosen barline selects the button");

        openMenuOf(button);
        assertSelected(button, "the button is selected while its menu is open");

        click(button);
        assertNoMenuOf(button, "a click on the button closes its open menu");
        assertSelected(button, "the button stays selected after its menu closes");
    }

    @Test
    void testAMenuStartsAtTheLeftEdgeOfTheVisibleFaceOfItsButton() {
        // The staff annotation button is enabled only while an element is selected.
        score.selectNote(SongFixture.THREE_NOTES.at(Place.BARE_NOTE));
        makeRoomBelowTheMainWindow();

        assertMenuStartsAtTheFaceOf(zoomButton(), "zoom");
        assertMenuStartsAtTheFaceOf(staffAnnotationButton(), "staff annotation");
    }

    @Test
    void testATripletChosenFromTheTupletMenuIsCheckedInItAndUndoTakesItOff() {
        makeRoomBelowTheMainWindow();
        score.selectRange(
            SongFixture.THREE_NOTES.at(Place.FIRST_NOTE), SongFixture.THREE_NOTES.at(Place.THIRD_NOTE));
        var button = app.robot().finder().findByType(TupletPopupButton.class);
        var triplet = AppDriver.actions().tupletAction(TupletGrade.TRIPLET);

        choose(openMenuOf(button), triplet);

        var item = itemOf(openMenuOf(button), triplet);
        assertThat(AppDriver.readOnEventThread(item::isSelected)).as("the triplet is checked").isTrue();
        closeMenuOf(button);

        undo.undo();
        assertThat(undo.canUndo()).as("the triplet was one undo step").isFalse();
        assertThat(AppDriver.readOnEventThread(triplet::isSelected)).as("undo takes the triplet off").isFalse();
    }

    @Test
    void testAnItemOfTheStaffAnnotationMenuOpensItsDialog() {
        makeRoomBelowTheMainWindow();
        // The staff annotation button is enabled only while an element is selected.
        score.selectNote(SongFixture.THREE_NOTES.at(Place.BARE_NOTE));

        choose(openMenuOf(staffAnnotationButton()), AppDriver.annotationAction());

        dialogs.pressCancel(dialogs.awaitDialog(AnnotationDialog.class));
    }

    private void choose(JPopupMenu menu, Action action) {
        app.robot().click(itemOf(menu, action));
        app.pause();
    }

    private static JMenuItem itemOf(JPopupMenu menu, Action action) {
        return AppDriver.readOnEventThread(() -> Arrays.stream(menu.getComponents())
            .filter(component -> component instanceof JMenuItem item && item.getAction() == action)
            .map(JMenuItem.class::cast)
            .findFirst()
            .orElseThrow());
    }

    private void assertMenuStartsAtTheFaceOf(AbstractButton button, String buttonName) {
        var faceLeft = faceLeftOf(button);
        assertThat(faceLeft)
            .as("the face of the %s button starts inside the edge of the button", buttonName)
            .isGreaterThan(0);
        assertThat(menuLeftFrom(button)).as("the left edge of the %s menu", buttonName).isEqualTo(faceLeft);
    }

    /** The left edge of the painted face of {@code button}, measured from that of the button. */
    private int faceLeftOf(AbstractButton button) {
        // A toolbar button paints its face only while the mouse is over it or it is selected.
        app.robot().moveMouse(button);
        app.robot().waitForIdle();
        var image = PixelCapture.capture(button);
        var middleRow = new Rectangle(0, image.getHeight() / 2, image.getWidth(), 1);

        return PixelCapture.inkBounds(image, middleRow).x;
    }

    /** The left edge of the open menu of {@code button}, measured from that of the button. */
    private int menuLeftFrom(AbstractButton button) {
        var menu = openMenuOf(button);
        var left = AppDriver.readOnEventThread(
            () -> menu.getLocationOnScreen().x - button.getLocationOnScreen().x);
        closeMenuOf(button);

        return left;
    }

    private void assertSelected(AbstractButton button, String promise) {
        assertThat(AppDriver.readOnEventThread(button::isSelected)).as(promise).isTrue();
    }

    private void assertNotSelected(AbstractButton button, String promise) {
        assertThat(AppDriver.readOnEventThread(button::isSelected)).as(promise).isFalse();
    }

    private void assertClicksOpenAndCloseTheMenuInTurn(AbstractButton button) {
        openAndCloseMenuOf(button);
        openAndCloseMenuOf(button);
    }

    private JPopupMenu openAndCloseMenuOf(AbstractButton button) {
        var menu = openMenuOf(button);
        closeMenuOf(button);

        return menu;
    }

    private JPopupMenu openMenuOf(AbstractButton button) {
        click(button);
        Pause.pause(new Condition("a click on the button opens its menu") {
            @Override
            public boolean test() {
                return showingMenuOf(button).isPresent();
            }
        }, Timeout.timeout(MENU_TIMEOUT_MS));
        app.pause();

        return showingMenuOf(button).orElseThrow();
    }

    private void closeMenuOf(AbstractButton button) {
        click(button);
        assertNoMenuOf(button, "a click on the button closes its open menu");
    }

    private void assertNoMenuOf(AbstractButton button, String promise) {
        Pause.pause(REOPENING_MS);
        app.robot().waitForIdle();
        assertThat(showingMenuOf(button)).as(promise).isEmpty();
    }

    private void click(AbstractButton button) {
        var isInMainWindow = AppDriver.readOnEventThread(
            () -> SwingUtilities.getWindowAncestor(button) == AppDriver.mainFrame());

        if (isInMainWindow) {
            app.click(button);
            return;
        }

        // AppDriver.click waits for the main window to be active, which it is not while a dialog is open.
        app.robot().click(button);
        app.pause();
    }

    private Optional<JPopupMenu> showingMenuOf(AbstractButton button) {
        return app.showingComponentsOf(JPopupMenu.class).stream()
            .filter(menu -> menu.getInvoker() == button)
            .findFirst();
    }

    /**
     * The main window starts as high as the screen, and Swing moves a menu that does not fit below
     * its button up, over the button, where it takes the next click.
     */
    private void makeRoomBelowTheMainWindow() {
        GuiActionRunner.execute(() -> {
            var frame = AppDriver.mainFrame();
            frame.setSize(frame.getWidth(), frame.getMinimumSize().height);
            frame.validate();
        });
        app.robot().waitForIdle();
        app.pause();
    }

    private BarlinePopupButton barlineButton() {
        return app.robot().finder().findByType(BarlinePopupButton.class);
    }

    private StaffAnnotationPopupButton staffAnnotationButton() {
        return app.robot().finder().findByType(StaffAnnotationPopupButton.class);
    }

    private JButton zoomButton() {
        return app.robot().finder().findByName(ComponentNames.ZOOM_PERCENT_BUTTON, JButton.class);
    }
}
