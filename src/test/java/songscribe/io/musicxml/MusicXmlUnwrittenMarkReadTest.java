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
package songscribe.io.musicxml;

import java.util.EnumSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.audiveris.proxymusic.AccidentalValue;
import org.audiveris.proxymusic.BackwardForward;
import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.audiveris.proxymusic.StemValue;
import org.audiveris.proxymusic.Step;
import org.audiveris.proxymusic.WedgeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Direction;
import songscribe.dom.NoteValue;
import songscribe.dom.Syllabic;
import songscribe.io.DamagedDocumentException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static songscribe.io.XmlFixtures.attr;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.emptyTag;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.HALIGN_LEFT_ATTRIBUTE;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.annotationDirection;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.beatChangeTo;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.eighthOnStep;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.invisibleBarline;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.lyricNumbered;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.metronome;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.threeNoteTuplet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.timeModification;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.wedge;

/**
 * A file that holds a mark SongScribe never writes is refused, and no song is made from it. Such a
 * mark includes a word that is on no MusicXML list, such as a misspelled bar style, and a mark that
 * lacks a part SongScribe always writes, such as a pitched note with no step. The corpus is
 * one document for each such mark, beside the same document with a mark that SongScribe does write,
 * which the reader accepts: a refusal that the document reaches only because it is malformed
 * elsewhere would prove nothing.
 *
 * <p>An element that the MusicXML schema does not allow in its place is not such a mark: the
 * reader ignores it.
 */
class MusicXmlUnwrittenMarkReadTest extends UnitTest {

    /** A beat unit that no SongScribe beat unit is written as. */
    private static final String UNWRITTEN_BEAT_UNIT = "64th";

    private static final String WRITTEN_TEMPO_UNIT = NoteTypeMapping.toMusicXml(NoteValue.QUARTER);
    private static final String WRITTEN_BEAT_CHANGE_UNIT = NoteTypeMapping.toMusicXml(NoteValue.EIGHTH);
    private static final String PER_MINUTE = "92";
    private static final String WRITTEN_NOTE_TYPE = NoteTypeMapping.toMusicXml(NoteValue.EIGHTH);
    private static final String UNWRITTEN_NOTE_TYPE = UNWRITTEN_BEAT_UNIT;
    private static final String TRIPLET_ACTUAL_NOTES = "3";
    private static final String TRIPLET_NORMAL_NOTES = "2";
    private static final String BEAT_UNIT_DOT = "<beat-unit-dot/>";

    private static final String WRITTEN_ENDING_START_NUMBER = EndingNumber.FIRST.token();
    private static final String WRITTEN_ENDING_STOP_NUMBER = EndingNumber.SECOND.token();
    private static final String UNWRITTEN_ENDING_NUMBER = "3";

    private static final String GARBLED_BAR_STYLE = "lihgt-heavy";
    private static final String GARBLED_REPEAT_DIRECTION = "bakward";
    private static final String GARBLED_ACCIDENTAL = "shrap";
    private static final String GARBLED_WEDGE_TYPE = "cresendo";

    private static final String WRITTEN_STEP = Step.C.value();
    private static final String UNPITCHED = "<unpitched/>";
    private static final String METRONOME_NOTE = MusicXmlTags.METRONOME_NOTE;
    private static final String METRONOME_TYPE = "metronome-type";

    private static final String REPEAT = "repeat";
    private static final String ATTR_DIRECTION = "direction";
    private static final String MISPLACED_WORDS = "Allegro";

    private static final String WRITTEN_DYNAMIC = "<f/>";
    private static final String UNWRITTEN_DYNAMIC = "<sf/>";

    private static final String WRITTEN_LYRIC_NUMBER = "1";
    private static final String NON_NUMERIC_LYRIC_NUMBER = "x";

    private static final String LYRIC_EXTEND = "extend";
    private static final String SECOND_MEASURE_NUMBER = "2";
    private static final String CHANGED_FIFTHS = "1";

