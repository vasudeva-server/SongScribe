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
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.ReportedChanges.linesReportedUnder;
import static songscribe.dom.ReportedChanges.reasonsReportedUnder;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;

/**
 * A load removes the glissando from a grace note that ends its line, and reports each changed line
 * once, in line order, as {@link GraceGlissandoLoadPass#run} promises.
 */
class GraceGlissandoLoadPassTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    private static final int THIRD_LINE = 2;

    private static final int GRACE_AT_LINE_END = 1;

    private static final int GRACE_BEFORE_NOTE = 0;

    /**
     * A one-line song with a grace note that has a glissando, and what the load leaves.
     *
     * @param description   the case, as the test's display name
     * @param elements      the line's elements, in order
     * @param graceIndex    where the grace note stands
     * @param expectedSlide the grace note's slide after the load
     * @param expectedLines the lines the load reports under {@link ChangeHeading#GLISSANDOS_REMOVED}
     */
    private record GraceCase(
        String description,
        List<StaffElement> elements,
        int graceIndex,
        @Nullable Slide expectedSlide,
        List<LineRange> expectedLines
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<GraceCase> graceCases() {
        return Stream.of(
            new GraceCase("a grace note that ends its line loses its glissando and its line is reported",
                List.of(crotchet(), pairedGrace(null)), GRACE_AT_LINE_END,
                null, List.of(new LineRange(FIRST_LINE, FIRST_LINE))),
            new GraceCase("a grace note with an element after it keeps its glissando",
                List.of(pairedGrace(null), crotchet()), GRACE_BEFORE_NOTE,
                Slide.GLISSANDO, List.of()),
            new GraceCase("a grace note with no glissando that ends its line leaves its line unreported",
                List.of(crotchet(), graceQuaver()), GRACE_AT_LINE_END,
                null, List.of())
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("graceCases")
    void testAGraceNoteThatEndsItsLineLosesItsGlissandoAndTheLineIsReported(GraceCase testCase)
        throws StrandedKeyChangeException {
        var loaded = loadSong(line -> testCase.elements().forEach(line::append));
        var grace = (NoteElement) loaded.song().getLine(FIRST_LINE).getElement(testCase.graceIndex());
        var report = loaded.report();
        var reason = Strings.get(Strings.REPORT_REASON_GRACE_GLISSANDO_HOST);

        assertThat(grace.getSlide()).isEqualTo(testCase.expectedSlide());
        assertThat(reasonsReportedUnder(report, ChangeHeading.GLISSANDOS_REMOVED)).allMatch(reason::equals);
        assertThat(linesReportedUnder(report, ChangeHeading.GLISSANDOS_REMOVED))
            .containsExactlyElementsOf(testCase.expectedLines());
    }

    @Test
    void testEachChangedLineIsReportedOnceInLineOrder() throws StrandedKeyChangeException {
        var loaded = loadSong(
            line -> {
                line.append(crotchet());
                line.append(pairedGrace(null));
            },
            line -> {
                line.append(pairedGrace(null));
                line.append(crotchet());
            },
            line -> {
                line.append(crotchet());
                line.append(pairedGrace(null));
            });

        assertThat(linesReportedUnder(loaded.report(), ChangeHeading.GLISSANDOS_REMOVED))
            .containsExactly(new LineRange(FIRST_LINE, FIRST_LINE), new LineRange(THIRD_LINE, THIRD_LINE));
    }
}
