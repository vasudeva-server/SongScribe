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

package songscribe.ui.action;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.ChainedAccidental.ChainType;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;

/**
 * {@link AccidentalAction#matchesElement} and {@link AccidentalAction#canToggle} against the
 * table in {@link AccidentalAction}'s class Javadoc, for every {@link ChainType} the note the
 * action reads can be in, crossed with every {@link Accidental} the action can be, in a key that
 * leaves the note's pitch class alone and in one that alters it.
 */
class AccidentalActionTest extends UnitTest {

    private static final int F = 3;
    private static final int OTHER = 4;

    /**
     * A key to build the states in, with {@code alteration} — {@code k} in the class Javadoc — for
     * F, and {@code cancelCode}, the compact-notation code that writes that alteration.
     */
    private record KeyCase(Key key, Accidental alteration, String cancelCode) {
        @Override
        public String toString() {
            return key.toString();
        }
    }

    /** One note's chain state, ready to ask both {@code matchesElement} and {@code canToggle} about. */
    private record StateFixture(KeyCase keyCase, Line line, int index, Accidental sounding) {
        NoteElement note() {
            return (NoteElement) line.getElement(index);
        }

        ChainType type() {
            return note().chainedAccidental().type();
        }

        @Override
        public String toString() {
            return keyCase + " " + type();
        }
    }

    private record ActionCase(StateFixture state, Accidental actionAccidental) {
        @Override
        public String toString() {
            return state + " x " + actionAccidental;
        }
    }

    static Stream<KeyCase> keyCases() {
        return Stream.of(
            new KeyCase(Key.NO_ACCIDENTALS, Accidental.NATURAL, "n"),
            new KeyCase(Key.TWO_SHARPS, Accidental.SHARP, "s"));
    }

    /**
     * One line carrying a note in each of the five chain states, built fresh so no test mutates a
     * shared line another test then reads.
     */
    private static List<StateFixture> states(KeyCase keyCase) {
        var notation = F + " " + F + "f " + OTHER + " " + F + " " + F + " " + F + keyCase.cancelCode();
        var line = compactSong(keyCase.key(), notation).getLine(0);
        var alteration = keyCase.alteration();

        return List.of(
            new StateFixture(keyCase, line, 0, alteration),
            new StateFixture(keyCase, line, 1, Accidental.FLAT),
            new StateFixture(keyCase, line, 3, Accidental.FLAT),
            new StateFixture(keyCase, line, 4, Accidental.FLAT),
            new StateFixture(keyCase, line, 5, alteration));
    }

    /** The action that writes {@code accidental}, built against a fresh mock environment. */
    private AccidentalAction actionFor(Accidental accidental) {
        var frame = MockEnvHelper.setupMockEnv(messageCenter).frame();

        return switch (accidental) {
            case FLAT -> AccidentalAction.createFlatAction(frame, messageCenter);
            case DOUBLE_FLAT -> AccidentalAction.createDoubleFlatAction(frame, messageCenter);
            case NATURAL -> AccidentalAction.createNaturalAction(frame, messageCenter);
            case SHARP -> AccidentalAction.createSharpAction(frame, messageCenter);
            case DOUBLE_SHARP -> AccidentalAction.createDoubleSharpAction(frame, messageCenter);
        };
    }

    static Stream<ActionCase> cases() {
        return keyCases()
            .flatMap(keyCase -> states(keyCase).stream())
            .flatMap(state -> Stream.of(Accidental.values()).map(accidental -> new ActionCase(state, accidental)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyCases")
    void testTheStatesCoverEveryChainType(KeyCase keyCase) {
        assertThat(states(keyCase).stream().map(StateFixture::type)).containsExactlyInAnyOrder(ChainType.values());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void testMatchesElementMatchesTheTable(ActionCase testCase) {
        var action = actionFor(testCase.actionAccidental());
        var state = testCase.state();

        assertThat(action.matchesElement(state.note())).isEqualTo(expectedMatches(state, testCase.actionAccidental()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void testCanToggleMatchesTheTable(ActionCase testCase) {
        var action = actionFor(testCase.actionAccidental());
        var state = testCase.state();

        assertThat(action.canToggle(state.line(), state.index(), state.note()))
            .isEqualTo(expectedCanToggle(state, testCase.actionAccidental()));
    }

    /** {@code false} for {@link ChainType#IN_KEY}; {@code a == s} otherwise. */
    private static boolean expectedMatches(StateFixture state, Accidental actionAccidental) {
        return (state.type() != ChainType.IN_KEY) && (actionAccidental == state.sounding());
    }

    /** {@code a != k} for {@link ChainType#IN_KEY} and {@link ChainType#ANCHOR}; {@code a != s} otherwise. */
    private static boolean expectedCanToggle(StateFixture state, Accidental actionAccidental) {
        return switch (state.type()) {
            case IN_KEY, ANCHOR -> actionAccidental != state.keyCase().alteration();
            case REPETITION, IMPLICIT, CANCEL -> actionAccidental != state.sounding();
        };
    }
}
