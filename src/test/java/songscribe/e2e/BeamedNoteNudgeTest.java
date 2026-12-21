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

import org.junit.jupiter.api.Test;

import songscribe.dom.Beam;
import songscribe.dom.ElementLocation;
import songscribe.e2e.SongFixture.Place;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A file whose beamed note carries a stored horizontal offset that would carry it past the next
 * note of its beam opens, and the note stops short of that note.
 */
class BeamedNoteNudgeTest extends E2ETest {

    /** Columns that layout places at one X agree to well under a pixel. */
    private static final double TOLERANCE_SS = 1.0e-6;

    /**
     * Each nudged note is limited by the note after it, at the minimum gap, so its place does not
     * depend on how far its offset reaches; the other two notes stay where spacing puts them, which
     * the line with no offset shows, since an offset moves its note only after spacing.
     */
    @Test
    void testANudgePastTheNextNoteOfItsBeamStopsTheNoteBeforeThatNote() {
        var fixture = SongFixture.BEAMED_TRIPLETS_NUDGED_PAST_NEIGHBORS;
        score.loadFixture(fixture);
        var nearerNudge = fixture.at(Place.FIRST_NOTE);
        var fartherNudge = fixture.at(Place.FIRST_NOTE_OF_SECOND_LINE);
        var spacedXSs = memberXSs(fixture.at(Place.FIRST_NOTE_OF_THIRD_LINE));
        var nearerXSs = memberXSs(nearerNudge);
        var fartherXSs = memberXSs(fartherNudge);

        for (var nudged : List.of(nearerNudge, fartherNudge)) {
            assertThat(firstMemberOffsetSs(nudged))
                .as("the offset on line %d carries its note past the next", nudged.lineIndex())
                .isGreaterThan(spacedXSs.get(1) - spacedXSs.getFirst());
            assertThat(isBeamLaidOut(nudged)).as("the beam on line %d is laid out", nudged.lineIndex()).isTrue();
        }

        for (var nudgedXSs : List.of(nearerXSs, fartherXSs)) {
            assertThat(nudgedXSs.get(1)).as("the second note stays").isCloseTo(spacedXSs.get(1), within(TOLERANCE_SS));
            assertThat(nudgedXSs.get(2)).as("the third note stays").isCloseTo(spacedXSs.get(2), within(TOLERANCE_SS));
            assertThat(nudgedXSs.getFirst())
                .as("the nudged note moves right, at most to the minimum gap from the second")
                .isGreaterThanOrEqualTo(spacedXSs.getFirst() - TOLERANCE_SS)
                .isLessThan(nudgedXSs.get(1));
            assertThat(nudgedXSs.get(1)).as("the second and third notes stay in order").isLessThan(nudgedXSs.get(2));
        }

        assertThat(fartherXSs.getFirst())
            .as("a farther offset stops the note at the same place")
            .isCloseTo(nearerXSs.getFirst(), within(TOLERANCE_SS));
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
