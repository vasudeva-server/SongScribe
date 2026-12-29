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

package songscribe.dom;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.ReportedChanges.placesReportedUnder;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.crotchetWithGlissando;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * A load removes every glissando that does not lead to a pitched note of another pitch directly
 * after its first note, and reports each changed line in line order, but refuses a glissando from a
 * grace note to a note of the same pitch, as {@link GlissandoLoadPass#run} promises.
 */
class GlissandoLoadPassTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    private static final int SECOND_LINE = 1;

    private static final int THIRD_LINE = 2;

    /** Where the note that has the glissando stands, behind one other note. */
    private static final int OWNER_INDEX = 1;

    /** Not the position of either kind of {@link Owner}. */
    private static final int OTHER_STAFF_POSITION = 2;

    /** A kind of note that can have a glissando, and the reason the report gives when it loses it. */
    private enum Owner {
        GRACE_NOTE(ChangeReason.General.GRACE_GLISSANDO_HOST) {
            @Override
            NoteElement withGlissando() {
                return pairedGrace(null);
            }
        },
        ORDINARY_NOTE(MarkDamage.UNBOUND) {
            @Override
            NoteElement withGlissando() {
                return crotchetWithGlissando();
            }
        };

        private final ChangeReason reason;

        Owner(ChangeReason reason) {
            this.reason = reason;
        }

        abstract NoteElement withGlissando();
    }

    /**
     * What stands behind the note with the glissando, on its line.
     *
     * @param keeps whether the first of {@code elements} is a pitched note, of another pitch
     */
    private record Followers(String description, Supplier<List<StaffElement>> elements, boolean keeps) {}

    private record GlissandoCase(Owner owner, Followers followers) {

        @Override
        public String toString() {
            return owner + ", " + followers.description();
        }
    }

    static Stream<GlissandoCase> glissandoCases() {
        var followers = List.of(
            new Followers("nothing after it", List::of, false),
            new Followers("a pitched note after it", () -> List.of(note(OTHER_STAFF_POSITION)), true),
            new Followers("a rest after it", () -> List.of(crotchetRest(), crotchet()), false),
            new Followers("a barline after it", () -> List.of(singleBarline(), crotchet()), false),
            new Followers("a breath mark after it", () -> List.of(breathMark(), crotchet()), false),
            new Followers("a grace note after it", () -> List.of(graceQuaver(), crotchet()), false));

        return Stream.of(Owner.values())
            .flatMap(owner -> followers.stream().map(after -> new GlissandoCase(owner, after)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("glissandoCases")
    void testOnlyAGlissandoThatLeadsToAPitchedNoteStaysAndARemovalIsReported(GlissandoCase testCase)
        throws RefusedSongException {
        var keeps = testCase.followers().keeps();
        var loaded = loadSong(line -> {
            line.append(crotchet());
            line.append(testCase.owner().withGlissando());
            testCase.followers().elements().get().forEach(line::append);
        });
        var owner = (NoteElement) EditRelay.open(loaded).getLine(FIRST_LINE).getElement(OWNER_INDEX);
        var report = loaded.report();

        assertThat(owner.hasGlissando()).isEqualTo(keeps);
        assertThat(reasonsReportedUnder(report, ChangeHeading.GLISSANDOS_REMOVED))
            .isEqualTo(keeps ? List.of() : List.of(testCase.owner().reason));
        assertThat(placesReportedUnder(report, ChangeHeading.GLISSANDOS_REMOVED))
            .isEqualTo(keeps ? List.of() : List.of(ReportedChanges.onLine(FIRST_LINE)));
    }

    @Test
    void testAGlissandoBetweenTwoOrdinaryNotesOfTheSamePitchIsRemovedAndReported() throws RefusedSongException {
        var loaded = loadSong(line -> {
            line.append(crotchetWithGlissando());
            line.append(crotchet());
        });
        var report = loaded.report();

        assertThat(EditRelay.open(loaded).getLine(FIRST_LINE).noteAt(0).hasGlissando()).isFalse();
        assertThat(reasonsReportedUnder(report, ChangeHeading.GLISSANDOS_REMOVED))
            .containsExactly(ChangeReason.General.GLISSANDO_SAME_PITCH);
        assertThat(placesReportedUnder(report, ChangeHeading.GLISSANDOS_REMOVED))
            .containsExactly(ReportedChanges.onLine(FIRST_LINE));
    }

    @Test
    void testAGlissandoFromAGraceNoteToAHostOfTheSamePitchRefusesTheSong() {
        assertThatThrownBy(() -> loadSong(line -> {
            var grace = pairedGrace(null);
            line.append(grace);
            line.append(note(grace.getStaffPosition().value()));
        })).isInstanceOf(SamePitchGracePairException.class);
    }

    /**
     * A line holding one grace note that has no glissando.
     *
     * @param description the case, as the test's display name
     * @param line        builds the line
     * @param graceIndex  where the grace note stands on it
     */
    private record PlainGraceCase(String description, SongFactory.LineBuilder line, int graceIndex) {}

    static Stream<PlainGraceCase> plainGraceCases() {
        return Stream.of(
            new PlainGraceCase("at the pitch of the note after it", line -> {
                var grace = graceQuaver();
                line.append(grace);
                line.append(note(grace.getStaffPosition().value()));
            }, 0),
            new PlainGraceCase("at the end of its line", line -> {
                line.append(crotchet());
                line.append(graceQuaver());
            }, 1));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("plainGraceCases")
    void testAGraceNoteWithNoGlissandoStaysUnreported(PlainGraceCase testCase) throws RefusedSongException {
        var loaded = loadSong(testCase.line());
        var line = EditRelay.open(loaded).getLine(FIRST_LINE);

        assertThat(line.getElement(testCase.graceIndex()).getType().isGraceNote()).isTrue();
        assertThat(loaded.report().changes()).isEmpty();
    }

    @Test
    void testEachChangedLineIsReportedOnceForEachReasonInLineOrder() throws RefusedSongException {
        var loaded = loadSong(
            line -> {
                line.append(crotchetWithGlissando());
                line.append(crotchetRest());
                line.append(crotchetWithGlissando());
                line.append(crotchetRest());
            },
            line -> {
                line.append(pairedGrace(null));
                line.append(crotchet());
            },
            line -> {
                line.append(crotchetWithGlissando());
                line.append(crotchet());
                line.append(crotchetWithGlissando());
                line.append(crotchetRest());
                line.append(pairedGrace(null));
            });
        var report = loaded.report();

        assertThat(placesReportedUnder(report, ChangeHeading.GLISSANDOS_REMOVED))
            .as("line %d keeps its glissando", SECOND_LINE)
            .containsExactly(ReportedChanges.onLine(FIRST_LINE), ReportedChanges.onLine(THIRD_LINE), ReportedChanges.onLine(THIRD_LINE), ReportedChanges.onLine(THIRD_LINE));
        assertThat(reasonsReportedUnder(report, ChangeHeading.GLISSANDOS_REMOVED))
            .containsExactly(
                MarkDamage.UNBOUND,
                ChangeReason.General.GRACE_GLISSANDO_HOST, MarkDamage.UNBOUND, ChangeReason.General.GLISSANDO_SAME_PITCH);
    }

}
