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

import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import songscribe.engraving.StaffPosition;

/** Shared factory methods for {@link StaffElement} instances used across test classes. */
public final class StaffElementFactory {

    private static final int GRACE_STAFF_POSITION = 1;

    private StaffElementFactory() {}

    /**
     * @param type a note type
     * @return a note of {@code type} with the position, stem and dots given
     */
    public static NoteElement noteOfType(ElementType type, int staffPosition, Stem stem, Dots dots) {
        var note = stemmed((NoteElement) type.newInstance(), staffPosition, stem);
        note.setDots(dots);

        return note;
    }

    public static StaffElement elementOf(ElementType type) {
        return type.newInstance();
    }

    /** A note is chosen natural, because a note outside a song has no pitch until an accidental is chosen. */
    public static StaffElement soundingElementOf(ElementType type) {
        var element = elementOf(type);

        if (element instanceof NoteElement note) {
            note.choose(Accidental.NATURAL);
        }

        return element;
    }

    /** A grace quaver at {@code staffPosition}, chosen to sound {@code accidental}. */
    public static NoteElement graceQuaver(int staffPosition, Accidental accidental) {
        var note = graceQuaver(staffPosition);
        note.choose(accidental);

        return note;
    }

    /**
     * A crotchet at {@code staffPosition}, {@link AccidentalState.Chosen Chosen} to sound
     * {@code accidental}, or bare and {@link AccidentalState.Adopting Adopting} what is in force
     * where it lands.
     *
     * @param staffPosition the note's staff position
     * @param accidental the accidental it is pitched with, or null for a note that adopts what is
     *     in force where it lands
     * @return the note
     */
    public static NoteElement note(int staffPosition, @Nullable Accidental accidental) {
        var note = placed(crotchet(), staffPosition);

        if (accidental != null) {
            note.choose(accidental);
        }

        return note;
    }

    /**
     * A crotchet at {@code staffPosition}, bare — one that adopts whatever is in force where it
     * lands.
     *
     * @param staffPosition the note's staff position
     * @return the note
     */
    public static NoteElement note(int staffPosition) {
        return note(staffPosition, (Accidental) null);
    }

    /**
     * A crotchet at {@code staffPosition} whose stem is decided by {@code stem}.
     *
     * @param staffPosition the note's staff position
     * @param stem the forced direction, or {@link Stem#AUTO}
     * @return the note
     */
    public static NoteElement note(int staffPosition, Stem stem) {
        return stemmed(crotchet(), staffPosition, stem);
    }

    /** As {@link #note(int, Stem)}, chosen to sound {@code accidental}. */
    public static NoteElement note(int staffPosition, Stem stem, Accidental accidental) {
        var note = note(staffPosition, stem);
        note.choose(accidental);

        return note;
    }

    /**
     * A quaver at {@code staffPosition} whose stem is decided by {@code stem}.
     *
     * @param staffPosition the note's staff position
     * @param stem the forced direction, or {@link Stem#AUTO}
     * @return the note
     */
    public static NoteElement quaver(int staffPosition, Stem stem) {
        return stemmed(quaver(), staffPosition, stem);
    }

    /**
     * A semiquaver at {@code staffPosition} whose stem is decided by {@code stem}.
     *
     * @param staffPosition the note's staff position
     * @param stem the forced direction, or {@link Stem#AUTO}
     * @return the note
     */
    public static NoteElement semiquaver(int staffPosition, Stem stem) {
        return stemmed(semiquaver(), staffPosition, stem);
    }

    /**
     * A demisemiquaver at {@code staffPosition} whose stem is decided by {@code stem}.
     *
     * @param staffPosition the note's staff position
     * @param stem the forced direction, or {@link Stem#AUTO}
     * @return the note
     */
    public static NoteElement demiSemiquaver(int staffPosition, Stem stem) {
        return stemmed(demiSemiquaver(), staffPosition, stem);
    }

    /**
     * A grace quaver at {@code staffPosition}.
     *
     * @param staffPosition the note's staff position
     * @return the note
     */
    public static NoteElement graceQuaver(int staffPosition) {
        return placed(graceQuaver(), staffPosition);
    }

    public static NoteElement noteOf(NoteValue value, Dots dots) {
        var note = (NoteElement) value.note().newInstance();
        note.setDots(dots);

        return note;
    }

    public static RestElement restOf(NoteValue value, Dots dots) {
        var rest = (RestElement) value.rest().newInstance();
        rest.setDots(dots);

        return rest;
    }

    private static NoteElement placed(NoteElement note, int staffPosition) {
        note.setStaffPosition(new StaffPosition(staffPosition));
        return note;
    }

    private static NoteElement stemmed(NoteElement note, int staffPosition, Stem stem) {
        placed(note, staffPosition).setStem(stem);
        return note;
    }

    public static NoteElement semibreve() {
        return (NoteElement) ElementType.SEMIBREVE.newInstance();
    }

    public static NoteElement minim() {
        return (NoteElement) ElementType.MINIM.newInstance();
    }

    public static NoteElement crotchet() {
        return (NoteElement) ElementType.CROTCHET.newInstance();
    }

