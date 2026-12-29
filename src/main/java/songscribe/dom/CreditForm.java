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
 * How a credit on the score joins what is credited to a name.
 */
public enum CreditForm {
    BY(Strings.ATTRIBUTION_CREDIT_BY),
    FROM(Strings.ATTRIBUTION_CREDIT_FROM),
    COLON(Strings.ATTRIBUTION_CREDIT_COLON);

    private final Strings.UnaryKey<String> headingKey;

    CreditForm(Strings.UnaryKey<String> headingKey) {
        this.headingKey = headingKey;
    }

    /**
     * Sri Chinmoy is always credited "by", whatever the source of the words or the music is.
     */
    CreditForm creditedTo(CreditedName name) {
        return name.isSriChinmoy() ? BY : this;
    }

    String heading(String roles) {
        return headingKey.format(roles);
    }
}
