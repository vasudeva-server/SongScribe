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

import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import org.audiveris.proxymusic.BackwardForward;
import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.audiveris.proxymusic.ScorePartwise;
import org.jspecify.annotations.Nullable;

import songscribe.UnitTest;
import songscribe.dom.EditRelay;
import songscribe.dom.NoteValue;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.SongLoad;
import songscribe.dom.Syllabic;
import songscribe.dom.TupletGrade;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.io.DamagedDocumentException;
import songscribe.layout.OpeningNoteOffsetLimits;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static songscribe.UnitTest.FIXED_CLOCK;
import static songscribe.io.XmlFixtures.attr;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.emptyTag;
import static songscribe.io.XmlFixtures.musicXmlDocument;
import static songscribe.io.XmlFixtures.openTag;

/**
 * Shared plumbing for the MusicXML test classes: the write/read cycle, song
 * construction, the fixed clock every date-bearing case writes under, and the
 * cross-cutting assertion helpers used by more than one concern-specific test file.
 *
 * <p>Static helpers rather than a base class. Tests that need them already extend
 * {@link songscribe.UnitTest} directly, so making them inherited would leave every such
 * caller re-declaring its own copy.
 */
final class MusicXmlRoundTripSupport {

    private MusicXmlRoundTripSupport() {
    }

    static final String PART_LIST      = "part-list";
    static final String SCORE_PART     = "score-part";
    static final String PART           = "part";
    static final String MEASURE        = "measure";
    static final String ATTRIBUTES     = "attributes";
    static final String KEY            = "key";
    static final String PRINT          = "print";
    static final String BARLINE        = "barline";
    private static final String REPEAT = "repeat";
    private static final String ATTR_DIRECTION = "direction";
    static final String PITCH          = "pitch";
    static final String OCTAVE         = "octave";
    static final String REST           = "rest";
    static final String GRACE          = "grace";
    static final String DURATION       = "duration";
    static final String NOTATIONS      = "notations";
    static final String LYRIC          = "lyric";
    static final String LYRIC_TEXT     = "text";
    static final String TIED           = "tied";
    static final String SLIDE          = "slide";
    static final String TIME_MOD       = "time-modification";
    static final String BEAT_UNIT_DOT  = "beat-unit-dot";
    static final String ACTUAL_NOTES   = "actual-notes";
    static final String NORMAL_NOTES   = "normal-notes";
    static final String TUPLET         = "tuplet";
    static final String DIRECTION      = "direction";
    static final String DIRECTION_TYPE = "direction-type";
    static final String ORNAMENTS      = "ornaments";
    static final String ENDING         = "ending";
    static final String WORDS          = "words";
    static final String CREATOR             = "creator";
    static final String MISCELLANEOUS_FIELD = "miscellaneous-field";
    static final String ATTR_NAME           = "name";

    static final String ATTR_NEW_SYSTEM   = "new-system";
    static final String ATTR_LOCATION     = "location";
    static final String ATTR_ID           = "id";
    static final String ATTR_DEFAULT_X    = "default-x";
    static final String ATTR_TYPE         = "type";
    static final String ATTR_PRINT_OBJECT = "print-object";

    static final String YES             = "yes";
    static final String NO              = "no";
    static final String BEAM_BEGIN      = "begin";
    static final String BEAM_END        = "end";
    static final String TYPE_START      = "start";
    static final String TYPE_STOP       = "stop";
    static final String WEDGE_CRESCENDO = "crescendo";

    /**
     * Staff position of C4 — six steps below the B4 origin (staffPosition 0) in the
     * descending-pitch lattice.
     */
    static final int C4_STAFF_POSITION = 6;

    /** The year {@link UnitTest#FIXED_CLOCK} reports, for cases asserting on the rights credit. */
    static final int FIXED_CLOCK_YEAR = FIXED_CLOCK.instant().atZone(ZoneOffset.UTC).getYear();

