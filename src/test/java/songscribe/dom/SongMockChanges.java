/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.dom;

import songscribe.message.mutation.Mutation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.AdditionalAnswers.answerVoid;

/**
 * Stubs the change route of a mocked {@link Song}, which only code in this package can name.
 */
public final class SongMockChanges {

    private SongMockChanges() {
    }

    /**
     * Makes {@code songMock} run the mutator of every change a line posts to it. An unstubbed mock
     * would swallow the mutator, so the change under test would never happen.
     *
     * @param songMock a Mockito mock of {@link Song}
     */
    public static void runEveryChange(Song songMock) {
        doAnswer(answerVoid((Mutation mutation, Runnable mutator) -> mutator.run()))
            .when(songMock).applyChange(any(Mutation.class), any(Runnable.class));
    }
}
