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

/**
 * The MusicXML element names, attribute names and fixed values that the code reads or writes
 * by name rather than through the proxymusic object graph.
 */
final class MusicXmlTags {

    private MusicXmlTags() {}

    /**
     * The minimum version the reader accepts; older documents are rejected.
     */
    static final String VERSION_VALUE = "4.0";

    static final String SCORE_PARTWISE = "score-partwise";

    static final String NOTE        = "note";
    static final String DOT         = "dot";
    static final String ACCENT      = "accent";
    static final String STACCATO    = "staccato";
    static final String BREATH_MARK = "breath-mark";
    static final String FALLOFF     = "falloff";
    static final String NORMAL_DOT  = "normal-dot";
    static final String WAVY_LINE   = "wavy-line";

    static final String METRONOME          = "metronome";
    static final String PER_MINUTE         = "per-minute";
    static final String METRONOME_NOTE     = "metronome-note";
    static final String METRONOME_RELATION = "metronome-relation";

    static final String SOFTWARE = "software";
    static final String SUPPORTS = "supports";

    static final String PAGE_WIDTH = "page-width";

    static final String CREDIT_TYPE  = "credit-type";
    static final String CREDIT_WORDS = "credit-words";

    static final String ATTR_VERSION    = "version";
    static final String ATTR_RELATIVE_X = "relative-x";
    static final String ATTR_RELATIVE_Y = "relative-y";
    static final String ATTR_FONT_SIZE  = "font-size";

    // The wedge @number is always "1" (only one hairpin is ever open at a time); the ending
    // @number is "1" for the first volta bracket and "2" for the second.
    static final String NUMBER_1 = "1";
    static final String NUMBER_2 = "2";

    static final String ACCIDENTAL = "accidental";
    static final String BEAM       = "beam";
    static final String STEM       = "stem";
}
