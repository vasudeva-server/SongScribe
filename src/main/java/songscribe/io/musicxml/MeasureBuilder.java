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

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

import org.audiveris.proxymusic.Attributes;
import org.audiveris.proxymusic.BackwardForward;
import org.audiveris.proxymusic.BarStyle;
import org.audiveris.proxymusic.Barline;
import org.audiveris.proxymusic.ClefSign;
import org.audiveris.proxymusic.Direction;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.Print;
import org.audiveris.proxymusic.RightLeftMiddle;
import org.audiveris.proxymusic.ScorePartwise;
import org.audiveris.proxymusic.ScorePartwise.Part.Measure;
import org.audiveris.proxymusic.StartStopDiscontinue;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.dom.Ending;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllabicSequence;
import songscribe.dom.UserOffset;
import songscribe.error.RuntimeError;

/**
 * Builds the {@code <measure>} objects one {@link Line} contributes to a
 * {@link ScorePartwise}, together with every {@code <barline>} and the
 * {@code <ending>} children folded onto them.
 *
 * <p>The cautionary key signature drawn at the end of a system is never written; the reader
 * derives it from the next line's key.
 */
final class MeasureBuilder {

    private static final BigInteger TREBLE_CLEF_LINE = BigInteger.valueOf(2);

    // The MusicXML spec requires positive measure numbers.
    private static final int FIRST_MEASURE_NUMBER = 1;

    // Every SongScribe key is major, so this is the only <mode> value the writer emits and the
    // reader never reads one back.
    private static final String MODE_MAJOR = "major";

    private final BuildContext context;

    private final ScoreState state;

    private final Line line;

    private final Key keyBeforeLine;

    private final boolean startsScore;

    private final List<Measure> measures = new ArrayList<>();

    private final List<ElementOutput> outputs = new ArrayList<>();

    private final List<StaffElement> noteElements = new ArrayList<>();

    private Measure measure;

    private MeasureBuilder(BuildContext context, ScoreState state, Line line, Key keyBeforeLine) {
        this.context = context;
        this.state = state;
        this.line = line;
        this.keyBeforeLine = keyBeforeLine;
        startsScore = state.isAtFirstMeasure();
        measure = openMeasure();
    }

    /**
     * Measure numbers are continuous across lines.
     */
    private static final class ScoreState {

        private int nextMeasureNumber = FIRST_MEASURE_NUMBER;
        private final SyllabicSequence syllabics = new SyllabicSequence();
        private final WrittenNotes writtenNotes = new WrittenNotes();

        private boolean isAtFirstMeasure() {
            return nextMeasureNumber == FIRST_MEASURE_NUMBER;
        }

        private int takeNextMeasureNumber() {
            return nextMeasureNumber++;
        }
    }

    /**
     * What one {@link StaffElement} wrote, as far as a later step writes beside it. Each variant
     * holds only the nodes that such an element always has.
     */
    sealed interface ElementOutput {}

    /**
     * The nodes of an element that wrote a {@code <note>}, all in {@code measure}. {@code head} is
     * the earliest of them: the first direction, or the note when the element carries none.
     */
    record NoteContent(
        Measure measure, Object head, Note note, @Nullable Direction annotation) implements ElementOutput {

        /** {@code output} must be that of a note, a grace note or a rest. */
        static NoteContent of(ElementOutput output) {
            if (output instanceof NoteContent content) {
                return content;
            }

            throw RuntimeError.exit("The element wrote no note");
        }

        /**
         * Puts the wedge after the tempo and metric-modulation directions and before the
         * annotation, or before the note when there is no annotation.
         */
        void insertWedge(Direction wedge) {
            var items = items();
            items.add(positionOf(items, annotation != null ? annotation : note), wedge);
        }

        private Barline insertLeftBarline(BuildContext context) {
            var items = items();
            var barline = buildInvisibleBarline(context, RightLeftMiddle.LEFT);
            items.add(positionOf(items, head), barline);
            return barline;
        }

        /**
         * An invisible right barline that already follows the note is the one returned, because a
         * second one would end the same measure twice.
         */
        private Barline ensureRightBarline(BuildContext context) {
            var items = items();
            var nextPosition = positionOf(items, note) + 1;

            if (items.get(nextPosition) instanceof Barline following && isInvisibleRightBarline(following)) {
                return following;
            }

            var barline = buildInvisibleBarline(context, RightLeftMiddle.RIGHT);
            items.add(nextPosition, barline);
            return barline;
        }

        private List<Object> items() {
            return measure.getNoteOrBackupOrForward();
        }
    }

