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

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import songscribe.engraving.NotePartScales;
import songscribe.engraving.StaffPosition;
import songscribe.message.mutation.AccidentalRestamp;
import songscribe.smufl.BBox;
import songscribe.smufl.Notehead;
import songscribe.smufl.SMuFLMetadata;
import songscribe.smufl.StemmedNotehead;

/**
 * A sounding element: a note or a grace note, drawn from a notehead. The one leaf that has a
 * pitch.
 *
 * <p>{@link ElementType#newInstance()} builds one for every type whose appearance is a notehead
 * and for no other, which is what makes the narrowing to that arm sound.
 *
 * <p>A note stores whether it is tied to the next note, and nothing more: the note the tie ends
 * on is derived each time ({@link #tie()}, {@link #incomingTie()}). Only a note that passes
 * {@link #canCarryTie} is ever tied. Apart from {@link #copyStateFrom} and conversion, only
 * {@link Line#addTie} and {@link Line#removeTie} write whether a note in a line is tied.
 */
public final class NoteElement extends StaffElement implements Dottable {

    private StaffPosition staffPosition = new StaffPosition(0);
    private Dots dots = Dots.NONE;
    private @Nullable Slide slide = null;

    private boolean tiedToNext = false;

    private Stem stem = Stem.AUTO;
    private AccidentalState accidentalState = new AccidentalState.Adopting();

    private final KeyedMarks<ArticulationType, Articulation> articulations = new KeyedMarks<>(
        new EnumMap<>(ArticulationType.class), Articulation::getType, Articulation::copy);

    NoteElement(ElementType type) {
        super(type);
    }

    public static NoteElement newGraceQuaver() {
        return new NoteElement(ElementType.GRACE_QUAVER);
    }

    public Notehead notehead() {
        return ((NoteheadAppearance) getType().appearance()).notehead();
    }

    /**
     * @return the box of the head as drawn, at the {@link NotePartScales#head()} of the note's type,
     *     note-local
     */
    public BBox headBBoxSs() {
        return SMuFLMetadata.bboxSs(notehead().glyph()).scale(getType().partScales().head());
    }

    /**
     * Ask it only of a note whose type {@link ElementType#isNoteWithStem()}.
     */
    public StemmedNotehead stemmedNotehead() {
        return (StemmedNotehead) notehead();
    }

    public StaffPosition getStaffPosition() {
        return staffPosition;
    }

    @Override
    public StaffPosition seatSp() {
        return staffPosition;
    }

    /**
     * Leaves {@link #accidentalState()} untouched; whether it still holds at the new position is
     * the caller's business.
     */
    void setStaffPosition(StaffPosition staffPosition) {
        this.staffPosition = staffPosition;
    }

    public Stem stem() {
        return stem;
    }

    /**
     * @param stem {@link Stem#AUTO} for a grace note, whose direction is fixed at up
     */
    void setStem(Stem stem) {
        this.stem = stem;
    }

    /**
     * Needs no layout pass to have run. A grace note always answers {@code UP}.
     */
    public Direction direction() {
        if (getType().isGraceNote()) {
            return Direction.UP;
        }

        return switch (stem) {
            case Stem.Forced forced -> forced.direction();
            case Stem.Auto _ -> autoDirection();
        };
    }

    /**
     * The <em>drawn</em> stem direction, so a grace note answers {@code UP}. Needs no layout pass
     * to have run.
     *
     * @return {@code null} when this note draws no stem
     */
    public @Nullable Direction stemDirection() {
        return getType().isNoteWithStem() ? direction() : null;
    }

    /** A note that draws no stem answers {@code false}, whatever its {@link #direction}. */
    public boolean isStemUp() {
        return stemDirection() == Direction.UP;
    }

    /**
     * The stem opposes the direction its head alone would give it: up for a head below the middle
     * line, down for a head on or above it. A middle-line head that points up opposes it. A grace
     * stem never opposes it. LilyPond shortens such a stem ({@code lily/stem.cc}, "Stems in
     * unnatural (forced) direction should be shortened").
     */
    public boolean stemOpposesNaturalDirection() {
        return direction() != naturalDirection();
    }

    /**
     * The stem counts as forced in a beam group: its head is off the middle line and the stem
     * opposes its natural direction, as {@link #stemOpposesNaturalDirection()} defines it. A
     * middle-line head never counts. LilyPond's {@code Beam::forced_stem_count}
     * ({@code lily/beam.cc}) applies this rule.
     */
    public boolean stemCountsAsForcedInBeam() {
        return staffPosition.value() != 0 && stemOpposesNaturalDirection();
    }

