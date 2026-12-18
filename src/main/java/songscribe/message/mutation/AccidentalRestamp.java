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

package songscribe.message.mutation;

import java.util.List;

import songscribe.dom.AccidentalState;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;

/**
 * The chain walk's restamp of one note's accidental state. The chain walk is its only creator,
 * through {@link #stamping}; a notator's accidental edit is an {@link ElementModification}.
 *
 * <p>{@link #note()} is the live note on {@link #line()}, never a clone, because every other record
 * that holds the note must stay valid after replay.
 *
 * <p>A final class and not a record, because a record's canonical constructor cannot be less
 * accessible than the record (JLS §8.10.4), and only {@link #stamping} may read {@link #before()}
 * from the note, which makes it the note's state before the stamp by construction.
 */
public final class AccidentalRestamp implements LineScopedMutation {

    private final Line line;
    private final NoteElement note;
    private final AccidentalState before;
    private final AccidentalState after;

    private AccidentalRestamp(Line line, NoteElement note, AccidentalState before, AccidentalState after) {
        this.line = line;
        this.note = note;
        this.before = before;
        this.after = after;
    }

    /**
     * Requires that {@code note} is on {@code line} and that {@code stamped} is not yet written on
     * it, because the note's state at this call is what undo restores.
     */
    public static AccidentalRestamp stamping(Line line, NoteElement note, AccidentalState stamped) {
        return new AccidentalRestamp(line, note, note.accidentalState(), stamped);
    }

    @Override
    public Line line() {
        return line;
    }

    public NoteElement note() {
        return note;
    }

    public AccidentalState before() {
        return before;
    }

    public AccidentalState after() {
        return after;
    }

    @Override
    public List<Mutation> inverse() {
        return List.of(new AccidentalRestamp(line, note, after, before));
    }
}
