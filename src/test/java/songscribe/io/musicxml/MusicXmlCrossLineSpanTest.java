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

package songscribe.io.musicxml;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.audiveris.proxymusic.BackwardForward;
import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Beam;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ElementType;
import songscribe.dom.Ending;
import songscribe.dom.Hairpin;
import songscribe.dom.LineRange;
import songscribe.dom.MarkDamage;
import songscribe.dom.ReportedChange;
import songscribe.dom.Span;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.attr;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.emptyTag;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.EIGHTH_DURATION;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.MIDDLE_C_PITCH;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.note;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * A mark the reader cannot keep is dropped, and the rest of the document is read. Each dropped
 * mark makes one report entry, under its kind's heading, with the reason it was dropped and the
 * elements it sat on, and the notes it sat on stay.
 *
 * <p>A span that opens on one line and closes on the next cannot be represented — a line holds
 * its own spans. A row for each span kind is also read with its notes on one line, which proves
 * the span is dropped for the line break and not for anything else in the markup.
 */
class MusicXmlCrossLineSpanTest extends UnitTest {

    /**
     * One span kind and the elements that carry it from its start marker to its stop marker.
     *
     * <p>The note count is the kind's own business rather than a fixture convention: a beam and a
     * trill are stated by two notes, while a triplet's 3:2 ratio is only satisfied by three, so a
     * two-note triplet is refused for its ratio and would prove nothing about line breaks.
     * A cross-line triplet has three notes too, so the line break is its only defect.
     *
     * @param description the case, as the test's display name
     * @param notes       the span's notes in order, with the barline that splits an ending, the
     *                    first carrying its start marker and the last its stop marker
     * @param spanType    the span the notes build when they all sit on one line
     * @param heading  the report heading the dropped span is reported under
     */
    private record CrossLineCase(
        String description, List<String> notes, Class<? extends Span<?>> spanType, ChangeHeading heading
    ) {

        /** The notes with {@code separator} between the last note and the ones before it. */
        String markupSplitBeforeLastNote(String separator) {
            var upToLast = String.join("", notes.subList(0, notes.size() - 1));
            return upToLast + separator + notes.getLast();
        }
    }

    private static final String TRIPLET_ACTUAL_NOTES = "3";
    private static final String TRIPLET_NORMAL_NOTES = "2";

    /** An {@code <actual-notes>} that no tuplet grade holds, one below the lowest and one above the highest. */
    private static final String TUPLET_ACTUAL_NOTES_BELOW_GRADES = "1";
    private static final String TUPLET_ACTUAL_NOTES_ABOVE_GRADES = "8";

    private static final String NO_NORMAL_NOTES = "0";

    private static final String NEW_SYSTEM =
        "      " + emptyTag(MusicXmlRoundTripSupport.PRINT, MusicXmlRoundTripSupport.ATTR_NEW_SYSTEM, MusicXmlRoundTripSupport.YES) + '\n';

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final LineRange FIRST_LINE_RANGE = new LineRange(FIRST_LINE, FIRST_LINE);

    /** The lines a span's notes land on when {@link #NEW_SYSTEM} splits them. */
    private static final int CROSS_LINE_COUNT = 2;

