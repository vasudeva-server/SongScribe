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

import org.assertj.core.data.Offset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.CollisionRegion;
import songscribe.dom.DocumentScale;
import songscribe.dom.NoteValue;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;
import songscribe.font.TextMeasurement;
import songscribe.smufl.SMuFLMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The vertical placement of the notes in a metronome marking. The corpus is the engraving rule: a
 * note with a stem stands on the text baseline, and a whole note is centered on the equals sign.
 * The equals sign is centered on the x-height of a description, and stands on the text baseline
 * when there is none.
 */
class MetronomeContentTest extends UnitTest {

    /** Point size of the stand-in annotation font, in document pixels. */
    private static final int ANNOTATION_FONT_SIZE_PX = 14;

    private static final Font FONT = new Font(Font.SERIF, Font.PLAIN, ANNOTATION_FONT_SIZE_PX);

    private static final Offset<Double> TOLERANCE = within(1.0e-6);

    private static final int BEATS_PER_MINUTE = 140;

    private static double inkCenterYSs(String text) {
        return DocumentScale.pxToSs(
            TextMeasurement.requireVisualBounds(text, FONT).getCenterY());
    }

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

    @ParameterizedTest
    @EnumSource(BeatUnit.class)
    void testStemmedNoteStandsOnTheBaselineAndWholeNoteIsCenteredOnTheEqualsSign(BeatUnit unit) {
        var content = contentStartingWith(unit);
        var region = content.regions().getFirst();
        var textBaselineYSs = textItems(content).getFirst().baselineOffsetSs();

        if (unit.noteValue() == NoteValue.WHOLE) {
            var equalsCenterYSs = textBaselineYSs + inkCenterYSs(MetronomeContent.EQUALS_STR);

            assertThat(region.yOffsetSs() + region.heightSs() / 2)
                .isCloseTo(equalsCenterYSs, TOLERANCE);
        } else {
            assertThat(region.yOffsetSs() + region.heightSs())
                .isCloseTo(textBaselineYSs, TOLERANCE);
        }
    }

    @ParameterizedTest
    @EnumSource(BeatUnit.class)
    void testEqualsSignIsCenteredOnTheXHeightOfADescription(BeatUnit unit) {
        var content = tempoContent(unit, "a tempo");
        var texts = textItems(content);
        var equalsCenterYSs =
            texts.getFirst().baselineOffsetSs() + inkCenterYSs(MetronomeContent.EQUALS_STR);
        var textBaselineYSs = texts.getLast().baselineOffsetSs();

        assertThat(equalsCenterYSs).isCloseTo(textBaselineYSs + inkCenterYSs("x"), TOLERANCE);

        var note = content.regions().getFirst();

        if (unit.noteValue() == NoteValue.WHOLE) {
            assertThat(note.yOffsetSs() + note.heightSs() / 2)
                .isCloseTo(equalsCenterYSs, TOLERANCE);
        } else {
            assertThat(note.yOffsetSs() + note.heightSs()).isCloseTo(textBaselineYSs, TOLERANCE);
        }
    }

    @ParameterizedTest
    @EnumSource(BeatUnit.class)
    void testEqualsSignStandsOnTheTextBaselineWithoutADescription(BeatUnit unit) {
        var texts = textItems(tempoContent(unit, ""));

        assertThat(texts.getFirst().baselineOffsetSs())
            .isCloseTo(texts.getLast().baselineOffsetSs(), TOLERANCE);
    }
}
