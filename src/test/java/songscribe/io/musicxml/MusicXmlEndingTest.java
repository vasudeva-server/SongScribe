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
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.Barline;
import org.audiveris.proxymusic.Direction;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.Print;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.audiveris.proxymusic.ScorePartwise;
import org.audiveris.proxymusic.StartStopDiscontinue;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.io.DamagedDocumentException;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.doubleBarline;
import static songscribe.dom.StaffElementFactory.finalDoubleBarline;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.build;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;

/**
 * Which barlines host the {@code <ending>} markers of a written ending, and that the reader gives the
 * ending back over the same elements. Each case is one line holding one or more endings.
 */
class MusicXmlEndingTest extends UnitTest {

    private static final String ANNOTATION_TEXT = "Fine";

    /** Something of a written line that says where a barline stands. */
    private sealed interface Written {}

    private enum Mark implements Written {
        NOTE,
        DIRECTION,
        NEW_MEASURE
    }

    private record EndingMarker(EndingNumber number, StartStopDiscontinue type) {}

    private record Bar(RightLeftMiddle location, BarStyle style, @Nullable EndingMarker marker) implements Written {

        Bar with(EndingNumber number, StartStopDiscontinue type) {
            return new Bar(location, style, new EndingMarker(number, type));
        }
    }

    /** The empty left barline that opens the first bracket before a note or rest. */
    private static final Bar NOTE_START =
        left(BarStyle.NONE).with(EndingNumber.FIRST, StartStopDiscontinue.START);

    /** The split's right repeat, where the first bracket stops. */
    private static final Bar SPLIT_STOP =
        right(BarStyle.LIGHT_HEAVY).with(EndingNumber.FIRST, StartStopDiscontinue.STOP);

    /** The empty left barline that opens the second bracket. */
    private static final Bar SPLIT_START =
        left(BarStyle.NONE).with(EndingNumber.SECOND, StartStopDiscontinue.START);

    /** A second bracket left open at a single barline that the song holds. */
    private static final Bar SINGLE_OPEN =
        right(BarStyle.REGULAR).with(EndingNumber.SECOND, StartStopDiscontinue.DISCONTINUE);

    /** A second bracket left open on the empty right barline after its end note. */
    private static final Bar NOTE_OPEN =
        right(BarStyle.NONE).with(EndingNumber.SECOND, StartStopDiscontinue.DISCONTINUE);

    /** A second bracket closed on the empty right barline after its end note. */
    private static final Bar NOTE_CLOSED =
        right(BarStyle.NONE).with(EndingNumber.SECOND, StartStopDiscontinue.STOP);

