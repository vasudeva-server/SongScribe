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
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentCase;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.ElementFixtures;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Slide;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * A target that names a decoration by its place on one note (an attachment kind, an articulation
 * type, the slide, or the lyric of a script) stays live when a put replaces the decoration or the
 * note's state is restored from a snapshot, and is not live once the decoration is removed. Every
 * attachment kind, articulation type, slide and script is a row.
 */
class HitTargetLivenessTest extends UnitTest {

    /**
     * A note on a line that holds a decoration, and the target that names the decoration's place.
     */
    private abstract static class Subject {

        final Line line = songOfLines(List.of(crotchet())).getLine(0);
        final NoteElement note = (NoteElement) line.getElement(0);

        abstract HitTarget.Selectable target();

        /** Puts a new decoration in the place the target names. */
        abstract void put();

        abstract void remove();

        /** Edits the note and undoes the edit, which restores its state onto the same note. */
        void restoreStateFromACopyOfTheNote() {
            var recorder = new BatchRecorder();

            try {
                line.getSong().withModification(() -> line.write(note,
                    new ElementWrite.SetStaffPosition(new StaffPosition(note.getStaffPosition().value() + 1))));
                recorder.edits().getFirst().undo();
            } finally {
                recorder.dispose();
            }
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
        void put() {
            ElementFixtures.putAttachment(note, attachmentCase.builder().get());
        }

        @Override
        void remove() {
            ElementFixtures.removeAttachment(note, kind);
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
        void put() {
            ElementFixtures.putArticulation(note, new Articulation(type));
        }

        @Override
        void remove() {
            ElementFixtures.removeArticulation(note, type);
        }
    }

    private static final class SlideSubject extends Subject {

        private final Slide slide;

        SlideSubject(Slide slide) {
            this.slide = slide;
            put();
        }

        @Override
        HitTarget.Selectable target() {
            return new HitTarget.Slide(note);
        }

        @Override
        void put() {
            ElementFixtures.setSlide(note, slide);
        }

        @Override
        void remove() {
            line.removeSlide(0);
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
        void put() {
            ElementFixtures.putLyric(note, script, new Lyric.Syllable(text("la"), SyllableEnd.WORD_END));
        }

        @Override
        void remove() {
            ElementFixtures.removeLyric(note, script);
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
    void testATargetStaysLiveWhenItsNoteRestoresStateFromACopyOfItself(LivenessCase testCase) {
        var subject = testCase.subject().get();
        var target = subject.target();

        subject.restoreStateFromACopyOfTheNote();

        assertThat(target.isLiveOn(subject.line)).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("livenessCases")
    void testATargetIsNotLiveAfterItsPlaceIsRemoved(LivenessCase testCase) {
        var subject = testCase.subject().get();
        var target = subject.target();

        subject.line.getSong().withModification(subject::remove);

        assertThat(target.isLiveOn(subject.line)).isFalse();
    }
}
