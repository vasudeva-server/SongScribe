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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import songscribe.dom.ElementLocation;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;

/**
 * Every lint finding for one song as it was when it was linted. A state, not an event.
 *
 * <p>Immutable.
 *
 * <p>A finding may name an element that an edit has since removed; a reader that resolves a
 * position checks that the element is still in the song.
 */
public final class LintReport {

    public static final LintReport EMPTY = new LintReport(List.of());

    private final List<LintFinding> findings;

    private final Map<StaffElement, List<LintMark>> marksByElement = new IdentityHashMap<>();

    private final boolean hasMissingLyricMark;

    /**
     * @param findings in the order {@link #findings()} states
     */
    private LintReport(List<LintFinding> findings) {
        this.findings = List.copyOf(findings);

        var missingLyricFound = false;

        for (var finding : this.findings) {
            var mark = finding.mark();
            var marks = marksByElement.computeIfAbsent(mark.element(), _ -> new ArrayList<>());

            if (!marks.contains(mark)) {
                marks.add(mark);
            }

            if (mark instanceof LintMark.MissingLyric) {
                missingLyricFound = true;
            }
        }

        marksByElement.replaceAll((_, marks) -> List.copyOf(marks));
        hasMissingLyricMark = missingLyricFound;
    }

    /**
     * @param activeScript the script the score shows
     */
    public static LintReport of(Song song, Script activeScript) {
        var findings = new ArrayList<LintFinding>();

        for (var rule : LintRule.values()) {
            for (var violation : rule.check(song, activeScript)) {
                findings.add(new LintFinding(rule, violation));
            }
        }

        // List.sort is stable, so findings on one element keep the declaration order of their rules.
        findings.sort(Comparator.comparing(
            finding -> song.locationOf(finding.mark().element()), ElementLocation.SONG_ORDER));

        return new LintReport(findings);
    }

    /**
     * @return in the song order of the elements the findings mark, line first; findings on one
     *     element in the declaration order of their {@link LintRule}s
     */
    public List<LintFinding> findings() {
        return findings;
    }

    public List<LintFinding> findingsAt(LintMark mark) {
        return findings.stream().filter(finding -> finding.mark().equals(mark)).toList();
    }

    public boolean isEmpty() {
        return findings.isEmpty();
    }

    public boolean hasFlag(LintRule.Flag flag) {
        for (var finding : findings) {
            if (finding.rule().hasFlag(flag)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Answers in constant time, so a reader that runs on every pointer move can skip a walk of the
     * line's elements when no "?" is drawn.
     */
    public boolean hasMissingLyricMark() {
        return hasMissingLyricMark;
    }

    public List<LintMark> marksOn(StaffElement element) {
        var marks = marksByElement.get(element);
        return marks == null ? List.of() : marks;
    }
}
