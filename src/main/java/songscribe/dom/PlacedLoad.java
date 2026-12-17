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
import java.util.List;
import java.util.Map;
import java.util.function.Function;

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
     *   <li>The chain repairs, which end the chains at a repeat and the words and melismas at the
     *       song's end, precede the shortening of a melisma that stops on a paired grace note,
     *       because each can stop a melisma on a paired grace note, which the shortening then moves
     *       to the lyric before it.</li>
     *   <li>The grace-host melisma repair is the last lyric repair, because it moves a host's
     *       syllable only onto an empty grace note, and because it gives a word-final syllable on a
     *       paired grace note its melisma over the host, which an ended word can need.</li>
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

        var lines = song.getLines();
        lines.forEach(Line::fillWordGaps);

        GlissandoLoadPass.run(song);
        TerminalLoadPass.run(song);

        repairLyricsReported(lines, () -> lines.forEach(Line::endChainsAtRepeats), RecordedChange::lyricChainsEnded);

        var lastLine = lines.getLast();
        repairLyricsReported(lines, lastLine::endWordsAtSongEnd, RecordedChange::songEndWordEnded);
        repairLyricsReported(lines, lastLine::stopMelismasAtSongEnd, RecordedChange::songEndMelismaStopped);

        repairLyricsReported(
            lines, () -> lines.forEach(Line::endMelismasBeforePairedGraceNotes), RecordedChange::melismasShortened);
        lines.forEach(Line::repairGraceHostMelismas);

        BreathMarkLoadPass.run(song);
        LeadingBarLoadPass.run(song);

        var outOfRange = MetronomeMarks.settle(song);

        if (outOfRange != null) {
            throw new SpeedOutOfRangeException(outOfRange);
        }

        song.stampAccidentalsAfterParsing();
    }

    /**
     * A lyric repair can rewrite a chain on a neighboring line, such as a chain settled at a
     * repeat that stands first or last on its line, so the lines whose lyrics changed are found by
     * comparing the whole song before and after.
     */
    private void repairLyricsReported(List<Line> lines, Runnable repair, Function<Line, RecordedChange> changeOn) {
        var before = lines.stream().map(PlacedLoad::lyricsOf).toList();
        repair.run();

        for (var i = 0; i < lines.size(); i++) {
            var line = lines.get(i);

            if (!lyricsOf(line).equals(before.get(i))) {
                song.report(changeOn.apply(line));
            }
        }
    }

    private static List<Map<Script, Lyric>> lyricsOf(Line line) {
        var lyrics = new ArrayList<Map<Script, Lyric>>();

        for (var index = 0; index < line.elementCount(); index++) {
            lyrics.add(line.getElement(index).getLyrics());
        }

        return lyrics;
    }
}
