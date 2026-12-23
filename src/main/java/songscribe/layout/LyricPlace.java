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

import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.stream.DoubleStream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.GracePairLyrics;
import songscribe.dom.GracePairLyrics.PairMelisma;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;

/**
 * The place on a line of one syllable, of the "?" of a missing one, or of no lyric text at all. It
 * is one column, or a paired grace note and its host, which share the syllable that the grace note
 * holds. A grace note with no glissando, or with no column after it, is an ordinary note here, and
 * so is the note after it.
 *
 * @param textColumn the column that holds the lyric text, if there is any
 * @param host       the host when {@code textColumn} is a paired grace note, and {@code null} when
 *                   the place is one column
 */
record LyricPlace(ElementColumn textColumn, @Nullable ElementColumn host) {

    static LyricPlace endingAt(List<ElementColumn> columns, int index) {
        return index > 0 && isPairAt(columns, index - 1)
            ? new LyricPlace(columns.get(index - 1), columns.get(index))
            : new LyricPlace(columns.get(index), null);
    }

    static LyricPlace startingAt(List<ElementColumn> columns, int index) {
        return new LyricPlace(
            columns.get(index),
            isPairAt(columns, index) ? columns.get(index + 1) : null);
    }

    private static boolean isPairAt(List<ElementColumn> columns, int index) {
        return index + 1 < columns.size()
            && columns.get(index).getElement() instanceof NoteElement note
            && note.isPairedGraceNote();
    }

    boolean isPair() {
        return host != null;
    }

    /** Whether a "?" stands here in place of a syllable. */
    boolean isLyricMissing() {
        return textColumn.isLyricMissing();
    }

    /** Whether a syllable, or the "?" of a missing one, stands here. */
    boolean hasLyricText() {
        return textColumn.hasLyricText();
    }

    /**
     * How far the lyric reaches left of the origin of the place's first column. Negative for a
     * syllable narrower than its notehead, but never for a pair or for the "?" of a missing lyric, so
     * a "?" makes no gap smaller than the gap is without it.
     */
    double leftReachSs() {
        if (host != null) {
            return widestPairReachSs(host, syllable ->
                -HorizontalSpacingCalculator.graceLyricLeftOffsetSs(syllable, textColumn));
        }

        if (!hasLyricText()) {
            return 0;
        }

        var reachSs = (textColumn.getLyricTextWidthSs() - textColumn.getNoteheadWidthSs()) / 2;

        return isLyricMissing() ? Math.max(0, reachSs) : reachSs;
    }

    /**
     * How far the lyric reaches right of the origin of the place's last column. For a pair, this
     * includes the least length of a melisma that the host ends.
     */
    double rightReachSs() {
        if (host != null) {
            var hostNoteheadWidthSs = host.getNoteheadWidthSs();

            return widestPairReachSs(host, syllable -> {
                var hostOriginSs = syllable.unionWidthSs() - hostNoteheadWidthSs;

                return HorizontalSpacingCalculator.graceLyricRightInkSs(syllable, textColumn) - hostOriginSs;
            });
        }

        return hasLyricText()
            ? (textColumn.getLyricTextWidthSs() + textColumn.getNoteheadWidthSs()) / 2
            : 0;
    }

    /** The least gap from the lyric to the next one. */
    double gapAfterSs() {
        return textColumn.getMinGapToNextSyllableSs();
    }

    /** Whether the syllable starts a melisma that runs on past this place. */
    boolean leavesMelismaOpen() {
        return textColumn.getLyric() instanceof Lyric.Syllable syllable
            && syllable.sustainsMelisma()
            && pairMelisma() == PairMelisma.NONE;
    }

    /**
     * @param unionWidthSs from the origin of the grace note to the right edge of the host's notehead
     */
    HorizontalSpacingCalculator.GraceSyllable graceSyllable(double unionWidthSs) {
        return new HorizontalSpacingCalculator.GraceSyllable(
            textColumn.getLyricTextWidthSs(),
            textColumn.getLyricTextFirstGraphemeWidthSs(),
            unionWidthSs,
            pairMelisma());
    }

    /** Read off the columns, so the melisma belongs to the script the syllable widths were measured for. */
    private PairMelisma pairMelisma() {
        return host == null
            ? PairMelisma.NONE
            : new GracePairLyrics(textColumn.getLyric(), host.getLyric()).pairMelisma();
    }

    /**
     * The room for a lyric is reserved before the line is solved, but where the lyric of a pair is
     * drawn depends on the distance that the solve leaves between the two notes. So the reach is the
     * largest at any distance the solve can leave. The closest and the farthest distance are not
     * enough: the reach falls as the notes move apart, but it can rise again just past each distance
     * where the lyric is placed by another rule.
     */
    private double widestPairReachSs(
        ElementColumn hostColumn,
        ToDoubleFunction<? super HorizontalSpacingCalculator.GraceSyllable> reachSs) {

        var hostNoteheadWidthSs = hostColumn.getNoteheadWidthSs();
        var narrowestUnionSs = hostNoteheadWidthSs
            + HorizontalSpacingCalculator.calculateMinimumPairDistanceSs(textColumn, hostColumn);
        var widestUnionSs = hostNoteheadWidthSs
            + HorizontalSpacingCalculator.naturalGraceHostDistanceSs(textColumn, hostColumn);
        var unionsPastRuleLimitsSs = HorizontalSpacingCalculator
            .graceLyricRuleLimitsSs(textColumn.getLyricTextWidthSs(), pairMelisma())
            .map(Math::nextUp)
            .filter(unionSs -> unionSs >= narrowestUnionSs && unionSs <= widestUnionSs);
        var widestReachSs = DoubleStream
            .concat(DoubleStream.of(narrowestUnionSs, widestUnionSs), unionsPastRuleLimitsSs)
            .map(unionSs -> reachSs.applyAsDouble(graceSyllable(unionSs)))
            .max()
            .orElseThrow();

        return Math.max(0, widestReachSs);
    }
}
