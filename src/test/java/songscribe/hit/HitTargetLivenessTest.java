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
package songscribe.hit;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentCase;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.Beam;
import songscribe.dom.ElementWrite;
import songscribe.dom.Ending;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
import songscribe.dom.Script;
import songscribe.dom.Slide;
import songscribe.dom.Span;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.SyllableEnd;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.DOTTED_BEAT_TEMPO;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.TempoSongs.songOfElements;

/**
 * A target that names a decoration by its place on one note (an attachment kind, an articulation
 * type, the slide, or the lyric of a script) stays live when a put replaces the decoration or an
 * edit to the note is undone, and is not live once the decoration is removed. Every
 * attachment kind, articulation type, slide and script is a row.
 *
 * <p>A target that names a span is live only while the line holds the span, though removing the
 * span leaves its endpoint notes in place. A target that names a tie is live on the line of each
 * of the tie's two notes, and only while the anchor's tie ends on the same note.
 */
class HitTargetLivenessTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int THIRD_LINE = 2;
    private static final int FIRST_ELEMENT = 0;
    private static final int THIRD_ELEMENT = 2;
    private static final int ENDING_ANCHOR = 1;
    private static final int ENDING_END = 5;
    private static final int FIRST_QUAVER = 6;
    private static final int SECOND_QUAVER = 7;
    private static final ElementRange THREE_NOTES = new ElementRange(FIRST_ELEMENT, THIRD_ELEMENT);
    private static final ElementRange ENDING_RANGE = new ElementRange(ENDING_ANCHOR, ENDING_END);
    private static final ElementRange TWO_QUAVERS = new ElementRange(FIRST_QUAVER, SECOND_QUAVER);

    /**
     * A note on a line that holds a decoration, and the target that names the decoration's place.
     */
    private abstract static class Subject {

        // Each decoration must survive the edit's rules. The song's first element holds no
        // metronome mark, so the note is the second; a glissando leads to a note of another
        // pitch, below the note so that moving the note up never meets it; and the song's dotted
        // beat makes each metronome row a change of tempo rather than a redundant mark.
        final Line line = songOfElements(DOTTED_BEAT_TEMPO,
            List.of(List.of(crotchet(), crotchet(), note(crotchet().getStaffPosition().value() - 1)))).getLine(0);
        final NoteElement note = (NoteElement) line.getElement(1);

        abstract HitTarget.Selectable target();

        /** Puts a new decoration in the place the target names. */
        abstract ElementWrite<? super NoteElement> putting();

        abstract ElementWrite<? super NoteElement> removing();

        final void put() {
            write(putting());
        }

        final void remove() {
            write(removing());
        }

        private void write(ElementWrite<? super NoteElement> write) {
            line.getSong().withModification(() -> line.write(note, write));
        }

        /** Edits the note and undoes the edit, which restores its state onto the same note. */
        void undoAnEditToTheNote() {
            var song = line.getSong();

            BatchRecorder.whileRecording(song, recorder -> {
                song.withModification(() -> line.write(note,
                    new ElementWrite.SetStaffPosition(new StaffPosition(note.getStaffPosition().value() + 1))));
                recorder.edits().getFirst().undo();
            });
        }
    }

    private static final class AttachmentSubject extends Subject {

        private final AttachmentCase attachmentCase;
        private final AttachmentKind<?> kind;

        AttachmentSubject(AttachmentCase attachmentCase) {
            this.attachmentCase = attachmentCase;
            kind = attachmentCase.builder().get().kind();
            put();
        }

        @Override
        HitTarget.Selectable target() {
            return new HitTarget.Attachment(note, kind);
        }

        @Override
        ElementWrite<? super NoteElement> putting() {
            return new ElementWrite.PutAttachment(attachmentCase.builder().get());
        }

        @Override
        ElementWrite<? super NoteElement> removing() {
            return new ElementWrite.RemoveAttachment(kind);
        }
    }

    private static final class ArticulationSubject extends Subject {

        private final ArticulationType type;

        ArticulationSubject(ArticulationType type) {
            this.type = type;
            put();
        }

        @Override
        HitTarget.Selectable target() {
            return new HitTarget.Articulation(note, type);
        }

        @Override
        ElementWrite<? super NoteElement> putting() {
            return new ElementWrite.PutArticulation(new Articulation(type));
        }

        @Override
        ElementWrite<? super NoteElement> removing() {
            return new ElementWrite.RemoveArticulation(type);
        }
    }

    private static final class SlideSubject extends Subject {

        private final Slide slide;
        private int putCount = 0;

        SlideSubject(Slide slide) {
            this.slide = slide;
            put();
        }

        @Override
        HitTarget.Selectable target() {
            return (HitTarget.Slide) HitTarget.ofSlide(note);
        }

        @Override
        ElementWrite<? super NoteElement> putting() {
            var written = putCount == 0 ? slide : otherSlide();
            putCount++;
            return new ElementWrite.SetSlide(written);
        }

        private Slide otherSlide() {
            var slides = Slide.values();
            return slides[(slide.ordinal() + 1) % slides.length];
        }

        @Override
        ElementWrite<? super NoteElement> removing() {
            return new ElementWrite.RemoveSlide();
        }
    }

    private static final class LyricSubject extends Subject {

        private final Script script;

        LyricSubject(Script script) {
            this.script = script;
            put();
        }

        @Override
        HitTarget.Selectable target() {
            return new HitTarget.Lyric(note, script);
        }

        @Override
        ElementWrite<? super NoteElement> putting() {
            return new ElementWrite.PutLyric(script, new Lyric.Syllable(text("la"), SyllableEnd.WORD_END));
        }

        @Override
        ElementWrite<? super NoteElement> removing() {
            return new ElementWrite.RemoveLyric(script);
        }
    }

    private record LivenessCase(String description, Supplier<Subject> subject) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LivenessCase> livenessCases() {
        return Stream.of(
            AttachmentCase.cases().map(attachmentCase -> new LivenessCase(
                attachmentCase.toString(), () -> new AttachmentSubject(attachmentCase))),
            Stream.of(ArticulationType.values()).map(type -> new LivenessCase(
                type.toString(), () -> new ArticulationSubject(type))),
            Stream.of(Slide.values()).map(slide -> new LivenessCase(
                slide.toString(), () -> new SlideSubject(slide))),
            Stream.of(Script.values()).map(script -> new LivenessCase(
                script + " lyric", () -> new LyricSubject(script)))
        ).flatMap(Function.identity());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("livenessCases")
    void testATargetStaysLiveWhenAPutReplacesTheDecorationInItsPlace(LivenessCase testCase) {
        var subject = testCase.subject().get();
        var target = subject.target();

        subject.put();

        assertThat(target.isLiveOn(subject.line)).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("livenessCases")
    void testATargetStaysLiveWhenAnEditToItsNoteIsUndone(LivenessCase testCase) {
        var subject = testCase.subject().get();
        var target = subject.target();

        subject.undoAnEditToTheNote();

        assertThat(target.isLiveOn(subject.line)).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("livenessCases")
    void testATargetIsNotLiveOnceItsDecorationIsRemoved(LivenessCase testCase) {
        var subject = testCase.subject().get();
        var target = subject.target();

        subject.remove();

        assertThat(target.isLiveOn(subject.line)).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("livenessCases")
    void testATargetIsNotLiveOnALineThatDoesNotHoldItsNote(LivenessCase testCase) {
        var subject = testCase.subject().get();
        var otherSubject = testCase.subject().get();

        assertThat(subject.target().isLiveOn(otherSubject.line)).isFalse();
    }

    @Test
    void testASlideTargetEqualsEveryOtherSlideTargetOfTheSameNoteAndNoneOfAnotherNote() {
        var subject = new SlideSubject(Slide.values()[0]);
        var otherNote = subject.line.getElement(FIRST_ELEMENT);

        assertThat(subject.target()).isEqualTo(subject.target());
        assertThat(subject.target()).hasSameHashCodeAs(subject.target());
        assertThat(subject.target()).isNotEqualTo(HitTarget.ofSlide((NoteElement) otherNote));
    }

    private record Placed(Span<?> span, HitTarget.Selectable target) { }

    private static <S extends Span<?>> Placed placed(S span, Function<? super S, HitTarget.Selectable> targetOf) {
        return new Placed(span, targetOf.apply(span));
    }

    /**
     * @param kind  the kind of span the row places
     * @param place builds the span over the elements of {@link #lineOfEverySpan}, not yet added
     */
    private record SpanCase(String description, Class<? extends Span<?>> kind, Function<Line, Placed> place) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** A repeat bar precedes the notes that an ending spans, and two quavers end the line for a beam. */
    private static Line lineOfEverySpan() {
        return songOfElements(DOTTED_BEAT_TEMPO, List.of(List.of(
            crotchet(), crotchet(), crotchet(), repeatRight(), crotchet(), crotchet(), quaver(), quaver()
        ))).getLine(FIRST_LINE);
    }

    static Stream<SpanCase> spanCases() {
        return Stream.of(
            new SpanCase("hairpin", Hairpin.class, line -> placed(
                hairpinOver(line, Hairpin.Kind.CRESCENDO, THREE_NOTES), HitTarget.Hairpin::new)),
            new SpanCase("beam", Beam.class, line -> placed(beamOver(line, TWO_QUAVERS), HitTarget.Beam::new)),
            new SpanCase("trill", Trill.class, line -> placed(trillOver(line, THREE_NOTES), HitTarget.Trill::new)),
            new SpanCase("tuplet", Tuplet.class, line -> placed(
                tripletOver(line, THREE_NOTES, NoteValue.QUARTER), HitTarget.Tuplet::new)),
            new SpanCase("ending", Ending.class, line -> placed(
                endingOver(line, ENDING_RANGE), HitTarget.Ending::new))
        );
    }

    @Test
    void testTheSpanCasesCoverEveryKindOfSpan() {
        assertThat(spanCases().<Class<?>>map(SpanCase::kind))
            .containsExactlyInAnyOrder(Span.class.getPermittedSubclasses());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spanCases")
    void testASpanTargetIsLiveExactlyWhileItsLineHoldsTheSpan(SpanCase testCase) {
        var line = lineOfEverySpan();
        var placed = testCase.place().apply(line);

        line.getSong().withModification(placed.span()::addTo);
        assertThat(placed.target().isLiveOn(line)).as("while the line holds the span").isTrue();

        line.getSong().withModification(placed.span()::removeFrom);
        assertThat(placed.target().isLiveOn(line)).as("after the span is removed").isFalse();
    }

    @Test
    void testATieAcrossALineBreakIsLiveOnEachOfItsTwoLinesAndOnNoOther() {
        var song = songOfElements(DOTTED_BEAT_TEMPO,
            List.of(List.of(crotchet()), List.of(crotchet()), List.of(crotchet())));
        var anchor = (NoteElement) song.getLine(FIRST_LINE).getElement(0);
        song.withModification(() -> song.getLine(FIRST_LINE).addTie(anchor));
        var tie = anchor.tie();

        assertThat(tie).isNotNull();

        var target = new HitTarget.Tie(tie);

        assertThat(target.isLiveOn(song.getLine(FIRST_LINE))).as("the anchor's line").isTrue();
        assertThat(target.isLiveOn(song.getLine(SECOND_LINE))).as("the end's line").isTrue();
        assertThat(target.isLiveOn(song.getLine(THIRD_LINE))).as("a line that draws neither note").isFalse();
    }

    /**
     * An edit after which the target of the first note's tie is not live.
     *
     * @param description     the case, which doubles as the parameterized display name
     * @param edit            the edit of the line whose first two notes are tied
     * @param anchorStaysTied whether the first note still carries a tie after the edit
     */
    private record TieEditCase(String description, Consumer<Line> edit, boolean anchorStaysTied) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<TieEditCase> tieEditCases() {
        return Stream.of(
            new TieEditCase("a tie target is not live once its note is untied",
                line -> line.removeTie((NoteElement) line.getElement(0)), false),
            new TieEditCase("a tie target is not live once its note is tied to another note",
                line -> line.insertRun(1, List.of(crotchet())), true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tieEditCases")
    void testATieTargetIsNotLiveOnceItsTieIsReplacedOrRemoved(TieEditCase testCase) {
        var song = songOfElements(DOTTED_BEAT_TEMPO, List.of(List.of(crotchet(), crotchet())));
        var line = song.getLine(FIRST_LINE);
        var anchor = (NoteElement) line.getElement(0);
        song.withModification(() -> line.addTie(anchor));
        var tie = anchor.tie();

        assertThat(tie).isNotNull();

        var target = new HitTarget.Tie(tie);
        song.withModification(() -> testCase.edit().accept(line));

        assertThat(anchor.tie() != null).as("whether the anchor is still tied").isEqualTo(testCase.anchorStaysTied());
        assertThat(target.isLiveOn(line)).isFalse();
    }
}
