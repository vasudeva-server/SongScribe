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

import songscribe.Strings;

/**
 * One way to break a {@link LintRule}.
 */
public enum LintReason {

    REPEAT_NOT_OPENED(
        LintRule.BALANCED_REPEATS, LintHeading.REPEATS_UNBALANCED, Strings.LINT_REASON_REPEAT_NOT_OPENED),
    REPEAT_NESTED(
        LintRule.BALANCED_REPEATS, LintHeading.REPEATS_UNBALANCED, Strings.LINT_REASON_REPEAT_NESTED),
    REPEAT_NOT_CLOSED(
        LintRule.BALANCED_REPEATS, LintHeading.REPEATS_UNBALANCED, Strings.LINT_REASON_REPEAT_NOT_CLOSED),
    LYRIC_MISSING(
        LintRule.MISSING_LYRIC, LintHeading.LYRIC_MISSING, Strings.LINT_REASON_LYRIC_MISSING),
    FINE_NOT_ON_BAR(
        LintRule.UNBALANCED_FINE, LintHeading.FINE_UNBALANCED, Strings.LINT_REASON_FINE_NOT_ON_BAR),
    FINE_ON_LAST_BAR(
        LintRule.UNBALANCED_FINE, LintHeading.FINE_UNBALANCED, Strings.LINT_REASON_FINE_ON_LAST_BAR),
    FINE_NOT_REFERENCED(
        LintRule.UNBALANCED_FINE, LintHeading.FINE_UNBALANCED, Strings.LINT_REASON_FINE_NOT_REFERENCED),
    FINE_REFERENCE_WITHOUT_FINE(
        LintRule.UNBALANCED_FINE, LintHeading.FINE_MISSING, Strings.LINT_REASON_FINE_REFERENCE_WITHOUT_FINE);

    private final LintRule rule;
    private final LintHeading heading;
    private final String descriptionKey;

    LintReason(LintRule rule, LintHeading heading, String descriptionKey) {
        this.rule = rule;
        this.heading = heading;
        this.descriptionKey = descriptionKey;
    }

    public LintRule rule() {
        return rule;
    }

    public LintHeading heading() {
        return heading;
    }

    /**
     * @return display text
     */
    public String description() {
        return Strings.get(descriptionKey);
    }
}
