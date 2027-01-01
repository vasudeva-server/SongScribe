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
 * by name rather than through the proxymusic object graph, or names in a refusal.
 */
final class MusicXmlTags {

    private MusicXmlTags() {}

    /** The MusicXML version the writer writes, and the oldest the reader accepts. */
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

    static final String WORK            = "work";
    static final String MOVEMENT_NUMBER = "movement-number";
    static final String MOVEMENT_TITLE  = "movement-title";
    static final String IDENTIFICATION  = "identification";
    static final String ENCODING        = "encoding";
    static final String SOFTWARE        = "software";
    static final String SUPPORTS        = "supports";

    static final String MISCELLANEOUS = "miscellaneous";

    static final String DEFAULTS      = "defaults";
    static final String PAGE_LAYOUT   = "page-layout";
    static final String PAGE_HEIGHT   = "page-height";
    static final String PAGE_WIDTH    = "page-width";
    static final String LEFT_MARGIN   = "left-margin";
    static final String RIGHT_MARGIN  = "right-margin";
    static final String TOP_MARGIN    = "top-margin";
    static final String BOTTOM_MARGIN = "bottom-margin";
    static final String WORD_FONT     = "word-font";
    static final String LYRIC_FONT    = "lyric-font";

    static final String CREDIT       = "credit";
    static final String CREDIT_TYPE  = "credit-type";
    static final String CREDIT_WORDS = "credit-words";

    static final String ATTR_VERSION     = "version";
    static final String ATTR_RELATIVE_X  = "relative-x";
    static final String ATTR_RELATIVE_Y  = "relative-y";
    static final String ATTR_FONT_FAMILY = "font-family";
    static final String ATTR_FONT_SIZE   = "font-size";
    static final String ATTR_NUMBER      = "number";

    static final String ACCIDENTAL = "accidental";
    static final String BEAM       = "beam";
    static final String STEM       = "stem";

    static final String STEP           = "step";
    static final String TYPE           = "type";
    static final String NORMAL_TYPE    = "normal-type";
    static final String BEAT_UNIT      = "beat-unit";
    static final String METRONOME_TYPE = "metronome-type";
    static final String BAR_STYLE      = "bar-style";
    static final String WEDGE          = "wedge";
    static final String ENDING         = "ending";
    static final String SYLLABIC       = "syllabic";
    static final String DYNAMICS       = "dynamics";
    static final String FIFTHS         = "fifths";

    static final String END_LINE       = "end-line";
    static final String OTHER_NOTATION = "other-notation";

    /** The text of the {@code <other-notation>} that states a line start of the lyrics. */
    static final String LYRIC_LINE_START = "lyric-line-start";
}
