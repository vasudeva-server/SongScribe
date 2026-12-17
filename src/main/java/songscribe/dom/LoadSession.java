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

import java.util.EnumSet;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.Mutation;

/**
 * The recording policy of a load: a change applies and records nothing for undo, nothing is
 * posted, and every reported change goes into the load's report, in the order reported.
 *
 * <p>A modification bracket groups nothing in a load, so a bracket runs its body and nothing
 * else, every edit is accepted, and no bracket is required. A load is not a suspension: a
 * suspension nested in a load still reports into the load's report.
 */
final class LoadSession extends ModificationSession {

    private final Song song;

    private final ChangeReport.Builder report = new ChangeReport.Builder();

    LoadSession(Function<LoadSession, Song> newSong) {
        song = newSong.apply(this);
    }

    Song song() {
        return song;
    }

    ChangeReport buildReport() {
        return report.build();
    }

    @Override
    boolean isReplaying() {
        return false;
    }

    @Override
    boolean recordsChanges() {
        return false;
    }

    @Override
    boolean repairsItself() {
        return false;
    }

    @Override
    void withoutMutationTracking(Runnable body) {
        body.run();
    }

    @Override
    void withModification(Runnable body) {
        body.run();
    }

    @Override
    void withModification(String label, Runnable body) {
        body.run();
    }

    @Override
    EditOutcome edit(@Nullable String label, Runnable body) {
        body.run();
        return EditOutcome.ACCEPTED;
    }

    @Override
    <T> EditAnswer<T> editForResult(@Nullable String label, Supplier<T> body) {
        return new EditAnswer.Accepted<>(body.get());
    }

    @Override
    void whenAccepted(Runnable followUp) {
        followUp.run();
    }

    @Override
    void applyChange(Mutation mutation, Runnable mutator) {
        mutator.run();
    }

    @Override
    @Nullable ElementModification modifyElement(
        Line line, int index, EnumSet<ElementField> fields, Runnable mutator) {

        mutator.run();
        return null;
    }

    @Override
    void report(RecordedChange change) {
        report.record(change);
    }
}
