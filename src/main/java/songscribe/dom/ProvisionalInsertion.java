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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.ElementInsertion;

/**
 * A note placed on a line ahead of its undo step. Nothing around it is repaired until the caller
 * commits it.
 *
 * <p>The insertion and the accidental states its chain walk decides are on the song from the
 * moment it lands, so the score shows them. It ends in exactly one of {@link #commit} and
 * {@link #abort}; until then the song holds a change that undo does not know about and that
 * repairs nothing around the note. Until then too, the song misses the same syllables as before the
 * insertion ({@link Line#isSyllableMissingAt}).
 */
public final class ProvisionalInsertion {

    private final Line line;

    private final int index;

    private final NoteElement note;

    private final List<AccidentalChain.ProvisionalStamp> provisionalStamps = new ArrayList<>();

    ProvisionalInsertion(Line line, int index, NoteElement note) {
        this.line = line;
        this.index = index;
        this.note = note;

        var song = line.getSong();
        song.withoutMutationTracking(() -> line.addElement(index, note));

        // The suspended insertion ran no chain walk, so the note and every note its landing
        // reaches are still undecided. Each is stamped now, keeping what it held, so the commit
        // can record the restamp.
        var edit = ChainEdit.inserted(new Cursor(line.index(), index), List.of(note));

        for (var restamp : AccidentalChain.walk(song, edit)) {
            provisionalStamps.add(restamp.stampProvisionally());
        }
    }

    public Line line() {
        return line;
    }

    public int index() {
        return index;
    }

    public NoteElement note() {
        return note;
    }

    /**
     * True when the note sounds the same pitch as the note after it on the line, as
     * {@link NoteElement#soundsSamePitchAs} defines it. That note may not be its host, because the
     * song deletes a paired grace note on its host's pitch ({@link SamePitchRule}).
     */
    public boolean soundsPitchOfNextNote() {
        return line.isSamePitchAsFollower(index);
    }

    /**
     * As {@link #soundsPitchOfNextNote}, for {@code host} landing directly after the note, pitched
     * as the chain walk will decide it there.
     *
     * @param host a note in no line
     */
    public boolean soundsPitchOfHostToInsert(NoteElement host) {
        var landing = ProjectedEdit.inserting(line, index + 1, List.of(host)).settled();
        return note.soundsSamePitchAs(host, landing.decidedFor(host));
    }

    /**
     * The edit that commits this insertion, inserts {@code host} directly after the note, and pairs
     * the two with a glissando.
     *
     * @param host in no line
     */
    public ProjectedEdit projectedPairing(StaffElement host) {
        return ProjectedEdit.pairing(this, host).settled();
    }

    /**
     * Commits this insertion and pairs its note with the host that {@code landHost} gives, which stands
     * directly behind the note afterwards. Must be called where {@link #commit} must be.
     *
     * @param landHost gives the host, and puts it on the line when it is not there yet
     * @return the host
     */
    public <H extends StaffElement> H pairWith(Supplier<? extends H> landHost) {
        return pairOn(line, this::commit, landHost);
    }

    /**
     * As {@link #pairWith}, on this insertion's line or on the projection of it, so that the projection
     * cannot differ from the edit.
     *
     * <p>The order of the steps matters. The insertion is committed before the host lands, while the
     * element behind the note is still the one that the note was inserted in front of. The pair is
     * normalized after the glissando is on, because only the glissando makes the two a pair.
     *
     * @param commitOnRun commits this insertion on {@code run}
     */
    <H extends StaffElement> H pairOn(LyricRun<?> run, Runnable commitOnRun, Supplier<? extends H> landHost) {
        commitOnRun.run();

        var host = landHost.get();
        run.write(note, new ElementWrite.SetSlide(Slide.GLISSANDO));
        run.normalizeGracePair(index);

        return host;
    }

    /**
     * Whether a tie that ended on the element at {@code endIndex} of {@code endLine} before this
     * insertion now meets the note first. The tie is judged only when the insertion is committed.
     */
    boolean isPassedByTieInto(Line endLine, int endIndex) {
        return Tie.anchorBefore(endLine, endIndex) == note
            && Tie.anchorBefore(line, index) instanceof NoteElement anchor
            && anchor.isTiedToNext();
    }

    /**
     * Must be called inside a modification bracket, before any other change to the line. Undo of
     * that bracket then takes the note away, restores the accidental states its landing
     * decided, and restores the lyric chains and the glissando it broke.
     */
    public void commit() {
        line.getSong().setProvisionalInsertion(null);

        // The note is already on the line, so the mutator is empty: the record exists only so
        // that undo removes the note and redo puts it back.
        line.applyChange(new ElementInsertion(line, index, note), () -> {});

        // The states the untracked walk decided are already on the notes, so the song's own walk
        // after that record changes nothing. Each is put back to what it replaced and recorded as
        // a restamp from there, so undo restores the state the walk replaced, not the one it decided.
        for (var provisionalStamp : provisionalStamps) {
            var restampedNote = provisionalStamp.restamp().note();
            var decided = restampedNote.accidentalState();
            provisionalStamp.restore();

            var restampedLine = restampedNote.requireParentLine();
            restampedLine.applyChange(
                AccidentalRestamp.stamping(restampedLine, restampedNote, decided),
                () -> restampedNote.restoreAccidentalState(decided)
            );
        }

        line.repairNeighborsAfterUntrackedInsertion(index);
    }

    /**
     * Leaves the song as it was before the insertion, accidental states included, and leaves no
     * undo step.
     */
    public void abort() {
        var song = line.getSong();
        song.withoutMutationTracking(() -> line.removeElement(index));
        song.setProvisionalInsertion(null);

        // The suspended removal ran no chain walk either, so the notes the landing restamped are
        // walked back the same way.
        AccidentalChain.walk(song, ChainEdit.removed(new Cursor(line.index(), index), List.of(note)))
            .forEach(AccidentalChain.Restamp::stamp);
    }
}