    /**
     * @param label    the case, as the test's display name
     * @param elements the whole line
     * @param endings  each ending's anchor and end, as indices into {@code elements}, in line order
     * @param written  what the line writes: its notes, the directions of its elements, its measure
     *     boundaries and every barline
     */
    private record EndingCase(
        String label, List<StaffElement> elements, List<ElementRange> endings, List<Written> written) {

        Song song() {
            var song = SongFactory.buildSong(line -> elements.forEach(line::append));

            for (var ending : endings) {
                addInEdit(song, () -> endingOver(song.getLine(0), ending));
            }

            return song;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("endingCases")
    void testEachEndingMarkerIsWrittenOnTheBarlineItsElementCallsFor(EndingCase testCase) throws Exception {
        assertThat(writtenLine(build(testCase.song()))).containsExactlyElementsOf(testCase.written());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("endingCases")
    void testAWrittenEndingIsReadBackOverTheSameElements(EndingCase testCase) throws Exception {
        var line = roundTrip(testCase.song()).getLine(0);

        assertThat(line.spanRegistry().findEndings())
            .extracting(ending -> new ElementRange(
                ending.requireAnchorElementIndex(), ending.requireEndElementIndex()))
            .containsExactlyInAnyOrderElementsOf(testCase.endings());
    }

    /** The anchor of an ending is a note, a rest or a single barline; its end is a note, a rest or a bar. */
    @Test
    void testTheCasesCoverEveryKindOfAnchorAndEnd() {
        var anchorKinds = Stream.concat(
                Arrays.stream(ElementType.values()).filter(ElementType::isDuration),
                Stream.of(ElementType.SINGLE_BARLINE))
            .map(ElementType::kind)
            .distinct()
            .toList();
        var durationKinds = Arrays.stream(ElementType.values())
            .filter(ElementType::isDuration)
            .map(ElementType::kind)
            .distinct()
            .toList();
        var endBars = Arrays.stream(ElementType.values()).filter(ElementType::isEndingTerminal).toList();

        assertThat(endingCases().flatMap(testCase -> testCase.endings().stream()
                .map(ending -> typeAt(testCase, ending.begin()).kind())))
            .containsAll(anchorKinds);
        assertThat(endingCases().flatMap(testCase -> testCase.endings().stream()
                .map(ending -> typeAt(testCase, ending.end()).kind())))
            .containsAll(durationKinds);
        assertThat(endingCases().flatMap(testCase -> testCase.endings().stream()
                .map(ending -> typeAt(testCase, ending.end()))))
            .containsAll(endBars);
    }

    static Stream<EndingCase> endingCases() {
        return Stream.of(
            new EndingCase("anchor is the note that starts the line",
                List.of(crotchet(), crotchet(), repeatRight(), crotchet(), crotchet(), singleBarline()),
                List.of(new ElementRange(0, 5)),
                List.of(NOTE_START, Mark.NOTE, Mark.NOTE,
                    SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, Mark.NOTE, SINGLE_OPEN)),
            new EndingCase("anchor is a note with directions, behind a single barline",
                List.of(crotchet(), singleBarline(), annotated(crotchet()), repeatRight(), crotchet(),
                    singleBarline()),
                List.of(new ElementRange(2, 5)),
                List.of(Mark.NOTE, right(BarStyle.REGULAR), Mark.NEW_MEASURE, NOTE_START, Mark.DIRECTION, Mark.NOTE,
                    SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, SINGLE_OPEN)),
            new EndingCase("anchor is a note behind a note",
                List.of(crotchet(), crotchet(), repeatRight(), crotchet(), singleBarline()),
                List.of(new ElementRange(1, 4)),
                List.of(Mark.NOTE, NOTE_START, Mark.NOTE,
                    SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, SINGLE_OPEN)),
            new EndingCase("second bracket opens before the directions of the note behind the split",
                List.of(crotchet(), repeatRight(), annotated(crotchet()), singleBarline()),
                List.of(new ElementRange(0, 3)),
                List.of(NOTE_START, Mark.NOTE,
                    SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.DIRECTION, Mark.NOTE, SINGLE_OPEN)),
            new EndingCase("anchor is a rest behind a single barline",
                List.of(crotchet(), singleBarline(), crotchetRest(), repeatRight(), crotchet(), singleBarline()),
                List.of(new ElementRange(2, 5)),
                List.of(Mark.NOTE, right(BarStyle.REGULAR), Mark.NEW_MEASURE, NOTE_START, Mark.NOTE,
                    SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, SINGLE_OPEN)),
            new EndingCase("anchor is a single barline",
                List.of(crotchet(), singleBarline(), crotchet(), repeatRight(), crotchet(), singleBarline()),
                List.of(new ElementRange(1, 5)),
                List.of(Mark.NOTE, right(BarStyle.REGULAR).with(EndingNumber.FIRST, StartStopDiscontinue.START),
                    Mark.NEW_MEASURE, Mark.NOTE,
                    SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, SINGLE_OPEN)),
            new EndingCase("end is a double barline",
                List.of(crotchet(), repeatRight(), crotchet(), doubleBarline()),
                List.of(new ElementRange(0, 3)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE,
                    right(BarStyle.LIGHT_LIGHT).with(EndingNumber.SECOND, StartStopDiscontinue.STOP))),
            new EndingCase("end is a double barline before a note",
                List.of(crotchet(), repeatRight(), crotchet(), doubleBarline(), crotchet()),
                List.of(new ElementRange(0, 3)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE,
                    right(BarStyle.LIGHT_LIGHT).with(EndingNumber.SECOND, StartStopDiscontinue.STOP),
                    Mark.NEW_MEASURE, Mark.NOTE, right(BarStyle.NONE))),
            new EndingCase("end is a final double barline",
                List.of(crotchet(), repeatRight(), crotchet(), finalDoubleBarline()),
                List.of(new ElementRange(0, 3)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE,
                    right(BarStyle.LIGHT_HEAVY).with(EndingNumber.SECOND, StartStopDiscontinue.STOP))),
            new EndingCase("end is a left repeat",
                List.of(crotchet(), repeatRight(), crotchet(), repeatLeft(), crotchet()),
                List.of(new ElementRange(0, 3)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE,
                    right(BarStyle.NONE), Mark.NEW_MEASURE,
                    left(BarStyle.HEAVY_LIGHT).with(EndingNumber.SECOND, StartStopDiscontinue.STOP),
                    Mark.NOTE, right(BarStyle.NONE))),
            new EndingCase("end is the note that ends the line",
                List.of(crotchet(), repeatRight(), crotchet()),
                List.of(new ElementRange(0, 2)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, NOTE_OPEN)),
            new EndingCase("end is a note before a note",
                List.of(crotchet(), repeatRight(), crotchet(), crotchet()),
                List.of(new ElementRange(0, 2)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, NOTE_OPEN,
                    Mark.NOTE, right(BarStyle.NONE))),
            new EndingCase("end is a note with a breath mark",
                List.of(crotchet(), repeatRight(), crotchet(), breathMark(), crotchet()),
                List.of(new ElementRange(0, 2)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, NOTE_OPEN,
                    Mark.NOTE, right(BarStyle.NONE))),
            new EndingCase("end is a note before a single barline",
                List.of(crotchet(), repeatRight(), crotchet(), singleBarline()),
                List.of(new ElementRange(0, 2)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, NOTE_OPEN,
                    right(BarStyle.REGULAR))),
            new EndingCase("end is a note before a double barline",
                List.of(crotchet(), repeatRight(), crotchet(), doubleBarline()),
                List.of(new ElementRange(0, 2)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, NOTE_CLOSED,
                    right(BarStyle.LIGHT_LIGHT))),
            new EndingCase("end is a note with a breath mark before a double barline",
                List.of(crotchet(), repeatRight(), crotchet(), breathMark(), doubleBarline()),
                List.of(new ElementRange(0, 2)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, NOTE_CLOSED,
                    right(BarStyle.LIGHT_LIGHT))),
            new EndingCase("end is a note before a left repeat",
                List.of(crotchet(), repeatRight(), crotchet(), repeatLeft(), crotchet()),
                List.of(new ElementRange(0, 2)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, NOTE_CLOSED,
                    Mark.NEW_MEASURE, left(BarStyle.HEAVY_LIGHT), Mark.NOTE, right(BarStyle.NONE))),
            new EndingCase("end is a rest before a note",
                List.of(crotchet(), repeatRight(), crotchetRest(), crotchet()),
                List.of(new ElementRange(0, 2)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, NOTE_OPEN,
                    Mark.NOTE, right(BarStyle.NONE))),
            new EndingCase("two endings with a left repeat between them",
                List.of(crotchet(), repeatRight(), crotchet(), repeatLeft(), crotchet(), crotchet(), repeatRight(),
                    crotchet(), singleBarline()),
                List.of(new ElementRange(0, 2), new ElementRange(5, 8)),
                List.of(NOTE_START, Mark.NOTE, SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, NOTE_CLOSED,
                    Mark.NEW_MEASURE, left(BarStyle.HEAVY_LIGHT), Mark.NOTE, NOTE_START, Mark.NOTE,
                    SPLIT_STOP, Mark.NEW_MEASURE, SPLIT_START, Mark.NOTE, SINGLE_OPEN))
        );
    }

    private static Bar left(BarStyle style) {
        return new Bar(RightLeftMiddle.LEFT, style, null);
    }

    private static Bar right(BarStyle style) {
        return new Bar(RightLeftMiddle.RIGHT, style, null);
    }

    private static StaffElement annotated(StaffElement element) {
        ElementWrite.writeDetached(
            element, new ElementWrite.PutAttachment(new AnnotationAttachment(Annotation.of(ANNOTATION_TEXT))));

        return element;
    }

    private static ElementType typeAt(EndingCase testCase, int index) {
        return testCase.elements().get(index).getType();
    }

    /**
     * The written line from its {@code <print>} on, so without the song's tempo direction, which
     * precedes it.
     */
    private static List<Written> writtenLine(ScorePartwise score) throws DamagedDocumentException {
        var written = new ArrayList<Written>();
        var inLine = false;

        for (var measure : score.getPart().getFirst().getMeasure()) {
            if (inLine) {
                written.add(Mark.NEW_MEASURE);
            }

            for (var child : measure.getNoteOrBackupOrForward()) {
                switch (child) {
                    case Print _ -> inLine = true;
                    case Note _ -> written.add(Mark.NOTE);
                    case Direction _ -> {
                        if (inLine) {
                            written.add(Mark.DIRECTION);
                        }
                    }
                    case Barline barline -> written.add(barOf(barline));
                    default -> {
                    }
                }
            }
        }

        return written;
    }

    private static Bar barOf(Barline barline) throws DamagedDocumentException {
        var bar = new Bar(barline.getLocation(), barline.getBarStyle().getValue(), null);
        var ending = barline.getEnding();

        if (ending == null) {
            return bar;
        }

        return bar.with(EndingNumber.fromMusicXml(ending.getNumber()), ending.getType());
    }
}
