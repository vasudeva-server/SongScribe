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
 * <p><b>Where a {@code <key>} goes.</b> It lives in the {@code <attributes>} of the measure the
 * key takes effect in: a {@link Line} whose {@link Line#getRunningKey()} differs from the running
 * key emits one into that line's first measure, and a {@link KeyChangeElement} emits one into
 * the measure the barline before it opened. The cautionary key signature drawn at the end of a
 * system is <em>rendering only</em> and is never written — the reader re-derives it from the next
 * line's key.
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

    private final boolean startsScore;

    private final List<Measure> measures = new ArrayList<>();

    private final List<ElementOutput> outputs;

    private final List<StaffElement> emitted = new ArrayList<>();

    private Measure measure;

    // True once a real right barline has closed the line's final measure. Only the line's
    // last element can leave it true — every earlier barline opens the next measure — so
    // this decides one thing: whether the line break needs an invisible right barline of
    // its own, or would only add a spurious empty measure.
    private boolean endsWithBarline = false;

    private MeasureBuilder(BuildContext context, ScoreState state, Line line) {
        this.context = context;
        this.state = state;
        this.line = line;
        startsScore = state.isAtFirstMeasure();
        outputs = new ArrayList<>(line.elementCount());

        for (var i = 0; i < line.elementCount(); i++) {
            outputs.add(new ElementOutput());
        }

        measure = openMeasure();
    }

    /**
     * Measure numbers are continuous across lines. A MusicXML key persists until restated, so
     * lines that keep the running key emit nothing.
     */
    private static final class ScoreState {

        private int nextMeasureNumber = FIRST_MEASURE_NUMBER;
        private Key runningKey;
        private final SyllabicSequence syllabics = new SyllabicSequence();

        /**
         * @param runningKey the value measure 1's {@code <attributes>} carries
         */
        private ScoreState(Key runningKey) {
            this.runningKey = runningKey;
        }

        private boolean isAtFirstMeasure() {
            return nextMeasureNumber == FIRST_MEASURE_NUMBER;
        }

        private int takeNextMeasureNumber() {
            return nextMeasureNumber++;
        }
    }

    /**
     * The nodes of an element that wrote a {@code <note>}: the measure that holds them, the
     * earliest of them (the first direction, or the note when the element carries none), the
     * note, and its annotation direction if it has one. A note-anchored volta start is inserted
     * ahead of {@code head}.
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
     * The nodes one {@link StaffElement} contributed. One per element of the line, in element
     * order. Which parts exist follows the kind of the element: a note, a grace note or a rest has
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
     * What one line contributed to the score. The emitted list holds only the elements that
     * produced a {@code <note>}: the next note is not the next element, since a breath mark or
     * a barline produces none.
     */
    record LineOutput(
        Line line,
        List<Measure> measures,
        List<ElementOutput> elements,
        List<StaffElement> emitted
    ) {}

    /**
     * One entry for each line of the song, in order. Every line-starting measure carries
     * {@code <print new-system="yes">}, so {@code new-system="yes"} always starts a new line on
     * read.
     */
    static List<LineOutput> buildLines(BuildContext context) {
        var song = context.song();
        var state = new ScoreState(song.getStartingKey());
        var lineOutputs = new ArrayList<LineOutput>(song.getLines().size());

        for (var line : song.getLines()) {
            lineOutputs.add(new MeasureBuilder(context, state, line).build());
        }

        return lineOutputs;
    }

    private LineOutput build() {
        var items = measure.getNoteOrBackupOrForward();

        if (startsScore) {
            // The song tempo is not bound to a note; the reader recovers it as the first tempo
            // <direction> in the first <measure>.
            items.add(DirectionBuilder.buildTempoDirection(context, context.song().getTempo(), UserOffset.NONE));
        }

        items.add(buildNewSystemPrint(context));

        if (startsScore) {
            items.add(buildAttributes(context));
        } else {
            var lineKey = line.getRunningKey();

            if (!lineKey.equals(state.runningKey)) {
                items.add(buildKeyOnlyAttributes(
                    context, buildKeyChange(context, new KeyTransition(state.runningKey, lineKey))));
                state.runningKey = lineKey;
            }
        }

        var lastIndex = line.elementCount() - 1;

        for (var i = 0; i <= lastIndex; i++) {
            appendElement(i, i == lastIndex);
        }

        if (!endsWithBarline) {
            // The line break ends the measure. An invisible right barline marks it so the
            // reader can reconstruct the line boundary without inserting a barline element.
            measure.getNoteOrBackupOrForward().add(buildInvisibleBarline(context, RightLeftMiddle.RIGHT));
        }

        attachEndings(context, line, outputs);
        return new LineOutput(line, measures, outputs, emitted);
    }

    private void appendElement(int elementIndex, boolean isLastElement) {
        var element = line.getElement(elementIndex);
        var output = outputs.get(elementIndex);

        switch (element.getType().kind()) {
        case NOTE, GRACE_NOTE, REST -> appendNote(element, output, elementIndex);
        case BARLINE, REPEAT -> appendBar(element, output, isLastElement);
        case BREATH_MARK -> NoteBuilder.foldBreathMark(context, line, elementIndex);
        case KEY_CHANGE -> appendKeyChange(element, elementIndex);
        }
    }

    // REPEAT_LEFT opens a new measure: the forward-repeat barline is a left barline, not a
    // right one. An invisible right barline closes the current measure so the reader can still
    // see the boundary. An ending anchored (or ended) on the REPEAT_LEFT rides on the
    // forward-left barline.
    private void appendRepeatLeft(StaffElement element, ElementOutput output) {
        appendAnnotation(context, measure, element);
        measure.getNoteOrBackupOrForward().add(buildInvisibleBarline(context, RightLeftMiddle.RIGHT));
        measure = openMeasure();
        output.leftBarline = openForwardRepeat(context, measure);
    }

    // REPEAT_LEFT_RIGHT straddles a measure boundary: a backward-repeat right barline closes
    // the current measure and a forward-repeat left barline opens the next one. The reader
    // reconstructs the REPEAT_LEFT_RIGHT from the pair.
    private void appendRepeatLeftRight(StaffElement element, ElementOutput output) {
        appendAnnotation(context, measure, element);
        output.rightBarline = buildBarlineFor(context, ElementType.REPEAT_RIGHT);
        measure.getNoteOrBackupOrForward().add(output.rightBarline);
        measure = openMeasure();
        output.leftBarline = openForwardRepeat(context, measure);
    }

    private void appendBar(StaffElement element, ElementOutput output, boolean isLastElement) {
        var type = element.getType();

        if (type == ElementType.REPEAT_LEFT) {
            appendRepeatLeft(element, output);
        } else if (type == ElementType.REPEAT_LEFT_RIGHT) {
            appendRepeatLeftRight(element, output);
        } else {
            appendClosingBar(element, output, isLastElement);
        }
    }

    // Every other barline/repeat type closes the current measure with a right barline.
    private void appendClosingBar(StaffElement element, ElementOutput output, boolean isLastElement) {
        appendAnnotation(context, measure, element);
        output.rightBarline = buildBarlineFor(context, element.getType());
        measure.getNoteOrBackupOrForward().add(output.rightBarline);

        if (isLastElement) {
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
    //
    // The cast is unguarded on purpose: every KEY_CHANGE element is a KeyChangeElement, and one
    // that is not must fail here rather than fall into the note branch, which appends nothing
    // for an element with no <note> form and would drop the key change without a word.
    private void appendKeyChange(StaffElement element, int elementIndex) {
        var newKey = ((KeyChangeElement) element).getKey();
        var pmKey = buildKeyChange(context, new KeyTransition(line.keyBefore(elementIndex), newKey));
        pmKey.setRelativeX(MusicXmlUnits.horizontalShiftTenths(element.getUserXOffset()));
        measure.getNoteOrBackupOrForward().add(buildKeyOnlyAttributes(context, pmKey));
        state.runningKey = newKey;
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
        emitted.add(element);
    }

    private static Measure buildMeasure(BuildContext context, int measureNumber) {
        var measure = context.factory().createScorePartwisePartMeasure();
        measure.setNumber(Integer.toString(measureNumber));
        return measure;
    }

    /**
     * Measure 1's {@code <key>} never carries a {@code <cancel>}: nothing precedes it, so there
     * is no signature for it to cancel.
     */
    private static Attributes buildAttributes(BuildContext context) {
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
        var opened = buildMeasure(context, state.takeNextMeasureNumber());
        measures.add(opened);
        return opened;
    }

    private static Attributes buildKeyOnlyAttributes(
        BuildContext context, org.audiveris.proxymusic.Key pmKey) {
        var attributes = context.factory().createAttributes();
        attributes.getKey().add(pmKey);
        return attributes;
    }

    /**
     * The {@code <cancel>} is owed exactly when {@link Key#cancels} says so, so the policy has one
     * copy.
     */
    private static org.audiveris.proxymusic.Key buildKeyChange(BuildContext context, KeyTransition transition) {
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

    private static Print buildNewSystemPrint(BuildContext context) {
        var print = context.factory().createPrint();
        print.setNewSystem(YesNo.YES);
        return print;
    }

    /**
     * A barline element's annotation must be emitted <em>before</em> the barline: a
     * forward-repeat left barline is required to be its measure's first child, so nothing may
     * be emitted between a right barline and the forward-left barline that follows it.
     */
    private static void appendAnnotation(BuildContext context, Measure measure, StaffElement element) {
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
    private static Barline openForwardRepeat(BuildContext context, Measure measure) {
        var barline = buildBarlineFor(context, ElementType.REPEAT_LEFT);
        measure.getNoteOrBackupOrForward().add(0, barline);
        return barline;
    }

    private static Barline buildBarlineFor(BuildContext context, ElementType type) {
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

    /**
     * One SongScribe {@link songscribe.dom.Ending} expands to two MusicXML voltas: the anchor
     * carries {@code [1 start]}, the split carries {@code [1 stop]} and {@code [2 start]}, and
     * the end carries {@code [2 stop]}. Every ending has a split.
     */
    private static void attachEndings(BuildContext context, Line line, List<ElementOutput> outputs) {
        for (var ending : line.spanRegistry().findEndings()) {
            var anchorIndex = ending.requireAnchorElementIndex();
            var endIndex = ending.requireEndElementIndex();

            attachEndingAnchor(context, outputs.get(anchorIndex), ending);
            attachEndingEnd(context, outputs.get(endIndex), ending);
            attachEndingSplit(context, outputs.get(ending.getSplitIndex()), ending);
        }
    }

    /**
     * A key and the key it replaces.
     */
    private record KeyTransition(Key previous, Key next) {}

    private record EndingBracket(EndingNumber number, StartStopDiscontinue type, UserOffset offset) {}

    private static void attachEndingAnchor(BuildContext context, ElementOutput output, Ending ending) {
        var anchorType = ending.getAnchorElement().getType();
        var host = anchorType.isDuration() ? leftBarlineBeforeContent(context, output) : output.rightBarline();
        attachBracket(
            context, host,
            new EndingBracket(EndingNumber.FIRST, StartStopDiscontinue.START, ending.getUserOffset()));
    }

    private static void attachEndingEnd(BuildContext context, ElementOutput output, Ending ending) {
        var endType = ending.getEndElement().getType();
        var type = ending.isSecondBracketClosed() ? StartStopDiscontinue.STOP : StartStopDiscontinue.DISCONTINUE;
        var bracket = new EndingBracket(EndingNumber.SECOND, type, ending.getUserOffset());

        if (endType == ElementType.REPEAT_LEFT) {
            attachBracket(context, output.leftBarline(), bracket);
        } else if (endType.isDuration()) {
            attachBracket(context, rightBarlineAfterContent(context, output), bracket);
        } else {
            attachBracket(context, output.rightBarline(), bracket);
        }
    }

    private static void attachEndingSplit(BuildContext context, ElementOutput output, Ending ending) {
        var offset = ending.getUserOffset();
        attachBracket(
            context, output.rightBarline(),
            new EndingBracket(EndingNumber.FIRST, StartStopDiscontinue.STOP, offset));

        var left = buildInvisibleBarline(context, RightLeftMiddle.LEFT);
        output.measureAfter().getNoteOrBackupOrForward().add(0, left);
        output.leftBarline = left;

        attachBracket(
            context, left, new EndingBracket(EndingNumber.SECOND, StartStopDiscontinue.START, offset));
    }

    private static Barline leftBarlineBeforeContent(BuildContext context, ElementOutput output) {
        var existing = output.leftBarline;

        if (existing != null) {
            return existing;
        }

        var content = output.content();
        var items = content.items();
        var barline = buildInvisibleBarline(context, RightLeftMiddle.LEFT);
        items.add(positionOf(items, content.head()), barline);
        output.leftBarline = barline;
        return barline;
    }

    /**
     * When the note is already followed by an invisible right barline, the volta rides on that
     * one rather than adding a second.
     */
    private static Barline rightBarlineAfterContent(BuildContext context, ElementOutput output) {
        var existing = output.rightBarline;

        if (existing != null) {
            return existing;
        }

        var content = output.content();
        var items = content.items();
        var position = positionOf(items, content.note());
        var next = position + 1 < items.size() ? items.get(position + 1) : null;
        Barline barline;

        if (next instanceof Barline following && isInvisibleRightBarline(following)) {
            barline = following;
        } else {
            barline = buildInvisibleBarline(context, RightLeftMiddle.RIGHT);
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
    private static void attachBracket(BuildContext context, Barline host, EndingBracket bracket) {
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
     * Compared by identity, not by {@code equals}. Every node asked for was added to {@code items}
     * by this builder, so one that is absent is a defect.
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