    /** A {@code REPEAT_LEFT}. */
    private record LeftRepeat(Barline leftBarline) implements ElementOutput {}

    /** A bar with a right barline only, that another element of the line follows. */
    private record InnerBar(Barline rightBarline, Measure measureAfter) implements ElementOutput {}

    /** A bar with a right barline only, that ends the line. */
    private record LastBar(Barline rightBarline) implements ElementOutput {}

    /** A breath mark, a key change or a {@code REPEAT_LEFT_RIGHT}: no later step writes beside it. */
    private record Complete() implements ElementOutput {}

    /**
     * What one line contributed to the score. The noteElements list holds only the elements that
     * produced a {@code <note>}: the next note is not the next element, since a breath mark or
     * a barline produces none.
     *
     * @param elements one entry for each element of the line, in element order
     */
    record LineOutput(
        Line line,
        List<Measure> measures,
        List<ElementOutput> elements,
        List<StaffElement> noteElements
    ) {}

    /**
     * What the lines of a song wrote, once every line is built.
     *
     * @param lines one entry for each line of the song, in order
     */
    record ScoreOutput(List<LineOutput> lines, WrittenNotes writtenNotes) {}

    /**
     * Every line-starting measure carries {@code <print new-system="yes">}, so
     * {@code new-system="yes"} always starts a new line on read.
     * <p>
     * Each {@link Ending} of a line is written as four {@code <ending>} markers, each with the
     * ending's user offset, and no other {@code <barline>} carries an {@code <ending>}. An empty
     * barline, below, is one of bar style {@code none}.
     *
     * @invariant {@code number="1" type="start"}: for an anchor note or rest, on an empty left
     *     barline before the {@code <note>} and the directions of that element, even when a
     *     single barline stands before the anchor; for an anchor single barline, on its right
     *     barline
     * @invariant {@code number="1" type="stop"}: on the right barline of the split
     * @invariant {@code number="2" type="start"}: on an empty left barline at the head of the
     *     measure after the split
     * @invariant {@code number="2"} at the end: for an end note or rest, on an empty right
     *     barline directly after the {@code <note>}, never on a bar that follows it; for an end
     *     {@code REPEAT_LEFT}, on its forward-repeat left barline; for any other end bar, on its
     *     right barline. Its type is {@code stop} when {@link Ending#isSecondBracketClosed} and
     *     {@code discontinue} when not.
     */
    static ScoreOutput buildLines(BuildContext context) {
        var song = context.song();
        var state = new ScoreState();
        var lineOutputs = new ArrayList<LineOutput>(song.getLines().size());
        var keyBeforeLine = song.getStartingKey();

        for (var line : song.getLines()) {
            lineOutputs.add(new MeasureBuilder(context, state, line, keyBeforeLine).build());
            keyBeforeLine = line.keyAtEndOfLine();
        }

        return new ScoreOutput(lineOutputs, state.writtenNotes);
    }

    private LineOutput build() {
        var items = measure.getNoteOrBackupOrForward();

        if (startsScore) {
            // The song tempo is not bound to a note; the reader recovers it as the first tempo
            // <direction> in the first <measure>.
            items.add(DirectionBuilder.buildTempoDirection(context, context.song().getTempo(), UserOffset.NONE));
        }

        items.add(buildNewSystemPrint());

        if (startsScore) {
            items.add(buildAttributes());
        } else {
            var lineKey = line.getRunningKey();

            if (!lineKey.equals(keyBeforeLine)) {
                items.add(buildKeyOnlyAttributes(buildKeyChange(new KeyTransition(keyBeforeLine, lineKey))));
            }
        }

        for (var i = 0; i < line.elementCount(); i++) {
            outputs.add(appendElement(i));
        }

        if (outputs.isEmpty() || !(outputs.getLast() instanceof LastBar)) {
            // The line break ends the measure. An invisible right barline marks it so the
            // reader can reconstruct the line boundary without inserting a barline element. After
            // a bar that ends the line, it would only add a spurious empty measure.
            measure.getNoteOrBackupOrForward().add(buildInvisibleBarline(context, RightLeftMiddle.RIGHT));
        }

        attachEndings();
        return new LineOutput(line, measures, outputs, noteElements);
    }

