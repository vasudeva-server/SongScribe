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

import java.util.function.Function;

import songscribe.Strings;
import songscribe.dom.StaffElement;

/**
 * One way to break a {@link LintRule}.
 *
 * <p>The declaration order is the order in which the user reads two findings of one rule on one
 * element.
 */
public enum LintReason {

    REPEAT_NOT_OPENED(LintRule.BALANCED_REPEATS, LintHeading.REPEATS_UNBALANCED,
        Strings.LINT_REASON_REPEAT_NOT_OPENED, LintMark.Flagged::new),
    REPEAT_NESTED(LintRule.BALANCED_REPEATS, LintHeading.REPEATS_UNBALANCED,
        Strings.LINT_REASON_REPEAT_NESTED, LintMark.Flagged::new),
    REPEAT_NOT_CLOSED(LintRule.BALANCED_REPEATS, LintHeading.REPEATS_UNBALANCED,
        Strings.LINT_REASON_REPEAT_NOT_CLOSED, LintMark.Flagged::new),
    LYRIC_MISSING(LintRule.COMPLETE_LYRICS, LintHeading.LYRIC_MISSING,
        Strings.LINT_REASON_LYRIC_MISSING, LintMark.MissingLyric::new),
    FINE_NOT_ON_BAR(LintRule.BALANCED_FINE, LintHeading.FINE_UNBALANCED,
        Strings.LINT_REASON_FINE_NOT_ON_BAR, LintMark.FlaggedAnnotation::new),
    FINE_ON_LAST_BAR(LintRule.BALANCED_FINE, LintHeading.FINE_UNBALANCED,
        Strings.LINT_REASON_FINE_ON_LAST_BAR, LintMark.FlaggedAnnotation::new),
    FINE_NOT_REFERENCED(LintRule.BALANCED_FINE, LintHeading.FINE_UNBALANCED,
        Strings.LINT_REASON_FINE_NOT_REFERENCED, LintMark.FlaggedAnnotation::new),
    FINE_REFERENCE_WITHOUT_FINE(LintRule.BALANCED_FINE, LintHeading.FINE_MISSING,
        Strings.LINT_REASON_FINE_REFERENCE_WITHOUT_FINE, LintMark.FlaggedAnnotation::new);

    private final LintRule rule;
    private final LintHeading heading;
    private final Strings.PlainKey descriptionKey;
    private final Function<StaffElement, LintMark> markOn;

    LintReason(LintRule rule, LintHeading heading, Strings.PlainKey descriptionKey, Function<StaffElement, LintMark> markOn) {
        this.rule = rule;
        this.heading = heading;
        this.descriptionKey = descriptionKey;
        this.markOn = markOn;
    }

    LintRule rule() {
        return rule;
    }

    LintHeading heading() {
        return heading;
    }

    String description() {
        return descriptionKey.get();
    }

    LintMark markOn(StaffElement element) {
        return markOn.apply(element);
    }
}
