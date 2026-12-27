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

import java.awt.event.KeyEvent;
import java.util.Optional;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.Appearance;
import songscribe.ui.ToolTip;
import songscribe.ui.component.BarlinePopupButton;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.TupletPopupButton;
import songscribe.ui.component.toolbar.Toolbar;
import songscribe.ui.dialog.AnnotationDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The buttons that show a menu: clicks open and close the menu in turn, a click opens it again after
 * Escape, and a menu that is closed during a theme change takes the colors of the new theme.
 */
class MenuButtonTest extends E2ETest {

    private static final int MENU_TIMEOUT_MS = 5_000;

    /** A menu that a click wrongly opens again is on the screen before this ends. */
    private static final int REOPENING_MS = 500;

    private final AppearanceDriver appearance = new AppearanceDriver(app);
    private final DialogDriver dialogs = new DialogDriver(app);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));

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
        assertClicksOpenAndCloseTheMenuInTurn(barlineButton());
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
        assertMenuStaysClosed(button, "Escape closes the menu");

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
    void testAMenuButtonKeepsItsOwnToolTipWhenItShowsAnotherItem() {
        var barlines = ToolTip.of(new ToolTip.Section(
            Strings.get(Strings.TOOLTIP_BARLINES_TITLE), Strings.get(Strings.TOOLTIP_BARLINES))).html();
        var tuplets = ToolTip.of(new ToolTip.Section(
            Strings.get(Strings.TOOLTIP_TUPLET_TITLE), Strings.get(Strings.TOOLTIP_TUPLET))).html();
        var tupletButton = app.robot().finder().findByType(TupletPopupButton.class);

        assertThat(toolTipOf(barlineButton())).as("the tooltip of the barline button").isEqualTo(barlines);
        assertThat(toolTipOf(tupletButton)).as("the tooltip of the tuplet button").isEqualTo(tuplets);

        // A selection of notes makes the tuplet button show the first grade that fits them.
        score.selectRange(
            SongFixture.THREE_NOTES.at(Place.FIRST_NOTE), SongFixture.THREE_NOTES.at(Place.THIRD_NOTE));

        assertThat(toolTipOf(tupletButton)).as("the tooltip after the button shows another grade").isEqualTo(tuplets);
    }

    private static String toolTipOf(AbstractButton button) {
        return AppDriver.readOnEventThread(button::getToolTipText);
    }

    private void assertClicksOpenAndCloseTheMenuInTurn(AbstractButton button) {
        openMenuOf(button);
        closeMenuOf(button);
        openMenuOf(button);
        closeMenuOf(button);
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
        assertMenuStaysClosed(button, "a click on the button closes its open menu");
    }

    private void assertMenuStaysClosed(AbstractButton button, String promise) {
        Pause.pause(REOPENING_MS);
        app.robot().waitForIdle();
        assertThat(showingMenuOf(button)).as(promise).isEmpty();
        assertThat(AppDriver.readOnEventThread(button::isSelected))
            .as("the button is not selected when its menu is closed")
            .isFalse();
    }

    private void click(AbstractButton button) {
        var isInMainWindow = AppDriver.readOnEventThread(
            () -> SwingUtilities.getWindowAncestor(button) == MainFrame.getInstance());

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
            var frame = MainFrame.getInstance();
            frame.setSize(frame.getWidth(), MainFrame.MIN_WINDOW_HEIGHT);
            frame.validate();
        });
        app.robot().waitForIdle();
        app.pause();
    }

    private BarlinePopupButton barlineButton() {
        return app.robot().finder().findByType(BarlinePopupButton.class);
    }

    private JButton zoomButton() {
        return app.robot().finder().findByName(ComponentNames.ZOOM_PERCENT_BUTTON, JButton.class);
    }
}
