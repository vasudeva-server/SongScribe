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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.dom.Beam;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ElementLocation;
import songscribe.e2e.SongFixture.Place;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Opening a file whose beamed note carries a stored horizontal offset that would carry it past the
 * next note of its beam: the note takes the offset that stops it short of that note, the Messages
 * panel names the note, and the song opens modified. How far the offset is limited is
 * unit-tested.
 */
class BeamedNoteNudgeTest extends E2ETest {

    /** Columns that layout places at one X agree to well under a pixel. */
    private static final double TOLERANCE_SS = 1.0e-6;

    private final MessagesPanelDriver messages = new MessagesPanelDriver(score);
    private final UndoDriver undo = new UndoDriver(score);

    @AfterEach
    void forgetTheOpenedFile() {
        app.forgetCurrentFile();
    }

    /**
     * Each nudged note is limited by the note after it, at the minimum gap, so its place does not
     * depend on how far its offset reaches; the other two notes stay where spacing puts them, which
     * the line with no offset shows, since an offset moves its note only after spacing.
     */
    @Test
    void testOpeningAFileWhoseBeamedNoteIsNudgedPastTheNextStopsTheNoteBeforeItAndReportsIt() throws Exception {
        var fixture = SongFixture.BEAMED_TRIPLETS_NUDGED_PAST_NEIGHBORS;
        score.newSong();

        app.openFile(Fixtures.file(fixture.fileName()));

        var nearerNudge = fixture.at(Place.FIRST_NOTE);
        var fartherNudge = fixture.at(Place.FIRST_NOTE_OF_SECOND_LINE);
        var spacedXSs = memberXSs(fixture.at(Place.FIRST_NOTE_OF_THIRD_LINE));
        var nearerXSs = memberXSs(nearerNudge);
        var fartherXSs = memberXSs(fartherNudge);

        assertThat(messages.drawnChangeRows()).containsExactlyInAnyOrder(changedRow(nearerNudge), changedRow(fartherNudge));
        assertThat(undo.isModified()).as("the song opens modified").isTrue();

        for (var nudged : List.of(nearerNudge, fartherNudge)) {
            assertThat(isBeamLaidOut(nudged)).as("the beam on line %d is laid out", nudged.lineIndex()).isTrue();
            assertThat(spacedXSs.getFirst() + firstMemberOffsetSs(nudged))
                .as("the offset on line %d puts its note where it is drawn", nudged.lineIndex())
                .isCloseTo(memberXSs(nudged).getFirst(), within(TOLERANCE_SS));
        }

        for (var nudgedXSs : List.of(nearerXSs, fartherXSs)) {
            assertThat(nudgedXSs.get(1)).as("the second note stays").isCloseTo(spacedXSs.get(1), within(TOLERANCE_SS));
            assertThat(nudgedXSs.get(2)).as("the third note stays").isCloseTo(spacedXSs.get(2), within(TOLERANCE_SS));
            assertThat(nudgedXSs.getFirst())
                .as("the nudged note moves right, at most to the minimum gap from the second")
                .isGreaterThanOrEqualTo(spacedXSs.getFirst() - TOLERANCE_SS)
                .isLessThan(nudgedXSs.get(1));
        }

        assertThat(fartherXSs.getFirst())
            .as("a farther offset stops the note at the same place")
            .isCloseTo(nearerXSs.getFirst(), within(TOLERANCE_SS));
    }

    private static List<String> changedRow(ElementLocation note) {
        return List.of(
            ChangeHeading.NOTE_POSITIONS_CHANGED.text(),
            Strings.get(Strings.REPORT_LOCATION_ELEMENT, note.lineNumber(), note.elementNumber()),
            ChangeReason.General.BEAMED_NOTE_TOO_CLOSE.text());
    }

    /** @param firstMember the first note of a beam */
    private List<Double> memberXSs(ElementLocation firstMember) {
        var layout = score.layoutResultOf(firstMember.lineIndex());

        return AppDriver.readOnEventThread(
            () -> requireBeamAt(firstMember).members().stream()
                .map(member -> layout.getElementXSs(member.note()))
                .toList());
    }

    private double firstMemberOffsetSs(ElementLocation firstMember) {
        return AppDriver.readOnEventThread(
            () -> requireBeamAt(firstMember).members().getFirst().note().getUserXOffset().value());
    }

    private boolean isBeamLaidOut(ElementLocation firstMember) {
        var layout = score.layoutResultOf(firstMember.lineIndex());

        return AppDriver.readOnEventThread(() -> layout.getBeamLayout(requireBeamAt(firstMember)) != null);
    }

    private Beam requireBeamAt(ElementLocation location) {
        var beam = score.song().getLine(location.lineIndex()).spanRegistry().findBeamAt(location.elementIndex());

        if (beam == null) {
            throw new AssertionError("no beam at " + location);
        }

        return beam;
    }
}
