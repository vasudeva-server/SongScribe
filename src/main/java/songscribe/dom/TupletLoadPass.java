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

/**
 * Turns the tuplets a reader found into the song's tuplets, or drops them.
 *
 * <p>The one place a read {@link PendingTuplet} becomes a {@link Tuplet}. A stated ratio is
 * trusted and checked only for self-consistency; an absent one is derived from the beat in
 * effect. Anything that fails is dropped, and no ratio is repaired into one the file did not say.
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
     * <p>Each pending tuplet is judged under {@link TupletValidator.Strictness#LENIENT}: a mark, a
     * bar or a breath mark that it cannot hold is taken out, and is no reason to drop it.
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
     * @effects no element of an added tuplet after its first has a tempo change or a beat change;
     *     each one removed is recorded with
     *     {@link ChangeReason.General#METRONOME_MARK_INSIDE_TUPLET}
     */
    static void run(Song song, List<PendingTuplet> pendingTuplets) {
        var byAnchor = new IdentityHashMap<StaffElement, List<PendingTuplet>>();

        for (var pending : pendingTuplets) {
            byAnchor.computeIfAbsent(pending.ends().anchor(), _ -> new ArrayList<>()).add(pending);
        }

        var tempoMap = TempoMap.from(song);

        for (var line : song.getLines()) {
            for (var element : line.getElements()) {
                for (var pending : byAnchor.getOrDefault(element, List.of())) {
                    var site = new Tuplet.Site(line, pending.ends().range(), tempoMap);

                    if (place(song, pending, site) && removeForbiddenMarks(song, site)) {
                        tempoMap = TempoMap.from(song);
                    }
                }
            }
        }
    }

    /**
     * @return whether the tuplet was added
     */
    private static boolean place(Song song, PendingTuplet pending, Tuplet.Site site) {
        var grade = pending.grade();
        var statedRatio = pending.statedRatio();
        var spanning = statedRatio == null
            ? Tuplet.spanning(site, grade, TupletValidator.Strictness.LENIENT)
            : Tuplet.spanningStated(site, grade, statedRatio, TupletValidator.Strictness.LENIENT);

        return switch (spanning) {
            case Spanning.Refused<Tuplet> refused -> {
                song.report(refused.entryAt(ChangeLines.on(site.line())));

                yield false;
            }

            case Spanning.Spanned(var tuplet, _) -> {
                tuplet.setUserOffset(pending.offset());
                tuplet.addTo();

                if (statedRatio == null) {
                    song.report(RecordedChange.tupletUpdated(site.line(), tuplet));
                }

                yield true;
            }
        };
    }

    /**
     * @param site the site of an added tuplet
     * @return whether a mark was removed, which makes the site's tempo map out of date
     */
    private static boolean removeForbiddenMarks(Song song, Tuplet.Site site) {
        var line = site.line();
        var range = site.range();
        var removed = false;

        for (var index = range.begin(); index <= range.end(); index++) {
            var mark = line.getElement(index).findAttachment(AttachmentKind.METRONOME);

            if (mark != null && Tuplet.forbidsMetronomeMarkAt(range, index)) {
                MetronomeMarks.remove(
                    song,
                    new TempoMap.PlacedMark(new ElementLocation(line.index(), index), mark),
                    ChangeReason.General.METRONOME_MARK_INSIDE_TUPLET);
                removed = true;
            }
        }

        return removed;
    }
}
