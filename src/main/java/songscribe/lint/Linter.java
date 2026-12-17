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

import org.jspecify.annotations.Nullable;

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

    /** {@code null} until the first {@link #getReport}. */
    private @Nullable Linted linted = null;

    public Linter(Song song) {
        this.song = song;
    }

    /**
     * Answers the same instance while {@link Song#getRevision} and {@code activeScript} are
     * unchanged.
     *
     * @param activeScript the script the score shows
     */
    public LintReport getReport(Script activeScript) {
        var current = linted;

        if (current == null || !current.isCurrent(song, activeScript)) {
            current = Linted.of(song, activeScript);
            linted = current;
        }

        return current.report();
    }
}
