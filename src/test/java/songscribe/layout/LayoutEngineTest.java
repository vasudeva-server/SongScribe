/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.layout;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Key;
import songscribe.dom.Slide;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.elementOf;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;

/**
 * A glissando is hidden while a grace note waits for its host between its two notes. The bar that ends
 * the song, and a bar in front of a cautionary key signature, is pinned at the end of the staff on a
 * line that fits, and no bar is on a line that does not. A bar that a note follows is not pinned.
 */
class LayoutEngineTest extends UnitTest {

    private static final int GLISSANDO_SOURCE_POSITION = 6;
    private static final int GLISSANDO_TARGET_POSITION = 2;

    /** Far above the first note, so a segment to the grace note would be long enough to draw. */
    private static final int WAITING_GRACE_POSITION = -4;

    @Test
    void testAGlissandoIsNotLaidOutWhileAGraceNoteWaitsBetweenItsNotes() {
        var source = note(GLISSANDO_SOURCE_POSITION);
        ElementWrite.writeDetached(source, new ElementWrite.SetSlide(Slide.GLISSANDO));
        var song = songOfLines(List.of(source, note(GLISSANDO_TARGET_POSITION)));
        var line = song.getLine(0);

        assertThat(LineLayouts.layOut(line).getSlideLayout(source))
            .as("before the grace note lands")
            .isInstanceOf(SlideLayout.Glissando.class);

        line.insertProvisionally(1, graceQuaver(WAITING_GRACE_POSITION));

        assertThat(LineLayouts.layOut(line).getSlideLayout(source)).as("while the grace note waits").isNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.layout.LineLayouts#linesClosedByABar")
    void testABarThatClosesALineIsPinnedOnlyWhenTheLineFits(LineLayouts.ClosedLine closedLine) {
        var fittingLine = closedLine.fitting();
        var fittingLayout = LineLayouts.layOut(fittingLine);

        assertThat(fittingLayout.overflowsStaffWidth()).as("the line fits").isFalse();
        assertThat(fittingLayout.isPinnedAtStaffEnd(LineLayouts.lastElementOf(fittingLine))).isTrue();

        var overfullLine = closedLine.overfull();
        var overfullLayout = LineLayouts.layOut(overfullLine);

        assertThat(overfullLayout.overflowsStaffWidth()).as("the line is overfull").isTrue();
        assertThat(overfullLayout.isPinnedAtStaffEnd(LineLayouts.lastElementOf(overfullLine))).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.StaffElementFactory#barTypesBeforeTheSongsEnd")
    void testABarThatANoteFollowsIsNotPinned(ElementType barType) {
        var bar = elementOf(barType);
        var line = buildSong(
            draft -> {
                draft.append(crotchet());
                draft.append(bar);
                draft.append(crotchet());
            },
            draft -> draft.line().setKey(Key.TWO_SHARPS)).getLine(0);

        assertThat(LineLayouts.layOut(line).isPinnedAtStaffEnd(bar)).isFalse();
    }
}
