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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ChainedAccidental.ChainType;
import songscribe.engraving.StaffPosition;

/**
 * The chain walk: the one statement of how the notes of a song decide their accidental
 * states, and the only thing that constructs a {@link ChainedAccidental}. A walk over the live
 * song after a recorded change and a walk over a projection of an edit that has not landed
 * both come here, so an edit's preview and its result cannot disagree about a note.
 *
 * <p>A chain is the notes at one staff position from an anchor up to, and not including, the
 * next anchor or cancel at that position or the next key change. It crosses barlines, repeats and
 * line breaks, and its notes need not be adjacent. The walk changes what is written on a note,
 * never what the note sounds.
 */
public final class AccidentalChain {

    private AccidentalChain() {
    }

    public record Restamp(Line line, NoteElement note, ChainedAccidental state) {

        /**
         * Records nothing; a caller inside a modification bracket records it as a
         * {@link songscribe.message.mutation.AccidentalRestamp}.
         */
        public void stamp() {
            note.stamp(state);
        }

        /**
         * Package-private so that code outside this package stamps provisionally only through
         * {@link ProvisionalStamps}, which guarantees the restore.
         *
         * @return holds the note's state before the stamp, to put back with
         *     {@link ProvisionalStamp#restore}
         */
        ProvisionalStamp stampProvisionally() {
            var provisional = new ProvisionalStamp(this, note.accidentalState());
            stamp();
            return provisional;
        }
    }

    /**
     * A stamp that no recorded change holds.
     *
     * @param prior the note's state before the stamp
     */
    public record ProvisionalStamp(Restamp restamp, AccidentalState prior) {

        public boolean changesDrawnAccidental() {
            return prior.drawn() != restamp.state().drawn();
        }

        /** Records nothing. */
        void restore() {
            restamp.note().restoreAccidentalState(prior);
        }
    }

    /**
     * Decides every note {@code edit} can reach in {@code song}, under the rule in {@link ChainedAccidental}'s class Javadoc.
     *
     * <p>Every note in the edited range that is {@code Chosen} or {@code Adopting} is decided,
     * so a caller that applies the result leaves no such note on the line.
     *
     * @param song the song the edit has landed in
     * @param edit the edit, in {@code song}'s coordinates
     * @return the restamps, in song order, so that applying them left to right leaves every
     *     note stamped as decided; empty when no note's state changes
     * @invariant every restamp names a note {@code song} holds, on the live line it is on
     * @invariant no restamp names a note before the edit's start
     */
    public static List<Restamp> walk(Song song, ChainEdit edit) {
        return walk(new AccidentalScanView.Live(song), edit);
    }

    /**
     * Decides every note {@code edit} can reach in {@code view}, under the rule in {@link ChainedAccidental}'s class Javadoc.
     *
     * @param view the song the edit has landed in, or a projection of it as the edit will
     *             leave it
     * @param edit the edit, in {@code view}'s coordinates
     * @return the restamps, as {@link #walk(Song, ChainEdit)} answers them
     * @invariant every restamp names a note {@code view} holds, on the live line it is on or
     *     is about to land on
     */
    static List<Restamp> walk(AccidentalScanView view, ChainEdit edit) {
        // A removal at the end of the song, or of its last line, starts one past every element.
        var first = existingAtOrAfter(view, edit.start());
        return (first == null) ? List.of() : new Walk(view, edit, first).run();
    }

    /**
     * As {@link #walk(AccidentalScanView, ChainEdit)}, for changes that belong to one edit. Touches no
     * note.
     *
     * @param edits each in {@code view}'s coordinates; one that inserts notes that are
     *              {@code Chosen} or {@code Adopting} stands before every other, because the walk of a
     *              later one can read what those notes sound
     * @return names each note at most once
     */
    static List<Restamp> walk(AccidentalScanView view, List<ChainEdit> edits) {
        var stamps = new ArrayList<ProvisionalStamp>();

        try {
            for (var edit : edits) {
                // Each walk finds the notes that the walks before it decided already stamped, so it
                // decides none of them again.
                for (var restamp : walk(view, edit)) {
                    stamps.add(restamp.stampProvisionally());
                }
            }
        } finally {
            stamps.reversed().forEach(ProvisionalStamp::restore);
        }

        return stamps.stream().map(ProvisionalStamp::restamp).toList();
    }