    public static NoteElement quaverWithFall(int staffPosition, Stem stem) {
        var note = quaver(staffPosition, stem);
        note.setSlide(Slide.FALL);

        return note;
    }

    public static NoteElement crotchetWithGlissando() {
        return gliding(crotchet());
    }

    public static RestElement semibreveRest() {
        return (RestElement) ElementType.SEMIBREVE_REST.newInstance();
    }

    public static RestElement semiquaverRest() {
        return (RestElement) ElementType.SEMIQUAVER_REST.newInstance();
    }

    public static RestElement demiSemiquaverRest() {
        return (RestElement) ElementType.DEMI_SEMIQUAVER_REST.newInstance();
    }

    public static RestElement crotchetRest() {
        return (RestElement) ElementType.CROTCHET_REST.newInstance();
    }

    public static RestElement quaverRest() {
        return (RestElement) ElementType.QUAVER_REST.newInstance();
    }

    public static RestElement minimRest() {
        return (RestElement) ElementType.MINIM_REST.newInstance();
    }

    public static NoteElement quaver() {
        return (NoteElement) ElementType.QUAVER.newInstance();
    }

    public static NoteElement semiquaver() {
        return (NoteElement) ElementType.SEMIQUAVER.newInstance();
    }

    public static NoteElement demiSemiquaver() {
        return (NoteElement) ElementType.DEMI_SEMIQUAVER.newInstance();
    }

    public static NoteElement dottedCrotchet() {
        var note = crotchet();
        note.setDots(Dots.ONE);

        return note;
    }

    public static NoteElement dottedQuaver() {
        var note = quaver();
        note.setDots(Dots.ONE);

        return note;
    }

    /**
     * A grace quaver one staff position below a note at its type's default position, so that a test
     * that puts it in front of such a note and gives it a glissando does not lose it to
     * {@link SamePitchRule}, or have a load refuse the song.
     */
    public static NoteElement graceQuaver() {
        return placed((NoteElement) ElementType.GRACE_QUAVER.newInstance(), GRACE_STAFF_POSITION);
    }

    public static NoteElement graceQuaverWithGlissando() {
        return gliding(graceQuaver());
    }

    /** @return {@code note}, given a glissando */
    public static NoteElement gliding(NoteElement note) {
        note.setSlide(Slide.GLISSANDO);

        return note;
    }

    /** A MusicXML file can hold one, though the fall command does not add a fall to a grace note. */
    public static NoteElement graceQuaverWithFall() {
        var note = graceQuaver();
        note.setSlide(Slide.FALL);

        return note;
    }

    public static BreathMarkElement breathMark() {
        return (BreathMarkElement) ElementType.BREATH_MARK.newInstance();
    }

    public static BarElement repeatLeft() {
        return (BarElement) ElementType.REPEAT_LEFT.newInstance();
    }

    public static BarElement repeatRight() {
        return (BarElement) ElementType.REPEAT_RIGHT.newInstance();
    }

    public static BarElement repeatLeftRight() {
        return (BarElement) ElementType.REPEAT_LEFT_RIGHT.newInstance();
    }

    public static BarElement singleBarline() {
        return (BarElement) ElementType.SINGLE_BARLINE.newInstance();
    }

    public static BarElement doubleBarline() {
        return (BarElement) ElementType.DOUBLE_BARLINE.newInstance();
    }

    public static BarElement finalDoubleBarline() {
        return (BarElement) ElementType.FINAL_DOUBLE_BARLINE.newInstance();
    }

    /**
     * A bar of {@code type}, for a case table whose rows are derived from {@link ElementType}.
     *
     * @param type a type whose {@link ElementType#isBar()} is {@code true}
     * @return a new bar of {@code type}
     */
    public static BarElement bar(ElementType type) {
        return (BarElement) type.newInstance();
    }

    /** As {@link #bar}, with an annotation on the bar. */
    public static BarElement annotatedBar(ElementType type) {
        var bar = bar(type);
        bar.putAttachment(new AnnotationAttachment(Annotation.of("Fine")));

        return bar;
    }

    /** Every type that {@link #bar} builds, derived from {@link ElementType}. */
    public static Stream<ElementType> barTypes() {
        return Stream.of(ElementType.values()).filter(ElementType::isBar);
    }

    /** Every bar type that can stand in front of the last bar of a song. */
    public static Stream<ElementType> barTypesBeforeTheSongsEnd() {
        return barTypes().filter(type -> type != ElementType.FINAL_DOUBLE_BARLINE);
    }

    /**
     * A mid-line key change establishing {@code key}.
     *
     * @param key the key it establishes
     * @return the key change
     */
    public static KeyChangeElement keyChange(Key key) {
        return new KeyChangeElement(key);
    }

    /**
     * Gives {@code element} the user's horizontal offset {@code offsetSs}, in staff spaces.
     *
     * @return {@code element}
     */
    public static <E extends StaffElement> E movedSideways(E element, double offsetSs) {
        ElementWrite.writeDetached(element, new ElementWrite.SetUserXOffset(new Ss(offsetSs)));

        return element;
    }
}
