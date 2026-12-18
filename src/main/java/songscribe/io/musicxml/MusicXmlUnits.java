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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import songscribe.dom.Ss;
import songscribe.dom.UserOffset;
import songscribe.io.DocumentValidation;

final class MusicXmlUnits {

    private static final Logger LOG = LoggerFactory.getLogger(MusicXmlUnits.class);

    static final int DIVISIONS = NoteTypeMapping.DIVISIONS;

    // The MusicXML spec requires positive measure numbers.
    static final int FIRST_MEASURE_NUMBER = 1;

    // MusicXML tenths are decimal. Two places is enough precision for every position
    // value that SongScribe writes.
    private static final int POSITION_DECIMAL_PLACES = 2;

    // A staff position is half a staff space.
    static final int TENTHS_PER_STAFF_POSITION = MusicXmlTags.TENTHS_PER_STAFF_SPACE / 2;

    // The usual length of a stem, 3.5 staff spaces, from the notehead up to the tip.
    static final int GRACE_STEM_EXTENSION_TENTHS = 35;

    static final int MIDDLE_LINE_TO_TOP_LINE_TENTHS = 2 * MusicXmlTags.TENTHS_PER_STAFF_SPACE;

    // <staff-distance> is write-forward: SongScribe's single-staff model has no
    // inter-staff spacing, so a zero distance is emitted and ignored on read.
    static final String STAFF_DISTANCE_TENTHS = "0";

    private MusicXmlUnits() {}

    /**
     * Rounds to {@value #POSITION_DECIMAL_PLACES} decimal places.
     */
    static BigDecimal ssAsTenths(double ss) {
        return BigDecimal.valueOf(ss * MusicXmlTags.TENTHS_PER_STAFF_SPACE)
            .setScale(POSITION_DECIMAL_PLACES, RoundingMode.HALF_UP);
    }

    /**
     * {@code null} when the shift is zero, which keeps the attribute out of the document.
     */
    static @Nullable BigDecimal horizontalShiftTenths(Ss shift) {
        return shift.value() != 0 ? ssAsTenths(shift.value()) : null;
    }

    /**
     * MusicXML states a position as positive upward, and {@code shiftSs} is positive downward, so
     * the sign changes. {@code null} when the shift is zero, which keeps the attribute out of the
     * document.
     */
    static @Nullable BigDecimal verticalShiftTenths(double shiftSs) {
        return shiftSs != 0 ? ssAsTenths(-shiftSs) : null;
    }

    /**
     * Never rounds, because a rounded line width would move on every open and save. Refuses a
     * position that is out of the range of a {@code double}.
     *
     * @param tenths null when the document does not state the position
     * @return null when {@code tenths} is null
     */
    static @Nullable Double statedSs(String tag, @Nullable BigDecimal tenths) throws SAXException {
        if (tenths == null) {
            return null;
        }

        return DocumentValidation.requireFinite(LOG, tag, tenths.doubleValue()) / MusicXmlTags.TENTHS_PER_STAFF_SPACE;
    }

    /**
     * @return 0 when the document does not state the position
     */
    static Ss horizontalOffset(@Nullable BigDecimal tenths) throws SAXException {
        return new Ss(offsetSs(MusicXmlTags.ATTR_RELATIVE_X, tenths));
    }

    /**
     * @return positive downward, the opposite of the document; 0 when the document does not state
     *     the position
     */
    static double verticalOffsetSs(@Nullable BigDecimal tenths) throws SAXException {
        // Subtract, do not negate: -0.0 is not equal to 0.0 in a record such as UserOffset.
        return 0 - offsetSs(MusicXmlTags.ATTR_RELATIVE_Y, tenths);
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
        setRelativeY.accept(verticalShiftTenths(offset.ySs()));
    }

    static UserOffset readOffset(@Nullable BigDecimal relativeX, @Nullable BigDecimal relativeY)
        throws SAXException {
        return new UserOffset(horizontalOffset(relativeX).value(),verticalOffsetSs(relativeY));
    }

    private static double offsetSs(String attribute, @Nullable BigDecimal tenths) throws SAXException {
        var stated = statedSs(attribute, tenths);

        return stated == null ? 0 : stated;
    }

    static int parseIntOrThrow(String tag, String raw) throws SAXException {
        return DocumentValidation.parseIntOrThrow(LOG, tag, raw.trim());
    }

    static double parseDoubleOrThrow(String attr, String raw) throws SAXException {
        return DocumentValidation.parseDoubleOrThrow(LOG, attr, raw.trim());
    }
}
