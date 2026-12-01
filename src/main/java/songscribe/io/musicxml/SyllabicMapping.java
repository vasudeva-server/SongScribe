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

import org.audiveris.proxymusic.StartStopContinue;
import org.jspecify.annotations.Nullable;

import songscribe.dom.Lyric;

/**
 * Lookup table between SongScribe lyric values and their MusicXML {@code <syllabic>} text
 * content / {@code <extend type>} attribute values.
 *
 * <p>{@link Lyric.Extend#NONE} has <b>no</b> MusicXML value: it is the absence of an
 * {@code <extend>} child, and {@link #forExtendType} never produces it.
 */
final class SyllabicMapping {

    static final String SYLLABIC_SINGLE = "single";
    static final String SYLLABIC_BEGIN  = "begin";
    static final String SYLLABIC_MIDDLE = "middle";
    static final String SYLLABIC_END    = "end";

    private SyllabicMapping() {}

    static String forSyllabic(Lyric.Syllabic syllabic) {
        return switch (syllabic) {
            case SINGLE -> SYLLABIC_SINGLE;
            case BEGIN -> SYLLABIC_BEGIN;
            case MIDDLE -> SYLLABIC_MIDDLE;
            case END -> SYLLABIC_END;
        };
    }

    /**
     * The writer writes {@code <syllabic>} for every syllable, so an unrecognized token means a
     * damaged file.
     *
     * @throws MusicXmlReader.InvalidFormatException if {@code token} is none of the four values
     */
    static boolean continuesWord(String token) throws MusicXmlReader.InvalidFormatException {
        return switch (token) {
            case SYLLABIC_BEGIN, SYLLABIC_MIDDLE -> true;
            case SYLLABIC_SINGLE, SYLLABIC_END -> false;
            default -> throw new MusicXmlReader.InvalidFormatException(
                "Unrecognized <syllabic> token '" + token + "'");
        };
    }

    static StartStopContinue forCarrierEnd(Lyric.Carrier.End end) {
        return switch (end) {
            case CONTINUES -> StartStopContinue.CONTINUE;
            case STOPS -> StartStopContinue.STOP;
        };
    }

    /**
     * An absent type defaults to {@link Lyric.Extend#START}, as for a legacy self-closed
     * {@code <extend/>}.
     */
    static Lyric.Extend forExtendType(@Nullable StartStopContinue type) {
        if (type == null) {
            return Lyric.Extend.START;
        }

        return switch (type) {
            case START -> Lyric.Extend.START;
            case STOP -> Lyric.Extend.STOP;
            case CONTINUE -> Lyric.Extend.CONTINUE;
        };
    }
}