    @ParameterizedTest(name = "{0}")
    @MethodSource("crossLineCases")
    void testASpanOpeningOnOneLineAndClosingOnTheNextIsDropped(CrossLineCase testCase) throws Exception {
        var result = parseResult(scoreWithMeasureBody(testCase.markupSplitBeforeLastNote(NEW_SYSTEM)));

        assertThat(result.song().getLines())
            .as("a line holds its own spans, so a span across two lines has no line to live on")
            .hasSize(CROSS_LINE_COUNT)
            .allSatisfy(line -> assertThat(line.spanRegistry().getSpans()).isEmpty());
        assertThat(result.report().changes()).containsExactly(new ReportedChange(
            testCase.heading(),
            MarkDamage.LINE_BREAK,
            new LineRange(FIRST_LINE, SECOND_LINE)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("crossLineCases")
    void testTheSameSpanOpeningAndClosingOnOneLineIsRead(CrossLineCase testCase) throws Exception {
        var song = parse(scoreWithMeasureBody(testCase.markupSplitBeforeLastNote("")));

        assertThat(song.getLine(FIRST_LINE).spanRegistry().getSpans())
            .as("the same markup with no line break between the notes builds the span")
            .singleElement()
            .isInstanceOf(testCase.spanType());
    }

    static Stream<CrossLineCase> crossLineCases() {
        return Stream.of(
            new CrossLineCase("a beam", List.of(
                middleCEighth(beam(MusicXmlRoundTripSupport.BEAM_BEGIN)),
                middleCEighth(beam(MusicXmlRoundTripSupport.BEAM_END))), Beam.class, ChangeHeading.BEAMS_REMOVED),
            new CrossLineCase("a tuplet", List.of(
                middleCEighth(tripletRatio(), tupletBracket(MusicXmlRoundTripSupport.TYPE_START)),
                middleCEighth(tripletRatio()),
                middleCEighth(tripletRatio(), tupletBracket(MusicXmlRoundTripSupport.TYPE_STOP))),
                Tuplet.class, ChangeHeading.TUPLETS_REMOVED),
            new CrossLineCase("a trill", List.of(
                middleCEighth(trill(MusicXmlRoundTripSupport.TYPE_START)),
                middleCEighth(trill(MusicXmlRoundTripSupport.TYPE_STOP))), Trill.class, ChangeHeading.TRILLS_REMOVED),
            new CrossLineCase("a hairpin", List.of(
                wedge(MusicXmlRoundTripSupport.WEDGE_CRESCENDO) + middleCEighth(),
                wedge(MusicXmlRoundTripSupport.TYPE_STOP) + middleCEighth()),
                Hairpin.class, ChangeHeading.HAIRPINS_REMOVED),
            new CrossLineCase("an ending", List.of(
                endingStart() + middleCEighth(),
                RIGHT_REPEAT,
                middleCEighth() + endingStop()), Ending.class, ChangeHeading.ENDINGS_REMOVED)
        );
    }

    /**
     * One document with a mark the reader drops, and what the load reports.
     *
     * @param description the mark, as the test's display name
     * @param markup      the measure body holding the mark
     * @param noteCount   the notes {@code markup} writes, each of which stays
     * @param expected    the one entry the dropped mark makes
     */
    private record DroppedMarkCase(String description, String markup, int noteCount, ReportedChange expected) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("droppedMarkCases")
    void testADroppedMarkMakesOneReportEntryAndKeepsItsNotes(DroppedMarkCase testCase) throws Exception {
        var result = parseResult(scoreWithMeasureBody(testCase.markup()));

        assertThat(result.report().changes()).containsExactly(testCase.expected());
        assertThat(result.song().getLines().stream()
            .flatMap(line -> line.getElements().stream())
            .filter(element -> isPlayedElement(element.getType().kind()))
            .count()).isEqualTo(testCase.noteCount());
    }

    @Test
    void testAHairpinLeftOpenOnOneLineDoesNotTakeTheHairpinOfTheNextLine() throws Exception {
        var result = parseResult(scoreWithMeasureBody(
            wedge(MusicXmlRoundTripSupport.WEDGE_CRESCENDO) + middleCEighth() + middleCEighth()
                + NEW_SYSTEM
                + wedge(MusicXmlRoundTripSupport.WEDGE_CRESCENDO) + middleCEighth()
                + wedge(MusicXmlRoundTripSupport.TYPE_STOP) + middleCEighth()));
        var song = result.song();

        assertThat(song.getLine(FIRST_LINE).spanRegistry().getSpans()).isEmpty();
        assertThat(song.getLine(SECOND_LINE).spanRegistry().getSpans()).singleElement().isInstanceOf(Hairpin.class);
        assertThat(result.report().changes()).containsExactly(
            dropped(ChangeHeading.HAIRPINS_REMOVED, MarkDamage.NO_END));
    }

    private static boolean isPlayedElement(ElementType.Kind kind) {
        return kind == ElementType.Kind.NOTE || kind == ElementType.Kind.GRACE_NOTE || kind == ElementType.Kind.REST;
    }

    static Stream<DroppedMarkCase> droppedMarkCases() {
        return Stream.of(
            new DroppedMarkCase("a beam start no end pairs with",
                middleCEighth(beam(MusicXmlRoundTripSupport.BEAM_BEGIN)) + middleCEighth(), 2,
                dropped(ChangeHeading.BEAMS_REMOVED, MarkDamage.NO_END)),
            new DroppedMarkCase("a beam end no start pairs with",
                middleCEighth() + middleCEighth(beam(MusicXmlRoundTripSupport.BEAM_END)), 2,
                dropped(ChangeHeading.BEAMS_REMOVED, MarkDamage.NO_START)),
            new DroppedMarkCase("a trill start no end pairs with",
                middleCEighth(trill(MusicXmlRoundTripSupport.TYPE_START)) + middleCEighth(), 2,
                dropped(ChangeHeading.TRILLS_REMOVED, MarkDamage.NO_END)),
            new DroppedMarkCase("a trill end no start pairs with",
                middleCEighth() + middleCEighth(trill(MusicXmlRoundTripSupport.TYPE_STOP)), 2,
                dropped(ChangeHeading.TRILLS_REMOVED, MarkDamage.NO_START)),
            new DroppedMarkCase("a hairpin still open when the part ends",
                wedge(MusicXmlRoundTripSupport.WEDGE_CRESCENDO) + middleCEighth() + middleCEighth(), 2,
                dropped(ChangeHeading.HAIRPINS_REMOVED, MarkDamage.NO_END)),
            new DroppedMarkCase("a hairpin still open when another starts",
                wedge(MusicXmlRoundTripSupport.WEDGE_CRESCENDO) + middleCEighth()
                    + wedge(MusicXmlRoundTripSupport.WEDGE_CRESCENDO) + middleCEighth()
                    + wedge(MusicXmlRoundTripSupport.TYPE_STOP) + middleCEighth(), 3,
                dropped(ChangeHeading.HAIRPINS_REMOVED, MarkDamage.NO_END)),
            new DroppedMarkCase("a hairpin whose start no note follows",
                middleCEighth() + wedge(MusicXmlRoundTripSupport.WEDGE_CRESCENDO), 1,
                dropped(ChangeHeading.HAIRPINS_REMOVED, MarkDamage.UNBOUND)),
            new DroppedMarkCase("a hairpin whose end no note follows",
                wedge(MusicXmlRoundTripSupport.WEDGE_CRESCENDO) + middleCEighth() + middleCEighth()
                    + wedge(MusicXmlRoundTripSupport.TYPE_STOP), 2,
                dropped(ChangeHeading.HAIRPINS_REMOVED, MarkDamage.UNBOUND)),
            new DroppedMarkCase("an ending with no note between its start and its end",
                middleCEighth() + endingStart() + endingStop(), 1,
                dropped(ChangeHeading.ENDINGS_REMOVED, MarkDamage.UNBOUND)),
            new DroppedMarkCase("an ending's end that no start pairs with",
                middleCEighth() + endingStop(), 1,
                dropped(ChangeHeading.ENDINGS_REMOVED, MarkDamage.NO_START)),
            new DroppedMarkCase("an annotation no element follows",
                middleCEighth() + annotation(), 1,
                dropped(ChangeHeading.ANNOTATIONS_REMOVED, MarkDamage.UNBOUND)),
            new DroppedMarkCase("a tempo change no note follows",
                metronome(TEMPO) + middleCEighth() + metronome(TEMPO), 1,
                dropped(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.UNBOUND)),
            new DroppedMarkCase("two annotations before one element",
                annotation() + annotation() + middleCEighth(), 1,
                dropped(ChangeHeading.ANNOTATIONS_REMOVED, MarkDamage.DUPLICATE)),
            new DroppedMarkCase("two tempo changes before one note",
                metronome(TEMPO) + middleCEighth() + metronome(TEMPO) + metronome(OTHER_TEMPO) + middleCEighth(), 2,
                dropped(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.DUPLICATE)),
            new DroppedMarkCase("two beat changes before one note",
                middleCEighth() + metronome(BEAT_CHANGE) + metronome(BEAT_CHANGE) + middleCEighth(), 2,
                dropped(ChangeHeading.BEAT_CHANGES_REMOVED, MarkDamage.DUPLICATE)),
            new DroppedMarkCase("a tempo change with an unknown beat unit",
                metronome(TEMPO) + middleCEighth() + metronome(tempo(UNKNOWN_NOTE_TYPE, "60")) + middleCEighth(), 2,
                dropped(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.UNREADABLE)),
            new DroppedMarkCase("a beat change with an unknown note",
                middleCEighth() + metronome(beatChangeTo(UNKNOWN_NOTE_TYPE)) + middleCEighth(), 2,
                dropped(ChangeHeading.BEAT_CHANGES_REMOVED, MarkDamage.UNREADABLE)),
            new DroppedMarkCase("a beat change no note follows",
                middleCEighth() + metronome(BEAT_CHANGE), 1,
                dropped(ChangeHeading.BEAT_CHANGES_REMOVED, MarkDamage.UNBOUND)),
            new DroppedMarkCase("an ending still open when the part ends",
                endingStart() + middleCEighth() + middleCEighth(), 2,
                dropped(ChangeHeading.ENDINGS_REMOVED, MarkDamage.NO_END)),
            new DroppedMarkCase("a tuplet whose actual-notes is below every grade",
                threeNoteTuplet(timeModification(TUPLET_ACTUAL_NOTES_BELOW_GRADES, TRIPLET_NORMAL_NOTES)), 3,
                dropped(ChangeHeading.TUPLETS_REMOVED, MarkDamage.TUPLET_NUMBER)),
            new DroppedMarkCase("a tuplet whose actual-notes is above every grade",
                threeNoteTuplet(timeModification(TUPLET_ACTUAL_NOTES_ABOVE_GRADES, TRIPLET_NORMAL_NOTES)), 3,
                dropped(ChangeHeading.TUPLETS_REMOVED, MarkDamage.TUPLET_NUMBER)),
            new DroppedMarkCase("a tuplet with a normal-type and no positive normal-notes",
                threeNoteTuplet(timeModification(TRIPLET_ACTUAL_NOTES, NO_NORMAL_NOTES)), 3,
                dropped(ChangeHeading.TUPLETS_REMOVED, MarkDamage.NORMAL_NOTES)),
            new DroppedMarkCase("a tie on a rest",
                eighthRest(TIED_START) + middleCEighth(), 2,
                dropped(ChangeHeading.TIES_REMOVED, MarkDamage.WRONG_ELEMENT)),
            new DroppedMarkCase("a tie on a grace note",
                note(element(MusicXmlRoundTripSupport.GRACE, ""), MIDDLE_C_PITCH,
                    element(MusicXmlRoundTripSupport.NOTE_TYPE, NoteTypeMapping.TYPE_EIGHTH), TIED_START) + middleCEighth(), 2,
                dropped(ChangeHeading.TIES_REMOVED, MarkDamage.WRONG_ELEMENT)),
            new DroppedMarkCase("a trill starting on a rest",
                eighthRest(trill(MusicXmlRoundTripSupport.TYPE_START)) + middleCEighth(trill(MusicXmlRoundTripSupport.TYPE_STOP)), 2,
                dropped(ChangeHeading.TRILLS_REMOVED, ChangeReason.General.TRILL_ENDPOINT_UNUSABLE)),
            new DroppedMarkCase("a trill covering a rest",
                middleCEighth(trill(MusicXmlRoundTripSupport.TYPE_START)) + eighthRest()
                    + middleCEighth(trill(MusicXmlRoundTripSupport.TYPE_STOP)), 3,
                dropped(ChangeHeading.TRILLS_REMOVED, ChangeReason.General.TRILL_REST_OR_BREATH_MARK)),
            new DroppedMarkCase("a beam mark on a rest",
                eighthRest(beam(MusicXmlRoundTripSupport.BEAM_BEGIN)) + middleCEighth(beam(MusicXmlRoundTripSupport.BEAM_END)), 2,
                dropped(ChangeHeading.BEAMS_REMOVED, ChangeReason.General.BEAM_UNBEAMABLE_ELEMENT))
        );
    }

    /** The entry for a mark dropped from the first line. */
    private static ReportedChange dropped(ChangeHeading heading, ChangeReason reason) {
        return new ReportedChange(heading, reason, FIRST_LINE_RANGE);
    }

    /** Three eighths that open and close one tuplet bracket, each carrying {@code ratio}. */
    private static String threeNoteTuplet(String ratio) {
        return middleCEighth(ratio, tupletBracket(MusicXmlRoundTripSupport.TYPE_START))
            + middleCEighth(ratio)
            + middleCEighth(ratio, tupletBracket(MusicXmlRoundTripSupport.TYPE_STOP));
    }

    /** An eighth rest carrying {@code markers} after its {@code <type>}. */
    private static String eighthRest(String... markers) {
        var children = new ArrayList<>(List.of(
            element(MusicXmlRoundTripSupport.REST, ""),
            element(MusicXmlRoundTripSupport.DURATION, EIGHTH_DURATION),
            element(MusicXmlRoundTripSupport.NOTE_TYPE, NoteTypeMapping.TYPE_EIGHTH)));
        children.addAll(List.of(markers));

        return note(children.toArray(String[]::new));
    }

    /** A {@code <direction>} holding a wedge of {@code wedgeType}, which binds to the next note. */
    private static String wedge(String wedgeType) {
        return element(MusicXmlRoundTripSupport.DIRECTION,
            element(MusicXmlRoundTripSupport.DIRECTION_TYPE, emptyTag(MusicXmlRoundTripSupport.WEDGE, MusicXmlRoundTripSupport.ATTR_TYPE, wedgeType)))
            + '\n';
    }

    /** An annotation's {@code <direction>}, which binds to the next element. */
    private static String annotation() {
        return openTag(MusicXmlRoundTripSupport.DIRECTION, ATTR_PLACEMENT, PLACEMENT_ABOVE)
            + element(MusicXmlRoundTripSupport.DIRECTION_TYPE, element(MusicXmlRoundTripSupport.WORDS, "dolce"))
            + closeTag(MusicXmlRoundTripSupport.DIRECTION) + '\n';
    }

    /** A {@code <direction>} holding a metronome with {@code content}, which binds to the next note. */
    private static String metronome(String content) {
        return element(MusicXmlRoundTripSupport.DIRECTION,
            element(MusicXmlRoundTripSupport.DIRECTION_TYPE, element(MusicXmlTags.METRONOME, content))) + '\n';
    }

    private static final String ATTR_PLACEMENT = "placement";
    private static final String PLACEMENT_ABOVE = "above";

    private static final String UNKNOWN_NOTE_TYPE = "unknown";

    private static final String TEMPO = tempo(NoteTypeMapping.TYPE_QUARTER, "92");
    private static final String OTHER_TEMPO = tempo(NoteTypeMapping.TYPE_QUARTER, "60");

    private static final String BEAT_CHANGE = beatChangeTo(NoteTypeMapping.TYPE_EIGHTH);

    private static String tempo(String beatUnit, String perMinute) {
        return element(MusicXmlRoundTripSupport.BEAT_UNIT, beatUnit) + element(MusicXmlTags.PER_MINUTE, perMinute);
    }

    /** The content of a metronome that states a quarter note equal to {@code noteType}. */
    private static String beatChangeTo(String noteType) {
        return metronomeNote(NoteTypeMapping.TYPE_QUARTER) + element("metronome-relation", "equals")
            + metronomeNote(noteType);
    }

    private static String metronomeNote(String noteType) {
        return element("metronome-note", element("metronome-type", noteType));
    }

    private static final String RIGHT_REPEAT =
        openTag(MusicXmlRoundTripSupport.BARLINE, MusicXmlRoundTripSupport.ATTR_LOCATION, RightLeftMiddle.RIGHT.value())
            + element(MusicXmlRoundTripSupport.BAR_STYLE, BarStyle.LIGHT_HEAVY.value())
            + emptyTag("repeat", "direction", BackwardForward.BACKWARD.value())
            + closeTag(MusicXmlRoundTripSupport.BARLINE) + '\n';

    /** The invisible left barline that carries an ending's start, which binds to the next note. */
    private static String endingStart() {
        return invisibleBarline(
            RightLeftMiddle.LEFT.value(), MusicXmlTags.NUMBER_1, MusicXmlRoundTripSupport.TYPE_START);
    }

    /** The invisible right barline that carries an ending's end, which binds to the element before it. */
    private static String endingStop() {
        return invisibleBarline(
            RightLeftMiddle.RIGHT.value(), MusicXmlTags.NUMBER_2, MusicXmlRoundTripSupport.TYPE_STOP);
    }

    private static String invisibleBarline(String location, String endingNumber, String endingType) {
        return openTag(MusicXmlRoundTripSupport.BARLINE, MusicXmlRoundTripSupport.ATTR_LOCATION, location)
            + element(MusicXmlRoundTripSupport.BAR_STYLE, BarStyle.NONE.value())
            + '<' + MusicXmlRoundTripSupport.ENDING + ' ' + attr(MusicXmlRoundTripSupport.ATTR_NUMBER, endingNumber)
            + ' ' + attr(MusicXmlRoundTripSupport.ATTR_TYPE, endingType) + "/>"
            + closeTag(MusicXmlRoundTripSupport.BARLINE) + '\n';
    }

    /** The {@code <tied type="start">} marker, inside {@code <notations>}. */
    private static final String TIED_START =
        element(MusicXmlRoundTripSupport.NOTATIONS, emptyTag(MusicXmlRoundTripSupport.TIED, MusicXmlRoundTripSupport.ATTR_TYPE, MusicXmlRoundTripSupport.TYPE_START));

    /** The primary {@code <beam number="1">} marker with {@code beamValue}. */
    private static String beam(String beamValue) {
        return openTag(MusicXmlRoundTripSupport.BEAM, MusicXmlRoundTripSupport.ATTR_NUMBER, MusicXmlTags.NUMBER_1)
            + beamValue + closeTag(MusicXmlRoundTripSupport.BEAM);
    }

    /** A triplet's {@code <time-modification>}, which every note under the bracket carries. */
    private static String tripletRatio() {
        return timeModification(TRIPLET_ACTUAL_NOTES, TRIPLET_NORMAL_NOTES);
    }

    /** A {@code <time-modification>} stating {@code actualNotes} in the time of {@code normalNotes} eighths. */
    private static String timeModification(String actualNotes, String normalNotes) {
        return element(MusicXmlRoundTripSupport.TIME_MOD,
            element(MusicXmlRoundTripSupport.ACTUAL_NOTES, actualNotes)
                + element(MusicXmlRoundTripSupport.NORMAL_NOTES, normalNotes)
                + element(MusicXmlRoundTripSupport.NORMAL_TYPE, NoteTypeMapping.TYPE_EIGHTH));
    }

    /** The {@code <tuplet>} bracket marker of {@code type}, which only the outer notes carry. */
    private static String tupletBracket(String type) {
        return element(MusicXmlRoundTripSupport.NOTATIONS, emptyTag(MusicXmlRoundTripSupport.TUPLET, MusicXmlRoundTripSupport.ATTR_TYPE, type));
    }

    /** The {@code <wavy-line>} marker of {@code type}, inside {@code <ornaments>}. */
    private static String trill(String type) {
        return element(MusicXmlRoundTripSupport.NOTATIONS,
            element(MusicXmlRoundTripSupport.ORNAMENTS,
                emptyTag(MusicXmlTags.WAVY_LINE, MusicXmlRoundTripSupport.ATTR_TYPE, type)));
    }
}
