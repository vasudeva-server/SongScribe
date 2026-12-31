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

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import songscribe.engraving.StaffPosition;
import songscribe.message.mutation.ElementField;

/**
 * A write to one field of one element, as a value. {@link Line#write} makes it on an element that
 * is on a line and records the change; {@link #writeDetached} makes it in place on an element that
 * is on no line; {@link #applied} and {@link #appliedAll} make it on a clone, and leave the
 * original untouched.
 *
 * <p>The in-place write of a single write is package-private, and {@link #writeDetached} refuses an
 * element that is on a line, because a public in-place write would let any caller write a live
 * element past {@link Line#write}: undo and the chain walk would then miss the write.
 *
 * @param <E> the class of element the write fits
 */
public abstract sealed class ElementWrite<E extends StaffElement> {

    private ElementWrite() {
    }

    /**
     * @invariant {@code element} is unchanged, and the result is a clone of it
     * @invariant the writes apply to the clone in list order, so a later write of a field wins
     */
    public static <E extends StaffElement> E appliedAll(E element, List<? extends ElementWrite<? super E>> writes) {
        // StaffElement.clone() answers the receiver's own class.
        @SuppressWarnings("unchecked")
        var clone = (E) element.clone();
        writes.forEach(write -> write.applyTo(clone));
        return clone;
    }

    @SafeVarargs
    public static <E extends StaffElement> E appliedAll(E element, ElementWrite<? super E>... writes) {
        return appliedAll(element, List.of(writes));
    }

    /**
     * @effects the writes land on {@code element} itself, in list order, so a later write of a
     *     field wins
     * @throws IllegalStateException if {@code element} is on a line; nothing is then written
     */
    public static <E extends StaffElement> void writeDetached(E element, List<? extends ElementWrite<? super E>> writes) {
        if (element.getParentLine() != null) {
            throw new IllegalStateException("A write to an element on a line goes through Line.write: " + element);
        }

        writes.forEach(write -> write.applyTo(element));
    }

    @SafeVarargs
    public static <E extends StaffElement> void writeDetached(E element, ElementWrite<? super E> first,
                                                              ElementWrite<? super E>... rest) {
        writeDetached(element, listOf(first, rest));
    }

    /**
     * @return {@code first} followed by {@code rest}, unmodifiable
     */
    @SafeVarargs
    static <E extends StaffElement> List<ElementWrite<? super E>> listOf(ElementWrite<? super E> first,
                                                                        ElementWrite<? super E>... rest) {
        return Stream.concat(Stream.of(first), Arrays.stream(rest)).toList();
    }

