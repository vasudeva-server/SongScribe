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

import java.util.HashMap;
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

    // Derived from FORWARD_MAP so that the reader accepts exactly the pairs the writer emits.
    private static final Map<StyleKey, ElementType> REVERSE_MAP = buildReverseMap();

    private BarlineStyleMapping() {}

    private static Map<StyleKey, ElementType> buildReverseMap() {
        var reverse = new HashMap<StyleKey, ElementType>();

        for (var entry : FORWARD_MAP.entrySet()) {
            var barline = entry.getValue();
            reverse.put(new StyleKey(barline.barStyle(), barline.repeatDirection()), entry.getKey());
        }

        return Map.copyOf(reverse);
    }

    /**
     * @throws IllegalArgumentException for {@code REPEAT_LEFT_RIGHT} or a type that is not a
     *     barline; the caller writes {@code REPEAT_LEFT_RIGHT} as a {@code REPEAT_RIGHT} and a
     *     {@code REPEAT_LEFT}
     */
    static BarlineEntry forElementType(ElementType type) {
        var entry = FORWARD_MAP.get(type);

        if (entry == null) {
            throw new IllegalArgumentException("No single MusicXML barline for " + type);
        }

        return entry;
    }

    /**
     * @throws InvalidFormatException for a pair that SongScribe does not write
     */
    static ElementType forBarStyle(BarStyle barStyle, @Nullable BackwardForward repeatDirection)
        throws InvalidFormatException {
        var type = REVERSE_MAP.get(new StyleKey(barStyle, repeatDirection));

        if (type == null) {
            throw new InvalidFormatException(
                "Unrecognised <bar-style> '" + barStyle.value() + "' with repeat " + repeatDirection);
        }

        return type;
    }

    private record StyleKey(BarStyle barStyle, @Nullable BackwardForward repeatDirection) {}

    record BarlineEntry(
        BarStyle barStyle,
        @Nullable BackwardForward repeatDirection,
        RightLeftMiddle location
    ) {}
}