    /**
     * Up for a head below the middle line and for a grace note, down for any other head.
     */
    private Direction naturalDirection() {
        return (staffPosition.value() > 0) || getType().isGraceNote() ? Direction.UP : Direction.DOWN;
    }

    private Direction autoDirection() {
        var line = getParentLine();

        if (line == null) {
            return naturalDirection();
        }

        var beam = line.spanRegistry().findBeamJoining(line.getElementIndex(this));

        return beam == null ? naturalDirection() : beam.direction();
    }

    /**
     * A grace note always answers {@code NONE}, whatever {@link #setDots} gave it.
     */
    @Override
    public Dots dots() {
        return getType().isGraceNote() ? Dots.NONE : dots;
    }

    @Override
    public NoteValue noteValue() {
        return Objects.requireNonNull(getType().noteValue());
    }

    /**
     * Written as given; a boundary converts a raw count through {@link Dots#of(int)} first.
     */
    void setDots(Dots dots) {
        this.dots = dots;
    }

    public @Nullable Slide getSlide() {
        return slide;
    }

    public boolean hasFall() {
        return slide == Slide.FALL;
    }

    public boolean hasGlissando() {
        return slide == Slide.GLISSANDO;
    }

    void setSlide(Slide slide) {
        this.slide = slide;
    }

    void removeSlide() {
        slide = null;
    }

    /**
     * Answers without checking that a following note exists; a caller that needs the host checks
     * for one itself.
     */
    public boolean isPairedGraceNote() {
        return getType().isGraceNote() && hasGlissando();
    }

    /**
     * @invariant {@code true} only on a note that passes the pitched-note check
     *     ({@link #canCarryTie})
     */
    public boolean isTiedToNext() {
        return tiedToNext;
    }

    public boolean canCarryTie() {
        return getType().isPitchedNote();
    }

    /**
     * @return the tie from this note, or {@code null} when this note stores no tie, is in no
     *     line, or is followed by no note that a tie from it can end on
     * @invariant a non-null result's {@link Tie#anchor()} is this note, and
     *     {@code result.end().incomingTie()} equals the result
     */
    public @Nullable Tie tie() {
        return tiedToNext ? Tie.startingOn(this) : null;
    }

    /**
     * Asked only of a note in a line.
     *
     * @return the tie that ends on this note, or {@code null} when no tied note's tie ends on it
     * @invariant a non-null result's {@link Tie#end()} is this note, and
     *     {@code result.anchor().tie()} equals the result
     */
    public @Nullable Tie incomingTie() {
        var tie = Tie.endingOn(this);

        return tie != null && tie.anchor().isTiedToNext() ? tie : null;
    }

    public boolean isTiedTo(NoteElement next) {
        var tie = tie();

        return tie != null && tie.equals(next.incomingTie());
    }

    public List<NoteElement> tieChain() {
        var first = this;

        for (var incoming = incomingTie(); incoming != null; incoming = first.incomingTie()) {
            first = incoming.anchor();
        }

        var chain = new ArrayList<NoteElement>();
        chain.add(first);

        for (var outgoing = first.tie(); outgoing != null; outgoing = outgoing.end().tie()) {
            chain.add(outgoing.end());
        }

        return chain;
    }

    /**
     * Called only inside the mutator of {@link Line#addTie}.
     */
    void tieToNext() {
        tiedToNext = true;
    }

    /**
     * Called only inside the mutator of {@link Line#removeTie}.
     */
    void untie() {
        tiedToNext = false;
    }

    /**
     * For a note in no line only; a note in a line is untied through {@link Line#removeTie},
     * which records the change.
     */
    public void untieDetached() {
        if (getParentLine() != null) {
            throw new IllegalStateException("a note in a line is untied through Line.removeTie: " + this);
        }

        tiedToNext = false;
    }

    /**
     * @return an unmodifiable view in {@link ArticulationType} order, which shows later writes to
     *     this note
     */
    public Collection<Articulation> getArticulations() {
        return articulations.view();
    }

    /**
     * @effects afterwards {@link #findArticulation findArticulation(articulation.getType())}
     *     returns {@code articulation}
     * @effects when this note held an articulation of that type, {@code articulation} takes its
     *     {@link OffsetMark#getUserOffset()}, and this note no longer holds the replaced one
     */
    void putArticulation(Articulation articulation) {
        articulations.put(articulation);
    }

