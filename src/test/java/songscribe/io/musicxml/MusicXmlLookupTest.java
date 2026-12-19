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

import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/** A table that writes two values as one MusicXML value cannot be read back, so it fails to build. */
class MusicXmlLookupTest extends UnitTest {

    private static final String SHARED_VALUE = "shared";

    private enum Written { FIRST, SECOND }

    @Test
    void testATableThatWritesTwoValuesAlikeFailsToBuild() {
        assertThatIllegalStateException()
            .isThrownBy(() -> new MusicXmlLookup<>(EnumSet.allOf(Written.class), value -> SHARED_VALUE));
    }
}
