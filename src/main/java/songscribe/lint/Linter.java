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

import java.util.ArrayList;
import java.util.Comparator;

import songscribe.dom.ElementLocation;
import songscribe.dom.Script;
import songscribe.dom.Song;

/**
 * Gives the current {@link LintReport} of one song.
 *
 * <p>EDT only, by contract; reads the song only.
 */
public final class Linter {

    private final Song song;

    private LintReport report;

    private int lintedRevision;

    private Script lintedScript;

    /**
     * @param activeScript the script the score shows
     */
    public Linter(Song song, Script activeScript) {
        this.song = song;
        lintedRevision = song.getRevision();
        lintedScript = activeScript;
        report = lint(song, activeScript);
    }

    private static LintReport lint(Song song, Script activeScript) {
        var findings = new ArrayList<LintFinding>();

        for (var rule : LintRule.values()) {
            for (var violation : rule.check(song, activeScript)) {
                findings.add(new LintFinding(rule, violation));
            }
        }

        // List.sort is stable, so findings on one element keep the declaration order of their rules.
        findings.sort(Comparator.comparing(finding -> song.locationOf(finding.mark().element()),
                                           ElementLocation.SONG_ORDER));
        return new LintReport(findings);
    }

    /**
     * Answers the same instance until the song delivers an edit or {@code activeScript} changes.
     *
     * @param activeScript the script the score shows
     */
    public LintReport getReport(Script activeScript) {
        var revision = song.getRevision();

        if (revision != lintedRevision || activeScript != lintedScript) {
            report = lint(song, activeScript);
            lintedRevision = revision;
            lintedScript = activeScript;
        }

        return report;
    }
}