    /** Null at the end of the song. */
    private static @Nullable Cursor existingAtOrAfter(AccidentalScanView view, Cursor cursor) {
        var lineIndex = cursor.lineIndex();
        var index = cursor.index();

        while ((lineIndex < view.lineCount()) && (index >= view.run(lineIndex).elementCount())) {
            lineIndex++;
            index = 0;
        }

        return (lineIndex < view.lineCount()) ? new Cursor(lineIndex, index) : null;
    }

    /**
     * Decides every note in {@code song}, for the load pass: walks from the song's first
     * element, and again from every key change and every line with its own key, each walk
     * reaching the next key change so that it decides every note up to there.
     *
     * @param song the song to decide
     * @return the restamps, in song order, so that applying them left to right leaves every
     *     note in the song stamped as decided
     * @invariant afterwards every {@code Chosen} or {@code Adopting} note in {@code song} has a
     *     restamp
     */
    public static List<Restamp> walkSong(Song song) {
        var view = new AccidentalScanView.Live(song);
        var restamps = new ArrayList<Restamp>();

        for (var lineIndex = 0; lineIndex < view.lineCount(); lineIndex++) {
            if ((lineIndex == 0) || (view.ownKey(lineIndex) != null)) {
                restamps.addAll(walk(view, ChainEdit.rekeyingFrom(new Cursor(lineIndex, 0))));
            }

            var run = view.run(lineIndex);

            for (var index = 0; index < run.elementCount(); index++) {
                if (run.getElement(index) instanceof KeyChangeElement) {
                    restamps.addAll(walk(view, ChainEdit.rekeyingFrom(new Cursor(lineIndex, index))));
                }
            }
        }

        return restamps;
    }

    private static final class Walk {

        private final AccidentalScanView view;
        private final Cursor rangeStart;
        private final Cursor rangeEnd;
        private final @Nullable Cursor spanEnd;
        private final Cursor firstWalked;
        private final boolean reachesNextKeyChange;
        private final Map<StaffPosition, Accidental> inForce = new HashMap<>();
        private final Set<StaffPosition> open;
        private final List<Restamp> restamps = new ArrayList<>();
        private Key key;
        private boolean inForceIsKey = false;
        private @Nullable StaffElement previous;

        Walk(AccidentalScanView view, ChainEdit edit, Cursor firstWalked) {
            this.view = view;
            this.firstWalked = firstWalked;
            rangeStart = edit.start();
            rangeEnd = edit.end();
            spanEnd = firstUnskippedAtOrAfter(rangeEnd);
            reachesNextKeyChange = (edit.reach() == ChainEdit.Reach.TO_NEXT_KEY_CHANGE);
            open = new HashSet<>(edit.vacated());
            key = keyBefore(rangeStart);
            previous = previousBefore(rangeStart);
        }

        List<Restamp> run() {
            var cursor = firstWalked;
            var nextLineToEnter = (rangeStart.index() == 0) ? rangeStart.lineIndex() : rangeStart.lineIndex() + 1;

            while (cursor != null) {
                // The cursor visits elements only, so a line with no elements is entered here too:
                // its own key still holds for the lines that inherit it.
                for (; nextLineToEnter <= cursor.lineIndex(); nextLineToEnter++) {
                    if (!enterLine(nextLineToEnter)) {
                        return restamps;
                    }
                }

                var element = view.run(cursor.lineIndex()).getElement(cursor.index());

                if (element instanceof KeyChangeElement keyChange) {
                    if (keyEndsWalk(cursor)) {
                        break;
                    }

                    rekey(keyChange.getKey());
                } else if (element instanceof NoteElement note) {
                    decide(cursor, note);
                }

                if (!skipped(element)) {
                    previous = element;
                }

                if (stopsAfter(cursor)) {
                    break;
                }

                cursor = existingAtOrAfter(cursor.next());
            }

            return restamps;
        }

        /**
         * @return false when the line's own key ends the walk
         */
        private boolean enterLine(int lineIndex) {
            previous = null;

            var ownKey = view.ownKey(lineIndex);

            if (ownKey == null) {
                return true;
            }

            if (keyEndsWalk(new Cursor(lineIndex, 0))) {
                return false;
            }

            rekey(ownKey);
            return true;
        }

