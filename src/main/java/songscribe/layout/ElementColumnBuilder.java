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

import java.util.ArrayList;
import java.util.List;

import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.ProjectedLine;
import songscribe.dom.Script;
import songscribe.dom.StaffElementRun;

/**
 * Builds the {@link ElementColumn}s of elements, with their lyrics measured in the font and script
 * of one {@link LyricMeasurement}.
 */
public class ElementColumnBuilder {

    private final LyricFontMetrics lyricFontMetrics;
    private final Script script;

    public ElementColumnBuilder(LyricMeasurement lyricMeasurement) {
        lyricFontMetrics = lyricMeasurement.metrics();
        script = lyricMeasurement.script();
    }

    public LineColumns buildColumns(Line line) {
        return LineColumns.of(line, this);
    }

    ElementColumn columnAt(Line line, int index) {
        return new ElementColumn(
            measuredElementAt(line, index, line.getRunningKey()),
            line.linePlaceAt(index),
            lyricSlotAt(line, index),
            line.spanRegistry().findBeamJoining(index),
            lyricFontMetrics.widths());
    }

    public List<ElementColumn> buildColumns(ProjectedLine projectedLine) {
        var elementCount = projectedLine.elementCount();
        var startKey = projectedLine.startKey();
        var columns = new ArrayList<ElementColumn>(elementCount);

        for (var i = 0; i < elementCount; i++) {
            columns.add(new ElementColumn(
                measuredElementAt(projectedLine, i, startKey),
                projectedLine.linePlaceAt(i),
                lyricSlotAt(projectedLine, i),
                projectedLine.beamJoining(i),
                lyricFontMetrics.widths()));
        }

        return columns;
    }

    private static ElementColumn.MeasuredElement measuredElementAt(StaffElementRun run, int index, Key startKey) {
        return new ElementColumn.MeasuredElement(run.getElement(index), run.glyphWidthSs(index, startKey));
    }

    private ElementColumn.LyricSlot lyricSlotAt(StaffElementRun run, int index) {
        return switch (run.lyricAt(index, script)) {
            case Lyric.Syllable syllable -> new ElementColumn.MeasuredSyllable(
                syllable,
                lyricFontMetrics.syllableWidthSs(syllable.text()),
                lyricFontMetrics.firstGraphemeWidthSs(syllable.text()));
            case Lyric.Carrier carrier -> new ElementColumn.CarriedLyric(carrier);
            case null -> run.isSyllableMissingAt(index, script)
                ? new ElementColumn.MissingLyric(lyricFontMetrics.placeholderWidthSs())
                : new ElementColumn.NoLyric();
        };
    }
}
