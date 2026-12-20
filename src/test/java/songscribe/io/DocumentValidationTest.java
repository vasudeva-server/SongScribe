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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.xml.sax.SAXException;

import songscribe.UnitTest;
import songscribe.dom.AttachmentKind;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.ElementWrite;
import songscribe.dom.FermataAttachment;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static songscribe.dom.StaffElementFactory.crotchet;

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

    @Test
    void testAnIndexRangeInsideTheElementsIsReturned() throws SAXException {
        assertThat(DocumentValidation.requireRangeInLine(new IndexPair(INDEX_INSIDE, LAST_INDEX), ELEMENT_COUNT, KIND))
            .isEqualTo(new ElementRange(INDEX_INSIDE, LAST_INDEX));
    }

    @Test
    void testAPositionInsideTheElementsIsReturnedAsASingleRange() throws SAXException {
        assertThat(DocumentValidation.requirePositionInLine(INDEX_INSIDE, ELEMENT_COUNT, KIND))
            .isEqualTo(ElementRange.single(INDEX_INSIDE));
    }

    @Test
    void testAStartEqualToTheEndIsAccepted() throws SAXException {
        assertThat(DocumentValidation.requireRangeInLine(new IndexPair(INDEX_INSIDE, INDEX_INSIDE), ELEMENT_COUNT, KIND))
            .isEqualTo(ElementRange.single(INDEX_INSIDE));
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

    @Test
    void testAFlagThatIsNotTrueIsRefused() {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> DocumentValidation.requireTrue(new TagName("flag"), "false"))
            .withMessageContaining("flag");
    }

    @Test
    void testAnIntegerThatIsWrittenIsParsed() throws SAXException {
        assertThat(DocumentValidation.parseIntOrThrow(new TagName("count"), String.valueOf(WRITTEN_INT))).isEqualTo(WRITTEN_INT);
    }

    @Test
    void testAnIntegerThatIsNoNumberIsRefused() {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> DocumentValidation.parseIntOrThrow(new TagName("count"), "twelve"))
            .withMessageContaining("count");
    }

    @Test
    void testADecimalThatIsWrittenIsParsed() throws SAXException {
        assertThat(DocumentValidation.parseDoubleOrThrow(new TagName("width"), String.valueOf(WRITTEN_DOUBLE)))
            .isEqualTo(WRITTEN_DOUBLE);
    }

    @Test
    void testADecimalThatIsNoNumberIsRefused() {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> DocumentValidation.parseDoubleOrThrow(new TagName("width"), "wide"))
            .withMessageContaining("width");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("notFiniteDecimals")
    void testADecimalWhoseTextIsNotFiniteIsRefused(String text) {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> DocumentValidation.parseDoubleOrThrow(new TagName("width"), text))
            .withMessageContaining("width");
    }

    @Test
    void testASecondAttachmentOfOneKindIsRefused() throws SAXException {
        var note = crotchet();
        ElementWrite.writeDetached(note, DocumentValidation.uniqueAttachment(note, new FermataAttachment()));

        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> DocumentValidation.uniqueAttachment(note, new FermataAttachment()));
    }

    @Test
    void testAnAttachmentOfAnotherKindIsAccepted() throws SAXException {
        var note = crotchet();
        ElementWrite.writeDetached(note, DocumentValidation.uniqueAttachment(note, new FermataAttachment()));

        ElementWrite.writeDetached(
            note, DocumentValidation.uniqueAttachment(note, new DynamicAttachment(DynamicAttachment.DynamicType.PIANO)));

        assertThat(note.findAttachment(AttachmentKind.FERMATA)).isNotNull();
        assertThat(note.findAttachment(AttachmentKind.DYNAMIC)).isNotNull();
    }

    private static Stream<String> notFiniteDecimals() {
        return Stream.of("NaN", "Infinity", "-Infinity");
    }
}
