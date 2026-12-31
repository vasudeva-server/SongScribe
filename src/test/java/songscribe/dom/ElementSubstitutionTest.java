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
package songscribe.dom;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.BatchReplay.ReportRecorder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.ProjectedWalks.assertWalkAgreesWithLanding;
import static songscribe.dom.SongFactory.EMPTY_LINE;
import static songscribe.dom.SongFactory.compactElement;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.compactTokens;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * What {@link ElementSubstitution} promises: the new element takes the place of the clicked one and
 * of what goes with it, a repeat that then stands directly beside its opposite joins it, the
 * projected line is the line that the edit leaves, and one undo restores the song. The joined
 * repeat keeps the annotation of the repeat that already stood there, and only an annotation that
 * is lost is reported. A glissando into the clicked note stays only when the new element is a
 * pitched note, and its removal is reported. A grace note that starts a line of the lyric text and
 * goes with its host takes its barline along, and a word that runs over a paired grace note and its
 * host closes up over the new element.
 */
class ElementSubstitutionTest extends UnitTest {

    private static final String GLISSANDO_MARK = "/";

    /**
     * One substitution. The lines are in the compact notation of
     * {@link SongFactory#addCompactElements}, where a grace note is paired with the note after it.
     *
     * @param index       the index of the element that is replaced
     * @param resultIndex the index of the element that stands in its place afterward
     */
    private record SubstitutionCase(
        String description, String before, int index, ElementType newType, String after, int resultIndex
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("substitutionCases")
    void testTheNewElementTakesThePlaceAndJoinsItsOppositeAndOneUndoRestoresTheSong(SubstitutionCase testCase) {
        var line = editableLine(testCase.before());
        var typesAfter = typesOf(testCase.after());
        var substitution = substitutionAt(line, testCase.index(), testCase.newType());
        var projectedLine = substitution.projectedEdit().projectedLine();

        assertThat(SongReading.typesOf(projectedLine)).as("the projected line").isEqualTo(typesAfter);

        makeThenUndo(line, substitution, resultIndex -> {
            assertThat(SongReading.typesOf(line)).as("the line after the edit").isEqualTo(typesAfter);
            assertThat(resultIndex).as("the index of the element in the place").isEqualTo(testCase.resultIndex());
        });
    }

    /**
     * Makes the substitution as one edit and undoes it, and asserts that the edit is one batch and
     * that one undo restores the song.
     *
     * @param afterEdit asserts what the edit leaves; receives the index that
     *                  {@link ElementSubstitution#make} returned
     */
    private static void makeThenUndo(Line line, ElementSubstitution substitution, IntConsumer afterEdit) {
        var song = line.getSong();
        var before = SongReading.from(song);
        var resultIndex = new AtomicInteger();
        BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> resultIndex.set(substitution.make()));

            afterEdit.accept(resultIndex.get());
            assertThat(recorder.mutationLists()).as("the edit is one batch").hasSize(1);

            recorder.edits().getFirst().undo();

            assertThat(SongReading.from(song)).as("one undo restores the song").isEqualTo(before);
        });
    }

    static Stream<SubstitutionCase> substitutionCases() {
        return Stream.concat(clicksOnARepeatSign(), Stream.of(
            new SubstitutionCase("an opening repeat on the note after a closing repeat",
                "N :| N N", 2, ElementType.REPEAT_LEFT, "N :|: N", 1),
            new SubstitutionCase("a closing repeat on the note before an opening repeat",
                "N N |: N", 1, ElementType.REPEAT_RIGHT, "N :|: N", 1),
            new SubstitutionCase("an opening repeat on a note with a breath mark",
                "N :| N B N", 2, ElementType.REPEAT_LEFT, "N :|: N", 1),
            new SubstitutionCase("a closing repeat on a note with a breath mark",
                "N N B |: N", 1, ElementType.REPEAT_RIGHT, "N :|: N", 1),
            new SubstitutionCase("an opening repeat on the host of a paired grace note",
                "N :| g1 N N", 3, ElementType.REPEAT_LEFT, "N :|: N", 1),
            new SubstitutionCase("a closing repeat on the host of a paired grace note",
                "N g1 N |: N", 2, ElementType.REPEAT_RIGHT, "N :|: N", 1),
            new SubstitutionCase("the key change behind the neighbor stays",
                "N N |: K:ONE_SHARP N", 1, ElementType.REPEAT_RIGHT, "N :|: K:ONE_SHARP N", 1),
            new SubstitutionCase("an opening repeat on the second of two closing repeats joins the first",
                "N :| :| N", 2, ElementType.REPEAT_LEFT, "N :|: N", 1),
            new SubstitutionCase("an opening repeat between a closing and an opening one joins the closing one",
                "N :| N |: N", 2, ElementType.REPEAT_LEFT, "N :|: |: N", 1),
            new SubstitutionCase("a closing repeat between a closing and an opening one joins the opening one",
                "N :| N |: N", 2, ElementType.REPEAT_RIGHT, "N :| :|: N", 2),
            new SubstitutionCase("a repeat between notes joins nothing",
                "N N N", 1, ElementType.REPEAT_LEFT, "N |: N", 1),
            new SubstitutionCase("a left-right repeat joins nothing",
                "N :|: N N", 2, ElementType.REPEAT_LEFT, "N :|: |: N", 2),
            new SubstitutionCase("a repeat that joins nothing takes the grace note and the breath mark along",
                "N g1 N B N", 2, ElementType.REPEAT_LEFT, "N |: N", 1),
            new SubstitutionCase("a rest takes the grace note along and leaves the breath mark",
                "N g1 N B N", 2, ElementType.CROTCHET_REST, "N R B N", 1),
            new SubstitutionCase("a note leaves the grace note and the breath mark",
                "N g1 N B N", 2, ElementType.QUAVER, "N g1 Q B N", 2)
        ));
    }

    /** The clicked sign is replaced, and never joined with the sign that replaces it. */
    private static Stream<SubstitutionCase> clicksOnARepeatSign() {
        var signs = List.of("|:", ":|", ":|:");

        return signs.stream().flatMap(clicked -> signs.stream().map(sign -> new SubstitutionCase(
            sign + " on " + clicked + " replaces it",
            "N " + clicked + " N", 1, compactElement(sign).getType(), "N " + sign + " N", 1)));
    }

    /**
     * One substitution on a line whose first note has a glissando.
     *
     * @param before the line, with {@link #GLISSANDO_MARK} behind the first note; no two notes sound
     *               the same pitch, because a glissando between such notes is removed for that reason
     * @param stays    whether the first element has a glissando after the edit
     * @param reported the reason of each entry of the edit's report
     */
    private record GlissandoCase(
        String description, String before, int index, ElementType newType, boolean stays,
        List<ChangeReason> reported
    ) {

        /** The edit puts something other than a pitched note after the first note. */
        static GlissandoCase losingItsSecondNote(String description, String before, ElementType newType) {
            return new GlissandoCase(
                description, before, 1, newType, false, List.of(ChangeReason.General.GLISSANDO_NO_SECOND_NOTE));
        }

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<GlissandoCase> glissandoCases() {
        return Stream.of(
            GlissandoCase.losingItsSecondNote("a rest on the second note", "1/ 3 5", ElementType.CROTCHET_REST),
            GlissandoCase.losingItsSecondNote(
                "a single barline on the second note", "1/ 3 5", ElementType.SINGLE_BARLINE),
            GlissandoCase.losingItsSecondNote(
                "a repeat on the second note that joins nothing", "1/ 3 5", ElementType.REPEAT_LEFT),
            GlissandoCase.losingItsSecondNote(
                "a repeat on the second note that joins its neighbor", "1/ 3 |: 5", ElementType.REPEAT_RIGHT),
            new GlissandoCase("a quaver on the second note", "1/ 3 5", 1, ElementType.QUAVER, true, List.of()),
            new GlissandoCase("a quaver on the first note", "1/ 3 5", 0, ElementType.QUAVER, true, List.of()),
            new GlissandoCase(
                "a rest on the first note", "1/ 3 5", 0, ElementType.CROTCHET_REST, false, List.of()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("glissandoCases")
    void testAGlissandoStaysOnlyBetweenTwoPitchedNotesAndTheLossOfItsSecondNoteIsReported(GlissandoCase testCase) {
        var line = editableLine(testCase.before());
        var substitution = substitutionAt(line, testCase.index(), testCase.newType());

        ReportRecorder.whileRecording(line.getSong(), recorder -> {
            makeThenUndo(line, substitution, resultIndex ->
                assertThat(line.hasGlissandoInto(1)).isEqualTo(testCase.stays()));

            assertThat(recorder.entries()).extracting(ReportedChange::reason).isEqualTo(testCase.reported());
        });
    }

    /** The accidental of the grace note is in force on the next line until the edit takes it. */
    @Test
    void testARestOnTheHostOfALineStartingGraceNoteTakesTheGraceNoteAndItsBarline() {
        var after = "*N=a N=b R";
        var song = LineStartNotation.song("*N=a N=b | *g1s/=c_ N=|", "1=d");
        var line = song.getLine(0);
        var barlineIndex = 2;
        var substitution = substitutionAt(line, line.elementCount() - 1, ElementType.CROTCHET_REST);
        var edit = substitution.projectedEdit();
        var walk = edit.walk();

        assertThat(edit.landingIndex()).isEqualTo(barlineIndex);
        assertThat(LineStartNotation.notation(edit.projectedLine())).isEqualTo(after);
        assertThat(walk).extracting(AccidentalChain.Restamp::note)
            .containsExactly((NoteElement) song.getLine(1).getElement(0));

        assertWalkAgreesWithLanding(song, edit.inserted(), walk, substitution::make);

        assertThat(LineStartNotation.notation(line)).isEqualTo(after);
    }

    @Test
    void testAWordOverAPairedGraceNoteAndItsHostClosesUpOverTheRestOnTheHost() {
        var line = songOfLines(
            List.of(
                syllable("ka", SyllableEnd.CONTINUES),
                pairedGrace(new Lyric.Syllable(text("ma"), SyllableEnd.CONTINUES)),
                crotchet(),
                syllable("la", SyllableEnd.WORD_END)),
            List.of()
        ).getLine(0);
        var lyricsBefore = notation(line);

        makeThenUndo(line, substitutionAt(line, CLICKED_INDEX, ElementType.CROTCHET_REST), resultIndex ->
            assertThat(notation(line)).containsExactly("ka-", "", "la"));

        assertThat(notation(line)).as("one undo restores the lyrics").isEqualTo(lyricsBefore);
    }

    private static final AnnotationAttachment NEIGHBOR_ANNOTATION =
        annotation("Fine", new UserOffset(new Ss(1), new Ss(2)));

    private static final AnnotationAttachment CLICKED_ANNOTATION =
        annotation("dolce", new UserOffset(new Ss(3), new Ss(4)));

    private static final int NEIGHBOR_INDEX = 1;

    private static final int CLICKED_INDEX = 2;

    /**
     * An opening repeat on the note after a closing one.
     *
     * @param onNeighbor the annotation of the closing repeat, or null for none
     * @param onClicked  the annotation of the note, or null for none
     * @param kept       the annotation that the joined repeat holds
     * @param reported   the reason of each annotation that the edit reports as removed
     */
    private record AnnotationCase(
        String description, @Nullable AnnotationAttachment onNeighbor, @Nullable AnnotationAttachment onClicked,
        AnnotationAttachment kept, List<ChangeReason> reported
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<AnnotationCase> annotationCases() {
        return Stream.of(
            new AnnotationCase("on the neighbor only",
                NEIGHBOR_ANNOTATION, null, NEIGHBOR_ANNOTATION, List.of()),
            new AnnotationCase("on the clicked element only",
                null, CLICKED_ANNOTATION, CLICKED_ANNOTATION, List.of()),
            new AnnotationCase("on both",
                NEIGHBOR_ANNOTATION, CLICKED_ANNOTATION, NEIGHBOR_ANNOTATION,
                List.of(ChangeReason.General.REPEATS_JOINED))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("annotationCases")
    void testTheJoinedRepeatKeepsOneAnnotationAndOnlyALostOneIsReported(AnnotationCase testCase) {
        var line = editableLine("N :| N N");
        annotate(line.getElement(NEIGHBOR_INDEX), testCase.onNeighbor());
        annotate(line.getElement(CLICKED_INDEX), testCase.onClicked());
        var substitution = substitutionAt(line, CLICKED_INDEX, ElementType.REPEAT_LEFT);

        ReportRecorder.whileRecording(line.getSong(), recorder -> {
            line.getSong().withModification(substitution::make);

            var kept = line.getElement(NEIGHBOR_INDEX).findAttachment(AttachmentKind.ANNOTATION);
            var changes = recorder.entries();

            assertThat(kept).isNotNull();
            assertThat(kept.getAnnotation()).isEqualTo(testCase.kept().getAnnotation());
            assertThat(kept.getUserOffset()).isEqualTo(testCase.kept().getUserOffset());
            assertThat(changes).extracting(ReportedChange::reason).isEqualTo(testCase.reported());
            assertThat(changes).extracting(ReportedChange::heading)
                .allMatch(heading -> heading == ChangeHeading.ANNOTATIONS_REMOVED);
        });
    }

    private static AnnotationAttachment annotation(String text, UserOffset offset) {
        var attachment = new AnnotationAttachment(Annotation.of(text));
        attachment.setUserOffset(offset);

        return attachment;
    }

    private static void annotate(StaffElement element, @Nullable AnnotationAttachment annotation) {
        if (annotation != null) {
            element.putAttachment(annotation.copy());
        }
    }

    private static ElementSubstitution substitutionAt(Line line, int index, ElementType newType) {
        return new ElementSubstitution(line, index, StaffElement.convertedFrom(newType, line.getElement(index)));
    }

    private static Line editableLine(String notation) {
        // The empty line keeps the song's final barline off the edited line.
        return compactSong(
            Key.NO_ACCIDENTALS, (lineIndex, line, token) -> elementWithGlissando(token), notation, EMPTY_LINE
        ).getLine(0);
    }

    /** A grace note has a glissando, and so does a note with {@link #GLISSANDO_MARK} behind it. */
    private static StaffElement elementWithGlissando(String token) {
        var isMarked = token.endsWith(GLISSANDO_MARK);
        var element = compactElement(isMarked ? token.substring(0, token.length() - 1) : token);

        if (element instanceof NoteElement note && (isMarked || note.getType().isGraceNote())) {
            note.setSlide(Slide.GLISSANDO);
        }

        return element;
    }

    private static List<ElementType> typesOf(String notation) {
        return compactTokens(notation).stream().map(token -> compactElement(token).getType()).toList();
    }
}
