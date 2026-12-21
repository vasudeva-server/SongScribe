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

import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;

/**
 * The {@code <ending number>} of a volta bracket. One SongScribe ending is written as two
 * voltas, the first bracket and the second.
 */
enum EndingNumber implements XmlToken {
    FIRST("1"),
    SECOND("2");

    private static final MusicXmlLookup<EndingNumber, String> LOOKUP =
        new MusicXmlLookup<>(EnumSet.allOf(EndingNumber.class), EndingNumber::token);

    private final String token;

    EndingNumber(String token) {
        this.token = token;
    }

    /**
     * @throws DamagedDocumentException for a number other than the two that SongScribe writes
     */
    static EndingNumber fromMusicXml(String number) throws DamagedDocumentException {
        return LOOKUP.read(number, new TagName(MusicXmlTags.ENDING));
    }

    @Override
    public String token() {
        return token;
    }
}
