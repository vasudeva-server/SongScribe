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

import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.DocumentMutation;
import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;

/**
 * The rule that no barline or repeat stands first in the song.
 *
 * <p>The song's terminal is exempt. A song with no other element holds only its terminal, and
 * that song is valid.
 *
 * <p>The rule holds when a load settles and when an edit's modification bracket closes; it does
 * not hold between the mutations of an edit, where a deletion can leave a barline first.
 *
 * <p>The rule judges the song across lines, because a deletion that empties the first line, or
 * removes it, passes the start of the song to the next line.
 */
final class SongStartRule implements ModificationRule {

    /**
     * {@inheritDoc}
     *
     * @effects when {@code batch} holds a deletion, removes the barlines and repeats that stand
     *     first in the song, as {@link #removeLeadingBars} states, into the same bracket as the
     *     deletion
     */
    @Override
    public void apply(Song song, List<Mutation> batch) {
        if (batch.stream().anyMatch(SongStartRule::canExposeLeadingBar)) {
            removeLeadingBars(song);
        }
    }

    /**
     * Removes each barline or repeat that stands first in {@code song}, until its first element is
     * neither or is its terminal, and records what it removed.
     *
     * @param song the song to settle, with an open bracket or a load session to report into
     * @invariant afterwards no barline or repeat but the song's terminal stands first in
     *     {@code song}
     * @invariant the song's terminal is never removed
     * @invariant every element left on the song's lines sounds in the key it sounded in before
     *     the call
     * @effects a key change that sits behind a removed barline or repeat is removed with it, and its key
     *     becomes the line's own key; where several stand first, the line's own key is
     *     that of the last key change removed. No other line's key moves and no key change is
     *     stranded
     * @effects a span with an endpoint on a removed element, such as an ending that starts on the
     *     barline, is removed with it
     * @effects records to the report one entry per line it removed barlines or repeats from, naming that line
     *     and whether the removal moved a key, in line order, each before the entries of the spans
     *     its removal takes
     */
    static void removeLeadingBars(Song song) {
        var lineIndex = song.firstNonEmptyLineIndex();

        // A line left empty passes the start of the song to the next non-empty line, whose own
        // leading barlines then stand first.
        while (lineIndex != null && song.getLine(lineIndex).removeLeadingBars()) {
            lineIndex = song.firstNonEmptyLineIndex();
        }
    }

    /**
     * No default arm, so a new mutation type does not compile until it is decided here.
     */
    private static boolean canExposeLeadingBar(Mutation mutation) {
        return switch (mutation) {
            case ElementDeletion _ -> true;
            case LineDeletion _ -> true;
            case ElementInsertion _ -> false;
            case ElementReplacement _ -> false;
            case ElementModification _ -> false;
            case LineInsertion _ -> false;
            case LineKeyChange _ -> false;
            case SpanAddition _ -> false;
            case SpanRemoval _ -> false;
            case TieAddition _ -> false;
            case TieRemoval _ -> false;
            case AccidentalRestamp _ -> false;
            case DocumentMutation _ -> false;
        };
    }
}
