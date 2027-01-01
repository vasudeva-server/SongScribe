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

import java.io.StringReader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import javax.xml.XMLConstants;
import javax.xml.transform.sax.SAXResult;
import javax.xml.transform.sax.SAXSource;
import javax.xml.validation.SchemaFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Attachment;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.EditRelay;
import songscribe.dom.ElementWrite;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.LineRest;
import songscribe.dom.LineStartNotation;
import songscribe.dom.Lyric;
import songscribe.dom.MarginMirroring;
import songscribe.dom.NotatableValue;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
import songscribe.dom.OffsetMark;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.dom.Script;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.Span;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.StoredLayout;
import songscribe.dom.SyllableEnd;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.TempoMarking;
import songscribe.dom.TupletGrade;
import songscribe.dom.TupletNormalTime;
import songscribe.dom.UserOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.TEST_LINE_WIDTH;
import static songscribe.dom.SongFactory.atLayout;
import static songscribe.dom.SongFactory.compactTokens;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.SongMetadataFactory.fullMetadata;
import static songscribe.dom.SpanFactory.TRIPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.SpanFactory.tupletOver;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.barTypes;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetWithGlissando;
import static songscribe.dom.StaffElementFactory.demiSemiquaver;
import static songscribe.dom.StaffElementFactory.dottedQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.movedSideways;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.noteOf;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.restOf;
import static songscribe.dom.StaffElementFactory.semiquaver;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * That a written document is valid against the MusicXML 4.0 schema. A round trip cannot show this:
 * the generated classes write documents that the schema refuses, and the reader accepts them.
 * The schema is the W3C reference copy, not the one in the ProxyMusic jar that the reader compiles:
 * the jar's copy is simplified for JAXB (its {@code metronome} is looser), so it would accept
 * documents that another program refuses.
 *
 * <p>The full song holds each construct that the writer can emit:
 * <ul>
 *   <li>a header with every text, credit, date, font and setting;</li>
 *   <li>a note and a rest of every {@link NoteValue} with every number of {@link Dots};</li>
 *   <li>every {@link Accidental}, and both forced stems;</li>
 *   <li>every {@link ArticulationType} and {@link DynamicAttachment.DynamicType}, a fermata, a breath
 *       mark, a fall, and a glissando from a note and from a grace note;</li>
 *   <li>a tie, beams of every level with a hook on each side, tuplets with a plain and a dotted
 *       normal note, a trill, both kinds of hairpin, and endings that start on a note or a barline
 *       and end open, closed or on a repeat;</li>
 *   <li>every bar, with an annotation on it, and key changes with and without a cancellation;</li>
 *   <li>a tempo change with and without a description and with a description alone, and a beat
 *       change, on every {@link BeatUnit};</li>
 *   <li>an annotation of every alignment and placement;</li>
 *   <li>every {@link SyllableEnd} and {@link Lyric.Carrier.Kind} in every {@link Script};</li>
 *   <li>a note that starts a line of the lyric text behind a syllable and behind a melisma, and a rest
 *       that starts one;</li>
 *   <li>a line with no elements.</li>
 * </ul>
 *
 * <p>Each mark that MusicXML has a position for is moved by hand, as far as the writer can state it:
 * both ways for a mark on an element and for a span, and sideways for a note, a breath mark and a
 * key change.
 */
class MusicXmlSchemaTest extends UnitTest {

    private static final Path SCHEMA = Path.of("reference", "musicxml-4.0-schema", "musicxml.xsd");

    private static final String LOCAL_FILES_ONLY = "file";

    private static final String NO_ACCESS = "";

    private static final double OFFSET_SS = 0.25;

    /** Not the position of a new note: an edit removes a glissando between two notes of the same pitch. */
    private static final int GLISSANDO_END_POSITION = 2;

