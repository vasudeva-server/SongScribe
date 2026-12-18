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

import java.awt.Font;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;
import songscribe.font.ReferenceInk;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The geometry of a metronome marking: the vertical placement of its notes and equals sign, and
 * its regions. The corpus of the tests of the notes and of the equals sign is the engraving rule:
 * a note with a stem stands on the text baseline, and a whole note is centered on the equals sign.
 * The equals sign is centered on the x-height of a description, and stands on the text baseline
 * when there is none. The tests of the regions derive from the contract of {@link MetronomeContent}.
 */
class MetronomeContentTest extends UnitTest {

    /** Point size of the stand-in annotation font, in document pixels. */
    private static final int ANNOTATION_FONT_SIZE_PX = 14;

    private static final Font FONT = new Font(Font.SERIF, Font.PLAIN, ANNOTATION_FONT_SIZE_PX);

    private static final double TOLERANCE_SS = 1.0e-6;

    private static final Offset<Double> TOLERANCE = within(TOLERANCE_SS);

    private static final int EXPECTED_BEAT_CHANGE_REGIONS = 3;

    private static final int BEATS_PER_MINUTE = 140;

    private static MetronomeContent tempoContent(BeatUnit unit, String description) {
        return MetronomeContent.forTempo(
            new Tempo(
                unit,
                new BeatsPerMinute(BEATS_PER_MINUTE),
                new TempoMarking.Metronome(description)),
            FONT);
    }

    private static List<TextItem> textItems(MetronomeContent content) {
        return content.items().stream()
            .filter(TextItem.class::isInstance)
            .map(TextItem.class::cast)
            .toList();
    }

    private static MetronomeContent contentStartingWith(BeatUnit unit) {
        return MetronomeContent.forBeatChange(new BeatChange(unit, BeatUnit.CROTCHET), FONT);
    }

    @ParameterizedTest
    @EnumSource(BeatUnit.class)
    void testNoteRegionCoversExactlyTheHeightOfTheNoteInk(BeatUnit unit) {
        var content = contentStartingWith(unit);
        var note = (GlyphItem) content.items().getFirst();
        var region = content.regions().getFirst();
        var bbox = SMuFLMetadata.bboxSs(note.glyph());

        assertThat(region.yOffsetSs()).isCloseTo(
            note.baselineOffsetSs() + bbox.topSs() * MetronomeContent.NOTE_SCALE, TOLERANCE);
        assertThat(region.heightSs())
            .isCloseTo(bbox.heightSs() * MetronomeContent.NOTE_SCALE, TOLERANCE);
    }

    @ParameterizedTest
    @EnumSource(BeatUnit.class)
    void testHighestRegionStartsAtTheTopEdge(BeatUnit unit) {
        // With a whole note on both sides, no stem reaches the top edge.
        var content = MetronomeContent.forBeatChange(new BeatChange(unit, BeatUnit.SEMI_BREVE), FONT);

        assertThat(content.regions().stream().mapToDouble(CollisionRegion::yOffsetSs).min())
            .hasValue(0);
    }

    private record MarkForm(String description, Function<BeatUnit, MetronomeContent> content) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static final List<MarkForm> MARK_FORMS = List.of(
        new MarkForm("beat change", MetronomeContentTest::contentStartingWith),
        new MarkForm("tempo with a description", unit -> tempoContent(unit, "a tempo")),
        new MarkForm("tempo without a description", unit -> tempoContent(unit, "")));

    private static Stream<Arguments> formsWith(Predicate<BeatUnit> unitFilter) {
        return MARK_FORMS.stream().flatMap(form -> Stream.of(BeatUnit.values())
            .filter(unitFilter)
            .map(unit -> Arguments.of(form, unit)));
    }

    private static Stream<Arguments> stemmedNoteCases() {
        return formsWith(unit -> unit != BeatUnit.SEMI_BREVE);
    }

    private static Stream<Arguments> wholeNoteCases() {
        return formsWith(unit -> unit == BeatUnit.SEMI_BREVE);
    }

