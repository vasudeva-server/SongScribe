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
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.error.RuntimeError;

/**
 * An element occupying a column of a staff line: a note, a rest, a barline, a breath mark, a
 * mid-line key change. Abstract, and instantiated only through one of its leaves;
 * {@link ElementType#newInstance()} is the general way to get the right one.
 *
 * <p>An element holds at most one lyric per script and at most one attachment of each
 * {@link AttachmentKind}. A put of a second one of a script or a kind replaces the first.
 *
 * <p><b>Mutation contract.</b> A production caller of a lyric, attachment or articulation write
 * ({@code putLyric}, {@code removeLyricForScript}, {@code putAttachment},
 * {@code removeAttachment}, {@code putArticulation}, {@code removeArticulation}) calls it inside a
 * {@code Line.modifyElement} bracket that names the field the write changes:
 * {@link songscribe.message.mutation.ElementField#LYRIC LYRIC} for a lyric,
 * {@link AttachmentKind#field()} for an attachment, and
 * {@link songscribe.message.mutation.ElementField#ARTICULATION ARTICULATION} for an
 * articulation. Outside a bracket the write posts no notification and records no undo step, so
 * only a reader running with mutation tracking suspended, and test setup that mirrors
 * {@code song.withoutMutationTracking}, call it there.
 *
 * <p>{@link #getParentLine()} is the authoritative answer to "is this element live in the
 * document?", and a two-way tie holding at modification-bracket boundaries:
 * {@code getParentLine() == L} exactly when {@code L}'s elements contain this element. Inside a
 * bracket a re-parent may briefly break it.
 */
