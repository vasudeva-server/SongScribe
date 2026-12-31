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

import java.awt.Container;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import net.engio.mbassy.listener.Handler;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.RefusedSongException;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElement;
import songscribe.hit.HitTarget;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.LintMarkWasHoveredNotification;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.SongDocument;

import static org.assertj.core.api.Assertions.assertThat;

class LinePointerTest extends UnitTest {

    /**
     * A repeat that is not closed, a note and a repeat inside the first one. The only mark that the
     * note can carry is on its missing lyric, so the pointer on the note itself is on no mark.
     * The note before them is there because a load removes a repeat that stands first in the song.
     */
    private static final String TWO_FLAGGED_REPEATS_AROUND_A_NOTE = "N |: N |:";

    private static final class HoverCounter {

        private int count = 0;

        @Handler
        public void lintMarkWasHovered(LintMarkWasHoveredNotification notification) {
            count++;
        }
    }

    @Test
    void testLookUpPostsOnceOnEachEntryToAMark() throws RefusedSongException {
        var loaded = SongFactory.loadCompactSong(Key.NO_ACCIDENTALS, TWO_FLAGGED_REPEATS_AROUND_A_NOTE);
        var document = new SongDocument(loaded, null, messageCenter);
        var song = document.getSong();
        var view = new ScoreView(document, messageCenter);
        var lineComponent = lineComponentsIn(view).findFirst().orElseThrow();
        var line = song.getLine(0);
        var elements = List.of(line.getElement(1), line.getElement(2), line.getElement(3));
        var report = view.getLintReport();

        assertThat(report.marksOn(elements.get(0))).isNotEmpty();
        assertThat(report.marksOn(elements.get(2))).isNotEmpty();

        var firstMarkPoints = pointsOn(lineComponent, elements.get(0));
        var unmarked = pointsOn(lineComponent, elements.get(1)).getFirst();
        var secondMark = pointsOn(lineComponent, elements.get(2)).getFirst();
        var firstMark = firstMarkPoints.getFirst();
        var pointer = new LinePointer(lineComponent, messageCenter);
        var hovers = new HoverCounter();
        var subscription = new MessageSubscription(messageCenter, hovers);

        try {
            pointer.lookUp(unmarked);
            assertThat(hovers.count).as("off every mark").isZero();

            pointer.lookUp(firstMark);
            assertThat(hovers.count).as("entry to a mark").isEqualTo(1);

            pointer.lookUp(firstMark);
            pointer.lookUp(firstMarkPoints.getLast());
            assertThat(hovers.count).as("still on the mark").isEqualTo(1);

            pointer.lookUp(unmarked);
            assertThat(hovers.count).as("leaving the mark").isEqualTo(1);

            pointer.lookUp(firstMark);
            assertThat(hovers.count).as("back on the mark").isEqualTo(2);

            pointer.lookUp(secondMark);
            assertThat(hovers.count).as("from one mark straight to another").isEqualTo(3);

            pointer.forget();
            pointer.lookUp(secondMark);
            assertThat(hovers.count).as("first lookup after forget").isEqualTo(4);
        } finally {
            subscription.dispose();
        }
    }

    private static Stream<LineComponent> lineComponentsIn(Container container) {
        return Stream.of(container.getComponents()).flatMap(child -> {
            if (child instanceof LineComponent lineComponent) {
                return Stream.of(lineComponent);
            }

            return child instanceof Container nested ? lineComponentsIn(nested) : Stream.empty();
        });
    }

    private static List<Point> pointsOn(LineComponent lineComponent, StaffElement element) {
        var viewScale = lineComponent.getViewScale();
        var width = viewScale.toViewPx(lineComponent.getSong().getLineWidthSs()).sizePx();
        var height = viewScale.toViewPx(lineComponent.requireLayoutResult().paintLineHeightSs()).sizePx();
        var points = new ArrayList<Point>();

        for (var y = 0; y < height; y++) {
            for (var x = 0; x < width; x++) {
                var point = new Point(x, y);

                if (lineComponent.hitTest(point) instanceof HitTarget.Element(var hit) && hit == element) {
                    points.add(point);
                }
            }
        }

        assertThat(points).hasSizeGreaterThan(1);

        return points;
    }
}