        /**
         * A key at the edit's start or inside its range is part of the edit, so the walk decides
         * under it; a later key ends what is in force, so nothing past it depends on the edit.
         */
        private boolean keyEndsWalk(Cursor keyAt) {
            return (keyAt.compareTo(rangeStart) > 0) && !inRange(keyAt);
        }

        private void decide(Cursor cursor, NoteElement note) {
            var position = note.getStaffPosition();
            var state = note.accidentalState();
            var current = inForceAt(position);
            var sounding = (state instanceof AccidentalState.Adopting) ? current : state.sounding();
            var stamped = (state instanceof ChainedAccidental);
            var decided = !stamped || open.contains(position) || reachesNextKeyChange || inSpan(cursor);

            if (decided) {
                var type = ChainType.decide(sounding, current, key.alterationAt(position), intervenes(position));
                var stored = (state instanceof ChainedAccidental chained) ? chained.type() : null;

                if (stored != type) {
                    restamps.add(new Restamp(view.line(cursor.lineIndex()), note, new ChainedAccidental(sounding, type)));
                }

                if (stamped) {
                    open.remove(position);
                } else {
                    open.add(position);
                }
            }

            inForce.put(position, sounding);
        }

        private boolean intervenes(StaffPosition position) {
            var before = previous;

            if (before == null) {
                return true;
            }

            if (before instanceof NoteElement other) {
                return !other.getStaffPosition().equals(position);
            }

            return before.getType().intervenesInChain();
        }

        private boolean stopsAfter(Cursor cursor) {
            if (reachesNextKeyChange || !open.isEmpty()) {
                return false;
            }

            var end = (spanEnd != null) ? spanEnd : rangeEnd;
            return cursor.compareTo(end) >= 0;
        }

        private boolean inSpan(Cursor cursor) {
            return inRange(cursor) || cursor.equals(spanEnd);
        }

        private boolean inRange(Cursor cursor) {
            return cursor.compareTo(rangeEnd) < 0;
        }

        private void rekey(Key newKey) {
            key = newKey;
            inForce.clear();
            inForceIsKey = true;
        }

        private Accidental inForceAt(StaffPosition position) {
            var found = inForce.get(position);

            if (found != null) {
                return found;
            }

            var seeded = inForceIsKey ? keyAlterationFor(position) : inForceBeforeStart(position);
            inForce.put(position, seeded);

            return seeded;
        }

        private Accidental inForceBeforeStart(StaffPosition position) {
            var lineIndex = rangeStart.lineIndex();
            var index = rangeStart.index() - 1;

            while (true) {
                var run = view.run(lineIndex);

                for (; index >= 0; index--) {
                    var element = run.getElement(index);

                    if (element.getType().endsAccidentalsInForce()) {
                        return keyAlterationFor(position);
                    }

                    if ((element instanceof NoteElement note) && note.getStaffPosition().equals(position)) {
                        return note.accidentalState().sounding();
                    }
                }

                if ((lineIndex == 0) || (view.ownKey(lineIndex) != null)) {
                    return keyAlterationFor(position);
                }

                lineIndex--;
                index = view.run(lineIndex).elementCount() - 1;
            }
        }

        private Accidental keyAlterationFor(StaffPosition position) {
            return key.alterationAt(position);
        }

        /**
         * Read wholly from the view: a projection can move the key a line starts in.
         */
        private Key keyBefore(Cursor cursor) {
            return view.keyBefore(cursor);
        }

        private @Nullable StaffElement previousBefore(Cursor cursor) {
            var run = view.run(cursor.lineIndex());

            for (var index = cursor.index() - 1; index >= 0; index--) {
                var element = run.getElement(index);

                if (!skipped(element)) {
                    return element;
                }
            }

            return null;
        }

        private @Nullable Cursor firstUnskippedAtOrAfter(Cursor cursor) {
            var found = existingAtOrAfter(cursor);

            while ((found != null) && skipped(view.run(found.lineIndex()).getElement(found.index()))) {
                found = existingAtOrAfter(found.next());
            }

            return found;
        }

        private @Nullable Cursor existingAtOrAfter(Cursor cursor) {
            return AccidentalChain.existingAtOrAfter(view, cursor);
        }

        private static boolean skipped(StaffElement element) {
            return element.getType().isTransparentInChain();
        }
    }
}
