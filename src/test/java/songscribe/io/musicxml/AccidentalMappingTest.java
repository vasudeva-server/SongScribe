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

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;

import org.audiveris.proxymusic.AccidentalValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.io.DamagedDocumentException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * {@link AccidentalMapping#fromMusicXml} reads the two glyphs that earlier versions wrote for the
 * retired natural-flat and natural-sharp, and refuses every glyph that no version wrote.
 */
class AccidentalMappingTest extends UnitTest {

    /**
     * The clause of {@link AccidentalMapping#fromMusicXml}: a natural-flat reads as a flat and a
     * natural-sharp as a sharp.
     */
    private static final Map<AccidentalValue, Accidental> RETIRED_GLYPHS = Map.of(
        AccidentalValue.NATURAL_FLAT, Accidental.FLAT,
        AccidentalValue.NATURAL_SHARP, Accidental.SHARP);

    @ParameterizedTest
    @EnumSource(Accidental.class)
    void testNoWrittenGlyphIsReportedRetired(Accidental accidental) {
        assertThat(AccidentalMapping.isRetired(AccidentalMapping.toMusicXml(accidental))).isFalse();
    }

    @Test
    void testARetiredGlyphReadsAsItsAccidentalAndIsReportedRetired() throws DamagedDocumentException {
        for (var retired : RETIRED_GLYPHS.entrySet()) {
            assertThat(AccidentalMapping.fromMusicXml(retired.getKey())).isSameAs(retired.getValue());
            assertThat(AccidentalMapping.isRetired(retired.getKey())).isTrue();
        }
    }

    @Test
    void testEveryOtherGlyphIsRefused() {
        var known = new HashSet<>(RETIRED_GLYPHS.keySet());
        Arrays.stream(Accidental.values()).map(AccidentalMapping::toMusicXml).forEach(known::add);

        for (var glyph : AccidentalValue.values()) {
            if (!known.contains(glyph)) {
                assertThatExceptionOfType(DamagedDocumentException.class)
                    .as("%s", glyph)
                    .isThrownBy(() -> AccidentalMapping.fromMusicXml(glyph));
            }
        }
    }
}
