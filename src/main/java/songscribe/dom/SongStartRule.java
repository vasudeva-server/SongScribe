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

import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.FontChange;
import songscribe.message.mutation.LayoutChange;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.LyricsChange;
import songscribe.message.mutation.MetadataChange;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;

/**
 * The rule that no barline stands first in the song.
 *
 * <p>The song's terminal is exempt. A song with no other element holds only its terminal, and
 * that song is valid.
 *
 * <p>A removed barline's key change moves onto the line: a barline removed from the song start
 * takes the mid-line key change behind it with it, and that key becomes the own key of the line,
 * so every element after the pair sounds in the key it did before.
 *
 * <p>The rule holds when a load settles and when an edit's modification bracket closes; it does
 * not hold between the mutations of an edit, where a deletion can leave a barline first.
 *
 * <p>The rule judges the song across lines, because a deletion that empties the first line, or removes
 * it, passes the start of the song to the next line.
 */
final class SongStartRule implements ModificationRule {

    /**
     * {@inheritDoc}
     *
     * @effects when {@code batch} holds a deletion, removes the barlines that stand first in the
     *     song, as {@link #removeLeadingBars} states, into the same bracket as the
     *     deletion
     */
    @Override
    public void apply(Song song, List<Mutation> batch) {
        if (batch.stream().anyMatch(SongStartRule::canExposeLeadingBar)) {
            removeLeadingBars(song);
        }
    }

    /**
     * Removes each barline that stands first in {@code song}, until its first element is not a
     * barline or is its terminal, and records what it removed.
     *
     * @param song the song to settle, with an open bracket or a load session to report into
     * @return how many barlines it removed
     * @invariant afterwards no barline but the song's terminal stands first in {@code song}
     * @invariant the song's terminal is never removed
     * @invariant every element left on the song's lines sounds in the key it sounded in before
     *     the call
     * @effects a key change that sits behind a removed barline is removed with it, and its key
     *     becomes the line's own key; where several barlines stand first, the line's own key is
     *     that of the last key change removed. No other line's key moves and no key change is
     *     stranded
     * @effects a span with an endpoint on a removed element, such as an ending that starts on the
     *     barline, is removed with it
     * @effects records to the report one entry per line it removed barlines from, naming that line
     *     and whether the removal moved a key, in line order, each before the entries of the spans
     *     its removal takes
     */
    static int removeLeadingBars(Song song) {
        var removedCount = 0;

        // A line left empty passes the start of the song to the next non-empty line, whose own
        // leading barlines then stand first.
        for (var lineIndex = song.firstNonEmptyLineIndex(); lineIndex != null;
             lineIndex = song.firstNonEmptyLineIndex()) {

            var removedFromLine = song.getLine(lineIndex).removeLeadingBars();

            if (removedFromLine == 0) {
                break;
            }

            removedCount += removedFromLine;
        }

        return removedCount;
    }

    /**
     * No default arm, so a new mutation type does not compile until it is decided here.
     */
    private static boolean canExposeLeadingBar(Mutation mutation) {
        return switch (mutation) {
            case ElementDeletion deletion -> true;
            case LineDeletion deletion -> true;
            case ElementInsertion insertion -> false;
            case ElementReplacement replacement -> false;
            case ElementModification modification -> false;
            case LineInsertion insertion -> false;
            case LineKeyChange change -> false;
            case SpanAddition addition -> false;
            case SpanRemoval removal -> false;
            case TieAddition addition -> false;
            case TieRemoval removal -> false;
            case MetadataChange change -> false;
            case FontChange change -> false;
            case LayoutChange change -> false;
            case LyricsChange change -> false;
        };
    }
}
