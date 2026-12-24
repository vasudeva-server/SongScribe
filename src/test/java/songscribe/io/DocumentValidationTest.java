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
package songscribe.io;

import java.util.stream.Stream;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.ThrowingSupplier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.xml.sax.SAXException;

import songscribe.UnitTest;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.FermataAttachment;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.TempoSongs.marked;

/** A damaged value is refused with a message that names what was damaged. */
class DocumentValidationTest extends UnitTest {

    private static final String KIND = "tie";

    private static final int ELEMENT_COUNT = 5;

    private static final int LAST_INDEX = ELEMENT_COUNT - 1;

    private static final int INDEX_BEFORE_FIRST = -1;

    private static final int INDEX_INSIDE = 2;

    private static final int INDEX_AFTER_INSIDE = INDEX_INSIDE + 1;

    private static final int WRITTEN_INT = 12;

    private static final double WRITTEN_DOUBLE = 1.5;

    private record AcceptedRangeCase(String description, ThrowingSupplier<ElementRange> read, ElementRange expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    private record ParsedValueCase(String description, ThrowingSupplier<Object> parse, Object expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * @param named the part of the refusal that names the damaged value
     */
    private record RefusedValueCase(String description, ThrowingCallable read, String named) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<AcceptedRangeCase> acceptedRangeCases() {
        return Stream.of(
            new AcceptedRangeCase("an index range inside the elements is returned",
                () -> DocumentValidation.requireRangeInLine(
                    new IndexPair(INDEX_INSIDE, LAST_INDEX), ELEMENT_COUNT, KIND),
                new ElementRange(INDEX_INSIDE, LAST_INDEX)),
            new AcceptedRangeCase("a position inside the elements is returned as a single range",
                () -> DocumentValidation.requirePositionInLine(INDEX_INSIDE, ELEMENT_COUNT, KIND),
                ElementRange.single(INDEX_INSIDE)),
            new AcceptedRangeCase("a start equal to the end is accepted",
                () -> DocumentValidation.requireRangeInLine(
                    new IndexPair(INDEX_INSIDE, INDEX_INSIDE), ELEMENT_COUNT, KIND),
                ElementRange.single(INDEX_INSIDE))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptedRangeCases")
    void testARangeInsideTheElementsIsReturned(AcceptedRangeCase testCase) throws Throwable {
        assertThat(testCase.read().get()).isEqualTo(testCase.expected());
    }

    @Test
    void testAnIndexRangeOutsideTheElementsIsRefused() {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .as("start before the first element")
            .isThrownBy(() -> DocumentValidation.requireRangeInLine(new IndexPair(INDEX_BEFORE_FIRST, INDEX_INSIDE), ELEMENT_COUNT, KIND))
            .withMessageContaining(KIND);
        assertThatExceptionOfType(DamagedDocumentException.class)
            .as("end past the last element")
            .isThrownBy(() -> DocumentValidation.requireRangeInLine(new IndexPair(0, ELEMENT_COUNT), ELEMENT_COUNT, KIND))
            .withMessageContaining(KIND);
        assertThatExceptionOfType(DamagedDocumentException.class)
            .as("start after end")
            .isThrownBy(() -> DocumentValidation.requireRangeInLine(new IndexPair(INDEX_AFTER_INSIDE, INDEX_INSIDE), ELEMENT_COUNT, KIND))
            .withMessageContaining(KIND);
    }

    @Test
    void testTrueIsAFlagThatIsSet() throws SAXException {
        DocumentValidation.requireTrue(new TagName("flag"), "true");
    }

    static Stream<ParsedValueCase> parsedValueCases() {
        return Stream.of(
            new ParsedValueCase("an integer that is written is parsed",
                () -> DocumentValidation.parseIntOrThrow(new TagName("count"), String.valueOf(WRITTEN_INT)),
                WRITTEN_INT),
            new ParsedValueCase("a decimal that is written is parsed",
                () -> DocumentValidation.parseDoubleOrThrow(new TagName("width"), String.valueOf(WRITTEN_DOUBLE)),
                WRITTEN_DOUBLE)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("parsedValueCases")
    void testAWrittenNumberIsParsed(ParsedValueCase testCase) throws Throwable {
        assertThat(testCase.parse().get()).isEqualTo(testCase.expected());
    }

    static Stream<RefusedValueCase> refusedValueCases() {
        return Stream.of(
            new RefusedValueCase("a flag that is not true",
                () -> DocumentValidation.requireTrue(new TagName("flag"), "false"), "flag"),
            new RefusedValueCase("an integer that is no number",
                () -> DocumentValidation.parseIntOrThrow(new TagName("count"), "twelve"), "count"),
            refusedDecimal("a decimal that is no number", "wide"),
            refusedDecimal("a decimal that is NaN", "NaN"),
            refusedDecimal("a decimal that is positive infinity", "Infinity"),
            refusedDecimal("a decimal that is negative infinity", "-Infinity")
        );
    }

    private static RefusedValueCase refusedDecimal(String description, String text) {
        return new RefusedValueCase(
            description, () -> DocumentValidation.parseDoubleOrThrow(new TagName("width"), text), "width");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedValueCases")
    void testAValueThatIsNotOfItsKindIsRefused(RefusedValueCase testCase) {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(testCase.read())
            .withMessageContaining(testCase.named());
    }

    @Test
    void testASecondAttachmentOfOneKindIsRefused() {
        var note = marked(crotchet(), new FermataAttachment());

        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> DocumentValidation.refuseSecondAttachment(note, new FermataAttachment()))
            .withMessageContaining(FermataAttachment.class.getSimpleName());
    }

    @Test
    void testAnAttachmentOfAnotherKindIsAccepted() {
        var note = marked(crotchet(), new FermataAttachment());

        assertThatCode(() -> DocumentValidation.refuseSecondAttachment(
            note, new DynamicAttachment(DynamicAttachment.DynamicType.PIANO)))
            .doesNotThrowAnyException();
    }
}
