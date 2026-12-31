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

package songscribe.layout;

import java.awt.Font;
import java.util.List;

import songscribe.dom.Line;
import songscribe.dom.LyricChain;
import songscribe.dom.LyricEdit;
import songscribe.dom.LyricPosition;
import songscribe.dom.ProjectedLine;
import songscribe.dom.ProjectedSong;
import songscribe.dom.ProvisionalStamps;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.font.FontKey;

/**
 * Answers "will the lyrics still fit?", so that a wider lyric or a new lyrics font can be refused
 * <em>before</em> it is written to the model. A line that it finds room on is one that the layout
 * can always place.
 */
public final class LyricFitCalculator {

    private LyricFitCalculator() {
    }

    /**
     * An empty line always fits.
     */
    public static boolean lineFits(Line line, LyricMeasurement lyricMeasurement) {
        return fits(ProjectedSong.asItStands(line.getSong()).projectedLine(line), lyricMeasurement);
    }

    private static boolean fits(ProjectedLine projectedLine, LyricMeasurement lyricMeasurement) {
        return MeasuredLine.from(projectedLine, lyricMeasurement).fits();
    }

    /**
     * Whether {@code candidate} can replace the lyrics font of {@code song}.
     *
     * <p><strong>A line that already overflows never refuses the change</strong>, so that a
     * narrower font stays reachable from a document that is already broken.
     *
     * @param script the script that the lyrics are measured in
     * @return {@code false} exactly when a line that fits with the lyrics font of the song, as
     *     {@link #lineFits} answers, does not fit with {@code candidate}
     */
    public static boolean fontFits(Song song, Script script, Font candidate) {
        if (candidate.equals(song.getFonts().getFont(FontKey.LYRICS))) {
            return true;
        }

        var currentMeasurement = LyricMeasurement.of(song, script);
        var candidateMeasurement = LyricMeasurement.of(candidate, script);
        var projectedSong = ProjectedSong.asItStands(song);

        for (var i = 0; i < projectedSong.lineCount(); i++) {
            var projectedLine = projectedSong.run(i);

            // Probe the candidate first: almost every real change fits, and a line that fits the
            // candidate needs no second measurement.
            if (fits(projectedLine, candidateMeasurement)) {
                continue;
            }

            if (fits(projectedLine, currentMeasurement)) {
                return false;
            }
        }

        return true;
    }

    /**
     * A line that overflows before the edit never refuses it, so that the user can still shorten a
     * syllable to recover.
     *
     * @param position the element that the edit is made on
     * @param edit     in the script that is measured; one that {@link LyricChain#commit} refuses
     *                 changes nothing, so it fits
     * @return {@link EditFitGate.Verdict.EditedLineFull} with the line of {@code position} when that
     *     line fits before the edit and not after it; otherwise
     *     {@link EditFitGate.Verdict.OtherLineFull} when that is true of another line; otherwise
     *     {@link EditFitGate.Verdict.Fits}
     */
    public static EditFitGate.Verdict judge(
        LyricPosition<Line> position, LyricEdit edit, LyricMeasurement lyricMeasurement) {

        var filledLines = fullLinesAfter(position, edit, lyricMeasurement).stream()
            .filter(line -> lineFits(line, lyricMeasurement))
            .toList();

        if (filledLines.isEmpty()) {
            return new EditFitGate.Verdict.Fits();
        }

        return filledLines.contains(position.run())
            ? new EditFitGate.Verdict.EditedLineFull(position.run())
            : new EditFitGate.Verdict.OtherLineFull();
    }

    /**
     * The accidentals that the edit gives the notes are off them again when this returns, so the caller
     * can measure the lines as they are now.
     */
    private static List<Line> fullLinesAfter(
        LyricPosition<Line> position, LyricEdit edit, LyricMeasurement lyricMeasurement) {

        var script = lyricMeasurement.script();
        var settledSong = ProjectedSong.afterLyricEdit(position, script, edit);

        try (var _ = new ProvisionalStamps(settledSong.walk())) {
            return settledSong.linesWithChangedLyrics(script).stream()
                .filter(projectedLine -> !fits(projectedLine, lyricMeasurement))
                .map(ProjectedLine::line)
                .toList();
        }
    }
}
