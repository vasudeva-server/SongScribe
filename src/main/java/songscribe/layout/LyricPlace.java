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
            return widestPairReachSs(host, syllable -> -syllable.leftOffsetSs());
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

                return syllable.rightInkSs() - hostOriginSs;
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

    /** Whether a hyphen or a melisma line runs on from the syllable past this place. */
    private boolean opensConnector() {
        return leavesMelismaOpen()
            || textColumn.getLyric() instanceof Lyric.Syllable syllable
                && syllable.end().continuesWord();
    }

    /**
     * A hyphen or a melisma line that runs on into the next line stops in front of the barline before
     * a cautionary key signature, whether the cautionary or the music draws that barline, so its
     * minimum length must fit there.
     *
     * @return the least distance from the origin of the place's last column to that barline, or 0 when
     *         the syllable opens no such mark
     */
    double minDistanceToCautionaryBarLineSs() {
        return opensConnector()
            ? rightReachSs() + gapToLineExitSs() + LineCrossingLimits.CAUTIONARY_GAP_SS
            : 0;
    }

    /**
     * The least gap from the lyric to where its marks stop at the end of a line. It holds the
     * minimum length of a melisma that runs on into the next line.
     */
    double gapToLineExitSs() {
        return leavesMelismaOpen()
            ? Math.max(gapAfterSs(), LyricWidths.MIN_MELISMA_LENGTH_SS)
            : gapAfterSs();
    }

    /**
     * @param unionWidthSs from the origin of the grace note to the right edge of the host's notehead
     */
    GraceSyllable graceSyllable(double unionWidthSs) {
        return new GraceSyllable(
            textColumn.getLyricTextWidthSs(),
            textColumn.getLyricTextFirstGraphemeWidthSs(),
            textColumn.getNoteheadWidthSs(),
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
        ToDoubleFunction<? super GraceSyllable> reachSs) {

        var hostNoteheadWidthSs = hostColumn.getNoteheadWidthSs();
        var narrowestUnionSs = hostNoteheadWidthSs
            + HorizontalSpacingCalculator.calculateMinimumPairDistanceSs(textColumn, hostColumn);
        var widestUnionSs = hostNoteheadWidthSs
            + HorizontalSpacingCalculator.naturalGraceHostDistanceSs(textColumn, hostColumn);
        var unionsPastRuleLimitsSs = graceSyllable(widestUnionSs)
            .ruleLimitsSs()
            .map(Math::nextUp)
            .filter(unionSs -> unionSs >= narrowestUnionSs && unionSs <= widestUnionSs);
        var widestReachSs = DoubleStream
            .concat(DoubleStream.of(narrowestUnionSs, widestUnionSs), unionsPastRuleLimitsSs)
            .map(unionSs -> reachSs.applyAsDouble(graceSyllable(unionSs)))
            .max()
            .orElseThrow();

        return Math.max(0, widestReachSs);
    }

    /**
     * The syllable of a paired grace note and its host, which are one unioned column for lyric
     * layout. A pair that carries its own melisma ({@link PairMelisma#CARRIED}) draws an extender
     * at least {@link LyricWidths#MIN_MELISMA_LENGTH_SS} long past the syllable.
     *
     * @param firstGraphemeWidthSs measured in the font the syllable is drawn in
     * @param noteheadWidthSs      of the grace note
     * @param unionWidthSs         from the grace note's origin to the right edge of the host's
     *                             notehead; neither the host's flag nor its dots widen it
     */
    record GraceSyllable(
        double syllableWidthSs,
        double firstGraphemeWidthSs,
        double noteheadWidthSs,
        double unionWidthSs,
        PairMelisma pairMelisma
    ) {

        /**
         * Negative when the syllable starts left of the grace notehead.
         * <ul>
         *   <li>syllable narrower than the grace notehead → center the whole syllable on the
         *       notehead;
         *   <li>syllable alone spanning the union → the melisma is not drawn at all
         *       ({@link #spansUnion}), so center the syllable on the union;
         *   <li>syllable plus melisma within the union → center the syllable's <em>first
         *       grapheme</em> on the notehead;
         *   <li>syllable plus melisma wider than the union → center the two together on the union.
         * </ul>
         */
        double leftOffsetSs() {
            if (syllableWidthSs < noteheadWidthSs) {
                return (noteheadWidthSs - syllableWidthSs) / 2;
            }

            if (spansUnion()) {
                return -(syllableWidthSs - unionWidthSs) / 2;
            }

            var contentWidthSs = contentWidthSs();

            if (contentWidthSs <= unionWidthSs) {
                return (noteheadWidthSs - firstGraphemeWidthSs) / 2;
            }

            return -(contentWidthSs - unionWidthSs) / 2;
        }

        /**
         * From the grace note's origin. It counts the melisma's <em>minimum</em> length, not the
         * host notehead it prefers to end at, since {@link LyricLayoutBuilder} clamps an extender
         * back off a following syllable.
         */
        double rightInkSs() {
            var syllableEndSs = leftOffsetSs() + syllableWidthSs;

            if (pairMelisma == PairMelisma.NONE || spansUnion()) {
                return syllableEndSs;
            }

            return syllableEndSs + LyricWidths.MIN_MELISMA_LENGTH_SS;
        }

        /**
         * A syllable at least as wide as the whole union already ends at or past the host's notehead
         * right edge, so the pair's melisma is not drawn. The melisma stays in the model.
         */
        boolean spansUnion() {
            return syllableWidthSs >= unionWidthSs;
        }

        /**
         * The union widths past which {@link #leftOffsetSs} places the lyric by another rule.
         * Between two of them the lyric never reaches farther past either end of the pair as the
         * union widens. Just past one of them it can.
         */
        DoubleStream ruleLimitsSs() {
            return DoubleStream.of(syllableWidthSs, contentWidthSs());
        }

        /** The syllable, with the least length of the melisma that the pair carries. */
        private double contentWidthSs() {
            return pairMelisma == PairMelisma.CARRIED
                ? syllableWidthSs + LyricWidths.MIN_MELISMA_LENGTH_SS
                : syllableWidthSs;
        }
    }
}
