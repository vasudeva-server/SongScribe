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
 * A damaged mark does not refuse the document: the reader drops it, keeps the notes it sat on,
 * reports it through {@link Song#report} and reads on, so a file damaged in one mark still opens
 * and the user sees what was dropped. Each mark is reported as it is met.
 */
final class DroppedMarks {

    private static final Logger LOG = LoggerFactory.getLogger(DroppedMarks.class);

    private final Song song;

    DroppedMarks(Song song) {
        this.song = song;
    }

    /**
     * @param where {@code null} when the file puts the mark before its first line
     */
    void dropDamaged(ChangeHeading heading, MarkDamage damage, @Nullable ChangeLines where) {
        var entry = RecordedChange.damagedMark(heading, damage, where);
        LOG.warn("Dropping a damaged mark: {}", entry);
        song.report(entry);
    }

    /**
     * @param pending {@code null} when no mark awaits its element
     */
    void dropPending(ChangeHeading heading, MarkDamage damage, @Nullable Unbound<?> pending) {
        if (pending != null) {
            dropDamaged(heading, damage, on(pending.line()));
        }
    }

    /**
     * @return {@code null} when {@code line} is {@code null}
     */
    static @Nullable ChangeLines on(@Nullable Line line) {
        return line == null ? null : ChangeLines.on(line);
    }
}
