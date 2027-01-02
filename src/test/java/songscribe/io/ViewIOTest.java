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
package songscribe.io;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.font.FontKey;

import static org.assertj.core.api.Assertions.assertThat;

class ViewIOTest extends UnitTest {

    private static final int TITLE_SIZE_IN_PIXELS = 32;

    private static final int TITLE_SIZE_IN_POINTS = 20;

    private static final int LYRICS_SIZE_IN_PIXELS = 18;

    private static final int LYRICS_SIZE_IN_POINTS = 11;

    @Test
    void testTheFontSizesOfALegacyViewAreReadAsDocumentPixels() {
        var reader = new ViewIO.ViewReader();

        read(reader, "titlefontsize", TITLE_SIZE_IN_PIXELS);
        read(reader, "lyricsfontsize", LYRICS_SIZE_IN_PIXELS);

        var fonts = reader.getDocumentFonts();
        assertThat(fonts.get(FontKey.TITLE).size().points()).isEqualTo(TITLE_SIZE_IN_POINTS);
        assertThat(fonts.get(FontKey.LYRICS).size().points()).isEqualTo(LYRICS_SIZE_IN_POINTS);
    }

    private static void read(ViewIO.ViewReader reader, String tag, int number) {
        var text = Integer.toString(number).toCharArray();

        reader.startElement11(tag);
        reader.characters(text, 0, text.length);
        reader.endElement11(tag);
    }
}
