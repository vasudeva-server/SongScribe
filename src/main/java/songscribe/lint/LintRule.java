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

package songscribe.lint;

import java.util.List;

import songscribe.dom.Script;
import songscribe.dom.Song;

/**
 * A rule the song as it is now must keep. Every breach is an error: there is no severity, and
 * every breach restricts the output of the song.
 *
 * <p>A lint rule only reads the song. Declaration order is the order of the findings on one
 * element in a {@link LintReport}.
 */
public enum LintRule {

    /** Every repeat section is opened and closed exactly once, and none is nested. */
    BALANCED_REPEATS(new BalancedRepeatsCheck()) {
        // Playback cannot follow broken repeats.
        @Override
        boolean blocksPlaybackWithRepeats() {
            return true;
        }
    },

    /** Every element that can bear a syllable is sung in the active script: it holds a lyric, or a tie reaches it. */
    MISSING_LYRIC(new MissingLyricCheck()),

    /** Every Fine stands on a bar before the end of the song and a reference follows it, and every reference follows a Fine. */
    UNBALANCED_FINE(new UnbalancedFineCheck());

    private final LintCheck check;

    LintRule(LintCheck check) {
        this.check = check;
    }

    boolean blocksPlaybackWithRepeats() {
        return false;
    }

    List<LintFinding> check(Song song, Script activeScript) {
        return check.check(song, activeScript);
    }
}
