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

import org.audiveris.proxymusic.Step;

import songscribe.dom.DiatonicPitch;
import songscribe.dom.NoteElement;
import songscribe.dom.PitchClass;
import songscribe.engraving.StaffPosition;
import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;

/**
 * The MusicXML edge of pitch: a {@code <pitch>}'s diatonic {@code <step>} and {@code <octave>}
 * read as a SongScribe staff position, the {@code <step>} written for a pitch class, and the
 * sounding {@code <alter>}.
 *
 * <p>The displayed accidental glyph is recovered on read from {@code <accidental>}, never from
 * {@code <alter>}: a key-altered note has a nonzero {@code <alter>} and no glyph, and a
 * cautionary natural has a glyph and a zero {@code <alter>}. That is why no
 * {@code <alter>}&rarr;{@code Accidental} reverse exists.
 */
final class PitchSpelling {

    private static final MusicXmlLookup<PitchClass, Step> LOOKUP =
        new MusicXmlLookup<>(EnumSet.allOf(PitchClass.class), PitchSpelling::toMusicXml);

    private PitchSpelling() {}

    static StaffPosition staffPositionFor(Step step, int octave) throws DamagedDocumentException {
        var pitchClass = LOOKUP.read(step, new TagName(MusicXmlTags.STEP));
        var staffPositionSp = new DiatonicPitch(pitchClass, octave).staffPosition();

        return new StaffPosition(staffPositionSp);
    }

    static Step toMusicXml(PitchClass pitchClass) {
        return switch (pitchClass) {
            case C -> Step.C;
            case D -> Step.D;
            case E -> Step.E;
            case F -> Step.F;
            case G -> Step.G;
            case A -> Step.A;
            case B -> Step.B;
        };
    }

    /** The alteration the note sounds with, whether or not it shows an accidental. */
    static int soundingAlterFor(NoteElement note) {
        return note.accidentalState().sounding().semitones();
    }
}
