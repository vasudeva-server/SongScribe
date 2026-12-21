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

import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeLines;
import songscribe.dom.Line;
import songscribe.dom.MarkDamage;
import songscribe.dom.RecordedChange;
import songscribe.dom.Song;

/**
 * A damaged mark does not refuse the document: it is dropped, the notes it sat on are kept, and
 * the user is told what was dropped.
 */
final class DroppedMarks {

    private static final Logger LOG = LoggerFactory.getLogger(DroppedMarks.class);

    private final Song song;

    DroppedMarks(Song song) {
        this.song = song;
    }

    void dropDamaged(ChangeHeading heading, MarkDamage damage, ChangeLines where) {
        var entry = RecordedChange.damagedMark(heading, damage, where);
        LOG.warn("Dropping a damaged mark: {}", entry);
        song.report(entry);
    }

    /**
     * @param pending {@code null} when no mark awaits its element
     */
    void dropPending(ChangeHeading heading, MarkDamage damage, @Nullable Unbound<?> pending) {
        if (pending != null) {
            dropDamaged(heading, damage, ChangeLines.on(pending.line()));
        }
    }

    /**
     * Drops {@code pending} as a duplicate of {@code mark}, which then awaits the element instead.
     *
     * @param pending   {@code null} when no mark awaits its element
     * @param headingOf the heading the dropped mark is reported under, from the dropped mark itself
     */
    <P, T> Unbound<T> replacePending(
            @Nullable Unbound<P> pending, Function<? super P, ChangeHeading> headingOf, T mark, Line line) {
        if (pending != null) {
            dropDamaged(headingOf.apply(pending.mark()), MarkDamage.DUPLICATE, ChangeLines.on(pending.line()));
        }

        return new Unbound<>(mark, line);
    }
}
