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

import songscribe.dom.ElementLocation;
import songscribe.dom.StaffElement;

/**
 * One thing that is wrong with the song, and where.
 */
public final class LintFinding {

    private final LintReason reason;

    private final StaffElement element;

    private final ElementLocation location;

    /**
     * @param element an element in a line of its song
     */
    LintFinding(LintReason reason, StaffElement element) {
        this(reason, element, element.location());
    }

    /**
     * @param location the place of {@code element} in its song
     */
    LintFinding(LintReason reason, StaffElement element, ElementLocation location) {
        this.reason = reason;
        this.element = element;
        this.location = location;
    }

    public LintReason reason() {
        return reason;
    }

    /**
     * @return the element as it was found; an edit can remove it from its song, so take its place from
     *     {@link #location()}
     */
    public StaffElement element() {
        return element;
    }

    /**
     * @return the place the element had when the finding was made; it stays answerable after an edit
     *     removes the element from the song
     */
    public ElementLocation location() {
        return location;
    }

    public LintMark mark() {
        return reason.markOn(element);
    }

    LintRule rule() {
        return reason.rule();
    }

    public LintHeading heading() {
        return reason.heading();
    }

    /**
     * @return plain text; a line break in it is {@code \n}
     */
    public String description() {
        return reason.description();
    }
}
