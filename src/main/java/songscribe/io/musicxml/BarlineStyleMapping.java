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
import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;

/**
 * Bidirectional lookup table between SongScribe barline/repeat {@link ElementType}s
 * and their MusicXML {@code <bar-style>}, {@code <repeat direction>}, and
 * {@code location} representations.
 *
 * <p>{@code REPEAT_LEFT_RIGHT} is absent from the table: it is written as a straddling barline
 * pair and recomposed from it, at a higher level.
 */
final class BarlineStyleMapping {

    private static final Map<ElementType, BarlineEntry> WRITING_TABLE = Map.of(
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

    private static final MusicXmlLookup<ElementType, StyleKey> LOOKUP =
        new MusicXmlLookup<>(WRITING_TABLE.keySet(), type -> toMusicXml(type).styleKey());

    private BarlineStyleMapping() {}

    /**
     * @param type a single barline or a repeat sign. {@code REPEAT_LEFT_RIGHT} is not one: the
     *     caller writes it as a {@code REPEAT_RIGHT} and a {@code REPEAT_LEFT}.
     */
    static BarlineEntry toMusicXml(ElementType type) {
        var entry = WRITING_TABLE.get(type);

        if (entry == null) {
            throw new IllegalArgumentException("No single MusicXML barline for " + type);
        }

        return entry;
    }

    /**
     * @param repeatDirection {@code null} when the barline carries no {@code <repeat>}
     * @throws DamagedDocumentException for a pair that SongScribe never writes, whether the style is
     *     one it never writes or a written style with a repeat direction it never gives it
     */
    static ElementType fromMusicXml(BarStyle barStyle, @Nullable BackwardForward repeatDirection)
        throws DamagedDocumentException {
        return LOOKUP.read(new StyleKey(barStyle, repeatDirection), new TagName(MusicXmlTags.BAR_STYLE));
    }

    private record StyleKey(BarStyle barStyle, @Nullable BackwardForward repeatDirection) {}

    /** @param repeatDirection {@code null} when the barline carries no {@code <repeat>} */
    record BarlineEntry(
        BarStyle barStyle,
        @Nullable BackwardForward repeatDirection,
        RightLeftMiddle location
    ) {

        private StyleKey styleKey() {
            return new StyleKey(barStyle, repeatDirection);
        }
    }
}
