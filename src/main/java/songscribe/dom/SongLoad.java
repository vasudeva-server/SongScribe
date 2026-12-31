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

/**
 * The one runner of a load: the whole of turning what a file reader builds into a song ready to
 * open for editing, with the report of every change the load made to what the file said.
 */
public final class SongLoad {

    /**
     * What a reader does in a load: build the raw song from its file.
     *
     * @param <X> a checked exception the reader throws on a file it cannot read
     * @param <Y> a second checked exception the reader throws on a file it cannot read
     */
    @FunctionalInterface
    public interface SongBuild<X extends Exception, Y extends Exception> {

        /**
         * @param song empty, and in a load
         * @return each mark on a line of {@code song}
         */
        PendingMarks build(Song song) throws X, Y;
    }

    /**
     * A loaded song that is not yet open for editing, with the report of what the load changed.
     * Only {@link SongLoad#run} makes one, so the song has passed every load stage, and the report
     * is the report of that load.
     */
    public static final class LoadedSong {

        private final Song song;

        private final ChangeReport report;

        private LoadedSong(Song song, ChangeReport report) {
            this.song = song;
            this.report = report;
        }

        public ChangeReport report() {
            return report;
        }

        public LineWidth lineWidth() {
            return song.getLineWidth();
        }

        /**
         * Must be called at most one time.
         *
         * @invariant the song is open for editing: an edit to it reaches {@code listener}
         */
        public Song openForEditing(EditListener listener) {
            song.openForEditing(listener);
            return song;
        }
    }

    private SongLoad() {
    }

    /**
     * @invariant the report holds every change that {@code build} and the load stages reported
     *     through {@link Song#report}, in the order reported
     * @invariant the song has at least one line: when {@code build} adds none, the song has one empty
     *     line, and the report has no entry for it
     * @invariant the load records nothing for undo
     * @invariant each note whose offset {@code offsetLimits} limits holds the limited
     *     offset, and the report has one {@link ChangeHeading#NOTE_POSITIONS_CHANGED} entry for it,
     *     naming the note; the report has no such entry for any other note
     * @invariant no element between the two ends of a hairpin has a text dynamic, and the report
     *     has one {@link ChangeHeading#DYNAMICS_REMOVED} entry with
     *     {@link ChangeReason.General#DYNAMIC_INSIDE_HAIRPIN} for each dynamic the load removed
     *     for that reason
     * @invariant no tuplet holds a bar, a repeat or a breath mark inside it, or a tempo change or a
     *     beat change after its first element, and the report has one entry for each that the load
     *     removed
     * @invariant when {@code build} answers {@link PendingMarks.LineStartMarks#NOT_STATED}, one line of
     *     the lyric text begins on each line behind the opening of the song that can hold a line start:
     *     at the first note that can start one, or at the first of the rests with which the line leads up
     *     to that note ({@link LineStarts#markDefaults})
     * @invariant the line starts and the barlines in front of them are as {@link LineStarts} states,
     *     and the report has no entry for a line start that the load added or dropped for that, nor for
     *     a barline that it added
     * @throws X when {@code build} throws it
     * @throws Y when {@code build} throws it
     * @throws RefusedSongException a {@link StrandedKeyChangeException} when the song
     *     {@code build} built holds a key change that restates the key already in effect; a
     *     {@link SamePitchGracePairException} when a glissando joins a grace note to a note of the
     *     same pitch; a {@link ConflictingHostSyllableException} when the host of a paired grace note holds a
     *     syllable, in a script in which the grace note holds a syllable or a melisma that does not
     *     stop there; and a {@link SpeedOutOfRangeException} when a speed in the song is out of range
     *     once the load stages have removed every mark that the song cannot keep
     */
    public static <X extends Exception, Y extends Exception> LoadedSong run(
        StoredLayout storedLayout, NoteOffsetLimits offsetLimits, SongBuild<X, Y> build)
        throws X, Y, RefusedSongException {
        var load = Song.newInLoad(storedLayout);
        var song = load.song();

        new RawLoad(song, build.build(song)).settle().stamp().place().repair().limitOffsets(offsetLimits);

        return new LoadedSong(song, load.buildReport());
    }

    /**
     * A load whose song is as its reader built it, with the marks the reader left for the load to
     * place.
     */
    private record RawLoad(Song song, PendingMarks marks) {

        /**
         * Precedes every load stage, because the stranding check of
         * {@link KeyInheritance#settleAfterParsing} judges the song as the file wrote it. Example:
         * line 0 is in G, and the file starts with a barline and a key change to G. If
         * {@link SongStartRule#removeLeadingBars} ran first, it would remove that pair, and the file
         * would be accepted.
         */
        KeyedLoad settle() throws StrandedKeyChangeException {
            if (song.lineCount() == 0) {
                new LineDraft(song).place();
            }

            song.keyInheritance().settleAfterParsing();
            return new KeyedLoad(song, marks);
        }
    }

    /**
     * A load in which every inherited key is settled, and the marks are not yet placed.
     */
    private record KeyedLoad(Song song, PendingMarks marks) {

        StampedLoad stamp() {
            song.stampAccidentalsAfterParsing();
            return new StampedLoad(song, marks);
        }
    }

    /**
     * A load in which every note holds a stamped accidental, and the marks are not yet placed.
     */
    private record StampedLoad(Song song, PendingMarks marks) {

