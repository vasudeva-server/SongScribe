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
package songscribe.dom;

import songscribe.smufl.SMuFLGlyph;

/**
 * A beat unit is a note value with at most one dot, which is the whole domain a tempo or a beat
 * change can name.
 *
 * <p>The constants are declared longest first: the tempo and beat-change dialogs list their
 * combos straight from {@link #values()}.
 */
public enum BeatUnit {
    SEMI_BREVE(NoteValue.WHOLE, false),
    MINIM_DOTTED(NoteValue.HALF, true),
    MINIM(NoteValue.HALF, false),
    CROTCHET_DOTTED(NoteValue.QUARTER, true),
    CROTCHET(NoteValue.QUARTER, false),
    QUAVER_DOTTED(NoteValue.EIGHTH, true),
    QUAVER(NoteValue.EIGHTH, false);

    /**
     * Public because {@link #binaryDivisionRootTicks}'s contract names it.
     */
    public static final int DOTTED_BEAT_PARTS = 3;

    private final NoteValue noteValue;
    private final boolean dotted;

    BeatUnit(NoteValue noteValue, boolean dotted) {
        this.noteValue = noteValue;
        this.dotted = dotted;
    }

    public NoteValue noteValue() {
        return noteValue;
    }

    public boolean dotted() {
        return dotted;
    }

    /**
     * @return the note alone; the dot of a dotted unit is a glyph of its own
     */
    public SMuFLGlyph metronomeGlyph() {
        return switch (this) {
            case SEMI_BREVE -> SMuFLGlyph.MET_NOTE_WHOLE;
            case MINIM, MINIM_DOTTED -> SMuFLGlyph.MET_NOTE_HALF_UP;
            case CROTCHET, CROTCHET_DOTTED -> SMuFLGlyph.MET_NOTE_QUARTER_UP;
            case QUAVER, QUAVER_DOTTED -> SMuFLGlyph.MET_NOTE_8TH_UP;
        };
    }

    /**
     * @return the note alone, its stem up; the dot of a dotted unit is a glyph of its own
     */
    public SMuFLGlyph noteGlyph() {
        return switch (this) {
            case SEMI_BREVE -> SMuFLGlyph.NOTE_WHOLE;
            case MINIM, MINIM_DOTTED -> SMuFLGlyph.NOTE_HALF_UP;
            case CROTCHET, CROTCHET_DOTTED -> SMuFLGlyph.NOTE_QUARTER_UP;
            case QUAVER, QUAVER_DOTTED -> SMuFLGlyph.NOTE_8TH_UP;
        };
    }

    /**
     * This unit's length in ticks: the value's length, plus half again when dotted.
     *
     * @return the length in ticks, at {@link NoteValue#TICKS_PER_QUARTER}
     * @invariant the result is an exact integer for every unit — the shortest dotted unit is a
     *     dotted eighth, and an eighth is an even number of ticks
     */
    public int ticks() {
        var ticks = noteValue.ticks();

        if (dotted) {
            ticks += ticks / 2;
        }

        return ticks;
    }

    /**
     * The longest length this beat halves from: itself, or for a dotted beat one of its
     * {@value #DOTTED_BEAT_PARTS} parts. Exact for every unit.
     */
    public int binaryDivisionRootTicks() {
        var ticks = ticks();

        return dotted ? ticks / DOTTED_BEAT_PARTS : ticks;
    }
}