    private ElementOutput appendElement(int elementIndex) {
        var element = line.getElement(elementIndex);

        return switch (element.getType().kind()) {
            case NOTE, GRACE_NOTE, REST -> appendNote(element, elementIndex);
            case BARLINE, REPEAT -> appendBar(element, elementIndex);
            case BREATH_MARK -> appendBreathMark(element, elementIndex);
            case KEY_CHANGE -> appendKeyChange(element, elementIndex);
        };
    }

    private ElementOutput appendBar(StaffElement element, int elementIndex) {
        appendAnnotation(element);

        return switch (element.getType()) {
            case REPEAT_LEFT -> appendRepeatLeft();
            case REPEAT_LEFT_RIGHT -> appendRepeatLeftRight();
            default -> appendClosingBar(element.getType(), elementIndex);
        };
    }

    // REPEAT_LEFT opens a new measure: the forward-repeat barline is a left barline, not a
    // right one. An invisible right barline closes the current measure so the reader can still
    // see the boundary.
    private LeftRepeat appendRepeatLeft() {
        measure.getNoteOrBackupOrForward().add(buildInvisibleBarline(context, RightLeftMiddle.RIGHT));
        measure = openMeasure();
        return new LeftRepeat(openForwardRepeat());
    }

    // REPEAT_LEFT_RIGHT straddles a measure boundary: a backward-repeat right barline closes
    // the current measure and a forward-repeat left barline opens the next one. The reader
    // reconstructs the REPEAT_LEFT_RIGHT from the pair.
    private Complete appendRepeatLeftRight() {
        measure.getNoteOrBackupOrForward().add(buildBarlineFor(ElementType.REPEAT_RIGHT));
        measure = openMeasure();
        openForwardRepeat();
        return new Complete();
    }

    private ElementOutput appendClosingBar(ElementType type, int elementIndex) {
        var barline = buildBarlineFor(type);
        measure.getNoteOrBackupOrForward().add(barline);

        if (elementIndex == line.elementCount() - 1) {
            return new LastBar(barline);
        }

        measure = openMeasure();
        return new InnerBar(barline, measure);
    }

    // The key takes effect here, so its <key> goes in this measure's <attributes>.
    // KeyChangeElement's position invariant puts a barline immediately before this element,
    // and that barline opened the measure we are in — so the <attributes> lands at the head of
    // the measure, which is where the schema wants it.
    private Complete appendKeyChange(StaffElement element, int elementIndex) {
        var newKey = ((KeyChangeElement) element).getKey();
        var pmKey = buildKeyChange(new KeyTransition(line.keyBefore(elementIndex), newKey));
        pmKey.setRelativeX(MusicXmlUnits.horizontalShiftTenths(element.getUserXOffset()));
        measure.getNoteOrBackupOrForward().add(buildKeyOnlyAttributes(pmKey));
        return new Complete();
    }

    private NoteContent appendNote(StaffElement element, int elementIndex) {
        var pmNote = NoteBuilder.buildNote(context, line, elementIndex);
        var items = measure.getNoteOrBackupOrForward();
        var headIndex = items.size();
        var annotation = DirectionBuilder.buildElementAnnotationDirection(context, element);

        addIfPresent(items, DirectionBuilder.buildElementMetronomeDirection(
            context, element, new ElementLocation(line.index(), elementIndex)));
        addIfPresent(items, annotation);

        LyricBuilder.addLyrics(context, element, pmNote, state.syllabics);
        items.add(pmNote);

        noteElements.add(element);
        state.writtenNotes.record(element, pmNote);
        return new NoteContent(measure, items.get(headIndex), pmNote, annotation);
    }

