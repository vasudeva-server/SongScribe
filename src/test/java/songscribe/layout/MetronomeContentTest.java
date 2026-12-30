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
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.DocumentScale;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;
import songscribe.font.InstalledFonts;
import songscribe.font.ReferenceInk;
import songscribe.font.TextMeasurement;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assumptions.abort;

/**
 * What a metronome marking shows, and its geometry: the order of its parts, the placement of its
 * notes and equals sign, and its regions. The corpus of the tests of the placement of the notes and
 * of the equals sign is the engraving rule: a note with a stem stands on the text baseline, a whole
 * note is centered on the equals sign, and the gap is the same on both sides of the equals sign and
 * in every tempo and beat change. The other tests, the order included, derive from the contract of
 * {@link MetronomeContent}.
 */
class MetronomeContentTest extends UnitTest {

    private static final int ANNOTATION_FONT_SIZE_DOC_PX = 14;

    private static final Font FONT = new Font(Font.SERIF, Font.PLAIN, ANNOTATION_FONT_SIZE_DOC_PX);

    private static final double TOLERANCE_SS = 1.0e-6;

    private static final Offset<Double> TOLERANCE = within(TOLERANCE_SS);

    private static final int BEATS_PER_MINUTE = 140;

    private static final String EQUALS_SIGN = "=";

    /** In lowercase, so that a tempo change draws it as it is. */
    private static final String DESCRIPTION = "a tempo";

    private enum TempoKind {

        SONG_TEMPO("song tempo", MetronomeContent::forSongTempo),
        TEMPO_CHANGE("tempo change", MetronomeContent::forTempoChange);

        private final String description;
        private final BiFunction<Tempo, Font, MetronomeContent> factory;

        TempoKind(String description, BiFunction<Tempo, Font, MetronomeContent> factory) {
            this.description = description;
            this.factory = factory;
        }

