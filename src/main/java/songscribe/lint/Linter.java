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

import songscribe.dom.Script;
import songscribe.dom.Song;

/**
 * Gives the current {@link LintReport} of one song.
 *
 * <p>EDT only, by contract; reads the song only.
 */
public final class Linter {

    private record Linted(LintReport report, int revision, Script activeScript) {

        static Linted of(Song song, Script activeScript) {
            return new Linted(LintReport.of(song, activeScript), song.getRevision(), activeScript);
        }

        boolean isCurrent(Song song, Script shownScript) {
            return revision == song.getRevision() && activeScript == shownScript;
        }
    }

    private final Song song;

    private Linted linted;

    /**
     * @param activeScript the script the score shows
     */
    public Linter(Song song, Script activeScript) {
        this.song = song;
        linted = Linted.of(song, activeScript);
    }

    /**
     * Answers the same instance while {@link Song#getRevision} and {@code activeScript} are
     * unchanged.
     *
     * @param activeScript the script the score shows
     */
    public LintReport getReport(Script activeScript) {
        if (!linted.isCurrent(song, activeScript)) {
            linted = Linted.of(song, activeScript);
        }

        return linted.report();
    }
}
