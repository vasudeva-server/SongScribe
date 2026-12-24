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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.DocumentScale;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;
import songscribe.font.ReferenceInk;
import songscribe.font.TextMeasurement;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The geometry of a metronome marking: the placement of its notes and equals sign, and its regions.
 * The corpus of the tests of the notes and of the equals sign is the engraving rule: a note with a
 * stem stands on the text baseline, and a whole note is centered on the equals sign. The equals sign
 * is centered on the x-height of a description, and stands on the text baseline when there is none.
 * The gap is the same on both sides of the equals sign, and in every tempo and beat change. The tests of the regions derive from the contract of {@link MetronomeContent}.
 */
class MetronomeContentTest extends UnitTest {

    private static final int ANNOTATION_FONT_SIZE_DOC_PX = 14;

    private static final Font FONT = new Font(Font.SERIF, Font.PLAIN, ANNOTATION_FONT_SIZE_DOC_PX);

    private static final double TOLERANCE_SS = 1.0e-6;

    private static final Offset<Double> TOLERANCE = within(TOLERANCE_SS);

    private static final int BEATS_PER_MINUTE = 140;

    private static final String EQUALS_SIGN = "=";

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

    private static List<GlyphItem> glyphItems(MetronomeContent content) {
        return content.items().stream()
            .filter(GlyphItem.class::isInstance)
            .map(GlyphItem.class::cast)
            .toList();
    }

    private static List<GlyphItem> noteItems(MetronomeContent content) {
        return glyphItems(content).stream()
            .filter(item -> item.glyph() != SMuFLGlyph.MET_AUGMENTATION_DOT)
            .toList();
    }

    private static List<GlyphItem> notesOf(MetronomeContent content, BeatUnit unit) {
        return noteItems(content).stream()
            .filter(item -> item.glyph() == unit.metronomeGlyph())
            .toList();
    }

    private static boolean isEqualsSign(TextItem item) {
        return item.text().strip().equals(EQUALS_SIGN);
    }

    private static TextItem equalsSign(MetronomeContent content) {
        return textItems(content).stream()
            .filter(MetronomeContentTest::isEqualsSign)
            .findFirst()
            .orElseThrow();
    }

    /**
     * @return the baseline of the number and description, or of the equals sign in a mark that has
     *     neither
     */
    private static double textBaselineYSs(MetronomeContent content) {
        return textItems(content).stream()
            .filter(Predicate.not(MetronomeContentTest::isEqualsSign))
            .findFirst()
            .orElseGet(() -> equalsSign(content))
            .baselineOffsetSs();
    }

    private static double inkCenterYSs(TextItem item) {
        return item.baselineOffsetSs() + ReferenceInk.from(item.text(), FONT).centerYSs();
    }

    private static boolean startsInside(TypesetItem item, CollisionRegion region) {
        return item.xSs() >= region.xOffsetSs() - TOLERANCE_SS
            && item.xSs() < region.xOffsetSs() + region.widthSs();
    }

    private static MetronomeContent contentStartingWith(BeatUnit unit) {
        return MetronomeContent.forBeatChange(new BeatChange(unit, BeatUnit.CROTCHET), FONT);
    }

    /**
     * @param units the beat units the mark was built from, in the order they are written; empty
     *     when the mark has no note
     */
    private record Mark(String description, List<BeatUnit> units, MetronomeContent content) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** Every beat change, every tempo with and without a description, and a text-only tempo. */
    private static Stream<Mark> marks() {
        var beatChanges = Stream.of(BeatUnit.values()).flatMap(from -> Stream.of(BeatUnit.values())
            .map(to -> new Mark(
                from + " to " + to,
                List.of(from, to),
                MetronomeContent.forBeatChange(new BeatChange(from, to), FONT))));
        var tempos = Stream.of(BeatUnit.values()).flatMap(unit -> Stream.of("a tempo", "")
            .map(description -> new Mark(
                "tempo " + unit + " '" + description + "'",
                List.of(unit),
                tempoContent(unit, description))));
        var textOnly = new Mark(
            "text-only tempo",
            List.of(),
            MetronomeContent.forTempo(
                new Tempo(
                    BeatUnit.CROTCHET,
                    new BeatsPerMinute(BEATS_PER_MINUTE),
                    new TempoMarking.TextOnly("Freely")),
                FONT));

        return Stream.of(beatChanges, tempos, Stream.of(textOnly)).flatMap(Function.identity());
    }

    private static Stream<Mark> marksWithNotes() {
        return marks().filter(mark -> !mark.units().isEmpty());
    }

    @ParameterizedTest
    @MethodSource("marks")
    void testEachNoteAndTextHasARegionAndEveryItemStartsInsideOne(Mark mark) {
        var content = mark.content();
        var regions = content.regions().all();

        assertThat(regions).hasSize(noteItems(content).size() + textItems(content).size());
        assertThat(content.items()).allSatisfy(item ->
            assertThat(regions).anyMatch(region -> startsInside(item, region)));
    }

    @ParameterizedTest
    @MethodSource("marksWithNotes")
    void testANoteAndItsDotShareOneRegionExactlyAsTallAsTheNoteInk(Mark mark) {
        var content = mark.content();
        var regions = content.regions().all();
        var notes = noteItems(content);

        assertThat(notes).allSatisfy(note -> {
            var bbox = SMuFLMetadata.bboxSs(note.glyph()).scale(note.scale());

            assertThat(regions).anySatisfy(region -> {
                assertThat(startsInside(note, region)).isTrue();
                assertThat(region.yOffsetSs())
                    .isCloseTo(note.baselineOffsetSs() + bbox.topSs(), TOLERANCE);
                assertThat(region.heightSs()).isCloseTo(bbox.heightSs(), TOLERANCE);
            });
        });

        var dottedUnitCount = mark.units().stream().filter(BeatUnit::dotted).count();

        assertThat(glyphItems(content))
            .filteredOn(item -> item.glyph() == SMuFLGlyph.MET_AUGMENTATION_DOT)
            .hasSize(Math.toIntExact(dottedUnitCount))
            .allSatisfy(dot -> assertThat(regions).anyMatch(region ->
                startsInside(dot, region) && notes.stream().anyMatch(note -> startsInside(note, region))));
    }