        private MetronomeContent content(BeatUnit unit, TempoMarking marking, Font font) {
            return factory.apply(
                new Tempo(unit, new BeatsPerMinute(BEATS_PER_MINUTE), marking), font);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    private static MetronomeContent tempoContent(
        TempoKind kind, BeatUnit unit, String description) {

        return kind.content(unit, new TempoMarking.Metronome(description), FONT);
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

    private static TextItem equalsSign(MetronomeContent content) {
        return textItems(content).stream()
            .filter(item -> item.text().equals(EQUALS_SIGN))
            .findFirst()
            .orElseThrow();
    }

    /** The font that draws the item, at the size that text is measured in. */
    private static Font fontInDocPx(TextItem item) {
        return item.scaledFont().awtFont().deriveFont((float) ANNOTATION_FONT_SIZE_DOC_PX);
    }

    private static double textBaselineYSs(MetronomeContent content) {
        return textItems(content).getFirst().baselineOffsetSs();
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

    /**
     * Every beat change; and, for the song's tempo and for a tempo change, every beat unit with and
     * without a description, and a text-only mark.
     */
    private static Stream<Mark> marks() {
        var beatChanges = Stream.of(BeatUnit.values()).flatMap(from -> Stream.of(BeatUnit.values())
            .map(to -> new Mark(
                from + " to " + to,
                List.of(from, to),
                MetronomeContent.forBeatChange(new BeatChange(from, to), FONT))));
        var tempos = Stream.of(TempoKind.values()).flatMap(MetronomeContentTest::tempoMarks);

        return Stream.concat(beatChanges, tempos);
    }

    private static Stream<Mark> tempoMarks(TempoKind kind) {
        var metronomes = Stream.of(BeatUnit.values()).flatMap(unit -> Stream.of(DESCRIPTION, "")
            .map(description -> new Mark(
                kind + " " + unit + " '" + description + "'",
                List.of(unit),
                tempoContent(kind, unit, description))));
        var textOnly = new Mark(
            "text-only " + kind,
            List.of(),
            kind.content(BeatUnit.CROTCHET, new TempoMarking.TextOnly("Freely"), FONT));

        return Stream.concat(metronomes, Stream.of(textOnly));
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

    private static double ascentSs(Font font) {
        return TextMeasurement.fontAscentSs(font).value();
    }

    private static double descentSs(Font font) {
        return TextMeasurement.fontDescentSs(font).value();
    }

    private static double separatorWidthSs(Font font) {
        return TextMeasurement.textWidthSs(font, MetronomeContent.DESCRIPTION_SEPARATOR).value();
    }

    private static void assertRegionIsTheLineBoxOf(
        Font font, TextItem text, MetronomeContent content) {

        var ascentSs = ascentSs(font);

        assertThat(content.regions().all()).anySatisfy(region -> {
            assertThat(startsInside(text, region)).isTrue();
            assertThat(region.yOffsetSs())
                .isCloseTo(text.baselineOffsetSs() - ascentSs, TOLERANCE);
            assertThat(region.heightSs()).isCloseTo(ascentSs + descentSs(font), TOLERANCE);
        });
    }

    @ParameterizedTest
    @MethodSource("marks")
    void testEveryTextStandsOnOneBaselineAndItsRegionIsTheFontLineBox(Mark mark) {
        var content = mark.content();
        var baselineYSs = textBaselineYSs(content);

        assertThat(textItems(content)).allSatisfy(text -> {
            assertThat(text.baselineOffsetSs()).isCloseTo(baselineYSs, TOLERANCE);
            assertRegionIsTheLineBoxOf(fontInDocPx(text), text, content);
        });
    }

    /**
     * The upright and italic fonts of {@link #FONT} can have the same measurements, and then a test
     * with it cannot tell which of the two was measured.
     *
     * @param measurements the font that is returned differs from its italic in at least one
     */
    private static Font uprightFontWhoseItalicDiffersIn(
        String measurementNames, List<ToDoubleFunction<Font>> measurements) {

        return InstalledFonts.getAllFonts().stream()
            .map(font -> font.deriveFont((float) ANNOTATION_FONT_SIZE_DOC_PX))
            .filter(font -> font.canDisplayUpTo(DESCRIPTION) == -1)
            .filter(font -> {
                var italic = InstalledFonts.italicOf(font);

                return measurements.stream().anyMatch(measurement ->
                    Math.abs(measurement.applyAsDouble(font) - measurement.applyAsDouble(italic))
                        > TOLERANCE_SS);
            })
            .findFirst()
            .orElseGet(() -> abort(
                "no installed upright font differs from its italic in " + measurementNames
                + ", so this machine cannot show which of the two was measured"));
    }

    private static MetronomeContent describedTempoChange(Font font) {
        return TempoKind.TEMPO_CHANGE.content(
            BeatUnit.CROTCHET, new TempoMarking.Metronome(DESCRIPTION), font);
    }

    @Test
    void testTheRegionOfTheDescriptionOfATempoChangeIsTheLineBoxOfTheItalicFont() {
        var font = uprightFontWhoseItalicDiffersIn(
            "ascent or descent",
            List.of(MetronomeContentTest::ascentSs, MetronomeContentTest::descentSs));
        var content = describedTempoChange(font);

        assertRegionIsTheLineBoxOf(
            InstalledFonts.italicOf(font), textItems(content).getFirst(), content);
    }

    private enum Slant { UPRIGHT, ITALIC }

    private record DrawnText(String text, Slant slant) {

        private static DrawnText of(TextItem item) {
            var slant = item.scaledFont().awtFont().isItalic() ? Slant.ITALIC : Slant.UPRIGHT;

            return new DrawnText(item.text(), slant);
        }
    }

    /**
     * @param expectedParts what the mark draws, in order: a {@link DrawnText} for each text, and
     *     the glyph of each note
     */
    private record TempoCase(
        String description,
        TempoKind kind,
        TempoMarking marking,
        List<Object> expectedParts) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<TempoCase> tempoCases() {
        var note = BeatUnit.CROTCHET.metronomeGlyph();
        var equalsSign = new DrawnText(EQUALS_SIGN, Slant.UPRIGHT);
        var number = new DrawnText(String.valueOf(BEATS_PER_MINUTE), Slant.UPRIGHT);

        return Stream.of(
            new TempoCase(
                "song tempo with a description",
                TempoKind.SONG_TEMPO,
                new TempoMarking.Metronome("very slow"),
                List.of(new DrawnText("Very slow", Slant.UPRIGHT), note, equalsSign, number)),
            new TempoCase(
                "song tempo without a description",
                TempoKind.SONG_TEMPO,
                new TempoMarking.Metronome(""),
                List.of(note, equalsSign, number)),
            new TempoCase(
                "text-only song tempo",
                TempoKind.SONG_TEMPO,
                new TempoMarking.TextOnly("very slow"),
                List.of(new DrawnText("Very slow", Slant.UPRIGHT))),
            new TempoCase(
                "tempo change with a description",
                TempoKind.TEMPO_CHANGE,
                new TempoMarking.Metronome("Tempo I"),
                List.of(new DrawnText("tempo i", Slant.ITALIC), note, equalsSign, number)),
            new TempoCase(
                "tempo change without a description",
                TempoKind.TEMPO_CHANGE,
                new TempoMarking.Metronome(""),
                List.of(note, equalsSign, number)),
            new TempoCase(
                "text-only tempo change",
                TempoKind.TEMPO_CHANGE,
                new TempoMarking.TextOnly("Faster"),
                List.of(new DrawnText("faster", Slant.ITALIC))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tempoCases")
    void testATempoShowsItsDescriptionInTheStyleOfItsKindAndThenTheMetronome(TempoCase testCase) {
        var content = testCase.kind().content(BeatUnit.CROTCHET, testCase.marking(), FONT);

        assertThat(content.items())
            .<Object>map(item -> switch (item) {
                case GlyphItem glyph -> glyph.glyph();
                case TextItem text -> DrawnText.of(text);
            })
            .isEqualTo(testCase.expectedParts());
    }

    private static void assertSpaceAfterDescriptionIsTheSeparatorIn(
        Font font, MetronomeContent content) {

        var description = textItems(content).getFirst();
        var descriptionEndXSs = description.xSs()
            + TextMeasurement.textWidthSs(fontInDocPx(description), description.text()).value();
        var spaceSs = noteItems(content).getFirst().xSs() - descriptionEndXSs;

        assertThat(spaceSs).isCloseTo(separatorWidthSs(font), TOLERANCE);
    }

    private static Stream<Arguments> tempoKindsAndUnits() {
        return Stream.of(TempoKind.values()).flatMap(kind -> Stream.of(BeatUnit.values())
            .map(unit -> Arguments.of(kind, unit)));
    }

    @ParameterizedTest(name = "{0}, {1}")
    @MethodSource("tempoKindsAndUnits")
    void testTwoSpacesSeparateTheDescriptionFromTheNote(TempoKind kind, BeatUnit unit) {
        assertSpaceAfterDescriptionIsTheSeparatorIn(FONT, tempoContent(kind, unit, DESCRIPTION));
    }

    @Test
    void testTheSpaceAfterTheDescriptionOfATempoChangeHasTheWidthInTheUprightFont() {
        var font = uprightFontWhoseItalicDiffersIn(
            "the width of the separator", List.of(MetronomeContentTest::separatorWidthSs));

        assertSpaceAfterDescriptionIsTheSeparatorIn(font, describedTempoChange(font));
    }

    private record MarkForm(String description, Function<BeatUnit, MetronomeContent> content) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static final List<MarkForm> MARK_FORMS = Stream.concat(
        Stream.of(new MarkForm("beat change", MetronomeContentTest::contentStartingWith)),
        Stream.of(TempoKind.values()).flatMap(kind -> Stream.of(
            new MarkForm(
                kind + " with a description", unit -> tempoContent(kind, unit, DESCRIPTION)),
            new MarkForm(
                kind + " without a description", unit -> tempoContent(kind, unit, "")))))
        .toList();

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
            var signInkPx = TextMeasurement.inkBounds(sign.text(), FONT);
            var signLeftSs = inkLeftSs(sign);
            var signRightSs = signLeftSs + DocumentScale.pxToSs(signInkPx.width());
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
                    TextMeasurement.inkBounds(text.text(), FONT).leftBearing());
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
    @MethodSource("marks")
    void testNoHorizontalGapLiesBetweenRegions(Mark mark) {
        var regions = mark.content().regions().all();

        for (var i = 1; i < regions.size(); i++) {
            var previous = regions.get(i - 1);

            assertThat(regions.get(i).xOffsetSs())
                .isLessThanOrEqualTo(previous.xOffsetSs() + previous.widthSs() + TOLERANCE_SS);
        }
    }
}
