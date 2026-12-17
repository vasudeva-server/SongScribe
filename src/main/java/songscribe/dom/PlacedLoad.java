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
 * The last phase of a load: every mark the file carried is placed or reported, and the repairs
 * that remove and replace elements have not run.
 */
record PlacedLoad(Song song) {

    /**
     * The order has these reasons:
     * <ul>
     *   <li>The attachments that an element cannot hold are removed first, because a stage that
     *       removes or replaces an element takes its attachments with it and does not report
     *       them.</li>
     *   <li>The word gaps are filled next and unreported, because a file stores no lyric on a note
     *       inside a word, and each repair after them then starts from lyrics that hold the rule
     *       that {@link LyricChain} states for the notes of a word.</li>
     *   <li>The glissando stage precedes the terminal stage, because the removal of a final barline
     *       can put a note behind a glissando that the file leads to the barline. It precedes the
     *       lyric repairs, because they read the host of every paired grace note.</li>
     *   <li>The terminal stage runs after the placements, so a span on a final barline it removes,
     *       or on a last element it replaces, is judged by the span sweep and reported.</li>
     *   <li>The breath-mark stage precedes the leading-bar stage, because a breath mark that stands
     *       first is removed and can leave a barline first.</li>
     *   <li>The metronome marks are settled after every stage that removes an element, because a
     *       removal can leave a mark on the song's first element. The speeds are judged there and
     *       not before, because a mark that a repair removes is no reason to refuse the file.</li>
     *   <li>The final accidental stamp is last, because every removal changes what the chain walk
     *       reads.</li>
     * </ul>
     */
    void repair() throws SpeedOutOfRangeException {
        AttachmentLoadPass.run(song);
        LyricLoadPass.fillWordGaps(song);
        GlissandoLoadPass.run(song);
        TerminalLoadPass.run(song);
        LyricLoadPass.repair(song);
        BreathMarkLoadPass.run(song);
        SongStartRule.removeLeadingBars(song);

        var outOfRange = MetronomeMarks.settle(song);

        if (outOfRange != null) {
            throw new SpeedOutOfRangeException(outOfRange);
        }

        song.stampAccidentalsAfterParsing();
    }
}
