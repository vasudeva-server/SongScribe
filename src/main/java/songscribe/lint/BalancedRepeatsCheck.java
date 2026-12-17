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
import java.util.List;

import songscribe.dom.ElementLocation;
import songscribe.dom.RepeatSections;
import songscribe.dom.Script;
import songscribe.dom.Song;

/**
 * The check of {@link LintRule#BALANCED_REPEATS}: every repeat section is opened once and
 * closed once, by repeats, and no section opens inside another. What opens, closes and nests a
 * section is {@link RepeatSections}' rule.
 *
 * <p>Each finding carries the mark {@link LintMark.Flagged} on the offending bar:
 *
 * <ul>
 *   <li>{@link LintReason#REPEAT_NOT_OPENED} on each closer with no open section.</li>
 *   <li>{@link LintReason#REPEAT_NESTED} on each opener inside an open section.</li>
 *   <li>{@link LintReason#REPEAT_NOT_CLOSED} on each opener never closed.</li>
 * </ul>
 */
final class BalancedRepeatsCheck implements LintCheck {

    /**
     * Finds every unbalanced repeat in {@code song}.
     *
     * @param song the song to examine; read only
     * @return the findings
     * @invariant a balanced song, and a song with no repeat, gives no finding
     * @invariant every finding's mark is a {@link LintMark.Flagged} on a bar for which
     *     {@code ElementType.closesRepeat()} or {@code ElementType.opensRepeatSection()} holds
     */
    @Override
    public List<LintFinding> check(Song song, Script activeScript) {
        var sections = RepeatSections.of(song);
        var findings = new ArrayList<LintFinding>();
        addFindings(findings, song, sections.unopenedClosers(), LintReason.REPEAT_NOT_OPENED);
        addFindings(findings, song, sections.nestedOpeners(), LintReason.REPEAT_NESTED);
        addFindings(findings, song, sections.unclosedOpeners(), LintReason.REPEAT_NOT_CLOSED);

        return findings;
    }

    private static void addFindings(List<LintFinding> findings, Song song, List<ElementLocation> locations, LintReason reason) {
        for (var location : locations) {
            findings.add(new LintFinding(reason, new LintMark.Flagged(song.elementAt(location))));
        }
    }
}