    /**
     * The {@code <encoding>} half of the provenance block, on its own so a fixture that
     * needs other {@code <identification>} children can put them in the <em>same</em>
     * element. A document may carry only one {@code <identification>}: a second is
     * schema-invalid, and a reader working from an object graph keeps just one of them,
     * so a fixture that emits two loses whichever it did not keep.
     */
    static final String SOFTWARE_ENCODING =
        "    " + openTag(MusicXmlTags.ENCODING) + '\n' +
        "      " + element(MusicXmlTags.SOFTWARE, SoftwareProvenance.SOFTWARE) + '\n' +
        "    " + closeTag(MusicXmlTags.ENCODING) + '\n';

    /**
     * Minimal SongScribe provenance block. Every hand-built {@code <score-partwise>}
     * fixture read through {@link MusicXmlReader} must carry the {@code <software>} value
     * {@link SoftwareProvenance#SOFTWARE}, or the reader's provenance gate
     * refuses the document before mapping any of it. A fixture takes this block from
     * here so that future fixtures inherit the tag instead of silently breaking.
     */
    static final String SOFTWARE_IDENTIFICATION =
        "  " + openTag(MusicXmlTags.IDENTIFICATION) + '\n' +
        SOFTWARE_ENCODING +
        "    " + openTag(MusicXmlTags.MISCELLANEOUS) + closeTag(MusicXmlTags.MISCELLANEOUS) + '\n' +
        "  " + closeTag(MusicXmlTags.IDENTIFICATION) + '\n';



    /**
     * The {@code <defaults>} of a hand-built document, which states every element of it that
     * SongScribe always writes: the reader refuses a document that leaves one out.
     *
     * @param pageWidth the text of {@code <page-width>}, in tenths
     */
    static String defaults(String pageWidth) {
        var fonts = DocumentFonts.defaultFonts();

        return "  " + openTag(MusicXmlTags.DEFAULTS) +
            openTag(MusicXmlTags.PAGE_LAYOUT) +
            element(MusicXmlTags.PAGE_WIDTH, pageWidth) +
            closeTag(MusicXmlTags.PAGE_LAYOUT) +
            fontElement(MusicXmlTags.WORD_FONT, fonts.get(FontKey.ANNOTATION)) +
            fontElement(MusicXmlTags.LYRIC_FONT, fonts.get(FontKey.LYRICS)) +
            closeTag(MusicXmlTags.DEFAULTS) + '\n';
    }

    /** The {@code <defaults>} of a hand-built document of the line width {@link SongFactory#TEST_LINE_WIDTH}. */
    static final String TEST_DEFAULTS =
        defaults(Double.toString(SongFactory.TEST_LINE_WIDTH.width().value() * MusicXmlUnits.TENTHS_PER_STAFF_SPACE));

    private static String fontElement(String tag, DocumentFont font) {
        return '<' + tag
            + ' ' + attr(MusicXmlTags.ATTR_FONT_FAMILY, font.psName())
            + ' ' + attr(MusicXmlTags.ATTR_FONT_SIZE, Integer.toString(font.size().points()))
            + "/>";
    }

    /** The single part these fixtures declare and then fill. */
    private static final String PART_ID = "P1";

    /** A written eighth note's {@code <duration>}, in the codec's divisions. */
    static final String EIGHTH_DURATION = Integer.toString(Ticks.DIVISIONS / 2);

    private static final String MIDDLE_C_STEP = "C";
    private static final String MIDDLE_C_OCTAVE = "4";

    /** A {@code <step>} that is off its schema list, which the schema refuses. */
    static final String GARBLED_STEP = "H";

    /** The {@code <pitch>} of middle C. */
    static final String MIDDLE_C_PITCH = pitchInMiddleCOctave(MIDDLE_C_STEP);

    /** The {@code <print>} that starts a new line, as a child of a measure. */
    static final String NEW_SYSTEM_PRINT = "      " + emptyTag(PRINT, ATTR_NEW_SYSTEM, YES) + '\n';

    private static final String SECOND_MEASURE_NUMBER = "2";

    private static final String SECTION_KEY = "        " + element(KEY, element(MusicXmlTags.FIFTHS, "0")) + '\n';

    private static final String NOTE_INDENT = "      ";
    private static final String NOTE_CHILD_INDENT = "        ";

