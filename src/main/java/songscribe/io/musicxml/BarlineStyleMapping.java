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

import java.util.Map;

import org.audiveris.proxymusic.BackwardForward;
import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementType;

/**
 * Bidirectional lookup table between SongScribe barline/repeat {@link ElementType}s
 * and their MusicXML {@code <bar-style>}, {@code <repeat direction>}, and
 * {@code location} representations.
 *
 * <p>{@code REPEAT_LEFT_RIGHT} is absent from both maps: it is written as a straddling barline
 * pair and recomposed from it, at a higher level.
 */
final class BarlineStyleMapping {

    private static final Map<ElementType, BarlineEntry> FORWARD_MAP = Map.of(
        ElementType.SINGLE_BARLINE,
        new BarlineEntry(BarStyle.REGULAR, null, RightLeftMiddle.RIGHT),
        ElementType.DOUBLE_BARLINE,
        new BarlineEntry(BarStyle.LIGHT_LIGHT, null, RightLeftMiddle.RIGHT),
        ElementType.FINAL_DOUBLE_BARLINE,
        new BarlineEntry(BarStyle.LIGHT_HEAVY, null, RightLeftMiddle.RIGHT),
        ElementType.REPEAT_LEFT,
        new BarlineEntry(BarStyle.HEAVY_LIGHT, BackwardForward.FORWARD, RightLeftMiddle.LEFT),
        ElementType.REPEAT_RIGHT,
        new BarlineEntry(BarStyle.LIGHT_HEAVY, BackwardForward.BACKWARD, RightLeftMiddle.RIGHT)
    );

    // Bar-style alone identifies the element except for light-heavy, which a repeat direction
    // disambiguates (REPEAT_RIGHT has one; FINAL_DOUBLE_BARLINE does not). heavy-light always
    // resolves to REPEAT_LEFT, so REVERSE_MAP_NO_REPEAT covers it alone.

    private static final Map<BarStyle, ElementType> REVERSE_MAP_NO_REPEAT = Map.of(
        BarStyle.REGULAR,     ElementType.SINGLE_BARLINE,
        BarStyle.LIGHT_LIGHT, ElementType.DOUBLE_BARLINE,
        BarStyle.LIGHT_HEAVY, ElementType.FINAL_DOUBLE_BARLINE,
        BarStyle.HEAVY_LIGHT, ElementType.REPEAT_LEFT
    );

    private static final Map<BarStyle, ElementType> REVERSE_MAP_WITH_REPEAT = Map.of(
        BarStyle.LIGHT_HEAVY, ElementType.REPEAT_RIGHT
    );

    private BarlineStyleMapping() {}

    /**
     * Returns {@code null} if the type has no entry (e.g. {@code REPEAT_LEFT_RIGHT}).
     */
    static @Nullable BarlineEntry forElementType(ElementType type) {
        return FORWARD_MAP.get(type);
    }

    /**
     * Returns {@code null} if the combination is not recognized.
     *
     * <p>A non-null {@code repeatDirection} wins: {@code light-heavy + backward} is
     * {@code REPEAT_RIGHT}, not {@code FINAL_DOUBLE_BARLINE}.
     */
    static @Nullable ElementType forBarStyle(BarStyle barStyle, @Nullable BackwardForward repeatDirection) {
        if (repeatDirection != null) {
            var type = REVERSE_MAP_WITH_REPEAT.get(barStyle);

            if (type != null) {
                return type;
            }
        }

        return REVERSE_MAP_NO_REPEAT.get(barStyle);
    }

    record BarlineEntry(
        BarStyle barStyle,
        @Nullable BackwardForward repeatDirection,
        RightLeftMiddle location
    ) {}
}
