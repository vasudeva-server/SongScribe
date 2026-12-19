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

import songscribe.UnitTest;
import songscribe.io.DamagedDocumentException;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/** A {@code continue} wedge, which SongScribe never writes, is refused. */
class WedgeTypeMappingTest extends UnitTest {

    @Test
    void testAContinueIsRefused() {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> WedgeTypeMapping.fromMusicXml(WedgeType.CONTINUE));
    }
}