    /**
     * No effect when this note holds none of {@code type}. Afterwards
     * {@link #findArticulation findArticulation(type)} returns {@code null}.
     */
    void removeArticulation(ArticulationType type) {
        articulations.remove(type);
    }

    /**
     * @return {@code null} when this note holds none of that type
     */
    public @Nullable Articulation findArticulation(ArticulationType type) {
        return articulations.find(type);
    }

    public boolean hasArticulation(ArticulationType type) {
        return findArticulation(type) != null;
    }

    /**
     * @return a percentage of the time of the note; {@code null} when no articulation sets how long
     *     the note sounds, so the note duration of the playback applies
     */
    public @Nullable Integer findMidiDurationOverride() {
        for (var articulation : articulations.view()) {
            var midiDurationPercent = articulation.getType().getMidiDurationPercent();

            if (midiDurationPercent != null) {
                return midiDurationPercent;
            }
        }

        return null;
    }

    void clearArticulations() {
        articulations.clear();
    }

    /**
     * @param source the note whose articulations to copy
     * @effects replaces {@link #getArticulations()} with copies of {@code source}'s, each with the
     *     hand-placed offsets of the articulation it copies
     */
    void copyArticulationsFrom(NoteElement source) {
        articulations.replaceWithCopiesOf(source.articulations);
    }

    public AccidentalState accidentalState() {
        return accidentalState;
    }

    public ChainedAccidental chainedAccidental() {
        if (accidentalState instanceof ChainedAccidental chained) {
            return chained;
        }

        throw new IllegalStateException("Note is not stamped: " + accidentalState);
    }

    void choose(Accidental sounding) {
        accidentalState = new AccidentalState.Chosen(sounding);
    }

    void adopt() {
        accidentalState = new AccidentalState.Adopting();
    }

    /**
     * Package-private so that only {@link AccidentalChain.Restamp#stamp} writes one.
     */
    void stamp(ChainedAccidental decided) {
        accidentalState = decided;
    }

    /**
     * Writes {@code state} without recording; pass it as the mutator of an
     * {@link AccidentalRestamp}.
     */
    void restoreAccidentalState(AccidentalState state) {
        accidentalState = state;
    }

    public int getPitch() {
        return pitchUnder(accidentalState);
    }

    private int pitchUnder(AccidentalState state) {
        return DiatonicPitch.at(staffPosition.value()).midi(state.sounding());
    }

    /**
     * The one definition of "the same pitch" for the two notes of a glissando, a grace note and its
     * host included: the sounding pitch, so an F sharp and a G flat are the same pitch.
     * Ask it only of two notes that are not {@link AccidentalState.Adopting}.
     */
    public boolean soundsSamePitchAs(NoteElement other) {
        return soundsSamePitchAs(other, other.accidentalState);
    }

    /**
     * {@link #soundsSamePitchAs(NoteElement)} with {@code other} pitched under
     * {@code otherState}, such as the state {@link ProjectedEdit#decidedFor} gives a note
     * before it lands.
     *
     * @param otherState not {@link AccidentalState.Adopting}
     */
    public boolean soundsSamePitchAs(NoteElement other, AccidentalState otherState) {
        return getPitch() == other.pitchUnder(otherState);
    }

    @Override
    public NoteElement clone() {
        var copy = new NoteElement(getType());
        copy.copyStateFrom(this);

        return copy;
    }

    /**
     * Copies the whole of what a note holds beyond the base class. The tie is taken only when
     * this note passes {@link #canCarryTie}, so {@link #isTiedToNext()}'s invariant holds.
     */
    @Override
    protected void copySubtypeStateFrom(StaffElement source) {
        var sourceNote = (NoteElement) source;
        staffPosition = sourceNote.staffPosition;
        accidentalState = sourceNote.accidentalState;
        stem = sourceNote.stem;
        slide = sourceNote.slide;
        tiedToNext = sourceNote.tiedToNext && canCarryTie();
        dots = sourceNote.dots();
        copyArticulationsFrom(sourceNote);
    }

    @Override
    protected void applySubtypeConversionFrom(StaffElement source) {
        if (source instanceof NoteElement sourceNote) {
            copySubtypeStateFrom(sourceNote);
        } else {
            dots = Dottable.dotsOf(source);
        }
    }

    @Override
    public String toString() {
        return "NoteElement{type=" + getType().name() + ", staffPosition=" + staffPosition.value() + '}';
    }
}
