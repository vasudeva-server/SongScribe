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
     * The word gaps are filled first and unreported, because a file stores no lyric on a note
     * inside a word, and every repair after them reads a word by its carriers. The grace-note
     * glissando stage runs next, before the terminal stage can add a barline
     * after the last line's last element, because the grace-note repairs after it read the host
     * of every paired grace note. The terminal stage runs after the placements, so a span on a final barline it removes, or
     * on a last element it replaces, is judged by the span sweep and reported. The lyric repairs
     * come next: the ending of the chains at a repeat, the ending of a word and the stopping of a
     * melisma at the song's end, the shortening of a melisma that stops on a paired grace note, and
     * last the grace-host melisma repair. The chain repairs come first because each can stop a
     * melisma on a paired grace note, which the shortening then moves to the lyric before it. The
     * grace-host repair is last because it moves a host's syllable only onto an empty grace note,
     * and because it gives a word-final syllable on a paired grace note its melisma over the host,
     * which an ended word can need. The breath-mark
     * stage precedes the leading-bar stage, because a breath mark that stands first is removed and
     * can leave a barline first. The redundant-mark removal follows every stage that removes an
     * element, because a removed element can hold a mark. The final accidental stamp is last,
     * because every removal changes what the chain walk reads.
     */
    void repair() {
        var lines = song.getLines();
        lines.forEach(Line::fillWordGaps);

        GraceGlissandoLoadPass.run(song);
        TerminalLoadPass.run(song);

        repairLyricsReported(lines, () -> lines.forEach(Line::endChainsAtRepeats), RecordedChange::lyricChainsEnded);

        if (!lines.isEmpty()) {
            var lastLine = lines.getLast();
            repairLyricsReported(lines, lastLine::endWordsAtSongEnd, RecordedChange::songEndWordEnded);
            repairLyricsReported(lines, lastLine::stopMelismasAtSongEnd, RecordedChange::songEndMelismaStopped);
        }

        repairLyricsReported(
            lines, () -> lines.forEach(Line::endMelismasBeforePairedGraceNotes), RecordedChange::melismasShortened);
        lines.forEach(Line::repairGraceHostMelismas);

        BreathMarkLoadPass.run(song);
        LeadingBarLoadPass.run(song);
        RedundantMarks.removeAll(song);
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

    private static List<Map<Song.Script, Lyric>> lyricsOf(Line line) {
        var lyrics = new ArrayList<Map<Song.Script, Lyric>>();

        for (var index = 0; index < line.elementCount(); index++) {
            lyrics.add(line.getElement(index).getLyrics());
        }

        return lyrics;
    }
}
