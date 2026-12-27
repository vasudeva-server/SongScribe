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

import java.util.function.BiFunction;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;

class LayoutElementMemoTest extends UnitTest {

    /** A new object at every call, so that a held value can be told from a measured one. */
    private static final BiFunction<LayoutResult, StaffElement, Object> MEASURE = (layout, element) -> new Object();

    private final LayoutResult layout = layOutOneNote();
    private final StaffElement element = crotchet();

    @Test
    void testTheSameLayoutAndElementAnswerTheHeldValue() {
        var memo = new LayoutElementMemo<>();
        var first = memo.on(layout, element, MEASURE);

        assertThat(memo.on(layout, element, MEASURE)).isSameAs(first);
    }

    private record Request(LayoutResult layout, StaffElement element) {}

    /** What happens after a first measurement, and the request that follows it. */
    private record NewMeasurementCase(
        String description, BiFunction<LayoutElementMemo<Object>, Request, Request> cause) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NewMeasurementCase> newMeasurementCases() {
        return Stream.of(
            new NewMeasurementCase("another layout",
                (memo, request) -> new Request(layOutOneNote(), request.element())),
            new NewMeasurementCase("another element",
                (memo, request) -> new Request(request.layout(), crotchet())),
            new NewMeasurementCase("an invalidated memo", (memo, request) -> {
                memo.invalidate();
                return request;
            }));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("newMeasurementCases")
    void testANewMeasurementIsMadeAndItsValueHeld(NewMeasurementCase measurementCase) {
        var memo = new LayoutElementMemo<>();
        var first = memo.on(layout, element, MEASURE);
        var request = measurementCase.cause().apply(memo, new Request(layout, element));
        var second = memo.on(request.layout(), request.element(), MEASURE);

        assertThat(second).isNotSameAs(first);
        assertThat(memo.on(request.layout(), request.element(), MEASURE)).isSameAs(second);
    }

    private static LayoutResult layOutOneNote() {
        return LineLayouts.layOut(buildSong(draft -> draft.append(crotchet())).getLine(0));
    }
}
