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

import songscribe.dom.Ss;
import songscribe.dom.UserOffset;
import songscribe.io.DamagedDocumentException;
import songscribe.io.DocumentValidation;
import songscribe.io.TagName;

/**
 * The conversion between staff spaces and MusicXML tenths, and between the two directions that a
 * vertical position points.
 */
final class MusicXmlUnits {

    // The conversion to tenths and the conversion from tenths read this one value, so they cannot
    // disagree.
    static final int TENTHS_PER_STAFF_SPACE = 10;

    static final BigDecimal EXACT_TENTHS_PER_STAFF_SPACE = BigDecimal.valueOf(TENTHS_PER_STAFF_SPACE);

    // MusicXML tenths are decimal. Two places is enough precision for every position
    // value that SongScribe writes.
    static final int POSITION_DECIMAL_PLACES = 2;

    private MusicXmlUnits() {}

    /**
     * Rounds to {@value #POSITION_DECIMAL_PLACES} decimal places.
     */
    static BigDecimal ssAsTenths(Ss ss) {
        return BigDecimal.valueOf(ss.value() * MusicXmlUnits.TENTHS_PER_STAFF_SPACE)
            .setScale(POSITION_DECIMAL_PLACES, RoundingMode.HALF_UP);
    }

    /**
     * For a distance that must not move on a save and a reopen.
     *
     * @param ss finite, and not negative zero
     * @invariant {@link #statedSs} reads the result as a distance equal to {@code ss}
     */
    static BigDecimal ssAsExactTenths(Ss ss) {
        // A product of doubles would change the last bit of some distances.
        return BigDecimal.valueOf(ss.value()).multiply(EXACT_TENTHS_PER_STAFF_SPACE);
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
     * Refuses a position that is out of the range of a {@code double}.
     *
     * @param tenths {@code null} when the document does not state the position
     * @return {@code null} exactly when {@code tenths} is {@code null}
     * @invariant a distance that {@link #ssAsExactTenths} wrote is read as a distance equal to it, so a
     *     margin does not move on a save and a reopen
     */
    static @Nullable Ss statedSs(TagName tag, @Nullable BigDecimal tenths) throws DamagedDocumentException {
        if (tenths == null) {
            return null;
        }

        // The division comes before the conversion, because a quotient of doubles would change the last
        // bit of some distances.
        return new Ss(
            DocumentValidation.requireFinite(tag, tenths.divide(EXACT_TENTHS_PER_STAFF_SPACE).doubleValue()));
    }

    /**
     * @return 0 when the document does not state the position
     */
    static Ss horizontalOffset(@Nullable BigDecimal tenths) throws DamagedDocumentException {
        return offsetSs(new TagName(MusicXmlTags.ATTR_RELATIVE_X), tenths);
    }

    /**
     * @return positive downward, the opposite of the document; 0 when the document does not state
     *     the position
     */
    static Ss verticalOffset(@Nullable BigDecimal tenths) throws DamagedDocumentException {
        // Subtract, do not negate: -0.0 is not equal to 0.0 in a record such as UserOffset.
        return new Ss(0 - offsetSs(new TagName(MusicXmlTags.ATTR_RELATIVE_Y), tenths).value());
    }

    /**
     * In MusicXML, an element that states one end or one bracket of a span moves only that part.
     * Write the offset of a span to each of its elements, or the span is bent and not moved.
     */
    static void writeOffset(UserOffset offset, Consumer<RelativeTenths> setRelative) {
        setRelative.accept(
            new RelativeTenths(horizontalShiftTenths(offset.xSs()), verticalShiftTenths(offset.ySs())));
    }

    static UserOffset readOffset(RelativeTenths relative) throws DamagedDocumentException {
        return new UserOffset(horizontalOffset(relative.x()), verticalOffset(relative.y()));
    }

    private static Ss offsetSs(TagName attribute, @Nullable BigDecimal tenths) throws DamagedDocumentException {
        var stated = statedSs(attribute, tenths);

        return stated == null ? new Ss(0) : stated;
    }
}
