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

package songscribe.layout.stacking;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.ElementWrite;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.StaffElementFactory.crotchet;

class DynamicGrouperTest extends UnitTest {

    private static final int NOTE_COUNT = 7;

    /**
     * @param hairpins the range of each hairpin, in order, the kinds alternating
     * @param dynamics the index of each note that has a text dynamic
     * @param groups   the marks of each group, the groups in the promised order; {@code h1-3} is a hairpin
     *                 and {@code d4} a dynamic
     */
    private record GroupCase(
        String description, List<ElementRange> hairpins, List<Integer> dynamics, List<List<String>> groups) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<GroupCase> groupCases() {
        var middle = new ElementRange(2, 4);

        return Stream.of(
            new GroupCase("no mark", List.of(), List.of(), List.of()),
            new GroupCase("dynamics on neighbors with no hairpin", List.of(), List.of(1, 2),
                List.of(List.of("d1"), List.of("d2"))),
            new GroupCase("a dynamic two elements before a hairpin", List.of(middle), List.of(0),
                List.of(List.of("d0"), List.of("h2-4"))),
            new GroupCase("a dynamic just before a hairpin", List.of(middle), List.of(1),
                List.of(List.of("d1", "h2-4"))),
            new GroupCase("a dynamic on the first bound", List.of(middle), List.of(2),
                List.of(List.of("h2-4", "d2"))),
            new GroupCase("a dynamic on the last bound", List.of(middle), List.of(4),
                List.of(List.of("h2-4", "d4"))),
            new GroupCase("a dynamic just after a hairpin", List.of(middle), List.of(5),
                List.of(List.of("h2-4", "d5"))),
            new GroupCase("a dynamic two elements after a hairpin", List.of(middle), List.of(6),
                List.of(List.of("h2-4"), List.of("d6"))),
            new GroupCase("hairpins that share an element",
                List.of(new ElementRange(0, 2), new ElementRange(2, 4)), List.of(),
                List.of(List.of("h0-2", "h2-4"))),
            new GroupCase("a chain of hairpins",
                List.of(new ElementRange(0, 2), new ElementRange(2, 4), new ElementRange(4, 6)), List.of(),
                List.of(List.of("h0-2", "h2-4", "h4-6"))),
            new GroupCase("hairpins on neighboring elements",
                List.of(new ElementRange(0, 1), new ElementRange(2, 3)), List.of(),
                List.of(List.of("h0-1"), List.of("h2-3"))),
            new GroupCase("a dynamic between two hairpins",
                List.of(new ElementRange(0, 1), new ElementRange(3, 4)), List.of(2),
                List.of(List.of("h0-1", "d2", "h3-4"))),
            new GroupCase("a dynamic that belongs with one of two hairpins",
                List.of(new ElementRange(0, 1), new ElementRange(4, 5)), List.of(2),
                List.of(List.of("h0-1", "d2"), List.of("h4-5"))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("groupCases")
    void testTheMarksOfALineFallIntoTheirGroups(GroupCase testCase) {
        var groups = DynamicGrouper.group(lineWith(testCase));

        assertThat(groups).hasSameSizeAs(testCase.groups());

        for (var i = 0; i < groups.size(); i++) {
            var members = groups.get(i).members();

            assertThat(members).extracting(DynamicGrouperTest::nameOf)
                .containsExactlyInAnyOrderElementsOf(testCase.groups().get(i));
            assertThat(members).extracting(DynamicGrouper.Member::leftIndex).isSorted();
        }
    }

    private static String nameOf(DynamicGrouper.Member member) {
        return switch (member) {
            case DynamicGrouper.Member.OfHairpin hairpin ->
                "h" + hairpin.range().begin() + "-" + hairpin.range().end();
            case DynamicGrouper.Member.OfDynamic dynamic -> "d" + dynamic.leftIndex();
        };
    }

    private static Line lineWith(GroupCase testCase) {
        var line = buildSong(draft -> {
            for (var i = 0; i < NOTE_COUNT; i++) {
                draft.append(crotchet());
            }
        }).getLine(0);

        for (var i = 0; i < testCase.hairpins().size(); i++) {
            var range = testCase.hairpins().get(i);
            var kind = i % 2 == 0 ? Hairpin.Kind.CRESCENDO : Hairpin.Kind.DIMINUENDO;
            addInEdit(line.getSong(), () -> hairpinOver(line, kind, range));
        }

        for (var index : testCase.dynamics()) {
            var attachment = new DynamicAttachment(DynamicAttachment.DynamicType.FORTE);
            line.getSong().withModification(
                () -> line.write(line.getElement(index), new ElementWrite.PutAttachment(attachment)));
        }

        return line;
    }
}
