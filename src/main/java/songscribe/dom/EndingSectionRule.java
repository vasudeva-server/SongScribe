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
 * The section rule of {@link Ending} ({@link Ending#closesOpenSection}): an ending whose split
 * an edit or a load repair leaves closing no open section is removed.
 * <p>
 * The rule judges every ending in the song, not only those on the lines the batch touched: an
 * edit on one line can open or close the section of an ending any number of lines later, and a
 * line inserted or deleted goes through no span sweep.
 */
final class EndingSectionRule implements ModificationRule {

    /**
     * {@inheritDoc}
     *
     * @effects when {@code batch} holds a mutation that can change a repeat section, removes
     *     every ending in the song whose split closes no open repeat section, and reports each
     *     removal with {@link ChangeReason.General#ENDING_NO_OPEN_SECTION}
     */
    @Override
    public void apply(Song song, List<Mutation> batch) {
        if (batch.stream().noneMatch(EndingSectionRule::canChangeSections)) {
            return;
        }

        removeEndingsWithoutOpenSection(song);
    }

    /**
     * A modification bracket is open on {@code song}, or {@code song} is in a load. Each ending
     * removed is reported with {@link ChangeReason.General#ENDING_NO_OPEN_SECTION}.
     */
    static void removeEndingsWithoutOpenSection(Song song) {
        // Removing an ending changes no element, so one model stays true for the whole run.
        var sections = RepeatSections.from(song);

        for (var line : song.getLines()) {
            for (var ending : List.copyOf(line.spanRegistry().findEndings())) {
                if (!Ending.closesOpenSection(sections, line, ending.getSplitIndex())) {
                    ending.removeReported(ChangeReason.General.ENDING_NO_OPEN_SECTION);
                }
            }
        }
    }

    /**
     * No default arm, so a new mutation type does not compile until it is decided here.
     */
    private static boolean canChangeSections(Mutation mutation) {
        return switch (mutation) {
            case ElementInsertion _ -> true;
            case ElementDeletion _ -> true;
            case ElementReplacement _ -> true;
            case ElementModification _ -> true;
            case LineInsertion _ -> true;
            case LineDeletion _ -> true;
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