    private Complete appendBreathMark(StaffElement element, int elementIndex) {
        if (elementIndex == 0) {
            throw RuntimeError.exit("Breath mark at line " + line.index() + " is the first element");
        }

        var precedingNote = NoteContent.of(outputs.get(elementIndex - 1)).note();
        NoteBuilder.foldBreathMark(context, element, precedingNote);
        return new Complete();
    }

    private Attributes buildAttributes() {
        var factory = context.factory();
        var attributes = factory.createAttributes();
        attributes.setDivisions(BigDecimal.valueOf(Ticks.DIVISIONS));
        attributes.getKey().add(buildKey(context, context.song().getStartingKey()));

        // SongScribe songs are unmetered, so the time signature is present but not printed.
        var time = factory.createTime();
        time.setPrintObject(YesNo.NO);
        time.setSenzaMisura("");
        attributes.getTime().add(time);

        var clef = factory.createClef();
        clef.setSign(ClefSign.G);
        clef.setLine(TREBLE_CLEF_LINE);
        attributes.getClef().add(clef);

        return attributes;
    }

    private Measure openMeasure() {
        var opened = context.factory().createScorePartwisePartMeasure();
        opened.setNumber(Integer.toString(state.takeNextMeasureNumber()));
        measures.add(opened);
        return opened;
    }

    private Attributes buildKeyOnlyAttributes(org.audiveris.proxymusic.Key pmKey) {
        var attributes = context.factory().createAttributes();
        attributes.getKey().add(pmKey);
        return attributes;
    }

    /**
     * The {@code <cancel>} follows {@link Key#cancels}, the one copy of the cancellation policy.
     */
    private org.audiveris.proxymusic.Key buildKeyChange(KeyTransition transition) {
        var key = buildKey(context, transition.next());
        var previousKey = transition.previous();

        if (transition.next().cancels(previousKey)) {
            // <cancel>'s value is the signed fifths of the key being cancelled, not of the new one.
            var cancel = context.factory().createCancel();
            cancel.setValue(BigInteger.valueOf(previousKey.fifths()));
            key.setCancel(cancel);
        }

        return key;
    }

    private static org.audiveris.proxymusic.Key buildKey(BuildContext context, Key newKey) {
        var key = context.factory().createKey();
        key.setFifths(BigInteger.valueOf(newKey.fifths()));

        // Written on every <key> and never read back: nothing in the model stores a mode, and
        // only SongScribe-authored files get past the provenance gate, so an incoming <mode> is
        // always the one this writer emitted. It is written because output is for everyone — a
        // foreign consumer reads it.
        key.setMode(MODE_MAJOR);

        return key;
    }

    private Print buildNewSystemPrint() {
        var print = context.factory().createPrint();
        print.setNewSystem(YesNo.YES);
        return print;
    }

    /**
     * A barline element's annotation must be emitted <em>before</em> the barline: a
     * forward-repeat left barline is required to be its measure's first child, so nothing may
     * be emitted between a right barline and the forward-left barline that follows it.
     */
    private void appendAnnotation(StaffElement element) {
        addIfPresent(
            measure.getNoteOrBackupOrForward(),
            DirectionBuilder.buildElementAnnotationDirection(context, element));
    }

    private static void addIfPresent(List<Object> items, @Nullable Direction direction) {
        if (direction != null) {
            items.add(direction);
        }
    }

    /**
     * MusicXML requires a forward-repeat barline to open its measure.
     */
    private Barline openForwardRepeat() {
        var barline = buildBarlineFor(ElementType.REPEAT_LEFT);
        measure.getNoteOrBackupOrForward().add(0, barline);
        return barline;
    }

    private Barline buildBarlineFor(ElementType type) {
        var entry = BarlineStyleMapping.toMusicXml(type);
        return buildBarline(context, entry.location(), entry.barStyle(), entry.repeatDirection());
    }

    private static Barline buildInvisibleBarline(BuildContext context, RightLeftMiddle location) {
        return buildBarline(context, location, BarStyle.NONE, null);
    }

