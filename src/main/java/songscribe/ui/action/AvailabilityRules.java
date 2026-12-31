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

package songscribe.ui.action;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * The rules that every action states about when it is enabled. An instance never changes.
 */
public record AvailabilityRules(SelectionRequirement selection, LineRule line, Set<UIAction.Flag> flags) {

    public static final AvailabilityRules DEFAULT =
        new AvailabilityRules(SelectionRequirement.ANY_NUMBER, LineRule.JUDGED_BY_COUNT, Set.of());

    /** For an action that changes only how the score shows, and neither the song nor the selection. */
    // A host preview and a pending placement keep their place on the line.
    static final AvailabilityRules VIEW_ONLY =
        DEFAULT.and(UIAction.Flag.ENABLED_DURING_GRACE_ENTRY, UIAction.Flag.ENABLED_DURING_PLACEMENT);

    public AvailabilityRules {
        var copy = EnumSet.noneOf(UIAction.Flag.class);
        copy.addAll(flags);
        flags = Collections.unmodifiableSet(copy);
    }

    public AvailabilityRules requiring(SelectionRequirement requirement) {
        return new AvailabilityRules(requirement, line, flags);
    }

    public AvailabilityRules onSelectedLine(LineRule rule) {
        return new AvailabilityRules(selection, rule, flags);
    }

    public AvailabilityRules and(UIAction.Flag... extra) {
        var merged = EnumSet.noneOf(UIAction.Flag.class);
        merged.addAll(flags);
        Collections.addAll(merged, extra);
        return new AvailabilityRules(selection, line, merged);
    }

    boolean acceptsSelection(boolean lineSelected, int rangeSize) {
        if (!lineSelected) {
            return selection.accepts(rangeSize);
        }

        return switch (line) {
            case JUDGED_BY_COUNT -> selection.accepts(0);
            case DISABLES -> false;
            case SATISFIES -> true;
        };
    }
}
