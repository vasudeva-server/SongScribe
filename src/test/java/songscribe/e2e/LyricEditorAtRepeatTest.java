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
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import songscribe.dom.ElementType;
import songscribe.dom.LyricNotes;
import songscribe.ui.action.Actions;
import songscribe.ui.action.ElementTypeAction;
import songscribe.util.UIUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The keys that continue a word or a melisma stop at a repeat: on the last note before one, and
 * in an empty editor on the first note after one, each beeps and changes no lyric. Where a chain
 * stops is unit-tested in {@code LyricChainTest}; this proves the editor's refusal reaches the
 * user.
 */
class LyricEditorAtRepeatTest extends LyricEditorE2ETest {

    private static final int LINE = 0;

    private static final int LAST_NOTE_BEFORE_REPEAT = 1;

    private static final int REPEAT = 2;

    private static final int FIRST_NOTE_AFTER_REPEAT = 3;

    /** The keys that continue a word, a melisma and a compound word onto the next note. */
    private static final List<String> CHAIN_KEYS = List.of("-", "_", "=");

    /** The key that, in an empty editor, extends a melisma back from the lyric before. */
    private static final String EXTEND_BACK_KEY = "_";

    private final AtomicInteger beeps = new AtomicInteger();

    @Test
    void testTheKeysThatContinueAChainBeepAndChangeNothingAtARepeat() {
        buildTwoNotesEachSideOfARepeat();
        openLyricEditorOn(LINE, LAST_NOTE_BEFORE_REPEAT);
        type(SYLLABLE);
        pressEditorKey(KeyEvent.VK_ENTER, 0);
        var before = songNotation();

        var beepCounter = countBeepsOnTheEventThread();

        try {
            openLyricEditorOn(LINE, LAST_NOTE_BEFORE_REPEAT);

            for (var key : CHAIN_KEYS) {
                assertRefused(key, LAST_NOTE_BEFORE_REPEAT, before, "on the last note before a repeat");
            }

            closeEditor();
            openLyricEditorOn(LINE, FIRST_NOTE_AFTER_REPEAT);
            assertRefused(EXTEND_BACK_KEY, FIRST_NOTE_AFTER_REPEAT, before,
                "in an empty editor on the first note after a repeat");
            closeEditor();
        } finally {
            GuiActionRunner.execute(beepCounter::close);
        }
    }

    private void assertRefused(String key, int noteIndex, List<List<String>> before, String where) {
        var beepsBefore = beeps.get();
        type(key);

        assertThat(beeps.get()).as(key + " " + where + " beeps once").isEqualTo(beepsBefore + 1);
        assertEditorOn(LINE, noteIndex, key + " " + where + " leaves the editor on the note");
        assertThat(songNotation()).as(key + " " + where + " changes no lyric").isEqualTo(before);
    }

    /** Two notes, a left-right repeat and two notes, with no lyric. */
    private void buildTwoNotesEachSideOfARepeat() {
        resetSong();
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION,
            MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
        selectDuration(leftRightRepeatAction());
        clickAt(insertionPointBefore(LINE, REPEAT, MIDDLE_STAFF_LINE));
        performLayout(LINE);

        assertThat(GuiActionRunner.execute(() -> song().getLine(LINE).getElement(REPEAT).getType()))
            .as("the repeat stands between the two pairs of notes")
            .isEqualTo(ElementType.REPEAT_LEFT_RIGHT);
    }

    private static ElementTypeAction leftRightRepeatAction() {
        return Arrays.stream(Actions.REPEAT_ACTIONS)
            .filter(action -> action.getType() == ElementType.REPEAT_LEFT_RIGHT)
            .findFirst()
            .orElseThrow();
    }

    private List<List<String>> songNotation() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> LyricNotes.notation(song())));
    }

    /**
     * Counts {@link UIUtils#beep} calls instead of sounding them. A static mock intercepts calls
     * only on the thread that opened it, so it is opened, and must be closed, on the event thread,
     * where the editor handles its keys. Every other method of {@link UIUtils} runs as it is.
     */
    private MockedStatic<UIUtils> countBeepsOnTheEventThread() {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> {
            var mock = Mockito.mockStatic(UIUtils.class, Mockito.CALLS_REAL_METHODS);
            mock.when(UIUtils::beep).thenAnswer(_ -> {
                beeps.incrementAndGet();

                return null;
            });

            return mock;
        }));
    }
}