    /**
     * Wraps {@code measureBody} in a minimal {@code <score-partwise>} document with a
     * SongScribe provenance tag, a new-system {@code <print>} (so the reader starts a
     * line), and standard attributes. Shared by the hand-built reader edge-case and
     * round-trip fixtures.
     */
    static String scoreWithMeasureBody(String measureBody) {
        return scoreOf(measureBody, NEW_SYSTEM_PRINT, SECTION_KEY);
    }

    private static String scoreOf(String measureBody, String newSystemPrint, String key) {
        return
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
            openTag(MusicXmlTags.SCORE_PARTWISE, MusicXmlTags.ATTR_VERSION, MusicXmlTags.VERSION_VALUE) + '\n' +
            "  " + element(MusicXmlTags.MOVEMENT_TITLE, "Untitled") + '\n' +
            SOFTWARE_IDENTIFICATION +
            TEST_DEFAULTS +
            "  " + openTag(PART_LIST) + '\n' +
            "    " + openTag(SCORE_PART, ATTR_ID, PART_ID) +
                "<part-name></part-name>" + closeTag(SCORE_PART) + '\n' +
            "  " + closeTag(PART_LIST) + '\n' +
            "  " + openTag(PART, ATTR_ID, PART_ID) + '\n' +
            "    " + openTag(MEASURE, MusicXmlTags.ATTR_NUMBER, "1") + '\n' +
            newSystemPrint +
            "      " + openTag(ATTRIBUTES) + '\n' +
            "        <divisions>" + Ticks.DIVISIONS + "</divisions>\n" +
            key +
            "        <time print-object=\"no\"><senza-misura/></time>\n" +
            "        <clef><sign>G</sign><line>2</line></clef>\n" +
            "      " + closeTag(ATTRIBUTES) + '\n' +
            measureBody +
            "    " + closeTag(MEASURE) + '\n' +
            "  " + closeTag(PART) + '\n' +
            closeTag(MusicXmlTags.SCORE_PARTWISE) + '\n';
    }

    /**
     * As {@link #scoreWithMeasureBody}, for a document that starts no line: it has neither the
     * new-system {@code <print>} nor the {@code <key>}, which a line must hold.
     */
    static String scoreWithMeasureBodyBeforeAnyLine(String measureBody) {
        return scoreOf(measureBody, "", "");
    }

    /** As {@link #scoreWithMeasureBodyBeforeAnyLine}, with the {@code <key>} that a line holds. */
    static String scoreWithKeyBeforeAnyLine(String measureBody) {
        return scoreOf(measureBody, "", SECTION_KEY);
    }

    /**
     * A document of one note whose {@code <identification>} holds {@code creators} and the
     * {@code <miscellaneous-field>}s {@code fields}.
     */
    static String scoreWithIdentification(String creators, String fields) {
        var identification =
            openTag(MusicXmlTags.IDENTIFICATION) +
            creators +
            SOFTWARE_ENCODING +
            openTag(MusicXmlTags.MISCELLANEOUS) +
            fields +
            closeTag(MusicXmlTags.MISCELLANEOUS) +
            closeTag(MusicXmlTags.IDENTIFICATION);

        return scoreWithMeasureBody(middleCEighth()).replace(SOFTWARE_IDENTIFICATION, identification);
    }

    /** A document of one note with one {@code <credit>}, whose children are {@code creditBody}. */
    static String scoreWithCredit(String creditBody) {
        return scoreWithMeasureBody(middleCEighth()).replace(TEST_DEFAULTS,
            TEST_DEFAULTS + openTag(MusicXmlTags.CREDIT) + creditBody + closeTag(MusicXmlTags.CREDIT));
    }

    /** A {@code <creator>} of the kind {@code type}. */
    static String creator(String type, String name) {
        return openTag(CREATOR, ATTR_TYPE, type) + name + closeTag(CREATOR);
    }

    /** The {@code <credit-type>} child of a {@code <credit>}. */
    static String creditType(String type) {
        return element(MusicXmlTags.CREDIT_TYPE, type);
    }

    /** A {@code <credit-words>} child of a {@code <credit>} that states no font. */
    static String creditWords(String text) {
        return element(MusicXmlTags.CREDIT_WORDS, text);
    }

