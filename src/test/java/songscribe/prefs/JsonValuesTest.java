/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.prefs;

import java.util.List;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests of {@link JsonValues}. */
class JsonValuesTest extends UnitTest {

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
        "[\"first\", null]",
        "[\"first\", {\"name\": \"second\"}]",
        "[\"first\", [\"second\"]]"
    })
    void testAListWithAnItemThatIsNotASingleValueGivesNull(String json) {
        assertThat(JsonValues.toJavaValue(JsonParser.parseString(json))).isNull();
    }

    @Test
    void testAListOfTextComesBackUnchanged() {
        assertThat(JsonValues.toJavaValue(JsonParser.parseString("[\"first\", \"second\"]")))
            .isEqualTo(List.of("first", "second"));
    }
}