    /**
     * @param writtenBody the measure body with a mark that SongScribe writes
     * @param unwrittenBody the same body with the mark replaced by one that it never writes
     */
    private record UnwrittenMarkCase(String description, String writtenBody, String unwrittenBody) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<UnwrittenMarkCase> unwrittenMarkCases() {
        return Stream.of(
            new UnwrittenMarkCase("an accidental glyph",
                accidentalBody(AccidentalValue.SHARP.value()), accidentalBody(AccidentalValue.QUARTER_SHARP.value())),
            new UnwrittenMarkCase("a barline style",
                barlineBody(BarStyle.LIGHT_HEAVY.value()), barlineBody(BarStyle.DASHED.value())),
            new UnwrittenMarkCase("a hairpin of type continue",
                hairpinBody(WedgeType.CRESCENDO.value()), hairpinBody(WedgeType.CONTINUE.value())),
            new UnwrittenMarkCase("a volta ending numbered other than 1 or 2",
                endingBody(WRITTEN_ENDING_START_NUMBER), endingBody(UNWRITTEN_ENDING_NUMBER)),
            new UnwrittenMarkCase("a tempo change with an unknown beat unit",
                tempoBody(WRITTEN_TEMPO_UNIT, ""), tempoBody(UNWRITTEN_BEAT_UNIT, "")),
            new UnwrittenMarkCase("a tempo change with a dot count that no beat unit has",
                tempoBody(WRITTEN_TEMPO_UNIT, BEAT_UNIT_DOT), tempoBody(WRITTEN_TEMPO_UNIT, BEAT_UNIT_DOT + BEAT_UNIT_DOT)),
            new UnwrittenMarkCase("a beat change with an unknown beat unit",
                beatChangeBody(WRITTEN_BEAT_CHANGE_UNIT), beatChangeBody(UNWRITTEN_BEAT_UNIT)),
            new UnwrittenMarkCase("a time modification with an unknown normal type",
                tripletBody(WRITTEN_NOTE_TYPE), tripletBody(UNWRITTEN_NOTE_TYPE)),
            new UnwrittenMarkCase("a barline style that is no MusicXML word",
                barlineBody(BarStyle.LIGHT_HEAVY.value()), barlineBody(GARBLED_BAR_STYLE)),
            new UnwrittenMarkCase("a repeat direction that is no MusicXML word",
                repeatBody(BackwardForward.BACKWARD.value()), repeatBody(GARBLED_REPEAT_DIRECTION)),
            new UnwrittenMarkCase("an accidental that is no MusicXML word",
                accidentalBody(AccidentalValue.SHARP.value()), accidentalBody(GARBLED_ACCIDENTAL)),
            new UnwrittenMarkCase("a pitch step that is no MusicXML word",
                middleCEighth(), eighthOnStep(MusicXmlRoundTripSupport.GARBLED_STEP)),
            new UnwrittenMarkCase("a hairpin type that is no MusicXML word",
                hairpinBody(WedgeType.CRESCENDO.value()), hairpinBody(GARBLED_WEDGE_TYPE)),
            withoutPart("a pitched note with no step",
                eighthOnStep(WRITTEN_STEP), element(MusicXmlRoundTripSupport.STEP, WRITTEN_STEP)),
            new UnwrittenMarkCase("a note that is not a rest and states no pitch",
                middleCEighth(), middleCEighth().replace(MusicXmlRoundTripSupport.MIDDLE_C_PITCH, UNPITCHED)),
            withoutPart("a barline with no style",
                barlineBody(BarStyle.LIGHT_HEAVY.value()),
                element(MusicXmlRoundTripSupport.BAR_STYLE, BarStyle.LIGHT_HEAVY.value())),
            withoutPart("an ending with no type",
                endingBody(WRITTEN_ENDING_START_NUMBER),
                ' ' + attr(MusicXmlRoundTripSupport.ATTR_TYPE, MusicXmlRoundTripSupport.TYPE_START)),
            withoutPart("a hairpin with no type",
                hairpinBody(WedgeType.CRESCENDO.value()),
                ' ' + attr(MusicXmlRoundTripSupport.ATTR_TYPE, WedgeType.CRESCENDO.value())),
            withoutPart("a tempo change with no beat unit",
                tempoBody(WRITTEN_TEMPO_UNIT, ""), element(MusicXmlRoundTripSupport.BEAT_UNIT, WRITTEN_TEMPO_UNIT)),
            withoutPart("a tempo change with no speed",
                tempoBody(WRITTEN_TEMPO_UNIT, ""), element(MusicXmlTags.PER_MINUTE, PER_MINUTE)),
            new UnwrittenMarkCase("a beat change with one note",
                beatChangeBody(WRITTEN_BEAT_CHANGE_UNIT),
                middleCEighth() + metronome(element(METRONOME_NOTE, element(METRONOME_TYPE, WRITTEN_BEAT_CHANGE_UNIT)))
                    + middleCEighth()),
            new UnwrittenMarkCase("a dynamic that no dynamic is written as",
                dynamicBody(WRITTEN_DYNAMIC), dynamicBody(UNWRITTEN_DYNAMIC)),
            withoutPart("an annotation with no halign",
                annotationDirection() + middleCEighth(), HALIGN_LEFT_ATTRIBUTE),
            withoutPart("a lyric with no number",
                lyricBody(), lyricNumberAttribute(WRITTEN_LYRIC_NUMBER)),
            withoutPart("a lyric with no syllabic",
                lyricBody(), element(MusicXmlRoundTripSupport.SYLLABIC, SyllabicMapping.toMusicXml(Syllabic.SINGLE).value())),
            withoutPart("a lyric extension with no type",
                extendedLyricBody(), ' ' + attr(MusicXmlRoundTripSupport.ATTR_TYPE, MusicXmlRoundTripSupport.TYPE_START)),
            new UnwrittenMarkCase("a key change after a note in the same measure",
                keyChangeAfter(barlineBody(BarStyle.LIGHT_HEAVY.value())), keyChangeAfter(middleCEighth())),
            new UnwrittenMarkCase("a key change on a line with no element",
                keyChangeAfter(barlineBody(BarStyle.LIGHT_HEAVY.value())), keyChangeAfter("")),
            new UnwrittenMarkCase("a lyric whose number is no integer",
                lyricBody(), lyricBody().replace(
                    lyricNumberAttribute(WRITTEN_LYRIC_NUMBER), lyricNumberAttribute(NON_NUMERIC_LYRIC_NUMBER)))
        );
    }