    private static Barline buildBarline(
        BuildContext context, RightLeftMiddle location, BarStyle barStyle,
        @Nullable BackwardForward repeatDirection) {
        var factory = context.factory();
        var barline = factory.createBarline();
        barline.setLocation(location);

        var style = factory.createBarStyleColor();
        style.setValue(barStyle);
        barline.setBarStyle(style);

        if (repeatDirection != null) {
            var repeat = factory.createRepeat();
            repeat.setDirection(repeatDirection);
            barline.setRepeat(repeat);
        }

        return barline;
    }

    private void attachEndings() {
        for (var ending : line.spanRegistry().findEndings()) {
            var anchorIndex = ending.requireAnchorElementIndex();
            var endIndex = ending.requireEndElementIndex();

            attachEndingAnchor(outputs.get(anchorIndex), ending);
            attachEndingEnd(outputs.get(endIndex), ending);
            attachEndingSplit(outputs.get(ending.getSplitIndex()), ending);
        }
    }

    /**
     * A key and the key it replaces.
     */
    private record KeyTransition(Key previous, Key next) {}

    /**
     * One {@code <ending>} to write on a barline.
     */
    private record EndingBracket(EndingNumber number, StartStopDiscontinue type, UserOffset offset) {}

    private void attachEndingAnchor(ElementOutput output, Ending ending) {
        var host = switch (output) {
            case NoteContent content -> content.insertLeftBarline(context);
            case InnerBar bar -> bar.rightBarline();
            case LeftRepeat _, LastBar _, Complete _ ->
                throw RuntimeError.exit("An ending opens on neither a note, a rest nor a bar inside the line");
        };

        attachBracket(
            host,
            new EndingBracket(EndingNumber.FIRST, StartStopDiscontinue.START, ending.getUserOffset()));
    }

    private void attachEndingEnd(ElementOutput output, Ending ending) {
        var host = switch (output) {
            case NoteContent content -> content.ensureRightBarline(context);
            case LeftRepeat repeat -> repeat.leftBarline();
            case InnerBar bar -> bar.rightBarline();
            case LastBar bar -> bar.rightBarline();
            case Complete _ -> throw RuntimeError.exit("An ending closes on neither a note, a rest nor a bar");
        };
        var type = ending.isSecondBracketClosed() ? StartStopDiscontinue.STOP : StartStopDiscontinue.DISCONTINUE;

        attachBracket(host, new EndingBracket(EndingNumber.SECOND, type, ending.getUserOffset()));
    }

    private void attachEndingSplit(ElementOutput output, Ending ending) {
        if (!(output instanceof InnerBar split)) {
            throw RuntimeError.exit("An ending is split at an element that is not a bar inside the line");
        }

        var offset = ending.getUserOffset();
        attachBracket(
            split.rightBarline(),
            new EndingBracket(EndingNumber.FIRST, StartStopDiscontinue.STOP, offset));

        var left = buildInvisibleBarline(context, RightLeftMiddle.LEFT);
        split.measureAfter().getNoteOrBackupOrForward().add(0, left);

        attachBracket(left, new EndingBracket(EndingNumber.SECOND, StartStopDiscontinue.START, offset));
    }

    private static boolean isInvisibleRightBarline(Barline barline) {
        return barline.getLocation() == RightLeftMiddle.RIGHT && barline.getBarStyle().getValue() == BarStyle.NONE;
    }

    private void attachBracket(Barline host, EndingBracket bracket) {
        var pmEnding = context.factory().createEnding();
        pmEnding.setNumber(bracket.number().token());
        pmEnding.setType(bracket.type());
        MusicXmlUnits.writeOffset(bracket.offset(), relative -> {
            pmEnding.setRelativeX(relative.x());
            pmEnding.setRelativeY(relative.y());
        });
        host.setEnding(pmEnding);
    }

    /**
     * Compared by identity, not by {@code equals}. {@code node} must be in {@code items}.
     */
    private static int positionOf(List<Object> items, Object node) {
        for (var i = 0; i < items.size(); i++) {
            if (items.get(i) == node) {
                return i;
            }
        }

        throw RuntimeError.exit("A node the builder wrote is missing from its measure");
    }
}
