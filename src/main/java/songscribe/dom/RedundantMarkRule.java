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
 * The redundant-mark rule, kept by every edit: no element holds a tempo change or beat change that
 * leaves the beat and the speed as they were, as {@link TempoMap#redundantMarks()} defines one. An
 * edit can make a mark redundant by changing the song's tempo, by changing or removing another
 * mark, by deleting an element that holds a mark, or by changing a repeat bar.
 * <p>
 * The rule judges the whole song, not only the lines the edit touched, because a mark's effect
 * reaches every element after it. It runs after every other rule, because a rule before it can
 * delete an element that holds a mark.
 */
final class RedundantMarkRule implements ModificationRule {

    /**
     * {@inheritDoc}
     *
     * @effects afterwards, {@code song} holds no redundant mark, as
     *     {@link RedundantMarks#removeAll} states, and each removal is in the open bracket
     * @effects reports one {@link RecordedChange#redundantMarkRemoved} entry for each removed mark
     */
    @Override
    public void apply(Song song, List<Mutation> batch, ChangeReport.Builder report) {
        RedundantMarks.removeAll(song);
    }
}
