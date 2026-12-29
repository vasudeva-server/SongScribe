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
package songscribe.dom;

import songscribe.Strings;

/**
 * How a file states a mark that cannot be read.
 */
public enum MarkDamage implements ChangeReason {
    /** The file marks where the mark starts, and no end mark pairs with it. */
    NO_END(Strings.REPORT_REASON_DAMAGED_NO_END),
    /** The file marks where the mark ends, and no start mark pairs with it. */
    NO_START(Strings.REPORT_REASON_DAMAGED_NO_START),
    /** The file starts the mark on one line and ends it on another. */
    LINE_BREAK(Strings.REPORT_REASON_DAMAGED_LINE_BREAK),
    /** The file places the mark where no note follows to hold it. */
    UNBOUND(Strings.REPORT_REASON_DAMAGED_UNBOUND),
    /** The file places another mark of the same kind on the same element. */
    DUPLICATE(Strings.REPORT_REASON_DAMAGED_DUPLICATE),
    /** The file states the mark in a form that has no meaning to this program. */
    UNREADABLE(Strings.REPORT_REASON_DAMAGED_UNREADABLE),
    /** The file places the mark on an element that cannot carry it. */
    WRONG_ELEMENT(Strings.REPORT_REASON_DAMAGED_WRONG_ELEMENT),
    /** The file states a tuplet number that no tuplet can have. */
    TUPLET_NUMBER(Strings.REPORT_REASON_DAMAGED_TUPLET_NUMBER),
    /** The file states a tuplet number that cannot be read, and the tuplet became a triplet. */
    UNREADABLE_TUPLET_NUMBER(Strings.REPORT_REASON_DAMAGED_TUPLET_NUMBER_UNREADABLE),
    /**
     * The file states the note value of the tuplet's ratio, and not how many of those notes the
     * tuplet takes the time of.
     */
    NORMAL_NOTES(Strings.REPORT_REASON_DAMAGED_NORMAL_NOTES);

    private final Strings.PlainKey key;

    MarkDamage(Strings.PlainKey key) {
        this.key = key;
    }

    @Override
    public String text() {
        return key.get();
    }
}