    @ParameterizedTest
    @MethodSource("marks")
    void testTheRegionOfEachTextIsTheFontLineBoxOnTheTextBaseline(Mark mark) {
        var content = mark.content();
        var ascentSs = TextMeasurement.fontAscentSs(FONT).value();
        var lineHeightSs = ascentSs + TextMeasurement.fontDescentSs(FONT).value();
        var expectedTopYSs = textBaselineYSs(content) - ascentSs;

        assertThat(textItems(content)).allSatisfy(text ->
            assertThat(content.regions().all()).anySatisfy(region -> {
                assertThat(startsInside(text, region)).isTrue();
                assertThat(region.yOffsetSs()).isCloseTo(expectedTopYSs, TOLERANCE);
                assertThat(region.heightSs()).isCloseTo(lineHeightSs, TOLERANCE);
            }));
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
        var baselineYSs = textBaselineYSs(content);

        assertThat(notesOf(content, unit)).isNotEmpty().allSatisfy(note -> {
            var bbox = SMuFLMetadata.bboxSs(note.glyph()).scale(note.scale());

            assertThat(note.baselineOffsetSs() + bbox.bottomSs()).isCloseTo(baselineYSs, TOLERANCE);
        });
    }

    @ParameterizedTest(name = "{0}, {1}")
    @MethodSource("wholeNoteCases")
    void testWholeNoteIsCenteredOnTheEqualsSign(MarkForm form, BeatUnit unit) {
        var content = form.content().apply(unit);
        var equalsCenterYSs = inkCenterYSs(equalsSign(content));

        assertThat(notesOf(content, unit)).isNotEmpty().allSatisfy(note -> {
            var bbox = SMuFLMetadata.bboxSs(note.glyph()).scale(note.scale());
            var inkCenterYSs = note.baselineOffsetSs() + (bbox.topSs() + bbox.bottomSs()) / 2;

            assertThat(inkCenterYSs).isCloseTo(equalsCenterYSs, TOLERANCE);
        });
    }

    /**
     * @param beforeSs from the note or dot in front of the equals sign to the ink of the sign
     * @param afterSs  from the ink of the sign to the ink of the note or number behind it
     */
    private record EqualsSignGaps(double beforeSs, double afterSs) {

        private static EqualsSignGaps of(MetronomeContent content) {
            var items = content.items();
            var sign = equalsSign(content);
            var signIndex = items.indexOf(sign);
            var signInkPx = TextMeasurement.requireVisualBounds(sign.text(), FONT);
            var signLeftSs = inkLeftSs(sign);
            var signRightSs = signLeftSs + DocumentScale.pxToSs(signInkPx.getWidth());
            var glyphBefore = (GlyphItem) items.get(signIndex - 1);
            var glyphRightSs = glyphBefore.xSs()
                + SMuFLMetadata.advanceWidthSs(glyphBefore.glyph()) * glyphBefore.scale();

            return new EqualsSignGaps(
                signLeftSs - glyphRightSs, inkLeftSs(items.get(signIndex + 1)) - signRightSs);
        }

        /** The ink of a note glyph starts at its drawing origin. */
        private static double inkLeftSs(TypesetItem item) {
            return switch (item) {
                case GlyphItem glyph -> glyph.xSs();
                case TextItem text -> text.xSs() + DocumentScale.pxToSs(
                    TextMeasurement.requireVisualBounds(text.text(), FONT).getX());
            };
        }
    }

    @ParameterizedTest
    @MethodSource("marksWithNotes")
    void testTheGapIsTheSameOnBothSidesOfTheEqualsSignAndInEveryMark(Mark mark) {
        var gapSs = EqualsSignGaps.of(contentStartingWith(BeatUnit.CROTCHET)).beforeSs();
        var gaps = EqualsSignGaps.of(mark.content());

        assertThat(gapSs).isPositive();
        assertThat(gaps.beforeSs()).isCloseTo(gapSs, TOLERANCE);
        assertThat(gaps.afterSs()).isCloseTo(gapSs, TOLERANCE);
    }

    @ParameterizedTest
    @EnumSource(BeatUnit.class)
    void testEqualsSignIsCenteredOnTheXHeightOfADescription(BeatUnit unit) {
        var content = tempoContent(unit, "a tempo");
        var textBaselineYSs = textBaselineYSs(content);

        assertThat(equalsSign(content).baselineOffsetSs())
            .describedAs("the sign has to leave the text baseline for the case to be reached")
            .isNotCloseTo(textBaselineYSs, TOLERANCE);
        assertThat(inkCenterYSs(equalsSign(content)))
            .isCloseTo(textBaselineYSs + ReferenceInk.from("x", FONT).centerYSs(), TOLERANCE);
    }

    @ParameterizedTest
    @EnumSource(BeatUnit.class)
    void testEqualsSignStandsOnTheTextBaselineWithoutADescription(BeatUnit unit) {
        var content = tempoContent(unit, "");

        assertThat(equalsSign(content).baselineOffsetSs())
            .isCloseTo(textBaselineYSs(content), TOLERANCE);
    }
}
