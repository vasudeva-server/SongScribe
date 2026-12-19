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

import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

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
    void testAnIndexRangeInsideTheElementsIsAccepted() throws SAXException {
        DocumentValidation.requireIndexInRange(0, LAST_INDEX, ELEMENT_COUNT, KIND);
    }

    @Test
    void testAnIndexRangeOutsideTheElementsIsRefused() {
        assertThatExceptionOfType(SAXException.class)
            .as("start before the first element")
            .isThrownBy(() -> DocumentValidation.requireIndexInRange(INDEX_BEFORE_FIRST, INDEX_INSIDE, ELEMENT_COUNT, KIND))
            .withMessageContaining(KIND);
        assertThatExceptionOfType(SAXException.class)
            .as("end past the last element")
            .isThrownBy(() -> DocumentValidation.requireIndexInRange(0, ELEMENT_COUNT, ELEMENT_COUNT, KIND));
        assertThatExceptionOfType(SAXException.class)
            .as("start after end")
            .isThrownBy(() -> DocumentValidation.requireIndexInRange(INDEX_AFTER_INSIDE, INDEX_INSIDE, ELEMENT_COUNT, KIND));
    }

    @Test
    void testOnlyTrueIsAFlagThatIsSet() throws SAXException {
        DocumentValidation.requireTrue("flag", "true");

        assertThatExceptionOfType(SAXException.class)
            .isThrownBy(() -> DocumentValidation.requireTrue("flag", "false"))
            .withMessageContaining("flag");
    }

    @Test
    void testAnIntegerThatIsNoNumberIsRefused() throws SAXException {
        assertThat(DocumentValidation.parseIntOrThrow("count", String.valueOf(WRITTEN_INT))).isEqualTo(WRITTEN_INT);

        assertThatExceptionOfType(SAXException.class)
            .isThrownBy(() -> DocumentValidation.parseIntOrThrow("count", "twelve"))
            .withMessageContaining("count");
    }

    @Test
    void testADecimalThatIsNoFiniteNumberIsRefused() throws SAXException {
        assertThat(DocumentValidation.parseDoubleOrThrow("width", String.valueOf(WRITTEN_DOUBLE)))
            .isEqualTo(WRITTEN_DOUBLE);

        assertThatExceptionOfType(SAXException.class)
            .as("not a number")
            .isThrownBy(() -> DocumentValidation.parseDoubleOrThrow("width", "wide"))
            .withMessageContaining("width");
        assertThatExceptionOfType(SAXException.class)
            .as("a number's text that is not finite")
            .isThrownBy(() -> DocumentValidation.parseDoubleOrThrow("width", "NaN"));
    }
}