    /** The end of the first measure and the start of a second one. */
    static String nextMeasure() {
        return closeTag(MEASURE) + '\n' + openTag(MEASURE, MusicXmlTags.ATTR_NUMBER, SECOND_MEASURE_NUMBER) + '\n';
    }

    static String miscellaneousField(MiscellaneousField field, String text) {
        return openTag(MISCELLANEOUS_FIELD, ATTR_NAME, field.token())
            + text + closeTag(MISCELLANEOUS_FIELD);
    }

    /** The field that states the face of {@code key}'s font: a face that exists. */
    static String fontNameField(FontKey key) {
        var face = DocumentFonts.defaultFonts().getFont(key).getPSName();

        return miscellaneousField(FontFields.from(key).name(), face);
    }

    /** The field that states {@code sizeText} as the size of {@code key}'s font. */
    static String fontSizeField(FontKey key, String sizeText) {
        return miscellaneousField(FontFields.from(key).size(), sizeText);
    }

    /**
     * A named document text, for a parameterized test over files.
     *
     * @param document the file's text; it may throw while it is being built
     */
    record DocumentCase(String description, Callable<String> document) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** Asserts that reading the file of {@code testCase} is refused as a damaged document. */
    static void assertRefused(DocumentCase testCase) {
        assertThatThrownBy(() -> parse(testCase.document().call())).isInstanceOf(DamagedDocumentException.class);
    }

    private static String pitchInMiddleCOctave(String step) {
        return element(PITCH, element(MusicXmlTags.STEP, step) + element(OCTAVE, MIDDLE_C_OCTAVE));
    }

    /**
     * A {@code <note>} inside a measure body, holding {@code children} in order, one per line.
     * An empty child is left out, so a caller can pass a marker it may not need.
     */
    static String note(String... children) {
        var markup = new StringBuilder(NOTE_INDENT + openTag(MusicXmlTags.NOTE) + '\n');

        for (var child : children) {
            if (!child.isEmpty()) {
                markup.append(NOTE_CHILD_INDENT).append(child).append('\n');
            }
        }

        return markup.append(NOTE_INDENT).append(closeTag(MusicXmlTags.NOTE)).append('\n').toString();
    }

    /** A middle-C eighth note carrying {@code markers} after its {@code <type>}. */
    static String middleCEighth(String... markers) {
        return eighthOnStep(MIDDLE_C_STEP, markers);
    }

    /**
     * An eighth note whose {@code <step>} is {@code step}, in middle C's octave, carrying
     * {@code markers} after its {@code <type>}.
     */
    static String eighthOnStep(String step, String... markers) {
        var children = new ArrayList<>(List.of(
            pitchInMiddleCOctave(step),
            element(DURATION, EIGHTH_DURATION),
            element(MusicXmlTags.TYPE, NoteTypeMapping.toMusicXml(NoteValue.EIGHTH))));
        children.addAll(List.of(markers));

        return note(children.toArray(String[]::new));
    }

    /** The text of the syllable that {@link #lyricNumbered} gives. */
    static final String SYLLABLE = "la";

    /** A lyric number that names no script: scripts hold the numbers 1 through their count. */
    static final int UNKNOWN_LYRIC_NUMBER = Script.values().length + 1;

    /** A {@code <lyric>} of one whole word. Both file formats write it so. */
    static String lyricNumbered(int number) {
        return lyricNumbered(number, SYLLABLE);
    }

    /** As {@link #lyricNumbered(int)}, with {@code text} as the syllable. */
    static String lyricNumbered(int number, String text) {
        return openTag(LYRIC, MusicXmlTags.ATTR_NUMBER, Integer.toString(number))
            + element(MusicXmlTags.SYLLABIC, SyllabicMapping.toMusicXml(Syllabic.SINGLE).value())
            + element(LYRIC_TEXT, text)
            + closeTag(LYRIC);
    }

    /** A middle-C grace eighth note carrying {@code markers} after its {@code <type>}. */
    static String graceEighth(String... markers) {
        var children = new ArrayList<>(List.of(
            element(GRACE, ""),
            MIDDLE_C_PITCH,
            element(MusicXmlTags.TYPE, NoteTypeMapping.toMusicXml(NoteValue.EIGHTH))));
        children.addAll(List.of(markers));

        return note(children.toArray(String[]::new));
    }