    @ParameterizedTest(name = "{0}, {1}")
    @MethodSource("stemmedNoteCases")
    void testStemmedNoteStandsOnTheTextBaseline(MarkForm form, BeatUnit unit) {
        var content = form.content().apply(unit);
        var region = content.regions().getFirst();

        assertThat(region.yOffsetSs() + region.heightSs())
            .isCloseTo(textItems(content).getLast().baselineOffsetSs(), TOLERANCE);
    }

    @ParameterizedTest(name = "{0}, {1}")
    @MethodSource("wholeNoteCases")
    void testWholeNoteIsCenteredOnTheEqualsSign(MarkForm form, BeatUnit unit) {
        var content = form.content().apply(unit);
        var region = content.regions().getFirst();
        var equalsSign = textItems(content).getFirst();

        assertThat(region.yOffsetSs() + region.heightSs() / 2).isCloseTo(
            equalsSign.baselineOffsetSs() + ReferenceInk.from(equalsSign.text(), FONT).centerYSs(),
            TOLERANCE);
    }

    private static Stream<Arguments> beatChangeUnitPairs() {
        return Stream.of(BeatUnit.values()).flatMap(from -> Stream.of(BeatUnit.values())
            .map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} to {1}")
    @MethodSource("beatChangeUnitPairs")
    void testRegionsRunLeftToRightWithEveryItemInsideOne(BeatUnit from, BeatUnit to) {
        var content = MetronomeContent.forBeatChange(new BeatChange(from, to), FONT);
        var regions = content.regions();

        assertThat(regions).hasSize(EXPECTED_BEAT_CHANGE_REGIONS);

        for (var i = 1; i < regions.size(); i++) {
            var previous = regions.get(i - 1);

            assertThat(regions.get(i).xOffsetSs())
                .isGreaterThanOrEqualTo(previous.xOffsetSs() + previous.widthSs() - TOLERANCE_SS);
        }

        for (var item : content.items()) {
            assertThat(regions).anySatisfy(region -> assertThat(item.xSs())
                .isBetween(region.xOffsetSs() - TOLERANCE_SS,
                    region.xOffsetSs() + region.widthSs() + TOLERANCE_SS));
        }

        var last = regions.getLast();

        assertThat(last.xOffsetSs() + last.widthSs())
            .isLessThanOrEqualTo(content.widthSs() + TOLERANCE_SS);
    }

    @Test
    void testTextRegionsShareOneLineBoxWhenTheEqualsSignIsMoved() {
        var content = tempoContent(BeatUnit.CROTCHET, "a tempo");
        var texts = textItems(content);
        var regions = content.regions();
        var equalsRegion = regions.get(regions.size() - 2);
        var descriptionRegion = regions.getLast();

        assertThat(texts.getFirst().baselineOffsetSs())
            .isNotCloseTo(texts.getLast().baselineOffsetSs(), TOLERANCE);
        assertThat(equalsRegion.yOffsetSs()).isCloseTo(descriptionRegion.yOffsetSs(), TOLERANCE);
        assertThat(equalsRegion.heightSs()).isCloseTo(descriptionRegion.heightSs(), TOLERANCE);
    }

    @Test
    void testEqualsSignIsCenteredOnTheXHeightOfADescription() {
        var texts = textItems(tempoContent(BeatUnit.CROTCHET, "a tempo"));
        var equalsCenterYSs = texts.getFirst().baselineOffsetSs()
            + ReferenceInk.from(texts.getFirst().text(), FONT).centerYSs();
        var textBaselineYSs = texts.getLast().baselineOffsetSs();

        assertThat(equalsCenterYSs)
            .isCloseTo(textBaselineYSs + ReferenceInk.from("x", FONT).centerYSs(), TOLERANCE);
    }

    @Test
    void testEqualsSignStandsOnTheTextBaselineWithoutADescription() {
        var texts = textItems(tempoContent(BeatUnit.CROTCHET, ""));

        assertThat(texts.getFirst().baselineOffsetSs())
            .isCloseTo(texts.getLast().baselineOffsetSs(), TOLERANCE);
    }
}