    public static Set<ElementField> fieldsOf(List<? extends ElementWrite<?>> writes) {
        var fields = writes.stream()
            .map(ElementWrite::field)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(ElementField.class)));
        return Collections.unmodifiableSet(fields);
    }

    /**
     * A {@code source} that did not choose its accidental yields an {@link Adopt}: the note then
     * takes the accidental in force where it stands, not {@code source}'s.
     */
    public static ElementWrite<NoteElement> accidentalIntentOf(NoteElement source) {
        return source.accidentalState().intent() instanceof AccidentalState.Chosen chosen
            ? new Choose(chosen.sounding())
            : new Adopt();
    }

    /**
     * @return the only field that this write changes; a recorded change is judged by it, so a
     *     write that changed another field would leave spans, keys and accidentals stale
     */
    public abstract ElementField field();

    abstract void applyTo(E element);

    public final E applied(E element) {
        return appliedAll(element, List.of(this));
    }

    /** Gives a note a slide. */
    public static final class SetSlide extends ElementWrite<NoteElement> {
        private final Slide slide;

        public SetSlide(Slide slide) {
            this.slide = slide;
        }

        @Override
        public ElementField field() {
            return ElementField.SLIDE;
        }

        @Override
        void applyTo(NoteElement element) {
            element.setSlide(slide);
        }
    }

    /** Takes a note's slide away. */
    public static final class RemoveSlide extends ElementWrite<NoteElement> {
        @Override
        public ElementField field() {
            return ElementField.SLIDE;
        }

        @Override
        void applyTo(NoteElement element) {
            element.removeSlide();
        }
    }

    /** Gives a note a stem. */
    public static final class SetStem extends ElementWrite<NoteElement> {
        private final Stem stem;

        /**
         * @param stem {@link Stem#AUTO} for a grace note, whose direction is fixed at up
         */
        public SetStem(Stem stem) {
            this.stem = stem;
        }

        @Override
        public ElementField field() {
            return ElementField.STEM;
        }

        @Override
        void applyTo(NoteElement element) {
            element.setStem(stem);
        }
    }

    /**
     * Moves a note to a staff position. This write leaves the note's accidental state as it is, even
     * when the state no longer holds at the new position.
     */
    public static final class SetStaffPosition extends ElementWrite<NoteElement> {
        private final StaffPosition staffPosition;

        public SetStaffPosition(StaffPosition staffPosition) {
            this.staffPosition = staffPosition;
        }

        @Override
        public ElementField field() {
            return ElementField.PITCH;
        }

        @Override
        void applyTo(NoteElement element) {
            element.setStaffPosition(staffPosition);
        }
    }

    /** Gives a note the accidental the notator chose. */
    public static final class Choose extends ElementWrite<NoteElement> {
        private final Accidental sounding;

        public Choose(Accidental sounding) {
            this.sounding = sounding;
        }

        @Override
        public ElementField field() {
            return ElementField.ACCIDENTAL;
        }

        @Override
        void applyTo(NoteElement element) {
            element.choose(sounding);
        }
    }

    /** Lets a note adopt the accidental in force where it stands. */
    public static final class Adopt extends ElementWrite<NoteElement> {
        @Override
        public ElementField field() {
            return ElementField.ACCIDENTAL;
        }

        @Override
        void applyTo(NoteElement element) {
            element.adopt();
        }
    }

    /**
     * Gives a note an articulation. An articulation of the same type that the note held is
     * replaced, and its offset passes to the new one.
     */
    public static final class PutArticulation extends ElementWrite<NoteElement> {
        private final Articulation articulation;

        public PutArticulation(Articulation articulation) {
            this.articulation = articulation;
        }

        @Override
        public ElementField field() {
            return ElementField.ARTICULATION;
        }

        @Override
        void applyTo(NoteElement element) {
            element.putArticulation(articulation);
        }
    }

    /** Takes a note's articulation of one type away. No effect when the note holds none. */
    public static final class RemoveArticulation extends ElementWrite<NoteElement> {
        private final ArticulationType type;

        public RemoveArticulation(ArticulationType type) {
            this.type = type;
        }

        @Override
        public ElementField field() {
            return ElementField.ARTICULATION;
        }

        @Override
        void applyTo(NoteElement element) {
            element.removeArticulation(type);
        }
    }

    /** Takes every articulation of a note away. */
    public static final class ClearArticulations extends ElementWrite<NoteElement> {
        @Override
        public ElementField field() {
            return ElementField.ARTICULATION;
        }

        @Override
        void applyTo(NoteElement element) {
            element.clearArticulations();
        }
    }

    /**
     * Replaces a note's articulations with copies of those {@code source} holds when the write is
     * made, each with the offset of the articulation it copies.
     */
    public static final class CopyArticulations extends ElementWrite<NoteElement> {
        private final NoteElement source;

        public CopyArticulations(NoteElement source) {
            this.source = source;
        }

        @Override
        public ElementField field() {
            return ElementField.ARTICULATION;
        }

        @Override
        void applyTo(NoteElement element) {
            element.copyArticulationsFrom(source);
        }
    }

    /** Sets whether a line of the lyric text begins at a note, a grace note or a rest. */
    public static final class SetLinePlace extends ElementWrite<DottableElement> {
        private final LinePlace place;

        public SetLinePlace(LinePlace place) {
            this.place = place;
        }

        LinePlace place() {
            return place;
        }

        @Override
        public ElementField field() {
            return ElementField.LINE_PLACE;
        }

        @Override
        void applyTo(DottableElement element) {
            element.setLinePlace(place);
        }
    }

    /**
     * Gives a note or a rest a number of augmentation dots.
     */
    public static final class SetDots extends ElementWrite<DottableElement> {
        private final Dots dots;

        public SetDots(Dots dots) {
            this.dots = dots;
        }

        @Override
        public ElementField field() {
            return ElementField.DOT_COUNT;
        }

        @Override
        void applyTo(DottableElement element) {
            element.setDots(dots);
        }
    }

    /** Gives a key change its key. */
    public static final class SetKey extends ElementWrite<KeyChangeElement> {
        private final Key key;

        public SetKey(Key key) {
            this.key = key;
        }

        @Override
        public ElementField field() {
            return ElementField.KEY;
        }

        @Override
        void applyTo(KeyChangeElement element) {
            element.setKey(key);
        }
    }

    /** Gives an element the sideways offset the user dragged it to. */
    public static final class SetUserXOffset extends ElementWrite<StaffElement> {
        private final Ss userXOffset;

        public SetUserXOffset(Ss userXOffset) {
            this.userXOffset = userXOffset;
        }

        @Override
        public ElementField field() {
            return ElementField.USER_X_OFFSET;
        }

        @Override
        void applyTo(StaffElement element) {
            element.setUserXOffset(userXOffset);
        }
    }

    /** Gives an element an attachment, in place of any it held of the same kind. */
    public static final class PutAttachment extends ElementWrite<StaffElement> {
        private final Attachment attachment;

        public PutAttachment(Attachment attachment) {
            this.attachment = attachment;
        }

        @Override
        public ElementField field() {
            return attachment.kind().field();
        }

        @Override
        void applyTo(StaffElement element) {
            element.putAttachment(attachment);
        }
    }

    /** Takes an element's attachment of one kind away. No effect when the element holds none. */
    public static final class RemoveAttachment extends ElementWrite<StaffElement> {
        private final AttachmentKind<?> kind;

        public RemoveAttachment(AttachmentKind<?> kind) {
            this.kind = kind;
        }

        @Override
        public ElementField field() {
            return kind.field();
        }

        @Override
        void applyTo(StaffElement element) {
            element.removeAttachment(kind);
        }
    }

    /**
     * Gives an element the lyric of one script. An erased syllable is a {@link RemoveLyric}, never
     * a lyric with blank text.
     */
    public static final class PutLyric extends ElementWrite<StaffElement> {
        private final Script script;
        private final Lyric lyric;

        public PutLyric(Script script, Lyric lyric) {
            this.script = script;
            this.lyric = lyric;
        }

        Script script() {
            return script;
        }

        Lyric lyric() {
            return lyric;
        }

        @Override
        public ElementField field() {
            return ElementField.LYRIC;
        }

        @Override
        void applyTo(StaffElement element) {
            element.putLyric(script, lyric);
        }
    }

    /** Takes an element's lyric of one script away. No effect when there is none. */
    public static final class RemoveLyric extends ElementWrite<StaffElement> {
        private final Script script;

        public RemoveLyric(Script script) {
            this.script = script;
        }

        Script script() {
            return script;
        }

        @Override
        public ElementField field() {
            return ElementField.LYRIC;
        }

        @Override
        void applyTo(StaffElement element) {
            element.removeLyricForScript(script);
        }
    }
}
