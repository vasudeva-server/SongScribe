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

import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The name that {@link MonthStyle} gives to each month: the English name for {@code FULL}, and its
 * first three letters for {@code SHORT}.
 */
class MonthStyleTest extends UnitTest {
    private static final int SHORT_NAME_LENGTH = 3;

    @ParameterizedTest
    @EnumSource(Month.class)
    void testTheFullNameOfEveryMonthIsItsEnglishName(Month month) {
        assertThat(MonthStyle.FULL.nameOf(month))
            .isEqualTo(month.getDisplayName(TextStyle.FULL, Locale.ENGLISH));
    }

    @ParameterizedTest
    @EnumSource(Month.class)
    void testTheShortNameOfEveryMonthIsTheFirstThreeLettersOfItsEnglishName(Month month) {
        var fullName = month.getDisplayName(TextStyle.FULL, Locale.ENGLISH);

        assertThat(MonthStyle.SHORT.nameOf(month))
            .isEqualTo(fullName.substring(0, SHORT_NAME_LENGTH));
    }
}
