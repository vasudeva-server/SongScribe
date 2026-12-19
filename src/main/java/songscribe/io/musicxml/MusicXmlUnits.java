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
package songscribe.io.musicxml;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.xml.sax.SAXException;

import songscribe.dom.Ss;
import songscribe.dom.UserOffset;
import songscribe.io.DocumentValidation;

/**
 * The conversion between staff spaces and MusicXML tenths, and between the two directions that a
 * vertical position points.
 */
final class MusicXmlUnits {

    // The conversion to tenths and the conversion from tenths read this one value, so they cannot
    // disagree.
    static final int TENTHS_PER_STAFF_SPACE = 10;

    // MusicXML tenths are decimal. Two places is enough precision for every position
    // value that SongScribe writes.
    private static final int POSITION_DECIMAL_PLACES = 2;

    private MusicXmlUnits() {}

    /**
     * Rounds to {@value #POSITION_DECIMAL_PLACES} decimal places.
     */
    static BigDecimal ssAsTenths(Ss ss) {
        return BigDecimal.valueOf(ss.value() * MusicXmlUnits.TENTHS_PER_STAFF_SPACE)
            .setScale(POSITION_DECIMAL_PLACES, RoundingMode.HALF_UP);
    }

    /**
     * {@code null} when the shift is zero, which keeps the attribute out of the document.
     */
    static @Nullable BigDecimal horizontalShiftTenths(Ss shift) {
        return shift.value() != 0 ? ssAsTenths(shift) : null;
    }

    /**
     * MusicXML states a position as positive upward, and {@code shift} is positive downward, so
     * the sign changes. {@code null} when the shift is zero, which keeps the attribute out of the
     * document.
     */
    static @Nullable BigDecimal verticalShiftTenths(Ss shift) {
        return shift.value() != 0 ? ssAsTenths(new Ss(-shift.value())) : null;
    }

    /**
     * Never rounds, because a rounded line width would move on every open and save. Refuses a
     * position that is out of the range of a {@code double}.
     *
     * @param tenths {@code null} when the document does not state the position
     * @return {@code null} exactly when {@code tenths} is {@code null}
     */
    static @Nullable Ss statedSs(String tag, @Nullable BigDecimal tenths) throws SAXException {
        if (tenths == null) {
            return null;
        }

        return new Ss(
            DocumentValidation.requireFinite(tag, tenths.doubleValue()) / MusicXmlUnits.TENTHS_PER_STAFF_SPACE);
    }

    /**
     * @return 0 when the document does not state the position
     */
    static Ss horizontalOffset(@Nullable BigDecimal tenths) throws SAXException {
        return offsetSs(MusicXmlTags.ATTR_RELATIVE_X, tenths);
    }

    /**
     * @return positive downward, the opposite of the document; 0 when the document does not state
     *     the position
     */
    static Ss verticalOffset(@Nullable BigDecimal tenths) throws SAXException {
        // Subtract, do not negate: -0.0 is not equal to 0.0 in a record such as UserOffset.
        return new Ss(0 - offsetSs(MusicXmlTags.ATTR_RELATIVE_Y, tenths).value());
    }

    /**
     * In MusicXML, an element that states one end or one bracket of a span moves only that part.
     * Write the offset of a span to each of its elements, or the span is bent and not moved.
     */
    static void writeOffset(
        UserOffset offset,
        Consumer<@Nullable BigDecimal> setRelativeX,
        Consumer<@Nullable BigDecimal> setRelativeY
    ) {
        setRelativeX.accept(horizontalShiftTenths(new Ss(offset.xSs())));
        setRelativeY.accept(verticalShiftTenths(new Ss(offset.ySs())));
    }

    static UserOffset readOffset(@Nullable BigDecimal relativeX, @Nullable BigDecimal relativeY)
        throws SAXException {
        return new UserOffset(horizontalOffset(relativeX).value(), verticalOffset(relativeY).value());
    }

    private static Ss offsetSs(String attribute, @Nullable BigDecimal tenths) throws SAXException {
        var stated = statedSs(attribute, tenths);

        return stated == null ? new Ss(0) : stated;
    }

    static int parseIntOrThrow(String tag, String raw) throws SAXException {
        return DocumentValidation.parseIntOrThrow(tag, raw.trim());
    }

    static double parseDoubleOrThrow(String attr, String raw) throws SAXException {
        return DocumentValidation.parseDoubleOrThrow(attr, raw.trim());
    }
}
