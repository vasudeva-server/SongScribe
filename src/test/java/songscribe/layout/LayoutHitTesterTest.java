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

package songscribe.layout;

import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.layout.LineLayouts.STAFF_RIGHT_MARGIN_SS;
import static songscribe.layout.LineLayouts.layOut;

/**
 * A preview shown after the last element of a line that has room to spare is where the committed
 * layout puts the element.
 */
class LayoutHitTesterTest extends UnitTest {

    private static final double TOLERANCE_SS = 0.0001;

    /** Over no element of a line that ends inside the margin. */
    private static final double MOUSE_PAST_THE_LINE_SS = 2 * STAFF_RIGHT_MARGIN_SS;

    /** Wide enough that it widens every gap of its line. */
    private static final String LONG_SYLLABLE = "supercalifragilistic";

    private static final int GRACE_POSITION = 3;

    /** The positions of the note in front of the preview, which reach both stem directions. */
    static IntStream staffPositions() {
        return IntStream.rangeClosed(StaffPosition.MIN.value(), StaffPosition.MAX.value());
    }

    @ParameterizedTest
    @MethodSource("staffPositions")
    void testAnAppendedNoteLandsWhereItsPreviewIs(int positionBefore) {
        for (var newAppended : List.<IntFunction<NoteElement>>of(position -> graceQuaver(position), position -> note(position))) {
            var line = buildSong(draft -> draft.append(note(positionBefore))).getLine(0);

            assertAppendedLandsWherePreviewed(line, newAppended.apply(GRACE_POSITION));
        }
    }

    @Test
    void testAGraceNoteAppendedToALineThatItsLyricsWidenLandsWhereItsPreviewIs() {
        var line = buildSong(draft -> {
            draft.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            draft.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            draft.append(crotchet());
        }).getLine(0);

        assertAppendedLandsWherePreviewed(line, graceQuaver(GRACE_POSITION));
    }

    private static void assertAppendedLandsWherePreviewed(Line line, NoteElement appended) {
        var index = line.effectiveElementCount();
        var previewXSs = layOut(line).calculateInsertionXSs(index, MOUSE_PAST_THE_LINE_SS, appended, line, false);

        line.insertProvisionally(index, appended);

        assertThat(previewXSs)
            .as("%s", appended.getType())
            .isCloseTo(layOut(line).getElementXSs(appended), within(TOLERANCE_SS));
    }
}
