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

package songscribe.ui.component.score;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementFactory;
import songscribe.layout.PreviewSlot;

import static org.assertj.core.api.Assertions.assertThat;

class PreviewEffectTest extends UnitTest {

    private static final String GLISSANDO_MARK = "/";

    private static final String NO_NOTES = "F";
    private static final String TWO_NOTES = "0 2 F";
    private static final int TWO_NOTES_FINAL_BAR = 2;
    private static final String TWO_NOTES_REPEAT_END = "0 2 :|";
    private static final String GLISSANDO_BETWEEN_NOTES = "0" + GLISSANDO_MARK + " 2";
    private static final String BREATH_MARK_BETWEEN_NOTES = "0 B 2 F";

    /** A grace note that a glissando joins to the note after it. */
    private static final String PAIRED_GRACE_NOTE = "g" + GLISSANDO_MARK;

    /** The host has another pitch than its grace note, because a glissando joins no two notes of one pitch. */
    private static final String GRACE_PAIR = PAIRED_GRACE_NOTE + " 2 F";

    private static final int HOST = 1;

    private static PreviewSlot on(int index) {
        return new PreviewSlot.OnElement(index);
    }

    private static PreviewSlot beside(int index) {
        return new PreviewSlot.Beside(index);
    }

    private record EffectCase(
        String description,
        String notation,
        PreviewSlot slot,
        Supplier<StaffElement> element,
        PreviewEffect expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static List<EffectCase> cases() {
        return List.of(
            new EffectCase("a right repeat on the final bar",
                TWO_NOTES, on(TWO_NOTES_FINAL_BAR), StaffElementFactory::repeatRight, PreviewEffect.REPLACES_FINAL_BAR),
            new EffectCase("a right repeat on the final bar that is the song's only element",
                NO_NOTES, on(0), StaffElementFactory::repeatRight, PreviewEffect.REPLACES_FINAL_BAR),
            new EffectCase("a note on the final bar",
                TWO_NOTES, on(TWO_NOTES_FINAL_BAR), StaffElementFactory::crotchet, PreviewEffect.BLOCKED_ON_FINAL_BAR),
            new EffectCase("the final bar the song already has",
                TWO_NOTES_REPEAT_END, on(TWO_NOTES_FINAL_BAR), StaffElementFactory::repeatRight,
                PreviewEffect.BLOCKED_ON_FINAL_BAR),
            new EffectCase("a breath mark on the final bar",
                TWO_NOTES, on(TWO_NOTES_FINAL_BAR), StaffElementFactory::breathMark,
                PreviewEffect.BLOCKED_ON_FINAL_BAR),
            new EffectCase("a grace note on the final bar",
                TWO_NOTES, on(TWO_NOTES_FINAL_BAR), StaffElementFactory::graceQuaver,
                PreviewEffect.BLOCKED_ON_FINAL_BAR),
            new EffectCase("a grace note on a note",
                TWO_NOTES, on(1), StaffElementFactory::graceQuaver, PreviewEffect.REFUSED),
            new EffectCase("a grace note on the host of a pair",
                GRACE_PAIR, on(HOST), StaffElementFactory::graceQuaver, PreviewEffect.REFUSED),
            new EffectCase("a grace note on a breath mark",
                BREATH_MARK_BETWEEN_NOTES, on(1), StaffElementFactory::graceQuaver, PreviewEffect.REFUSED),
            new EffectCase("a grace note between a grace note and its host",
                GRACE_PAIR, beside(HOST), StaffElementFactory::graceQuaver, PreviewEffect.NO_INSERTION),
            new EffectCase("a grace note in front of a breath mark",
                BREATH_MARK_BETWEEN_NOTES, beside(1), StaffElementFactory::graceQuaver, PreviewEffect.INSERTS),
            new EffectCase("a grace note between two notes",
                TWO_NOTES, beside(1), StaffElementFactory::graceQuaver, PreviewEffect.INSERTS),
            new EffectCase("a barline in front of the song",
                TWO_NOTES, beside(0), StaffElementFactory::singleBarline, PreviewEffect.NO_INSERTION),
            new EffectCase("a breath mark between a grace note and its host",
                GRACE_PAIR, beside(HOST), StaffElementFactory::breathMark, PreviewEffect.NO_INSERTION),
            new EffectCase("a breath mark on a note",
                TWO_NOTES, on(1), StaffElementFactory::breathMark, PreviewEffect.REFUSED),
            new EffectCase("a breath mark inside a glissando",
                GLISSANDO_BETWEEN_NOTES, beside(1), StaffElementFactory::breathMark, PreviewEffect.INSERTS),
            new EffectCase("a barline on the first note of the song",
                TWO_NOTES, on(0), StaffElementFactory::singleBarline, PreviewEffect.REFUSED),
            new EffectCase("a note on a note",
                TWO_NOTES, on(0), StaffElementFactory::crotchet, PreviewEffect.REPLACES),
            new EffectCase("a note between two notes",
                TWO_NOTES, beside(1), StaffElementFactory::crotchet, PreviewEffect.INSERTS),
            new EffectCase("a breath mark after a note",
                TWO_NOTES, beside(1), StaffElementFactory::breathMark, PreviewEffect.INSERTS));
    }

    private static Stream<EffectCase> effectCases() {
        return cases().stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("effectCases")
    void testEffectAtASlot(EffectCase testCase) {
        var line = SongFactory.compactSong(
            Key.NO_ACCIDENTALS,
            (lineIndex, draft, token) -> readToken(token),
            testCase.notation()
        ).getLine(0);

        assertThat(PreviewEffect.of(line, testCase.slot(), testCase.element().get()))
            .isEqualTo(testCase.expected());
    }

    @Test
    void testCasesCoverEveryEffect() {
        assertThat(cases().stream().map(EffectCase::expected).distinct())
            .containsExactlyInAnyOrder(PreviewEffect.values());
    }

    private static StaffElement readToken(String token) {
        if (token.equals(PAIRED_GRACE_NOTE)) {
            return StaffElementFactory.graceQuaverWithGlissando();
        }

        if (!token.endsWith(GLISSANDO_MARK)) {
            return SongFactory.compactElement(token);
        }

        return StaffElementFactory.crotchetWithGlissando();
    }
}