    /** A {@code <direction>} holding a wedge of {@code wedgeType}, which binds to the next note. */
    static String wedge(String wedgeType) {
        return element(DIRECTION, element(DIRECTION_TYPE, emptyTag(MusicXmlTags.WEDGE, ATTR_TYPE, wedgeType))) + '\n';
    }

    /** A {@code <direction>} holding a metronome with {@code content} and a wedge of {@code wedgeType}. */
    static String metronomeWithWedge(String content, String wedgeType) {
        return element(
            DIRECTION,
            element(DIRECTION_TYPE, element(MusicXmlTags.METRONOME, content))
                + element(DIRECTION_TYPE, emptyTag(MusicXmlTags.WEDGE, ATTR_TYPE, wedgeType))) + '\n';
    }

    /** A placed {@code <direction>} holding a metronome with {@code content} and an annotation's words. */
    static String metronomeWithAnnotationWords(String content) {
        var words = openTag(WORDS, ATTR_HALIGN, HALIGN_LEFT) + "dolce" + closeTag(WORDS);

        return openTag(DIRECTION, ATTR_PLACEMENT, PLACEMENT_ABOVE)
            + element(DIRECTION_TYPE, element(MusicXmlTags.METRONOME, content))
            + element(DIRECTION_TYPE, words)
            + closeTag(DIRECTION) + '\n';
    }

    static final String ATTR_HALIGN = "halign";
    static final String HALIGN_LEFT = "left";

    private static final String ATTR_PLACEMENT = "placement";
    private static final String PLACEMENT_ABOVE = "above";

    /** The {@code halign} of {@link #annotationDirection}, as it is written. */
    static final String HALIGN_LEFT_ATTRIBUTE = ' ' + attr(ATTR_HALIGN, HALIGN_LEFT);

    /** An annotation's {@code <direction>}, which binds to the next element. */
    static String annotationDirection() {
        var words = openTag(WORDS, ATTR_HALIGN, HALIGN_LEFT)
            + "dolce"
            + closeTag(WORDS);

        return openTag(DIRECTION, ATTR_PLACEMENT, PLACEMENT_ABOVE)
            + element(DIRECTION_TYPE, words)
            + closeTag(DIRECTION) + '\n';
    }

    /** A {@code <direction>} holding a metronome with {@code content}, which binds to the next note. */
    static String metronome(String content) {
        return element(DIRECTION, element(DIRECTION_TYPE, element(MusicXmlTags.METRONOME, content))) + '\n';
    }

    /** As {@link #metronome}, with {@code print-object="no"} on the metronome. */
    static String hiddenMetronome(String content) {
        var hidden = openTag(MusicXmlTags.METRONOME, ATTR_PRINT_OBJECT, NO) + content + closeTag(MusicXmlTags.METRONOME);
        return element(DIRECTION, element(DIRECTION_TYPE, hidden)) + '\n';
    }

    /** The content of a metronome that states a tempo of {@code perMinute} beats of {@code beatUnit}. */
    static String tempo(String beatUnit, String perMinute) {
        return tempo(beatUnit, 0, perMinute);
    }

    /** The content of a metronome that states a tempo of {@code perMinute} beats of {@code beatUnit} dotted {@code dots} times. */
    static String tempo(String beatUnit, int dots, String perMinute) {
        return element(MusicXmlTags.BEAT_UNIT, beatUnit)
            + ('<' + BEAT_UNIT_DOT + "/>").repeat(dots)
            + element(MusicXmlTags.PER_MINUTE, perMinute);
    }

    /** The content of a metronome that states a quarter note equal to {@code noteType}. */
    static String beatChangeTo(String noteType) {
        return metronomeNote(NoteTypeMapping.toMusicXml(NoteValue.QUARTER)) + element(MusicXmlTags.METRONOME_RELATION, "equals")
            + metronomeNote(noteType);
    }

    /** A {@code <metronome-note>} of {@code noteType}. */
    static String metronomeNote(String noteType) {
        return element(MusicXmlTags.METRONOME_NOTE, element(MusicXmlTags.METRONOME_TYPE, noteType));
    }