        /**
         * The ties are placed in a phase after the stamp, because {@link Tie#judge} compares the
         * sounding alteration of the two notes, which a bare note has only once stamped.
         *
         * <p>The tie placement precedes the beam placement: {@link Beam#spanning} refuses a beam over a
         * tied pair, so a file that beams two tied notes loses the beam and keeps the tie, as
         * {@link Tie}'s class invariant requires. In the other order nothing removes the beam,
         * because {@link TieRule} runs only when a bracket closes, and a load closes none.
         *
         * <p>The marks end here. A mark names its endpoints as element instances, and the later
         * stages remove and replace elements.
         */
        PlacedLoad place() {
            TupletLoadPass.run(song, marks.tuplets());
            SpanLoadPass.runEndings(song, marks.endings());
            SpanLoadPass.run(song, marks.hairpins());
            TieLoadPass.run(song, marks.ties());
            SpanLoadPass.run(song, marks.beams());
            SpanLoadPass.run(song, marks.trills());
            return new PlacedLoad(song, marks.lineStartMarks());
        }
    }

    /**
     * A load in which every mark the file carried is placed or reported, and the repairs that remove
     * and replace elements have not run.
     */
    private record PlacedLoad(Song song, PendingMarks.LineStartMarks lineStartMarks) {

        /**
         * The order has these reasons:
         * <ul>
         *   <li>The attachments that an element cannot hold are removed first, because a stage that
         *       removes or replaces an element takes its attachments with it and does not report
         *       them.</li>
         *   <li>The glissando stage precedes the terminal stage, because the removal of a final
         *       barline can put a note behind a glissando that the file leads to the barline.</li>
         *   <li>The glissando stage precedes the lyric stage, because a grace note that has a
         *       glissando is paired with the element after it, and the lyric stage reads the pair: it
         *       gives a host no carrier of a word, it repairs the lyrics of grace note and host
         *       together, and it refuses a pair whose lyrics conflict. A glissando that a repair
         *       removes is no reason to refuse the file.</li>
         *   <li>The bars and breath marks inside a tuplet are removed after the marks are placed,
         *       because a pending ending or hairpin names its ends as element instances, and after the
         *       glissando stage, because the removal can put a note behind a glissando that the file
         *       leads to a barline.</li>
         *   <li>That removal precedes the lyric stage, because the lyric stage ends a word at each
         *       repeat.</li>
         *   <li>The terminal stage runs after the placements, so a span on a final barline it removes,
         *       or on a last element it replaces, is judged by the span sweep and reported.</li>
         *   <li>The breath-mark stage precedes the leading-bar stage, because a breath mark that stands
         *       first is removed and can leave a barline first.</li>
         *   <li>The line starts are settled after the lyric stage, because they are judged by the
         *       syllables that it leaves, and after every stage that removes an element, because a
         *       removal can take the bar in front of a line start. They are settled before the
         *       final accidental stamp, because the chain walk judges what stands behind a bar, and the
         *       settlement adds barlines.</li>
         *   <li>The dynamics under a hairpin and the fermatas inside a tuplet are removed after every
         *       stage that removes or replaces an element, because such a change can move the ends of
         *       a hairpin or remove a tuplet, and a fermata stays when its tuplet is gone.</li>
         *   <li>The metronome marks are settled after every stage that removes an element, because a
         *       removal can leave a mark on the song's first element. The speeds are judged there and
         *       not before, because a mark that a repair removes is no reason to refuse the file.</li>
         *   <li>The final accidental stamp is last, because every removal changes what the chain walk
         *       reads.</li>
         * </ul>
         */
        RepairedLoad repair()
            throws SamePitchGracePairException, ConflictingHostSyllableException, SpeedOutOfRangeException {
            AttachmentLoadPass.run(song);
            GlissandoLoadPass.run(song);
            TupletContentLoadPass.run(song);
            TerminalLoadPass.run(song);
            LyricLoadPass.repair(song);
            BreathMarkLoadPass.run(song);
            SongStartRule.removeLeadingBars(song);

            if (lineStartMarks == PendingMarks.LineStartMarks.NOT_STATED) {
                LineStarts.markDefaults(song);
            }

            LineStarts.settle(song.getLines(), LineStarts.Before.NONE, ElementSuccessors.none());

            for (var line : song.getLines()) {
                SpanAttachmentRule.removeForbiddenAttachments(song, line);
            }

            var outOfRange = MetronomeMarks.settle(song);

            if (outOfRange != null) {
                throw new SpeedOutOfRangeException(outOfRange);
            }

            song.stampAccidentalsAfterParsing();
            return new RepairedLoad(song);
        }
    }

    /**
     * A load in which every repair has run, so each line holds the elements, the accidentals and the
     * lyrics that it opens with.
     */
    private record RepairedLoad(Song song) {

        /**
         * Runs last, because the limit depends on the spacing of the whole line, which every removal
         * and every accidental changes.
         */
        void limitOffsets(NoteOffsetLimits offsetLimits) {
            for (var limited : offsetLimits.limitedOffsets(song)) {
                var note = limited.note();
                song.report(RecordedChange.noteMovedBack(note, limited.cause()));
                note.line().write(note.element(), new ElementWrite.SetUserXOffset(limited.offset()));
            }
        }
    }
}
