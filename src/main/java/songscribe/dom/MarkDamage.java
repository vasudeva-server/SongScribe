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
    NO_END(Strings.REPORT_REASON_DAMAGED_NO_END),
    NO_START(Strings.REPORT_REASON_DAMAGED_NO_START),
    LINE_BREAK(Strings.REPORT_REASON_DAMAGED_LINE_BREAK),
    UNBOUND(Strings.REPORT_REASON_DAMAGED_UNBOUND),
    WRONG_ELEMENT(Strings.REPORT_REASON_DAMAGED_WRONG_ELEMENT),
    TUPLET_NUMBER(Strings.REPORT_REASON_DAMAGED_TUPLET_NUMBER),
    NORMAL_NOTES(Strings.REPORT_REASON_DAMAGED_NORMAL_NOTES);

    private final String key;

    MarkDamage(String key) {
        this.key = key;
    }

    @Override
    public String text() {
        return Strings.get(key);
    }
}
