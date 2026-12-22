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

package songscribe.hit;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Span;
import songscribe.dom.StaffElement;
import songscribe.error.RuntimeError;

/**
 * The complete vocabulary of things on a staff line that a click can resolve to and a selection
 * can name.
 *
 * <p>A kind outside {@link Selectable} can be resolved to and acted on, but never becomes the
 * selection.
 *
 * <p>A {@code Selectable} that names notation does so by object reference, never by index: an
 * index silently names a different live element after a mutation.
 */
public sealed interface HitTarget {

    HitPriority priority();

    sealed interface Selectable extends HitTarget {

        /**
         * Whether this target still addresses notation on {@code line}. A span target is live
         * only while the line's span registry holds the span, since removing a span leaves its
         * endpoints in place.
         */
        boolean isLiveOn(Line line);
    }

    private static boolean isRegisteredOn(Span<?> span, Line line) {
        return line.spanRegistry().getSpans().contains(span);
    }

    /** An element of any kind. Not {@link Selectable}: elements are selected as an index range. */
    record Element(StaffElement element) implements HitTarget {

        @Override
        public HitPriority priority() {
            return HitPriority.ELEMENT;
        }
    }

    record Lyric(StaffElement element, Script script) implements Selectable {

        @Override
        public HitPriority priority() {
            return HitPriority.LYRIC;
        }

        @Override
        public boolean isLiveOn(Line line) {
            return line.contains(element) && element.getLyricForScript(script) != null;
        }
    }

    /** The slide of a grace note is a {@link GraceGlissando}, which is not {@link Selectable}. */
    static HitTarget ofSlide(NoteElement note) {
        if (note.getType().isGraceNote()) {
            return new GraceGlissando(note);
        }

        return new Slide(note);
    }

    /** Not a record, because a public constructor would accept a grace note. */
    final class Slide implements Selectable {

        private final NoteElement note;

        private Slide(NoteElement note) {
            this.note = note;
        }

        public NoteElement note() {
            return note;
        }

        /**
         * This target is live ({@link #isLiveOn}) on its note's line.
         */
        public songscribe.dom.Slide requireSlide() {
            var slide = note.getSlide();

            if (slide == null) {
                throw RuntimeError.exit("a live slide target names no slide: " + this);
            }

            return slide;
        }

        @Override
        public HitPriority priority() {
            return HitPriority.SLIDE;
        }

        @Override
        public boolean isLiveOn(Line line) {
            return line.contains(note) && note.getSlide() != null;
        }

        @Override
        public boolean equals(@Nullable Object other) {
            return other instanceof Slide slide && note.equals(slide.note);
        }

        @Override
        public int hashCode() {
            return note.hashCode();
        }

        @Override
        public String toString() {
            return "Slide{note=" + note + '}';
        }
    }

    /**
     * Not selectable; exists so the click can be answered with an explanation. Not a record,
     * because a public constructor would accept a note that is not a grace note.
     */
    final class GraceGlissando implements HitTarget {

        private final NoteElement note;

        private GraceGlissando(NoteElement note) {
            this.note = note;
        }

        @Override
        public HitPriority priority() {
            return HitPriority.SLIDE;
        }

        @Override
        public boolean equals(@Nullable Object other) {
            return other instanceof GraceGlissando glissando && note.equals(glissando.note);
        }

        @Override
        public int hashCode() {
            return note.hashCode();
        }

        @Override
        public String toString() {
            return "GraceGlissando{note=" + note + '}';
        }
    }

    record Hairpin(songscribe.dom.Hairpin hairpin) implements Selectable {

        @Override
        public HitPriority priority() {
            return HitPriority.HAIRPIN;
        }

        @Override
        public boolean isLiveOn(Line line) {
            return isRegisteredOn(hairpin, line);
        }
    }

    record Ending(songscribe.dom.Ending ending) implements Selectable {

        @Override
        public HitPriority priority() {
            return HitPriority.ENDING;
        }

        @Override
        public boolean isLiveOn(Line line) {
            return isRegisteredOn(ending, line);
        }
    }

    /** The staff line itself, selectable only from its header region at the left. */
    record StaffLine() implements Selectable {

        @Override
        public HitPriority priority() {
            return HitPriority.STAFF_LINE;
        }

        @Override
        public boolean isLiveOn(Line line) {
            return true;
        }
    }

    /**
     * The articulation of one type on one note. Names the place rather than the articulation
     * object, so a selection stays on it when a put replaces the articulation.
     */
    record Articulation(NoteElement note, ArticulationType type) implements Selectable {

        @Override
        public HitPriority priority() {
            return HitPriority.ARTICULATION;
        }

        @Override
        public boolean isLiveOn(Line line) {
            return line.contains(note) && note.findArticulation(type) != null;
        }
    }

    /**
     * The attachment of one kind on one element. Names the place rather than the attachment
     * object, so a selection stays on it when a put replaces the attachment.
     */
    record Attachment(StaffElement element, AttachmentKind<?> kind) implements Selectable {

        public static Attachment of(StaffElement element, songscribe.dom.Attachment attachment) {
            return new Attachment(element, attachment.kind());
        }

        @Override
        public HitPriority priority() {
            return HitPriority.ATTACHMENT;
        }

        @Override
        public boolean isLiveOn(Line line) {
            return line.contains(element) && element.findAttachment(kind) != null;
        }

        /**
         * This target is live ({@link #isLiveOn}) on its element's line.
         */
        public songscribe.dom.Attachment requireAttachment() {
            var attachment = element.findAttachment(kind);

            if (attachment == null) {
                throw RuntimeError.exit("a live attachment target names no attachment: " + this);
            }

            return attachment;
        }
    }

    record Tie(songscribe.dom.Tie tie) implements Selectable {

        @Override
        public HitPriority priority() {
            return HitPriority.TIE;
        }

        /** A tie across a line break can be selected from either of its two lines. */
        @Override
        public boolean isLiveOn(Line line) {
            return tie.isTied() && line.draws(tie);
        }
    }

    record Beam(songscribe.dom.Beam beam) implements Selectable {

        @Override
        public HitPriority priority() {
            return HitPriority.BEAM;
        }

        @Override
        public boolean isLiveOn(Line line) {
            return isRegisteredOn(beam, line);
        }
    }

    record Trill(songscribe.dom.Trill trill) implements Selectable {

        @Override
        public HitPriority priority() {
            return HitPriority.TRILL;
        }

        @Override
        public boolean isLiveOn(Line line) {
            return isRegisteredOn(trill, line);
        }
    }

    record Tuplet(songscribe.dom.Tuplet tuplet) implements Selectable {

        @Override
        public HitPriority priority() {
            return HitPriority.TUPLET;
        }

        @Override
        public boolean isLiveOn(Line line) {
            return isRegisteredOn(tuplet, line);
        }
    }

    /** Not {@link Selectable}: the song always has a tempo, so there is nothing to delete or copy. */
    record SongTempo() implements HitTarget {

        @Override
        public HitPriority priority() {
            return HitPriority.SONG_TEMPO;
        }
    }

    /** Not {@link Selectable}: the block is edited in Song Settings, never on the page. */
    record Attribution() implements HitTarget {

        @Override
        public HitPriority priority() {
            return HitPriority.ATTRIBUTION;
        }
    }
}
