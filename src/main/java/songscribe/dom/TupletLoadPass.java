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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the tuplets a reader found into the song's tuplets, or drops them.
 *
 * <p>The one place a read {@link PendingTuplet} becomes a {@link Tuplet}. A stated ratio is
 * trusted and checked only for self-consistency; an absent one is derived from the beat in
 * effect. Anything that fails is dropped, and nothing is repaired into something the file did
 * not say.
 *
 * <p>It is a pass rather than reader work because the beat at a tuplet's anchor may still be
 * redefined by a tempo change later in the file, so neither reader can judge a tuplet while it
 * parses.
 */
final class TupletLoadPass {

    private TupletLoadPass() {
    }

    /**
     * Adds to {@code song} every pending tuplet that can stand, and records what it did.
     *
     * <p>Each pending tuplet is judged under {@link TupletValidator.Strictness#LENIENT}: the rules
     * on a metronome mark and on a bar or breath mark inside the tuplet constrain creation, not a
     * document that already exists.
     * A stated ratio stands when {@link Tuplet#spanningStated} accepts it, and an absent one is
     * the ratio {@link Tuplet#spanning} derives, each at the beat in effect at the tuplet's anchor.
     * An added tuplet takes the pending tuplet's offset as its
     * {@link OffsetMark#getUserOffset()}.
     * Of two pending tuplets that overlap, the one that is later in document order, or later in
     * {@code pendingTuplets} when both start on one note, replaces the other when it can stand, and
     * the one replaced is reported.
     *
     * @param song           the song to add the tuplets to, immediately after parsing and before
     *                       it is installed
     * @param pendingTuplets the tuplets the reader found in {@code song}
     * @effects leaves a {@link Tuplet} on its anchor's line for every pending tuplet neither
     *     dropped nor replaced; records to the load's report, in document order, every pending
     *     tuplet the pass dropped and every one it updated, that is, added with a derived ratio;
     *     records one replaced, with {@link ChangeReason.General#REPLACED}, at the place in that
     *     order of the one that replaces it; a pending tuplet added with its stated ratio and not
     *     replaced is not recorded
     */
    static void run(Song song, List<PendingTuplet> pendingTuplets) {
        var startLineIndex = song.firstNonEmptyLineIndex();

        if (startLineIndex == null) {
            return;
        }

        var byAnchor = new IdentityHashMap<StaffElement, List<PendingTuplet>>();

        for (var pending : pendingTuplets) {
            byAnchor.computeIfAbsent(pending.ends().anchor(), _ -> new ArrayList<>()).add(pending);
        }

        for (var sited : TupletValidator.sitesFrom(
            song, new ElementLocation(startLineIndex, 0), (line, index) -> pendingAnchoredAt(byAnchor, line, index))
        ) {
            place(song, sited);
        }
    }

    private static void place(Song song, TupletValidator.Sited<PendingTuplet> sited) {
        var pending = sited.tuplet();
        var site = sited.site();
        var grade = pending.grade();
        var statedRatio = pending.statedRatio();
        var spanning = statedRatio == null
            ? Tuplet.spanning(site, grade, TupletValidator.Strictness.LENIENT)
            : Tuplet.spanningStated(site, grade, statedRatio, TupletValidator.Strictness.LENIENT);

        switch (spanning) {
            case Spanning.Refused<Tuplet> refused -> song.report(refused.entryAt(ChangeLines.on(site.line())));

            case Spanning.Spanned(var tuplet, _) -> {
                tuplet.setUserOffset(pending.offset());
                tuplet.addTo();

                if (statedRatio == null) {
                    song.report(RecordedChange.tupletUpdated(site.line(), tuplet));
                }
            }
        }
    }

    private static List<TupletValidator.Anchored<PendingTuplet>> pendingAnchoredAt(
        Map<StaffElement, List<PendingTuplet>> byAnchor, Line line, int index
    ) {
        return byAnchor.getOrDefault(line.getElement(index), List.of()).stream()
            .map(pending -> new TupletValidator.Anchored<>(pending, pending.ends().range().end()))
            .toList();
    }
}