public abstract sealed class StaffElement implements LineContent, Cloneable
    permits NoteElement, StructuralElement {

    private @Nullable Line parentLine;

    private final EnumMap<Script, Lyric> lyrics = new EnumMap<>(Script.class);

    private final KeyedMarks<AttachmentKind<?>, Attachment> attachments =
        new KeyedMarks<>(new LinkedHashMap<>(), Attachment::kind, Attachment::copy);

    private ElementType type;

    private double userXOffsetSs = 0;

    protected StaffElement(ElementType type) {
        this.type = type;
    }

    /**
     * Returns an element of {@code targetType} carrying the attributes of {@code source} that
     * still apply under that type — what a type-change action leaves standing when the notator
     * turns a crotchet into a quaver, a note into a rest, or a barline into a repeat.
     *
     * <p>The lyrics of {@code source} are kept only when {@code targetType} can bear a syllable
     * ({@link ElementType#bearsSyllableText()}).
     *
     * <p>Each attachment of {@code source} is kept, with its hand-placed offsets, when
     * {@code targetType} can hold it ({@link ElementType#canHold}). The result holds none of the
     * others, which {@link #attachmentsNotHeldBy} answers for {@code source}; a caller whose
     * conversion can drop one reports it.
     *
     * <p>A tied note converted to a type that can carry a tie keeps its tie. A tied note
     * converted to a type that cannot, such as a grace note, is not tied.
     *
     * <p>Uses a whitelist: an attribute added to an element in the future defaults to missing
     * (visible, safe) rather than stale (invisible, potentially corrupt).
     *
     * <p>A factory rather than a constructor because the class of the result follows
     * {@code targetType} rather than the class of {@code source} — a rest is a
     * {@link RestElement} and a key change a {@link KeyChangeElement} however the
     * element it displaces was built. {@link ElementType#newInstance()} is what settles that,
     * so the conversion and the type registry cannot disagree about which class a type gets.
     *
     * @param targetType the type the returned element is of
     * @param source the element being converted, left untouched
     * @return a detached element of {@code targetType}, in no line
     * @invariant the returned element's class is the one {@link ElementType#newInstance()} gives
     *     for {@code targetType}
     */
    public static StaffElement convertedFrom(ElementType targetType, StaffElement source) {
        var converted = targetType.newInstance();
        converted.applyConversionFrom(source);

        return converted;
    }

    private void applyConversionFrom(StaffElement source) {
        userXOffsetSs = source.userXOffsetSs;

        if (getType().bearsSyllableText()) {
            lyrics.putAll(source.lyrics);
        }

        // The copy is born detached: only Line.attach parents a staff element, so a
        // copy reports null until a line actually takes it.

        attachments.replaceWithCopiesOf(source.attachments);
        source.attachmentsNotHeldBy(getType()).forEach(dropped -> attachments.remove(dropped.kind()));

        applySubtypeConversionFrom(source);
    }

    /**
     * Unlike {@link #copySubtypeStateFrom}, {@code source} may be of any class.
     */
    protected void applySubtypeConversionFrom(StaffElement source) {
    }

    /**
     * Copies all cloneable state from {@code source} onto this element,
     * replacing the existing state while preserving this element's identity.
     * <p>
     * Identity is preserved because undo replay restores an element in place through this
     * method: a swap would leave stale references inside span records still sitting on the undo
     * and redo stacks.
     * <p>
     * Final so that every subtype's state travels by that one route: an override could copy
     * the subtype's fields and leave the base ones behind.
     *
     * @param source an element of this element's own class, whose state to take
     * @effects replaces this element's state; leaves its identity and its parent line alone
     */
    public final void copyStateFrom(StaffElement source) {
        userXOffsetSs = source.userXOffsetSs;
        type = source.type;

        // parentLine is deliberately not copied. Line.attach/detach own it, and
        // undo replay calls this on a *live* element using a detached snapshot as
        // the source — copying the snapshot's pointer would orphan the target.

        attachments.replaceWithCopiesOf(source.attachments);

        lyrics.clear();
        lyrics.putAll(source.lyrics);

        copySubtypeStateFrom(source);
    }

    /**
     * A leaf that adds a field must override this, or clone and undo replay quietly drop it and the
     * notator sees the value the undone edit gave it.
     *
     * @param source an element of this element's own class
     */
    protected void copySubtypeStateFrom(StaffElement source) {
    }

    public ElementType getType() {
        return type;
    }

    public double getUserXOffsetSs() {
        return userXOffsetSs;
    }

    /**
     * The user can move a staff element sideways only. MusicXML has no position for a
     * {@link BarElement}, so a save drops the distance of one.
     *
     * @param userXOffsetSs in staff spaces, positive rightward, from where layout puts the element
     */
    public void setUserXOffsetSs(double userXOffsetSs) {
        this.userXOffsetSs = userXOffsetSs;
    }

    /**
     * @return {@code null} when the element is in no line
     */
    public @Nullable Line getParentLine() {
        return parentLine;
    }

    /**
     * For a caller that knows the element is in a line; otherwise ask {@link #getParentLine()}.
     */
    public Line requireParentLine() {
        var line = parentLine;

        if (line == null) {
            throw RuntimeError.exit("an element expected in a line is in no line: " + this);
        }

        return line;
    }

    /**
     * The element must be in a line of its song.
     */
    public ElementLocation location() {
        var line = requireParentLine();

        return new ElementLocation(line.index(), line.getElementIndex(this));
    }

    /**
     * @return {@code false} for an element in no line, and for a copy of the bar that ends the song
     */
    public boolean isSongTerminal() {
        var line = parentLine;

        if (line == null) {
            return false;
        }

        var lastIdx = line.elementCount() - 1;

        return line.isTerminalAt(lastIdx) && line.getElement(lastIdx) == this;
    }

    /**
     * Only {@code Line.attach} and {@code Line.detach} call it, to keep the class's two-way tie.
     */
    void setParentLine(@Nullable Line parentLine) {
        this.parentLine = parentLine;
    }

    /**
     * Returns a detached copy of this element: same class, same state, in no line.
     *
     * <p>Every implementation builds a bare element of its own class and fills it in through
     * {@link #copyStateFrom}, so the state a copy carries is stated once per class rather than
     * once per copy path.
     *
     * @return the copy, in no line whatever line this element is in
     */
    @Override
    public abstract StaffElement clone();

    /**
     * The notehead alone for a note, excluding stem, flag and augmentation dots. Prefer it to
     * {@link ElementType#getElementWidthSs()}, which for a mid-line key signature is only a
     * floor: the spacing column and the click hit rect read this, so a key signature is as wide
     * to the mouse as on the staff.
     */
    public double getGlyphWidthSs() {
        return getType().getElementWidthSs();
    }

    public double getAdvanceWidthSs() {
        return getType().getFullElementWidthSs();
    }

    /**
     * The result is an unmodifiable view, which shows later writes to this element.
     */
    public Collection<Attachment> getAttachments() {
        return attachments.view();
    }

    /**
     * The result does not show later writes to this element.
     */
    public List<Attachment> attachmentsNotHeldBy(ElementType holder) {
        return getAttachments().stream()
            .filter(attachment -> !holder.canHold(attachment.kind()))
            .toList();
    }

    /**
     * @effects afterwards {@link #findAttachment findAttachment(attachment.kind())} returns
     *     {@code attachment}
     * @effects when this element held an attachment of that kind, {@code attachment} takes its
     *     {@link OffsetMark#getUserOffset()}, and this element no longer holds the replaced one
     */
    public void putAttachment(Attachment attachment) {
        attachments.put(attachment);
    }

    /**
     * No effect when this element holds none of {@code kind}. Afterwards
     * {@link #findAttachment findAttachment(kind)} returns {@code null}.
     */
    public void removeAttachment(AttachmentKind<?> kind) {
        attachments.remove(kind);
    }

    /**
     * @return {@code null} when this element holds none of that kind
     */
    public <T extends Attachment> @Nullable T findAttachment(AttachmentKind<T> kind) {
        var attachment = attachments.find(kind);

        return attachment != null ? kind.cast(attachment) : null;
    }

    /**
     * The only place the two conditions are stated together: the type bears syllable text
     * ({@link ElementType#bearsSyllableText()}), and this element is not the host of a paired
     * grace note, whose syllable belongs to the grace note.
     *
     * @param predecessor {@code null} when this element is first in its line or run, which pairs
     *     it with no grace note
     */
    public boolean canBearSyllable(@Nullable StaffElement predecessor) {
        return getType().bearsSyllableText()
            && !(predecessor instanceof NoteElement note && note.isPairedGraceNote());
    }

    /**
     * @return {@code null} when nothing is written on this element in that script
     */
    public @Nullable Lyric getLyricForScript(Script script) {
        return lyrics.get(script);
    }

    /**
     * Returns every lyric written on this element, keyed by its script.
     *
     * @return an unmodifiable copy in script order, which later writes to this element leave
     *     unchanged
     */
    public Map<Script, Lyric> getLyrics() {
        return Collections.unmodifiableMap(new EnumMap<>(lyrics));
    }

    /**
     * Stores {@code lyric} as this element's lyric for {@code script}, replacing the one held for
     * that script if there is one. Afterwards {@link #getLyricForScript getLyricForScript(script)}
     * returns {@code lyric}.
     *
     * <p>Which combinations of text, extend and syllabic are legal is {@code Lyric}'s own
     * content model, enforced by its records — a syllable always bears text, so
     * an erased syllable is a {@link #removeLyricForScript} rather than a lyric stored here with
     * blank text. This is the write every writer of a syllable shares — the interactive paths
     * through {@link LyricChain#commit}, the file readers, and the chain repairs in
     * {@link LyricChain} that rewrite one script's lyric.
     *
     * @param script the script whose lyric is stored
     * @param lyric the lyric to hold for {@code script}
     */
    public void putLyric(Script script, Lyric lyric) {
        lyrics.put(script, lyric);
    }

    /**
     * Removes this element's lyric for {@code script}. No effect when there is none.
     * Afterwards {@link #getLyricForScript getLyricForScript(script)} returns {@code null}.
     *
     * @param script the script whose lyric is removed
     */
    public void removeLyricForScript(Script script) {
        lyrics.remove(script);
    }

    public int writtenDuration() {
        return Dottable.dotsOf(this).augment(getType().getDefaultDuration());
    }

    /**
     * Returns the time this element sounds for in playback, in ticks: the
     * {@link #writtenDuration() written duration}, held longer when the element carries a
     * fermata. The tuplet ratio and any articulation's shortening are not applied here; they are
     * the track builder's, which reads this as the value they scale.
     *
     * @return the played duration in ticks, 0 for an element that occupies no time
     * @invariant equals {@link #writtenDuration()} when the element carries no
     *     {@link FermataAttachment}, and {@link FermataAttachment#heldDuration} of it when it does
     */
    public int playedDuration() {
        var written = writtenDuration();
        var fermata = findAttachment(AttachmentKind.FERMATA);

        return (fermata == null) ? written : fermata.heldDuration(written);
    }

    @Override
    public String toString() {
        return "StaffElement{type=" + type.name() + '}';
    }

}
