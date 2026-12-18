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

import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.Mutation;

/**
 * The recording policy of a {@link Song}: what a change to the song leaves behind — an undo entry,
 * a {@link songscribe.message.notification.SongDidChangeNotification}, a report entry, or
 * nothing.
 *
 * <p>A song holds one session at a time, and the session decides which policy every change
 * follows:
 *
 * <ul>
 * <li>{@link EditSession} is the policy of a song open for editing: a change is recorded into a
 * modification bracket, and the outermost bracket delivers the edit as one undo entry with its
 * report.
 * <li>{@link LoadSession} is the policy of a song being built from a file: a change records
 * nothing for undo and posts nothing, and every reported change goes into the one report of the
 * load.
 * </ul>
 */
sealed abstract class ModificationSession permits EditSession, LoadSession {

    abstract boolean isReplaying();

    abstract boolean repairsItself();

    abstract void withoutMutationTracking(Runnable body);

    abstract void withModification(Runnable body);

    abstract void withModification(OpName label, Runnable body);

    abstract EditOutcome edit(@Nullable OpName label, Runnable body);

    abstract <T> EditAnswer<T> editForResult(Supplier<T> body);

    abstract void whenAccepted(Runnable followUp);

    abstract void applyChange(Mutation mutation, Runnable mutator);

    /**
     * Opens the record of writes to {@code element}, which must be made between this call and
     * {@link ElementWriteRecord#finish}: an element write's record holds a snapshot from before
     * the writes and one from after them, so it can only be taken around them. When the session
     * records and no edit is open, this throws {@link IllegalStateException}, and the caller must
     * then write nothing.
     */
    abstract ElementWriteRecord beginWrite(Line line, int index, StaffElement element, Set<ElementField> fields);

    abstract void report(RecordedChange change);

    /** The record of an element write, opened by {@link #beginWrite}. */
    @FunctionalInterface
    interface ElementWriteRecord {

        /** Does nothing when the session records nothing. */
        ElementWriteRecord UNRECORDED = _ -> {};

        /**
         * Requires that the writes have been made. When the session records, the finished record
         * enters the open edit and is then passed to {@code recorded}; otherwise nothing happens.
         */
        void finish(Consumer<ElementModification> recorded);
    }
}
