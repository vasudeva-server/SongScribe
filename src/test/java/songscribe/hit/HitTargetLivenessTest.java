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

import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * A target that names a decoration by its place, an attachment kind or an articulation type on one
 * note, stays the same target and stays live when a put replaces the decoration or the note's
 * state is restored from a snapshot, and is not live once the decoration is removed.
 */
class HitTargetLivenessTest extends UnitTest {

    /**
     * A note on a line that holds a decoration, and the target that names the decoration's place.
     */
    private abstract static class Subject {

        final Line line = lineOf(crotchet());
        final NoteElement note = (NoteElement) line.getElement(0);

        abstract HitTarget.Selectable target();

        /** Puts a new decoration in the place the target names. */
        abstract void put();

        abstract void remove();

        void restoreStateFromACopyOfTheNote() {
            var snapshot = crotchet();
            snapshot.copyStateFrom(note);
            note.copyStateFrom(snapshot);
        }
    }

    private static final class AttachmentSubject extends Subject {

        AttachmentSubject() {
            put();
        }

        @Override
        HitTarget.Selectable target() {
            return new HitTarget.Attachment(note, AttachmentKind.FERMATA);
        }

        @Override
        void put() {
            note.putAttachment(new FermataAttachment());
        }

        @Override
        void remove() {
            note.removeAttachment(AttachmentKind.FERMATA);
        }
    }

    private static final class ArticulationSubject extends Subject {

        private static final ArticulationType TYPE = ArticulationType.ACCENT;

        ArticulationSubject() {
            put();
        }

        @Override
        HitTarget.Selectable target() {
            return new HitTarget.Articulation(note, TYPE);
        }

        @Override
        void put() {
            note.putArticulation(new Articulation(TYPE));
        }

        @Override
        void remove() {
            note.removeArticulation(TYPE);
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
            new LivenessCase("an attachment target", AttachmentSubject::new),
            new LivenessCase("an articulation target", ArticulationSubject::new)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("livenessCases")
    void testATargetBuiltBeforeAPutOfItsPlaceEqualsOneBuiltAfterAndIsLive(LivenessCase testCase) {
        var subject = testCase.subject().get();
        var before = subject.target();

        subject.put();

        assertThat(before).isEqualTo(subject.target());
        assertThat(before.isLiveOn(subject.line)).isTrue();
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

        subject.remove();

        assertThat(target.isLiveOn(subject.line)).isFalse();
    }
}
