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

import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.keyChangeAt;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * That each of the three places a key change can be bound to answers the key in effect there, and
 * that a line that inherits its key is in the inherited key, which is then no change.
 *
 * <p>The three cases run against <b>one line</b>, keyed so that every place answers a different
 * key: the line's own key, the key a mid-line key change establishes, and the key running at
 * a position between two key changes. A site reading the wrong place would answer one of the other
 * two rather than something obviously absent, which is what makes the fixture worth its length.
 *
 * <p>A site that answers the wrong key opens the key dialog on that key, and lets the dialog write
 * the key that is in effect, which {@link KeyEdit#of} forbids.
 *
 * <p>"Each of the three" is kept true by {@link #testCasesCoverEveryKindOfSite}, which pins the case
 * table to the types {@link KeyChangeSite} permits.
 */
class KeyChangeSiteTest extends UnitTest {

    /** The key the test line's header establishes. */
    private static final Key LINE_KEY = Key.TWO_SHARPS;

    /** The key that the first key change of the test line establishes. */
    private static final Key EARLIER_KEY_CHANGE = Key.THREE_FLATS;

    /** The key the key change at {@link #LATER_KEY_CHANGE_INDEX} establishes. */
    private static final Key LATER_KEY_CHANGE = Key.FOUR_SHARPS;

    private static final String KEYED_LINE_NOTATION =
        "N | K:" + EARLIER_KEY_CHANGE.name() + " N N | K:" + LATER_KEY_CHANGE.name() + " N";

    /** The index of the second key change in {@link #KEYED_LINE_NOTATION}. */
    private static final int LATER_KEY_CHANGE_INDEX = 6;

    /** The index of the second note between the two key changes of {@link #KEYED_LINE_NOTATION}. */
    private static final int BETWEEN_KEY_CHANGES_INDEX = 4;

    /** The key an inheriting line runs in without establishing one of its own. */
    private static final Key INHERITED_KEY = Key.FIVE_SHARPS;

    /**
     * One place a key change can be bound to, and the key in effect there.
     *
     * @param kind        which of the three places, which pins the table to the permitted types
     * @param site        builds the site for that place against a given line
     * @param keyInEffect the key {@link KeyChangeSite#keyInEffect()} must answer for it
     */
    private record SiteCase(
        Class<? extends KeyChangeSite> kind, Function<Line, KeyChangeSite> site, Key keyInEffect
    ) {

        @Override
        public String toString() {
            return kind.getSimpleName();
        }
    }

    static Stream<SiteCase> siteCases() {
        return Stream.of(
            new SiteCase(KeyChangeSite.LineKey.class, KeyChangeSite.LineKey::new, LINE_KEY),
            new SiteCase(
                KeyChangeSite.ExistingKeyChange.class,
                line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, LATER_KEY_CHANGE_INDEX)),
                LATER_KEY_CHANGE
            ),
            new SiteCase(
                KeyChangeSite.NewPosition.class,
                line -> new KeyChangeSite.NewPosition(line, BETWEEN_KEY_CHANGES_INDEX),
                EARLIER_KEY_CHANGE
            )
        );
    }

    /**
     * The only line of a song in {@link #LINE_KEY}, carrying two mid-line key changes, so that each
     * place has a different key in effect at the index it is bound to.
     */
    private static Line keyedLine() {
        return compactSong(LINE_KEY, KEYED_LINE_NOTATION).getLine(0);
    }

    /**
     * The second line of a two-line song whose first line establishes {@link #INHERITED_KEY}, so
     * it runs in that key while establishing no key of its own.
     *
     * @return the line, in {@link #INHERITED_KEY} but holding no key
     */
    private static Line inheritingLine() {
        var song = buildSong(
            line -> {
                line.line().setKey(INHERITED_KEY);
                line.append(crotchet());
            },
            line -> line.append(crotchet()));

        return song.getLine(1);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("siteCases")
    void testEachSiteAnswersTheKeyInEffectThere(SiteCase testCase) {
        var site = testCase.site().apply(keyedLine());

        assertThat(site.keyInEffect()).isEqualTo(testCase.keyInEffect());
    }

    /**
     * The case the table cannot reach: every row of the table runs against a line that has a key
     * of its own.
     */
    @Test
    void testALineThatInheritsItsKeyIsInTheInheritedKeyAndThatKeyIsNoChange() {
        var site = new KeyChangeSite.LineKey(inheritingLine());

        assertThat(site.keyInEffect()).isEqualTo(INHERITED_KEY);
        assertThat(site.wouldChangeAnything(INHERITED_KEY)).isFalse();
    }

    @Test
    void testCasesCoverEveryKindOfSite() {
        assertThat(siteCases().<Class<?>>map(SiteCase::kind))
            .containsExactlyInAnyOrder(KeyChangeSite.class.getPermittedSubclasses());
    }
}
