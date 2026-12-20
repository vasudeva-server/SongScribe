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

    private final List<ElementOutput> outputs;

    private final List<StaffElement> noteElements = new ArrayList<>();

    private Measure measure;

    // Only the line's last element can set it, because every earlier barline opens the next
    // measure. It decides whether the line break needs an invisible right barline of its own,
    // or would only add a spurious empty measure.
    private boolean endsWithBarline = false;

    private MeasureBuilder(BuildContext context, ScoreState state, Line line, Key keyBeforeLine) {
        this.context = context;
        this.state = state;
        this.line = line;
        this.keyBeforeLine = keyBeforeLine;
        startsScore = state.isAtFirstMeasure();
        outputs = new ArrayList<>(line.elementCount());

        for (var i = 0; i < line.elementCount(); i++) {
            outputs.add(new ElementOutput());
        }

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
     * The nodes of an element that wrote a {@code <note>}, all in {@code measure}. {@code head} is
     * the earliest of them: the first direction, or the note when the element carries none.
     */
    private record NoteContent(
        Measure measure, Object head, Note note, @Nullable Direction annotation) {

        List<Object> items() {
            return measure.getNoteOrBackupOrForward();
        }

        /**
         * Puts the wedge after the tempo and metric-modulation directions and before the
         * annotation, or before the note when there is no annotation.
         */
        void insertWedge(Direction wedge) {
            var items = items();
            items.add(positionOf(items, annotation != null ? annotation : note), wedge);
        }
    }

    /**
     * The nodes one {@link StaffElement} contributed. Which parts exist follows the kind of the element: a note, a grace note or a rest has
     * content; a repeat has a left barline, a right barline or both; any other bar has a right
     * barline, and the measure after it unless it ends the line. A part that the element's kind
     * has no way to produce is a defect of the caller that asks for it.
     */
    static final class ElementOutput {

        @Nullable private Barline leftBarline = null;

        @Nullable private Barline rightBarline = null;

        @Nullable private Measure measureAfter = null;

        @Nullable private NoteContent content = null;

        private Barline leftBarline() {
            return required(leftBarline, "left barline");
        }

        private Barline rightBarline() {
            return required(rightBarline, "right barline");
        }

        private Measure measureAfter() {
            return required(measureAfter, "measure after");
        }

        private NoteContent content() {
            return required(content, "note");
        }

        void insertWedge(Direction wedge) {
            content().insertWedge(wedge);
        }

        private static <T> T required(@Nullable T part, String name) {
            if (part == null) {
                throw RuntimeError.exit("The element wrote no " + name);
            }

            return part;
        }
    }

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
            appendElement(i);
        }

        if (!endsWithBarline) {
            // The line break ends the measure. An invisible right barline marks it so the
            // reader can reconstruct the line boundary without inserting a barline element.
            measure.getNoteOrBackupOrForward().add(buildInvisibleBarline(RightLeftMiddle.RIGHT));
        }

        attachEndings();
        return new LineOutput(line, measures, outputs, noteElements);
    }

    private void appendElement(int elementIndex) {
        var element = line.getElement(elementIndex);
        var output = outputs.get(elementIndex);

        switch (element.getType().kind()) {
        case NOTE, GRACE_NOTE, REST -> appendNote(element, output, elementIndex);
        case BARLINE, REPEAT -> appendBar(element, output, elementIndex);
        case BREATH_MARK -> appendBreathMark(element, elementIndex);
        case KEY_CHANGE -> appendKeyChange(element, elementIndex);
        }
    }

    // REPEAT_LEFT opens a new measure: the forward-repeat barline is a left barline, not a
    // right one. An invisible right barline closes the current measure so the reader can still
    // see the boundary. An ending anchored (or ended) on the REPEAT_LEFT rides on the
    // forward-left barline.
    private void appendRepeatLeft(StaffElement element, ElementOutput output) {
        appendAnnotation(element);
        measure.getNoteOrBackupOrForward().add(buildInvisibleBarline(RightLeftMiddle.RIGHT));
        measure = openMeasure();
        output.leftBarline = openForwardRepeat();
    }

    // REPEAT_LEFT_RIGHT straddles a measure boundary: a backward-repeat right barline closes
    // the current measure and a forward-repeat left barline opens the next one. The reader
    // reconstructs the REPEAT_LEFT_RIGHT from the pair.
    private void appendRepeatLeftRight(StaffElement element, ElementOutput output) {
        appendAnnotation(element);
        output.rightBarline = buildBarlineFor(ElementType.REPEAT_RIGHT);
        measure.getNoteOrBackupOrForward().add(output.rightBarline);
        measure = openMeasure();
        output.leftBarline = openForwardRepeat();
    }

    private void appendBar(StaffElement element, ElementOutput output, int elementIndex) {
        var type = element.getType();

        if (type == ElementType.REPEAT_LEFT) {
            appendRepeatLeft(element, output);
        } else if (type == ElementType.REPEAT_LEFT_RIGHT) {
            appendRepeatLeftRight(element, output);
        } else {
            appendClosingBar(element, output, elementIndex);
        }
    }

    private void appendClosingBar(StaffElement element, ElementOutput output, int elementIndex) {
        appendAnnotation(element);
        output.rightBarline = buildBarlineFor(element.getType());
        measure.getNoteOrBackupOrForward().add(output.rightBarline);

        if (elementIndex == line.elementCount() - 1) {
            endsWithBarline = true;
        } else {
            measure = openMeasure();
            output.measureAfter = measure;
        }
    }

    // The key takes effect here, so its <key> goes in this measure's <attributes>.
    // KeyChangeElement's position invariant puts a barline immediately before this element,
    // and that barline opened the measure we are in — so the <attributes> lands at the head of
    // the measure, which is where the schema wants it.
    private void appendKeyChange(StaffElement element, int elementIndex) {
        var newKey = ((KeyChangeElement) element).getKey();
        var pmKey = buildKeyChange(new KeyTransition(line.keyBefore(elementIndex), newKey));
        pmKey.setRelativeX(MusicXmlUnits.horizontalShiftTenths(element.getUserXOffset()));
        measure.getNoteOrBackupOrForward().add(buildKeyOnlyAttributes(pmKey));
    }

    private void appendNote(StaffElement element, ElementOutput output, int elementIndex) {
        var pmNote = NoteBuilder.buildNote(context, line, elementIndex);
        var items = measure.getNoteOrBackupOrForward();
        var headIndex = items.size();
        var annotation = DirectionBuilder.buildElementAnnotationDirection(context, element);

        addIfPresent(items, DirectionBuilder.buildElementMetronomeDirection(
            context, element, new ElementLocation(line.index(), elementIndex)));
        addIfPresent(items, annotation);

        LyricBuilder.addLyrics(context, element, pmNote, state.syllabics);
        items.add(pmNote);

        output.content = new NoteContent(measure, items.get(headIndex), pmNote, annotation);
        noteElements.add(element);
        state.writtenNotes.record(element, pmNote);
    }

    private void appendBreathMark(StaffElement element, int elementIndex) {
        if (elementIndex == 0) {
            throw RuntimeError.exit("Breath mark at line " + line.index() + " is the first element");
        }

        var precedingNote = outputs.get(elementIndex - 1).content().note();
        NoteBuilder.foldBreathMark(context, element, precedingNote);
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

    private Barline buildInvisibleBarline(RightLeftMiddle location) {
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

    /**
     * One SongScribe {@link songscribe.dom.Ending} expands to two MusicXML voltas: the anchor
     * carries {@code [1 start]}, the split carries {@code [1 stop]} and {@code [2 start]}, and
     * the end carries {@code [2 stop]}. Every ending has a split.
     */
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
        var anchorType = ending.getAnchorElement().getType();
        var host = anchorType.isDuration() ? leftBarlineBeforeContent(output) : output.rightBarline();
        attachBracket(
            host,
            new EndingBracket(EndingNumber.FIRST, StartStopDiscontinue.START, ending.getUserOffset()));
    }

    private void attachEndingEnd(ElementOutput output, Ending ending) {
        var endType = ending.getEndElement().getType();
        var type = ending.isSecondBracketClosed() ? StartStopDiscontinue.STOP : StartStopDiscontinue.DISCONTINUE;
        var bracket = new EndingBracket(EndingNumber.SECOND, type, ending.getUserOffset());

        if (endType == ElementType.REPEAT_LEFT) {
            attachBracket(output.leftBarline(), bracket);
        } else if (endType.isDuration()) {
            attachBracket(rightBarlineAfterContent(output), bracket);
        } else {
            attachBracket(output.rightBarline(), bracket);
        }
    }

    private void attachEndingSplit(ElementOutput output, Ending ending) {
        var offset = ending.getUserOffset();
        attachBracket(
            output.rightBarline(),
            new EndingBracket(EndingNumber.FIRST, StartStopDiscontinue.STOP, offset));

        var left = buildInvisibleBarline(RightLeftMiddle.LEFT);
        output.measureAfter().getNoteOrBackupOrForward().add(0, left);
        output.leftBarline = left;

        attachBracket(left, new EndingBracket(EndingNumber.SECOND, StartStopDiscontinue.START, offset));
    }

    private Barline leftBarlineBeforeContent(ElementOutput output) {
        var existing = output.leftBarline;

        if (existing != null) {
            return existing;
        }

        var content = output.content();
        var items = content.items();
        var barline = buildInvisibleBarline(RightLeftMiddle.LEFT);
        items.add(positionOf(items, content.head()), barline);
        output.leftBarline = barline;
        return barline;
    }

    /**
     * A measure ends in one right barline, so an invisible one that already follows the note
     * carries the volta.
     */
    private Barline rightBarlineAfterContent(ElementOutput output) {
        var existing = output.rightBarline;

        if (existing != null) {
            return existing;
        }

        var content = output.content();
        var items = content.items();
        var position = positionOf(items, content.note());
        var next = items.get(position + 1);
        Barline barline;

        if (next instanceof Barline following && isInvisibleRightBarline(following)) {
            barline = following;
        } else {
            barline = buildInvisibleBarline(RightLeftMiddle.RIGHT);
            items.add(position + 1, barline);
        }

        output.rightBarline = barline;
        return barline;
    }

    private static boolean isInvisibleRightBarline(Barline barline) {
        return barline.getLocation() == RightLeftMiddle.RIGHT && barline.getBarStyle().getValue() == BarStyle.NONE;
    }

    /**
     * MusicXML allows at most one {@code <ending>} per {@code <barline>}, and the span rules give
     * each bracket a barline of its own.
     */
    private void attachBracket(Barline host, EndingBracket bracket) {
        if (host.getEnding() != null) {
            throw RuntimeError.exit("A barline would hold two <ending> elements");
        }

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
