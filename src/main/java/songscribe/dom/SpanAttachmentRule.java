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

import songscribe.message.mutation.Mutation;

/**
 * Keeps out of a span the mark that it cannot hold, after an edit and in a load: a text dynamic
 * between the ends of a hairpin, and a fermata inside a tuplet.
 */
final class SpanAttachmentRule implements ModificationRule {

    /**
     * {@inheritDoc}
     *
     * @effects afterwards, no element of a line that {@code batch} touched
     *     ({@link ModificationRule#touchedLines}) that stands between the two ends of a hairpin
     *     has a text dynamic
     * @effects reports each dynamic removed, with
     *     {@link ChangeReason.General#DYNAMIC_INSIDE_HAIRPIN}
     * @effects afterwards, no element of a tuplet on a line that {@code batch} touched, its two
     *     ends included, has a fermata
     * @effects reports each fermata removed, with
     *     {@link ChangeReason.General#FERMATA_INSIDE_TUPLET}
     */
    @Override
    public void apply(Song song, List<Mutation> batch) {
        for (var line : ModificationRule.touchedLines(song, batch)) {
            removeForbiddenAttachments(song, line);
        }
    }

    /**
     * A modification bracket is open on {@code song}, or {@code song} is in a load. Each attachment
     * removed is reported.
     */
    static void removeForbiddenAttachments(Song song, Line line) {
        var spans = line.spanRegistry();

        for (var hairpin : spans.findSpans(Hairpin.class)) {
            report(song, line, hairpin.removeInteriorDynamics(), ChangeReason.General.DYNAMIC_INSIDE_HAIRPIN);
        }

        for (var tuplet : spans.findSpans(Tuplet.class)) {
            report(song, line, tuplet.removeFermatas(), ChangeReason.General.FERMATA_INSIDE_TUPLET);
        }
    }

    private static void report(Song song, Line line, List<Attachment> removed, ChangeReason reason) {
        for (var attachment : removed) {
            song.report(RecordedChange.attachmentRemoved(line, attachment, reason));
        }
    }
}