    /** A {@code <barline>} with no style whose {@code <ending>} is numbered {@code endingNumber}. */
    static String invisibleBarline(RightLeftMiddle location, String endingNumber, String endingType) {
        return barline(location, BarStyle.NONE, null, endingMark(endingNumber, endingType));
    }

    /** An {@code <ending>} of {@code endingType} numbered {@code endingNumber}. */
    static String endingMark(String endingNumber, String endingType) {
        return '<' + ENDING + ' ' + attr(MusicXmlTags.ATTR_NUMBER, endingNumber) + ' ' + attr(ATTR_TYPE, endingType) + "/>";
    }

    /**
     * A {@code <barline>} at {@code location} of {@code style}, holding {@code ending} (markup, possibly empty) and,
     * when {@code repeatDirection} is not null, a {@code <repeat>} of that direction.
     */
    static String barline(
        RightLeftMiddle location, BarStyle style, @Nullable BackwardForward repeatDirection, String ending
    ) {
        var repeat = repeatDirection == null ? "" : emptyTag(REPEAT, ATTR_DIRECTION, repeatDirection.value());
        return openTag(BARLINE, ATTR_LOCATION, location.value())
            + element(MusicXmlTags.BAR_STYLE, style.value())
            + ending
            + repeat
            + closeTag(BARLINE) + '\n';
    }

    static final String TRIPLET_ACTUAL_NOTES = Integer.toString(TupletGrade.TRIPLET.number());
    static final String TRIPLET_NORMAL_NOTES = "2";

    /** A {@code <time-modification>} stating {@code actualNotes} in the time of {@code normalNotes} eighths. */
    static String timeModification(String actualNotes, String normalNotes) {
        return timeModification(actualNotes, normalNotes, NoteTypeMapping.toMusicXml(NoteValue.EIGHTH));
    }

    /** A {@code <time-modification>} stating {@code actualNotes} in the time of {@code normalNotes} notes of {@code normalType}. */
    static String timeModification(String actualNotes, String normalNotes, String normalType) {
        return element(TIME_MOD,
            element(ACTUAL_NOTES, actualNotes)
                + element(NORMAL_NOTES, normalNotes)
                + element(MusicXmlTags.NORMAL_TYPE, normalType));
    }

    /** Three eighths that open and close one tuplet bracket, each carrying {@code ratio}. */
    static String threeNoteTuplet(String ratio) {
        return middleCEighth(ratio, tupletBracket(TYPE_START))
            + middleCEighth(ratio)
            + middleCEighth(ratio, tupletBracket(TYPE_STOP));
    }

    /** The {@code <tuplet>} bracket marker of {@code type}, which only the outer notes carry. */
    static String tupletBracket(String type) {
        return element(NOTATIONS, emptyTag(TUPLET, ATTR_TYPE, type));
    }

    static String writeToString(Song song) throws Exception {
        return musicXmlDocument(song);
    }

    static Song parse(String xml) throws Exception {
        return EditRelay.open(parseResult(xml));
    }

    static SongLoad.LoadedSong parseResult(String xml) throws Exception {
        return MusicXmlReader.read(xml.getBytes(StandardCharsets.UTF_8), new OpeningNoteOffsetLimits());
    }

    static Song roundTrip(Song song) throws Exception {
        return parse(writeToString(song));
    }

    /**
     * Builds the complete {@link ScorePartwise} graph for {@code song}, dated
     * from {@link UnitTest#FIXED_CLOCK}. This is the construction
     * {@code MusicXmlWriter.toMusicXml} drives internally, minus the marshal step — a case
     * that only needs the shape the builder produced has no reason to also exercise the
     * serializer.
     */
    static ScorePartwise build(Song song) {
        return ScorePartwiseBuilder.build(song, FIXED_CLOCK);
    }

    /** How many non-overlapping times {@code needle} occurs in {@code haystack}. */
    static int countOccurrences(String haystack, String needle) {
        var count = 0;
        var index = haystack.indexOf(needle);

        while (index >= 0) {
            count++;
            index = haystack.indexOf(needle, index + needle.length());
        }

        return count;
    }
}
