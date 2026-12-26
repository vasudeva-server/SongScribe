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

package songscribe.dom;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.layout.OpeningNoteOffsetLimits;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfQuavers;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * No text dynamic stands between the two ends of a hairpin, after an edit or a load: it is removed
 * and reported, and one on either end note stays.
 */
class HairpinDynamicRuleTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    private static final ElementRange HAIRPIN = new ElementRange(0, 3);

    private static final int LINE_LENGTH = HAIRPIN.end() + 1;

    @Test
    void testAnEditThatPutsADynamicBetweenTheEndsOfAHairpinRemovesAndReportsIt() {
        var song = songOfQuavers(LINE_LENGTH);
        var line = song.getLine(FIRST_LINE);
        addWithoutTracking(song, () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, HAIRPIN));

        ReportRecorder.whileEditing(line, edited -> putDynamicOnEveryElement(edited), reports -> {
            assertDynamicsOnTheEndsOnly(line);
            assertThat(reports.reports()).singleElement()
                .satisfies(HairpinDynamicRuleTest::assertBothInnerRemovalsReported);
        });
    }

    @Test
    void testALoadRemovesAndReportsADynamicBetweenTheEndsOfAHairpin() throws RefusedSongException {
        var loaded = SongLoad.<RuntimeException, RuntimeException>run(
            SongFactory.testLayout(), new OpeningNoteOffsetLimits(), song -> {
                SongFactory.addLines(song, line -> IntStream.range(0, LINE_LENGTH).forEach(index -> {
                    var note = quaver();
                    note.putAttachment(new DynamicAttachment(DynamicType.FORTE));
                    line.append(note);
                }));

                var line = song.getLine(FIRST_LINE);

                return PendingMarksFactory.hairpins(List.of(
                    new PendingHairpin(Hairpin.Kind.CRESCENDO, MarkEnds.in(line, HAIRPIN), UserOffset.NONE)));
            });

        assertDynamicsOnTheEndsOnly(loaded.song().getLine(FIRST_LINE));
        assertBothInnerRemovalsReported(loaded.report().changes());
    }

    private static void putDynamicOnEveryElement(Line line) {
        for (var element : line.getElements()) {
            line.write(element, new ElementWrite.PutAttachment(new DynamicAttachment(DynamicType.FORTE)));
        }
    }

    private static void assertDynamicsOnTheEndsOnly(Line line) {
        // A load ends the song with a barline, so only the elements of the hairpin are read.
        assertThat(line.getElements(HAIRPIN))
            .extracting(element -> element.findAttachment(AttachmentKind.DYNAMIC) != null)
            .containsExactly(true, false, false, true);
    }

    private static void assertBothInnerRemovalsReported(List<ReportedChange> changes) {
        var removal = new ReportedChange(
            ChangeHeading.DYNAMICS_REMOVED,
            ChangeReason.General.DYNAMIC_INSIDE_HAIRPIN,
            ReportedChanges.onLine(FIRST_LINE));
        assertThat(changes).containsExactly(removal, removal);
    }
}
