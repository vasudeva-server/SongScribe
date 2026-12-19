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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.stream.Stream;

import org.audiveris.proxymusic.BackwardForward;
import org.audiveris.proxymusic.BarStyle;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.ElementType;
import songscribe.io.DamagedDocumentException;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * {@link BarlineStyleMapping#fromMusicXml} refuses every pair of style and repeat direction that
 * {@link BarlineStyleMapping#toMusicXml} does not write.
 */
class BarlineStyleMappingTest extends UnitTest {

    /** Every single barline and repeat sign; {@code REPEAT_LEFT_RIGHT} is written as a pair of them. */
    private static Stream<ElementType> writtenTypes() {
        return Stream.of(ElementType.values())
            .filter(ElementType::isBar)
            .filter(type -> type != ElementType.REPEAT_LEFT_RIGHT);
    }

    @Test
    void testEveryPairThatIsNotWrittenIsRefused() {
        var written = writtenTypes()
            .map(BarlineStyleMapping::toMusicXml)
            .map(entry -> new StylePair(entry.barStyle(), entry.repeatDirection()))
            .toList();
        var directions = new ArrayList<@Nullable BackwardForward>(Arrays.asList(BackwardForward.values()));
        directions.add(null);

        for (var style : BarStyle.values()) {
            for (var direction : directions) {
                if (!written.contains(new StylePair(style, direction))) {
                    assertThatExceptionOfType(DamagedDocumentException.class)
                        .as("%s with repeat %s", style, direction)
                        .isThrownBy(() -> BarlineStyleMapping.fromMusicXml(style, direction));
                }
            }
        }
    }

    private record StylePair(BarStyle style, @Nullable BackwardForward direction) {}
}
