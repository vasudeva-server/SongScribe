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
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import javax.swing.KeyStroke;

import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.junit.jupiter.api.Test;

import songscribe.e2e.SongFixture.Place;
import songscribe.ui.Appearance;
import songscribe.ui.action.Actions;
import songscribe.ui.component.InsertionPointBanner;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.inkBounds;
import static songscribe.e2e.PixelCapture.samePixels;

/**
 * The open lyric field and the insertion message look the same in the light and the dark theme, so a
 * theme change while one of them is open does not change a pixel of it.
 */
class ThemeChangeTest extends E2ETest {

    /** Its edges reach past the advance of the letter, so a text view that clips them shows. */
    private static final String TYPED_TEXT = "Wf";

    /** Longer than a blink of the caret, which one of the two images can show and the other not. */
    private static final int CARET_BLINK_TIMEOUT_MS = 3_000;

    private final AppearanceDriver appearance = new AppearanceDriver(app);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);

    @Test
    void testTheOpenLyricFieldLooksTheSameAfterAThemeChange() {
        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.LIGHT);
            score.loadFixture(SongFixture.THREE_NOTES);
            lyrics.openLyricEditorOn(SongFixture.THREE_NOTES.at(Place.FIRST_NOTE));
            lyrics.type(TYPED_TEXT);
            var editor = AppDriver.readOnEventThread(lyrics::activeEditor);
            var before = capture(editor);

            appearance.switchTo(Appearance.DARK);

            assertThat(AppDriver.readOnEventThread(editor::getCaretPosition))
                .as("the caret stays after the typed text").isEqualTo(TYPED_TEXT.length());
            awaitSamePixels("the lyric field looks as it did in the light theme", before, editor);
            lyrics.closeEditor();
        });
    }

    @Test
    void testTheInsertionPointMessageLooksTheSameAfterAThemeChange() {
        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.DARK);
            score.loadFixture(SongFixture.THREE_NOTES);
            score.enterEditMode();
            app.clickMenuItem(Actions.KEY_CHANGE_ACTION);
            var message = app.showingComponentsOf(InsertionPointBanner.class).iterator().next();
            var before = capture(message);
            assertThat(inkBounds(before).isEmpty()).as("the message is drawn").isFalse();

            appearance.switchTo(Appearance.LIGHT);

            assertThat(samePixels(before, capture(message)))
                .as("the message looks as it did in the dark theme").isTrue();
            app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
        });
    }

    private static void awaitSamePixels(String promise, BufferedImage expected, Component component) {
        Pause.pause(new Condition(promise) {
            @Override
            public boolean test() {
                return samePixels(expected, capture(component));
            }
        }, Timeout.timeout(CARET_BLINK_TIMEOUT_MS));
    }
}
