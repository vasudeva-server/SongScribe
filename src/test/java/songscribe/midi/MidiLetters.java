/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.midi;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Attachment;
import songscribe.dom.ElementWrite;
import songscribe.dom.Key;
import songscribe.dom.LineDraft;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElementRun.ElementRange;

import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.StaffElementFactory.note;

/**
 * Builds test songs from the notes A, B and C in a key with no accidentals, and names the letter
 * of a sounding pitch.
 */
final class MidiLetters {

    static final int FIRST_LINE = 0;

    static final int A_POSITION = 0;
    static final int B_POSITION = 2;
    static final int C_POSITION = 4;

    /** The ending over the notes B and C of {@code |: A B :| C}: from index 2 to index 4. */
    static final ElementRange ENDING_OVER_B_AND_C = new ElementRange(2, 4);

    private MidiLetters() {}

    /** A line in a key with no accidentals, populated by {@code populate}. */
    static SongFactory.LineBuilder lineWithoutAccidentals(Consumer<? super LineDraft> populate) {
        return line -> {
            line.line().setKey(Key.NO_ACCIDENTALS);
            populate.accept(line);
        };
    }

    /** A song of {@code lines}, with an ending over {@code ending} of its first line when not null. */
    static Song song(SongFactory.LineBuilder[] lines, @Nullable ElementRange ending) {
        var song = SongFactory.buildSong(lines);

        if (ending != null) {
            addInEdit(song, () -> endingOver(song.getLine(FIRST_LINE), ending));
        }

        return song;
    }

    /** A song of one line, in a key with no accidentals. */
    static Song oneLineSong(Consumer<? super LineDraft> populate) {
        return song(new SongFactory.LineBuilder[] {lineWithoutAccidentals(populate)}, null);
    }

    static NoteElement marked(NoteElement note, Attachment mark) {
        ElementWrite.writeDetached(note, new ElementWrite.PutAttachment(mark));

        return note;
    }

    static NoteElement articulated(NoteElement note, ArticulationType type) {
        ElementWrite.writeDetached(note, new ElementWrite.PutArticulation(new Articulation(type)));

        return note;
    }

    static NoteElement sliding(NoteElement note, Slide slide) {
        ElementWrite.writeDetached(note, new ElementWrite.SetSlide(slide));

        return note;
    }

    /**
     * @return {@code "A"}, {@code "B"} or {@code "C"}
     * @throws AssertionError when no letter has {@code pitch}
     */
    static String letterOf(int pitch) {
        var pitches = Pitches.INSTANCE;

        if (pitch == pitches.a) {
            return "A";
        }

        if (pitch == pitches.b) {
            return "B";
        }

        if (pitch == pitches.c) {
            return "C";
        }

        throw new AssertionError("a note-on at an unexpected pitch: " + pitch);
    }

    /** The pitches of the three letters, read from a song once the test environment is set up. */
    private static final class Pitches {

        static final Pitches INSTANCE = new Pitches();

        final int a;
        final int b;
        final int c;

        private Pitches() {
            var song = song(new SongFactory.LineBuilder[] {
                lineWithoutAccidentals(line -> {
                    line.append(note(A_POSITION));
                    line.append(note(B_POSITION));
                    line.append(note(C_POSITION));
                })
            }, null);
            var line = song.getLine(FIRST_LINE);

            a = ((NoteElement) line.getElement(0)).getPitch();
            b = ((NoteElement) line.getElement(1)).getPitch();
            c = ((NoteElement) line.getElement(2)).getPitch();
        }
    }
}