    /** The elements, and the attributes as {@code element@attribute}, that the writer emits only for some songs. */
    private static final String[] OPTIONAL_CONSTRUCTS = """
        movement-number miscellaneous-field credit-words@justify credit-words@relative-y credit-words@xml:lang
        cancel key@relative-x repeat ending ending@relative-x ending@relative-y
        metronome@print-object metronome@relative-x metronome@relative-y
        beat-unit-dot metronome-note metronome-dot metronome-relation
        words words@halign words@justify words@relative-x words@relative-y direction@placement
        wedge wedge@relative-x wedge@relative-y
        note@relative-x grace pitch alter rest duration dot accidental
        time-modification normal-type normal-dot stem stem@default-y beam
        tie tied tied@orientation slide tuplet tuplet@relative-x tuplet@relative-y
        trill-mark wavy-line wavy-line@relative-x wavy-line@relative-y
        accent accent@relative-x accent@relative-y staccato staccato@relative-x staccato@relative-y
        falloff breath-mark breath-mark@relative-x fermata fermata@relative-x fermata@relative-y
        dynamics@placement dynamics@relative-x dynamics@relative-y pp p mp mf f ff
        lyric@number syllabic text extend@type end-line other-notation
        """.strip().split("\\s+");

    @Test
    void testASongWithEveryConstructIsWrittenAsAValidDocument() throws Exception {
        var document = validated(writeToString(fullSong()));

        assertThat(document.violations).isEmpty();
        assertThat(document.constructs).contains(OPTIONAL_CONSTRUCTS);
        assertThat(document.constructs).filteredOn("accidental"::equals).hasSameSizeAs(Accidental.values());
    }

    @Test
    void testANewSongIsWrittenAsAValidDocument() throws Exception {
        var document = validated(writeToString(EditRelay.blankSong(TEST_LINE_WIDTH)));

        assertThat(document.violations).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(MarginMirroring.class)
    void testASongWithAnyMirroringIsWrittenAsAValidDocument(MarginMirroring mirroring) throws Exception {
        var song = EditRelay.blankSong(TEST_LINE_WIDTH);
        song.setPageSetup(new PageSetup(PaperSize.A4, PageMargins.DEFAULT, mirroring));

        var document = validated(writeToString(song));

        assertThat(document.violations).isEmpty();
    }

    /** What the schema says about a document, and the names that the document holds. */
    private static final class ValidatedDocument extends DefaultHandler {

        private final List<String> violations = new ArrayList<>();

        private final List<String> constructs = new ArrayList<>();

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes) {
            constructs.add(qName);

            for (var i = 0; i < attributes.getLength(); i++) {
                constructs.add(qName + '@' + attributes.getQName(i));
            }
        }

        @Override
        public void warning(SAXParseException e) {
            record(e);
        }

        @Override
        public void error(SAXParseException e) {
            record(e);
        }

        @Override
        public void fatalError(SAXParseException e) {
            record(e);
        }

        private void record(SAXParseException e) {
            violations.add("line " + e.getLineNumber() + ": " + e.getMessage());
        }
    }

