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
package songscribe.dom;

import java.util.Collection;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.elementOf;
import static songscribe.dom.StaffElementFactory.keyChange;

/**
 * That an element's copy owns its children rather than sharing the original's, and that the key a
 * {@link KeyChangeElement} establishes survives every copy route.
 *
 * <p>An element carries attachments and a note carries articulations, and both are mutable
 * objects the notator moves by hand. Four routes build an element from another one:
 * {@link StaffElement#clone()}, {@link StaffElement#copyStateFrom} — which undo replay uses to
 * restore state onto the live instance — {@link StaffElement#convertedFrom} and
 * {@link NoteElement#copyArticulationsFrom}. Each of them copies every child rather than adding
 * the source's own.
 *
 * <p>Sharing instead would pass every test that asks a child what it carries, because a shared
 * child carries exactly what it was asked to. It shows up only later, when something moves one:
 * an undo would drag the restored element's attachment away from where the notator put it, on an
 * element the edit was never supposed to reach. So the promise is not what the copy holds but
 * whose it is, and moving a child of the copy is what asks that question.
 *
 * <p>{@link AttachmentCopyTest} pins the other half — that an attachment's own {@code copy}
 * carries the state {@code Attachment} holds. Together they say a copied attachment arrives
 * intact and arrives separate.
 *
 * <p>A key change's key travels both {@link KeyChangeElement#clone()}, which builds a new element,
 * and {@link StaffElement#copyStateFrom}, which restores one in place. The second is the route undo
 * replay of an {@code ElementModification} takes, so a key that does not travel it is a key edit
 * that cannot be undone.
 */
class ElementCopyTest extends UnitTest {

    /** The key the copied element establishes. */
    private static final Key SOURCE_KEY = Key.TWO_SHARPS;

    /**
     * The key the copy target establishes before the copy. Differs from {@link #SOURCE_KEY} so
     * that an unchanged target fails the assertion rather than passing by coincidence.
     */
    private static final Key TARGET_KEY = Key.THREE_FLATS;

    /** One way of copying a key change, named for the assertion failure message. */
    private record CopyRoute(String description, UnaryOperator<KeyChangeElement> copy) {}

    private static final UserOffset PLACED_OFFSET = new UserOffset(new Ss(1.5), new Ss(2.5));
    private static final UserOffset MOVED_OFFSET = new UserOffset(new Ss(-3.25), new Ss(-0.5));

    /**
     * One copy route and one kind of child to follow through it.
     *
     * @param description what the route is, which doubles as the case name
     * @param copy builds a copy of the note the route's way
     * @param children the children of an element to compare across the copy
     */
    private record CopyCase(
        String description,
        Function<NoteElement, StaffElement> copy,
        Function<StaffElement, Collection<? extends OffsetMark>> children
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static final Function<StaffElement, Collection<? extends OffsetMark>> ATTACHMENTS =
        StaffElement::getAttachments;

    private static final Function<StaffElement, Collection<? extends OffsetMark>> ARTICULATIONS =
        element -> ((NoteElement) element).getArticulations();

    static Stream<CopyCase> copyCases() {
        return Stream.of(
            new CopyCase("clone, attachment", NoteElement::clone, ATTACHMENTS),
            new CopyCase("clone, articulation", NoteElement::clone, ARTICULATIONS),
            new CopyCase("copyStateFrom, attachment", ElementCopyTest::restored, ATTACHMENTS),
            new CopyCase(
                "copyStateFrom, articulation", ElementCopyTest::restored, ARTICULATIONS),
            new CopyCase("convertedFrom, attachment", ElementCopyTest::converted, ATTACHMENTS),
            new CopyCase(
                "convertedFrom, articulation", ElementCopyTest::converted, ARTICULATIONS),
            new CopyCase(
                "copyArticulationsFrom", ElementCopyTest::articulationsOnly, ARTICULATIONS)
        );
    }

    /**
     * @param source the note to restore from
     * @return a bare note of the same type, filled in the way undo replay fills a live element
     */
    private static NoteElement restored(NoteElement source) {
        var target = (NoteElement) elementOf(source.getType());
        target.copyStateFrom(source);

        return target;
    }

    /**
     * @param source the note being converted
     * @return the same note as a quaver, the way an element-type change builds one
     */
    private static StaffElement converted(NoteElement source) {
        return StaffElement.convertedFrom(ElementType.QUAVER, source);
    }

    /**
     * @param source the note whose articulations to take
     * @return a bare note of the same type carrying only the source's articulations
     */
    private static NoteElement articulationsOnly(NoteElement source) {
        var target = (NoteElement) elementOf(source.getType());
        target.copyArticulationsFrom(source);

        return target;
    }

    /**
     * @return a note in a line, carrying one attachment and one articulation, each moved off the
     *         position it would have been given by default
     */
    private static NoteElement placedNote() {
        var note = (NoteElement) lineOf(crotchet()).getElement(0);

        var attachment = new AnnotationAttachment(Annotation.of("dolce"));
        note.putAttachment(attachment);
        attachment.setUserOffset(PLACED_OFFSET);

        var articulation = new Articulation(ArticulationType.STACCATO);
        note.putArticulation(articulation);
        articulation.setUserOffset(PLACED_OFFSET);

        return note;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("copyCases")
    void testMovingAChildOfTheCopyLeavesTheOriginalsChildWhereItWas(CopyCase testCase) {
        var source = placedNote();
        var sourceChild = testCase.children().apply(source).iterator().next();
        var copiedChild = testCase.children().apply(testCase.copy().apply(source)).iterator().next();

        copiedChild.setUserOffset(MOVED_OFFSET);

        assertThat(copiedChild).isNotSameAs(sourceChild);
        assertThat(sourceChild.getUserOffset()).isEqualTo(PLACED_OFFSET);
    }

    static Stream<CopyRoute> copyRoutes() {
        return Stream.of(
            new CopyRoute("clone", KeyChangeElement::clone),
            new CopyRoute("copyStateFrom onto a live element", source -> {
                var target = keyChange(TARGET_KEY);
                target.copyStateFrom(source);
                return target;
            }));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("copyRoutes")
    void testCopyCarriesTheKey(CopyRoute route) {
        var copy = route.copy().apply(keyChange(SOURCE_KEY));

        assertThat(copy.getKey()).isEqualTo(SOURCE_KEY);
    }
}
