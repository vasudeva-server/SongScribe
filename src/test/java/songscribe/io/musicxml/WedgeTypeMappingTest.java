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

import org.audiveris.proxymusic.WedgeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.Hairpin;

import static org.assertj.core.api.Assertions.assertThat;

/** The wedge type written for a hairpin kind reads back as that kind, and a {@code stop} starts no hairpin. */
class WedgeTypeMappingTest extends UnitTest {

    @ParameterizedTest
    @EnumSource(Hairpin.Kind.class)
    void testEveryHairpinKindReadsBackFromItsWedgeType(Hairpin.Kind kind) throws InvalidFormatException {
        assertThat(WedgeTypeMapping.wedgeKind(WedgeTypeMapping.wedgeType(kind))).isSameAs(kind);
    }

    @Test
    void testAStopStartsNoHairpin() throws InvalidFormatException {
        assertThat(WedgeTypeMapping.wedgeKind(WedgeType.STOP)).isNull();
    }
}