    private static ValidatedDocument validated(String xml) throws Exception {
        var schemaFactory = SchemaFactory.newDefaultInstance();
        schemaFactory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, LOCAL_FILES_ONLY);
        schemaFactory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, NO_ACCESS);

        var document = new ValidatedDocument();
        var validator = schemaFactory.newSchema(SCHEMA.toFile()).newValidator();
        validator.setErrorHandler(document);
        validator.validate(new SAXSource(new InputSource(new StringReader(xml))), new SAXResult(document));

        return document;
    }

    /**
     * A line and the one mark on it, which is added once the line is in the song.
     *
     * @param before  the elements in front of the mark
     * @param covered the elements from the first to the last that the mark is on
     * @param addMark adds the mark over the range of {@code covered}
     */
    private record MarkedLine(
        List<StaffElement> before, List<StaffElement> covered, BiConsumer<Line, ElementRange> addMark
    ) {

        static MarkedLine of(List<StaffElement> covered, BiConsumer<Line, ElementRange> addMark) {
            return new MarkedLine(List.of(), covered, addMark);
        }

        /** An ending over {@code covered}, in a repeated section that opens in front of it. */
        static MarkedLine ending(String covered) {
            return new MarkedLine(
                compact("|: N"), compact(covered), (line, range) -> addMoved(endingOver(line, range)));
        }

        List<StaffElement> elements() {
            return Stream.concat(before.stream(), covered.stream()).toList();
        }

        void addMarkTo(Line line) {
            addMark.accept(line, new ElementRange(before.size(), before.size() + covered.size() - 1));
        }
    }

    private static Song fullSong() {
        var markedLines = markedLines();
        var lines = new ArrayList<List<StaffElement>>();
        markedLines.forEach(line -> lines.add(line.elements()));
        // The last marked line opens a repeated section, which the first of these closes.
        lines.add(compact("N :|"));
        lines.addAll(List.of(
            durations(), pitchesAndKeys(), noteMarks(), bars(), metronomeMarks(), annotations(), lyrics(),
            LineStartNotation.elements("*N=a N=b | *N=c N=d_ N=| | *N=e N=f | *R N=g N=h"), List.of(),
            compact("N F")));

        var layout = new StoredLayout(new LineRest(LineRest.DEFAULT.valueSs() + OFFSET_SS), new Ss(OFFSET_SS));
        var song = atLayout(layout, () -> songOfLines(lines));

        song.withModification(() -> {
            for (var i = 0; i < markedLines.size(); i++) {
                markedLines.get(i).addMarkTo(song.getLine(i));
            }
        });

        song.setMetadata(fullMetadata());
        song.setUnderLyrics("under\nlyrics");
        song.setBanglaLyrics("bangla");
        song.setTranslatedLyrics("translation");
        song.setFootnotes("footnote");
        song.setRowHeightAdjustmentSs(new Ss(OFFSET_SS));

        return song;
    }

    private static List<MarkedLine> markedLines() {
        return List.of(
            MarkedLine.of(
                List.of(crotchet(), crotchet()),
                (line, range) -> line.addTie((NoteElement) line.getElement(range.begin()))),
            MarkedLine.of(
                List.of(demiSemiquaver(), demiSemiquaver(), demiSemiquaver()),
                (line, range) -> addMoved(beamOver(line, range))),
            MarkedLine.of(
                List.of(dottedQuaver(), semiquaver()), (line, range) -> addMoved(beamOver(line, range))),
            MarkedLine.of(
                List.of(semiquaver(), dottedQuaver()), (line, range) -> addMoved(beamOver(line, range))),
            MarkedLine.of(
                List.of(quaver(), quaver(), quaver()),
                (line, range) -> addMoved(tripletOver(line, range, NoteValue.EIGHTH))),
            MarkedLine.of(
                List.of(dottedQuaver(), dottedQuaver(), dottedQuaver()),
                (line, range) -> addMoved(tupletOver(
                    line, range, TupletGrade.TRIPLET,
                    new TupletNormalTime(
                        TRIPLET_NORMAL_NOTES, new NotatableValue(NoteValue.EIGHTH, Dots.ONE))))),
            MarkedLine.of(
                List.of(crotchet(), crotchet()), (line, range) -> addMoved(trillOver(line, range))),
            MarkedLine.of(
                List.of(crotchet(), crotchet()),
                (line, range) -> addMoved(hairpinOver(line, Hairpin.Kind.CRESCENDO, range))),
            MarkedLine.of(
                List.of(crotchet(), crotchet()),
                (line, range) -> addMoved(hairpinOver(line, Hairpin.Kind.DIMINUENDO, range))),
            MarkedLine.ending("| N :| N ||"),
            MarkedLine.ending("N :| N"),
            MarkedLine.ending("N :| N |:"));
    }

    private static void addMoved(Span<?> span) {
        moved(span).addTo();
    }

    private static <M extends OffsetMark> M moved(M mark) {
        mark.setUserOffset(new UserOffset(new Ss(OFFSET_SS), new Ss(OFFSET_SS)));

        return mark;
    }

    private static List<StaffElement> compact(String notation) {
        return compactTokens(notation).stream().map(SongFactory::compactElement).toList();
    }

    private static List<StaffElement> durations() {
        var elements = new ArrayList<StaffElement>();

        for (var value : NoteValue.values()) {
            for (var dots : Dots.values()) {
                elements.add(noteOf(value, dots));
                elements.add(restOf(value, dots));
            }
        }

        return elements;
    }

    /**
     * Every accidental at one staff position, in a key that flattens it. Each differs from what is in
     * force where it stands, so each is drawn.
     */
    private static List<StaffElement> pitchesAndKeys() {
        var elements = new ArrayList<StaffElement>(
            List.of(crotchet(), singleBarline(), movedSideways(keyChange(Key.ONE_FLAT), OFFSET_SS)));

        for (var accidental : Accidental.values()) {
            elements.add(note(0, accidental));
        }

        elements.addAll(List.of(
            singleBarline(), movedSideways(keyChange(Key.NO_ACCIDENTALS), OFFSET_SS), crotchet(),
            singleBarline(), movedSideways(keyChange(Key.ONE_SHARP), OFFSET_SS), crotchet()));

        return elements;
    }

    private static List<StaffElement> noteMarks() {
        var elements = new ArrayList<StaffElement>();

        for (var direction : Direction.values()) {
            elements.add(note(0, new Stem.Forced(direction)));
        }

        elements.add(movedSideways(crotchet(), OFFSET_SS));

        for (var dynamicType : DynamicAttachment.DynamicType.values()) {
            elements.add(crotchetWith(new DynamicAttachment(dynamicType)));
        }

        var decorated = crotchetWith(new DynamicAttachment(DynamicAttachment.DynamicType.FORTE));
        ElementWrite.writeDetached(
            decorated, new ElementWrite.PutAttachment(moved(new FermataAttachment())), new ElementWrite.SetSlide(Slide.FALL));

        for (var articulationType : ArticulationType.values()) {
            ElementWrite.writeDetached(decorated, new ElementWrite.PutArticulation(moved(new Articulation(articulationType))));
        }

        var glissando = crotchetWithGlissando();

        elements.addAll(List.of(
            decorated, movedSideways(breathMark(), OFFSET_SS), crotchet(), movedSideways(breathMark(), OFFSET_SS),
            glissando, note(GLISSANDO_END_POSITION), pairedGrace(null), note(GLISSANDO_END_POSITION)));

        return elements;
    }

    private static List<StaffElement> bars() {
        var elements = new ArrayList<StaffElement>();

        for (var type : barTypes().toList()) {
            var bar = bar(type);
            ElementWrite.writeDetached(bar, new ElementWrite.PutAttachment(moved(new AnnotationAttachment(Annotation.of("Fine")))));
            elements.addAll(List.of(crotchet(), bar));
        }

        return elements;
    }

    /** Each mark changes the beat that the mark before it set, because an edit removes a redundant mark. */
    private static List<StaffElement> metronomeMarks() {
        var elements = new ArrayList<StaffElement>();
        var markings = List.of(
            new TempoMarking.Metronome(""), new TempoMarking.Metronome("Slow"), new TempoMarking.TextOnly("Freely"));
        var beats = List.of(BeatUnit.values());

        for (var marking : markings) {
            for (var beat : beats) {
                elements.add(crotchetWith(
                    new TempoChangeAttachment(new Tempo(beat, Tempo.DEFAULT.beatsPerMinute(), marking))));
            }
        }

        var beatBefore = beats.getLast();

        for (var beat : beats) {
            elements.add(crotchetWith(new BeatChangeAttachment(new BeatChange(beatBefore, beat))));
            beatBefore = beat;
        }

        return elements;
    }

    private static List<StaffElement> annotations() {
        var elements = new ArrayList<StaffElement>();

        for (var alignment : Annotation.Alignment.values()) {
            for (var placement : Direction.values()) {
                elements.add(crotchetWith(
                    new AnnotationAttachment(Annotation.of("dolce\ncantabile", alignment, placement))));
            }
        }

        return elements;
    }

    private static List<StaffElement> lyrics() {
        var lyrics = List.of(
            new Lyric.Syllable(text("as"), SyllableEnd.CONTINUES),
            new Lyric.Carrier(Lyric.Carrier.Kind.HYPHEN),
            new Lyric.Syllable(text("pi"), SyllableEnd.CONTINUES),
            new Lyric.Syllable(text("ring"), SyllableEnd.WORD_END),
            new Lyric.Syllable(text("heart"), SyllableEnd.CONTINUES_COMPOUND),
            new Lyric.Carrier(Lyric.Carrier.Kind.COMPOUND),
            new Lyric.Syllable(text("home"), SyllableEnd.MELISMA),
            new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA),
            new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END));

        return lyrics.stream().map(MusicXmlSchemaTest::crotchetInEveryScript).toList();
    }

    private static StaffElement crotchetInEveryScript(Lyric lyric) {
        var note = crotchet();
        ElementWrite.writeDetached(
            note, Arrays.stream(Script.values()).map(script -> new ElementWrite.PutLyric(script, lyric)).toList());

        return note;
    }

    private static NoteElement crotchetWith(Attachment attachment) {
        var note = crotchet();
        marked(note, moved(attachment));

        return note;
    }
}
