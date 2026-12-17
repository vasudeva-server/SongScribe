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
 * Gives the lyrics of a loaded song the form that {@link LyricChain} and {@link GracePairLyrics}
 * state for an edited song.
 */
final class LyricLoadPass {

    private LyricLoadPass() {
    }

    /**
     * Reports nothing, because a file stores no lyric on a note inside a word.
     */
    static void fillWordGaps(Song song) {
        song.getLines().forEach(Line::fillWordGaps);
    }

    /**
     * The order has these reasons:
     * <ul>
     *   <li>The chain repairs, which end the chains at a repeat and the words and melismas at the
     *       song's end, precede the shortening of a melisma that stops on a paired grace note,
     *       because each can stop a melisma on a paired grace note, which the shortening then moves
     *       to the lyric before it.</li>
     *   <li>The grace-host melisma repair is last, because it moves a host's syllable only onto an
     *       empty grace note, and because it gives a word-final syllable on a paired grace note its
     *       melisma over the host, which an ended word can need.</li>
     * </ul>
     */
    static void repair(Song song) {
        var lines = song.getLines();
        repairReported(song, () -> lines.forEach(Line::endChainsAtRepeats), RecordedChange::lyricChainsEnded);

        var lastLine = lines.getLast();
        repairReported(song, lastLine::endWordsAtSongEnd, RecordedChange::songEndWordEnded);
        repairReported(song, lastLine::stopMelismasAtSongEnd, RecordedChange::songEndMelismaStopped);

        repairReported(
            song, () -> lines.forEach(Line::endMelismasBeforePairedGraceNotes), RecordedChange::melismasShortened);
        lines.forEach(Line::repairGraceHostMelismas);
    }

    /**
     * A lyric repair can rewrite a chain on a neighboring line, such as a chain settled at a
     * repeat that stands first or last on its line, so the lines whose lyrics changed are found by
     * comparing the whole song before and after.
     */
    private static void repairReported(Song song, Runnable repair, Function<Line, RecordedChange> changeOn) {
        var lines = song.getLines();
        var before = lines.stream().map(LyricLoadPass::lyricsOf).toList();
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
