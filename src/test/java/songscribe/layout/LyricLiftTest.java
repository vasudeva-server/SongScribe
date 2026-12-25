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

package songscribe.layout;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.semiquaver;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.layout.LineLayouts.LONG_SYLLABLE;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.SHORT_SYLLABLE;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * The lyric lift widens every gap that takes it by its weight times one amount for the whole line,
 * just enough for the syllable that is shortest of room, and widens no lift-exempt gap.
 */
class LyricLiftTest extends UnitTest {

    private static final int BEAMED_NOTES = 4;

    private record LiftCase(String description, Song song) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LiftCase> liftCases() {
        var beamed = buildSong(line -> IntStream.range(0, BEAMED_NOTES).forEach(
            index -> line.append(sung(semiquaver(), index == 1 ? LONG_SYLLABLE : SHORT_SYLLABLE))));
        addInEdit(beamed, () -> beamOver(beamed.getLine(0), new ElementRange(0, BEAMED_NOTES - 1)));

        return Stream.of(
            new LiftCase("one long syllable among short ones", buildSong(line -> {
                line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                line.append(syllable(SHORT_SYLLABLE, SyllableEnd.WORD_END));
                line.append(crotchet());
            })),
            new LiftCase("flagged notes", buildSong(line -> {
                line.append(sung(quaver(), LONG_SYLLABLE));
                line.append(sung(quaver(), LONG_SYLLABLE));
                line.append(sung(quaver(), SHORT_SYLLABLE));
            })),
            new LiftCase("beamed notes, whose gaps weigh less", beamed),
            new LiftCase("a paired grace note", buildSong(line -> {
                line.append(pairedGrace(new Lyric.Syllable(text(LONG_SYLLABLE), SyllableEnd.WORD_END)));
                line.append(crotchet());
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            })),
            new LiftCase("a key change behind its barline", buildSong(line -> {
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
                line.append(singleBarline());
                line.append(keyChange(Key.TWO_SHARPS));
                line.append(syllable(LONG_SYLLABLE, SyllableEnd.WORD_END));
            })));
    }

    private static NoteElement sung(NoteElement note, String syllable) {
        return withLyric(note, Script.LATIN, new Lyric.Syllable(text(syllable), SyllableEnd.WORD_END));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("liftCases")
    void testEveryGapThatTakesTheLiftGetsItsWeightTimesOneLift(LiftCase testCase) {
        var line = testCase.song().getLine(0);
        var columns = new ElementColumnBuilder(LYRIC_MEASUREMENT).buildColumns(line).columns();
        var lineRest = testCase.song().getLineRest();
        var sprungGaps = new ArrayList<SprungGap>();

        for (var i = 0; i < columns.size() - 1; i++) {
            var gap = ColumnGap.at(columns, i);
            sprungGaps.add(new SprungGap(gap, gap.spring(lineRest)));
        }

        var liftSs = expectedLiftSs(sprungGaps);

        assertThat(liftSs).as("the fixture reaches the case only if a syllable is short of room").isPositive();

        var lifted = LyricLift.applyLyricLift(List.copyOf(sprungGaps));

        assertThat(lifted).extracting(SprungGap::gap)
            .containsExactlyElementsOf(sprungGaps.stream().map(SprungGap::gap).toList());

        for (var i = 0; i < sprungGaps.size(); i++) {
            var before = sprungGaps.get(i).spring();
            var after = lifted.get(i).spring();

            if (before.liftExempt()) {
                assertThat(after).as("lift-exempt gap %d", i).isSameAs(before);
                continue;
            }

            var requirementSs = sprungGaps.get(i).gap().lyricRequirementSs();

            assertThat(after.restSs())
                .as("the rest of gap %d", i)
                .isCloseTo(Math.max(before.restSs() + before.weight() * liftSs, requirementSs),
                    within(TOLERANCE_SS));
        }
    }

    private static double expectedLiftSs(List<SprungGap> sprungGaps) {
        return sprungGaps.stream()
            .filter(sprungGap -> !sprungGap.spring().liftExempt())
            .mapToDouble(sprungGap -> sprungGap.gap().lyricRequirementSs()
                - (sprungGap.spring().restSs() - sprungGap.gap().prev().getFlagExtentSs()))
            .reduce(0, Math::max);
    }
}