    /** One case for each stem value that no stem is written as. */
    static Stream<UnwrittenMarkCase> unwrittenStemCases() {
        var writtenStems = EnumSet.allOf(Direction.class).stream().map(StemMapping::toMusicXml).collect(Collectors.toSet());

        return Stream.of(StemValue.values())
            .filter(value -> !writtenStems.contains(value))
            .map(value -> new UnwrittenMarkCase("a stem of " + value.value(),
                stemBody(StemMapping.toMusicXml(Direction.UP)), stemBody(value)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unwrittenStemCases")
    void testAFileWithAStemThatNoStemIsWrittenAsIsRefused(UnwrittenMarkCase testCase) {
        assertUnwrittenMarkRefused(testCase);
    }

    private static String stemBody(StemValue value) {
        return middleCEighth(element(MusicXmlTags.STEM, value.value()));
    }

    private static String dynamicBody(String dynamic) {
        return middleCEighth(element(MusicXmlRoundTripSupport.NOTATIONS, element(MusicXmlTags.DYNAMICS, dynamic)));
    }

    private static String lyricBody() {
        return middleCEighth(lyricNumbered(Integer.parseInt(WRITTEN_LYRIC_NUMBER)));
    }

    /** A lyric that continues into the next note, stating the {@code type} of its {@code <extend>}. */
    private static String extendedLyricBody() {
        var extension = emptyTag(
            LYRIC_EXTEND, MusicXmlRoundTripSupport.ATTR_TYPE, MusicXmlRoundTripSupport.TYPE_START);

        return middleCEighth(lyricNumbered(Integer.parseInt(WRITTEN_LYRIC_NUMBER))
            .replace(closeTag(MusicXmlRoundTripSupport.LYRIC), extension + closeTag(MusicXmlRoundTripSupport.LYRIC)));
    }

    /** {@code before}, then a second measure that begins with a key change on the same line. */
    private static String keyChangeAfter(String before) {
        return before
            + closeTag(MusicXmlRoundTripSupport.MEASURE) + '\n'
            + openTag(MusicXmlRoundTripSupport.MEASURE, MusicXmlRoundTripSupport.ATTR_NUMBER, SECOND_MEASURE_NUMBER) + '\n'
            + element(MusicXmlRoundTripSupport.ATTRIBUTES,
                element(MusicXmlRoundTripSupport.KEY, element(MusicXmlRoundTripSupport.FIFTHS, CHANGED_FIFTHS)))
            + middleCEighth();
    }

    private static String lyricNumberAttribute(String number) {
        return ' ' + attr(MusicXmlRoundTripSupport.ATTR_NUMBER, number);
    }

    /**
     * The case whose unwritten body is {@code writtenBody} with {@code part}, which SongScribe always
     * writes, taken out.
     */
    private static UnwrittenMarkCase withoutPart(String description, String writtenBody, String part) {
        if (!writtenBody.contains(part)) {
            throw new IllegalArgumentException("The written body of '" + description + "' does not hold " + part);
        }

        return new UnwrittenMarkCase(description, writtenBody, writtenBody.replace(part, ""));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unwrittenMarkCases")
    void testAFileWithAMarkThatSongScribeNeverWritesIsRefused(UnwrittenMarkCase testCase) {
        assertUnwrittenMarkRefused(testCase);
    }

    private static void assertUnwrittenMarkRefused(UnwrittenMarkCase testCase) {
        assertThatCode(() -> parse(scoreWithMeasureBody(testCase.writtenBody()))).doesNotThrowAnyException();

        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> parse(scoreWithMeasureBody(testCase.unwrittenBody())));
    }

    @Test
    void testAKeyWithNoFifthsIsRefused() {
        var document = scoreWithMeasureBody(middleCEighth()).replace(
            element(MusicXmlRoundTripSupport.KEY, element(MusicXmlRoundTripSupport.FIFTHS, "0")),
            openTag(MusicXmlRoundTripSupport.KEY) + closeTag(MusicXmlRoundTripSupport.KEY));

        assertThatExceptionOfType(DamagedDocumentException.class).isThrownBy(() -> parse(document));
    }

    @Test
    void testADocumentWithNoPartIsRefused() {
        var document = scoreWithMeasureBody(middleCEighth())
            .replaceFirst("(?s)<" + MusicXmlRoundTripSupport.PART + " .*</" + MusicXmlRoundTripSupport.PART + '>', "");

        assertThatExceptionOfType(DamagedDocumentException.class).isThrownBy(() -> parse(document));
    }

    @Test
    void testAnElementThatTheSchemaDoesNotAllowInItsPlaceIsTolerated() {
        var noteWithMisplacedWords = middleCEighth(element(MusicXmlRoundTripSupport.WORDS, MISPLACED_WORDS));

        assertThatCode(() -> parse(scoreWithMeasureBody(noteWithMisplacedWords))).doesNotThrowAnyException();
    }

    /** Three eighths under one tuplet bracket, each stating {@code normalType} in its time modification. */
    private static String tripletBody(String normalType) {
        return threeNoteTuplet(timeModification(TRIPLET_ACTUAL_NOTES, TRIPLET_NORMAL_NOTES, normalType));
    }

    private static String accidentalBody(String glyph) {
        return middleCEighth(element(MusicXmlTags.ACCIDENTAL, glyph));
    }

    private static String barlineBody(String style) {
        return middleCEighth()
            + openTag(MusicXmlRoundTripSupport.BARLINE, MusicXmlRoundTripSupport.ATTR_LOCATION, RightLeftMiddle.RIGHT.value())
            + element(MusicXmlRoundTripSupport.BAR_STYLE, style)
            + closeTag(MusicXmlRoundTripSupport.BARLINE) + '\n';
    }

    /** An eighth closed by a right repeat sign facing {@code direction}. */
    private static String repeatBody(String direction) {
        return middleCEighth()
            + openTag(MusicXmlRoundTripSupport.BARLINE, MusicXmlRoundTripSupport.ATTR_LOCATION, RightLeftMiddle.RIGHT.value())
            + element(MusicXmlRoundTripSupport.BAR_STYLE, BarStyle.LIGHT_HEAVY.value())
            + emptyTag(REPEAT, ATTR_DIRECTION, direction)
            + closeTag(MusicXmlRoundTripSupport.BARLINE) + '\n';
    }

    private static String hairpinBody(String startType) {
        return wedge(startType) + middleCEighth() + middleCEighth()
            + wedge(WedgeType.STOP.value()) + middleCEighth();
    }

    private static String endingBody(String startNumber) {
        return invisibleBarline(RightLeftMiddle.LEFT.value(), startNumber, MusicXmlRoundTripSupport.TYPE_START)
            + middleCEighth()
            + invisibleBarline(RightLeftMiddle.RIGHT.value(), WRITTEN_ENDING_STOP_NUMBER, MusicXmlRoundTripSupport.TYPE_STOP);
    }

    private static String tempoBody(String beatUnit, String dots) {
        return metronome(element(MusicXmlRoundTripSupport.BEAT_UNIT, beatUnit) + dots
            + element(MusicXmlTags.PER_MINUTE, PER_MINUTE)) + middleCEighth();
    }

    private static String beatChangeBody(String beatUnit) {
        return middleCEighth() + metronome(beatChangeTo(beatUnit)) + middleCEighth();
    }
}
