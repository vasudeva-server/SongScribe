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

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Turns the endings, hairpins, beams and trills a reader found into the song's spans, or drops
 * them.
 *
 * <p>The one place a {@link PendingSpan} becomes a span, by the same factory rule the editor and
 * the paste ask. A span that rule refuses is dropped, and nothing is repaired into something the
 * file did not say.
 */
final class SpanLoadPass {

    private static final Logger LOG = LoggerFactory.getLogger(SpanLoadPass.class);

    private SpanLoadPass() {
    }

    /**
     * Adds to {@code song} every pending span that is well formed, and records every one it
     * dropped.
     *
     * <p>A pending span is well formed when its kind's factory ({@link LineJudgedPendingSpan#spanning})
     * accepts its range, judged against the spans already added. A hairpin merges with each
     * hairpin of its kind already there that it overlaps or touches. Of two pending hairpins of
     * opposite kinds that share more than one element, the pass drops the later.
     *
     * @param song         the song being loaded, whose lines hold every pending span
     * @param pendingSpans the hairpins, beams or trills the reader found in {@code song}
     * @effects adds a span to its anchor's line for every pending span not dropped; records to
     *     the load's report, in the order of {@code pendingSpans}, every pending span the pass
     *     dropped, as {@link Spanning.Refused#entryAt} states it on the span's line
     */
    static <S extends Span<?>> void run(Song song, List<? extends LineJudgedPendingSpan<S>> pendingSpans) {
        for (var pending : pendingSpans) {
            place(song, pending, pending.spanning());
        }
    }

    /**
     * Adds to {@code song} every pending ending that is well formed, and records every one it
     * dropped.
     *
     * <p>A pending ending is well formed when {@link Ending#spanning} accepts its range, judged
     * against the endings already added. Of two that share an element, the later in
     * {@code pendingEndings} is dropped. An ending whose split closes no open repeat section is
     * dropped too, such as the later of two back-to-back endings with no repeat opened between
     * them.
     *
     * @param song           the song being loaded, whose lines hold every pending ending
     * @param pendingEndings the endings the reader found in {@code song}
     * @effects adds an ending to its anchor's line for every pending ending not dropped; records
     *     to the load's report, in the order of {@code pendingEndings}, every one dropped, as
     *     {@link Spanning.Refused#entryAt} states it on its line
     */
    static void runEndings(Song song, List<PendingEnding> pendingEndings) {
        // The placement of an ending changes no element, so one set of sections serves them all.
        var sections = RepeatSections.from(song);

        for (var pending : pendingEndings) {
            place(song, pending, pending.spanning(sections));
        }
    }

    private static <S extends Span<?>> void place(Song song, PendingSpan<S> pending, Spanning<S> spanning) {
        switch (spanning) {
            case Spanning.Spanned(var span, _) -> span.addTo();

            case Spanning.Refused<S> refused -> {
                var line = pending.ends().line();
                var range = pending.ends().range();

                LOG.warn("Load pass: dropped an ill-formed span ({}) over elements {}-{} of line {} ({})",
                    refused.heading(), range.begin(), range.end(), line.index(), refused.reason());

                song.report(refused.entryAt(ChangeLines.on(line)));
            }
        }
    }
}
