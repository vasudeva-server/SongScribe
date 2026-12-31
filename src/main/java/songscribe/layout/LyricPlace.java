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
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.GracePairLyrics;
import songscribe.dom.GracePairLyrics.PairMelisma;
import songscribe.dom.LinePlace;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.engraving.LyricMetrics;

/**
 * The place on a line of one syllable, of the "?" of a missing one, or of no lyric text at all. It
 * is one column, or a paired grace note and its host, which share the syllable that the grace note
 * holds. A grace note with no glissando, or with no column after it, is an ordinary note here, and
 * so is the note after it.
 *
 * <p>A place takes room in the lyric row when it holds lyric text, or when its column is a rest, because
 * lyric text never stands under a rest. The room of a rest is its note column, its dots included.
 */
sealed interface LyricPlace {

    static LyricPlace endingAt(List<ElementColumn> columns, int index) {
        return index > 0 && isPairAt(columns, index - 1)
            ? new GracePair(columns.get(index - 1), columns.get(index))
            : new OneColumn(columns.get(index));
    }

    static LyricPlace startingAt(List<ElementColumn> columns, int index) {
        return isPairAt(columns, index)
            ? new GracePair(columns.get(index), columns.get(index + 1))
            : new OneColumn(columns.get(index));
    }

    private static boolean isPairAt(List<ElementColumn> columns, int index) {
        return index + 1 < columns.size()
            && columns.get(index).getElement() instanceof NoteElement note
            && note.isPairedGraceNote();
    }

    /** The places of the syllables of a line, in line order. A "?" is no syllable. */
    static List<LyricPlace> ofSyllables(List<ElementColumn> columns) {
        return IntStream.range(0, columns.size())
            .filter(index -> columns.get(index).lyricSlot() instanceof ElementColumn.MeasuredSyllable)
            .mapToObj(index -> startingAt(columns, index))
            .toList();
    }

    /**
     * @param columns the columns of a whole line
     * @return the place of the syllable whose melisma or word runs off the line, or {@code null} when no
     *     syllable of the line opens one that does
     */
    static @Nullable LyricPlace openAtLineEnd(List<ElementColumn> columns) {
        var index = columns.size() - 1;

        while (index >= 0 && !(columns.get(index).lyricSlot() instanceof ElementColumn.MeasuredSyllable)) {
            index--;
        }

        if (index < 0) {
            return null;
        }

        var lastSyllable = startingAt(columns, index);
        var runsOffLine = lastSyllable.startsMelisma()
            ? columns.subList(index + 1, columns.size()).stream().noneMatch(LyricPlace::endsMelisma)
            : lastSyllable.continuesWord() && emptyNoteAfter(columns, index) == null;

        return runsOffLine ? lastSyllable : null;
    }

    static boolean endsMelisma(ElementColumn column) {
        return column.getLyric() instanceof Lyric.Carrier carrier
            && carrier.kind() == Lyric.Carrier.Kind.MELISMA_END;
    }

    /**
     * @param columns the columns of a whole line
     * @return the first note after {@code index} that can bear a syllable and holds no lyric, or
     *     {@code null} when there is none
     */
    static @Nullable ElementColumn emptyNoteAfter(List<ElementColumn> columns, int index) {
        for (var i = index + 1; i < columns.size(); i++) {
            var column = columns.get(i);

            if (column.getLyric() == null && canBearSyllableAt(columns, i)) {
                return column;
            }
        }

        return null;
    }

    /**
     * Where a hyphen ends whose word has no next syllable yet.
     *
     * @param columns      the columns of a whole line, which must be solved
     * @param openingIndex the column that the hyphen starts from
     * @param startXSs     the X at which the hyphen starts
     * @param note         a column behind the opening one, whose note waits for the next syllable
     * @return the left edge of {@code note}. When a line of the lyrics starts at a rest in front of
     *     {@code note}, the usual word gap left of that rest, so that the hyphen stays clear of the mark
     *     under the rest; but never less than the width of one hyphen right of {@code startXSs}, so that
     *     the hyphen stays clear of its syllable too
     */
    static double waitingHyphenEndXSs(
        List<ElementColumn> columns, int openingIndex, double startXSs, ElementColumn note) {

        var rest = startingRestBetween(columns, openingIndex, note);

        if (rest == null) {
            return note.getLeftEdgeXSs();
        }

        var widths = rest.lyricWidths();

        return Math.max(rest.getLeftEdgeXSs() - widths.wordGapSs(), startXSs + widths.hyphenWidthSs());
    }

    /**
     * @param end a column behind the one at {@code openingIndex}
     * @return the first rest between the two at which a line of the lyrics starts; {@code null} when
     *     there is none
     */
    static @Nullable ElementColumn startingRestBetween(
        List<ElementColumn> columns, int openingIndex, ElementColumn end) {

        for (var index = openingIndex + 1; columns.get(index) != end; index++) {
            var column = columns.get(index);

            if (column.isRest() && column.linePlace() == LinePlace.LINE_START) {
                return column;
            }
        }

        return null;
    }

    static boolean canBearSyllableAt(List<ElementColumn> columns, int index) {
        var predecessor = index > 0 ? columns.get(index - 1).getElement() : null;

        return columns.get(index).getElement().canBearSyllable(predecessor);
    }

    /** Which distances between the two notes of a pair a reach must hold for. */
    enum PairDistance {
        /** Those that spacing can leave. */
        SPACED,
        /** Also the wider ones that the sideways offsets of the two notes can make. */
        OFFSET
    }

    /** The first column of the place, which holds the lyric text, if there is any. */
    ElementColumn textColumn();

    ElementColumn lastColumn();

    default boolean isPair() {
        return this instanceof GracePair;
    }

    private boolean holdsSyllable() {
        return textColumn().lyricSlot() instanceof ElementColumn.MeasuredSyllable;
    }

    private boolean isRest() {
        return textColumn().isRest();
    }

    private boolean continuesWord() {
        return textColumn().getLyric() instanceof Lyric.Syllable syllable && syllable.end().continuesWord();
    }

    /** Whether the syllable starts a melisma, also one that ends inside this place. */
    default boolean startsMelisma() {
        return textColumn().getLyric() instanceof Lyric.Syllable syllable && syllable.sustainsMelisma();
    }

    /**
     * How far the room of the place in the lyric row reaches left of the origin of the place's first
     * column. Negative for a syllable narrower than its notehead, but never for a pair or for the "?" of
     * a missing lyric, so a "?" makes no gap smaller than the gap is without it. It is 0 for a place that
     * takes no room.
     */
    double leftReachSs(PairDistance pairDistance);

    /**
     * How far the room of the place in the lyric row reaches right of the origin of the place's last
     * column. For a pair, this includes the least length of a melisma that the host ends. It is 0 for a
     * place that takes no room, and it can be 0 for a syllable of a pair too.
     */
    double rightReachSs(PairDistance pairDistance);

    /**
     * The left edge of the syllable, or of the "?" of a missing one. The place must hold one of the
     * two, and the line must be solved.
     */
    double textLeftXSs();

    /**
     * The clearance that the lyric needs when it is the first of its line, from the staff header's limit
     * for a syllable to the origin of the place's first column. It is negative for a syllable narrower
     * than its notehead, and 0 for a "?" and for no text, which ask for none.
     */
    default double clearanceFromHeaderSs() {
        return switch (textColumn().lyricSlot()) {
            case ElementColumn.MeasuredSyllable _ -> leftReachSs(PairDistance.SPACED);
            case ElementColumn.MissingLyric _, ElementColumn.CarriedLyric _, ElementColumn.NoLyric _ -> 0;
        };
    }

    /**
     * @param next the place directly after this one
     * @return the least distance from the origin of this place's last column to the origin of the first
     *     column of {@code next} that keeps their lyrics apart, and that keeps the lyric text of one at
     *     least {@link LyricWidths#wordGapSs} from the other when that is a rest; 0 when they need none,
     *     as two places with no text do, also when one of them is a rest
     */
    default double minDistanceToSs(LyricPlace next) {
        if (!textColumn().hasLyricText() && !next.textColumn().hasLyricText()) {
            return 0;
        }

        var rightReachSs = rightReachSs(PairDistance.SPACED);
        var leftReachSs = next.leftReachSs(PairDistance.SPACED);

        if (isRest() || next.isRest()) {
            var gapSs = Math.max(gapAfterSs(), textColumn().lyricWidths().wordGapSs());

            return rightReachSs + gapSs + leftReachSs;
        }

        if (!holdsSyllable() && !next.holdsSyllable()) {
            var bothMissing = textColumn().isLyricMissing() && next.textColumn().isLyricMissing();

            return bothMissing ? rightReachSs + leftReachSs : 0;
        }

        if (rightReachSs <= 0 && leftReachSs <= 0) {
            return 0;
        }

        return rightReachSs + gapAfterSs() + leftReachSs;
    }

    /**
     * The room that the lyric needs when it is the last of its line, from the origin of the place's last
     * column to the end of the staff. It is 0 for a "?" and for no text, which ask for none.
     */
    default double roomToStaffEndSs() {
        return switch (textColumn().lyricSlot()) {
            case ElementColumn.MeasuredSyllable _ -> rightReachSs(PairDistance.SPACED) + gapToLineExitSs();
            case ElementColumn.MissingLyric _, ElementColumn.CarriedLyric _, ElementColumn.NoLyric _ -> 0;
        };
    }

    /**
     * This place must hold a syllable that starts a melisma.
     *
     * @param next the place of the next syllable on the line
     * @return the least distance from the origin of this place's last column to the origin of the first
     *     column of {@code next} at which the melisma line between them has its minimum length, whatever
     *     the distance between the two notes of a pair
     */
    default double minMelismaDistanceToSs(LyricPlace next, LyricWidths widths) {
        // The reach of a pair whose host ends the melisma counts the minimum length already.
        var melismaLengthSs = leavesMelismaOpen() ? LyricMetrics.MIN_MELISMA_LENGTH_SS : 0;

        return rightReachSs(PairDistance.OFFSET)
            + melismaLengthSs
            + next.minDistanceFromMelismaEndSs(widths);
    }

    /**
     * This place must hold a syllable.
     *
     * @return the least distance from the end of a melisma line that this place's syllable ends to the
     *     origin of the place's first column, whatever the distance between the two notes of a pair
     */
    default double minDistanceFromMelismaEndSs(LyricWidths widths) {
        return widths.spaceWidthSs() + leftReachSs(PairDistance.OFFSET);
    }

    /** The least gap from the lyric to the next one. */
    private double gapAfterSs() {
        return textColumn().getMinGapToNextSyllableSs();
    }

    /** Whether the syllable starts a melisma that runs on past this place. */
    boolean leavesMelismaOpen();

    /** Whether an extender starts at the syllable's end. The line must be solved. */
    boolean opensExtender();

    /**
     * A hyphen or a melisma line that runs on into the next line stops in front of the barline before
     * a cautionary key signature, whether the cautionary or the music draws that barline, so its
     * minimum length must fit there.
     *
     * @return the least distance from the origin of the place's last column to that barline, or 0 when
     *         the syllable opens no such mark
     */
    default double minDistanceToCautionaryBarLineSs(PairDistance pairDistance) {
        return leavesMelismaOpen() || continuesWord()
            ? rightReachSs(pairDistance) + gapToLineExitSs() + LineCrossingLimits.CAUTIONARY_GAP_SS
            : 0;
    }

    /**
     * The least gap from the lyric to where its marks stop at the end of a line. It holds the
     * minimum length of a melisma that runs on into the next line.
     */
    private double gapToLineExitSs() {
        return leavesMelismaOpen()
            ? Math.max(gapAfterSs(), LyricMetrics.MIN_MELISMA_LENGTH_SS)
            : gapAfterSs();
    }

    /**
     * @param textColumn a column that shares its lyric with no other
     */
    record OneColumn(ElementColumn textColumn) implements LyricPlace {

        @Override
        public ElementColumn lastColumn() {
            return textColumn;
        }

        @Override
        public double leftReachSs(PairDistance pairDistance) {
            if (textColumn.isRest()) {
                return -textColumn.getLeftExtentSs();
            }

            if (!textColumn.hasLyricText()) {
                return 0;
            }

            var reachSs = (textColumn.getLyricTextWidthSs() - textColumn.getNoteheadWidthSs()) / 2;

            return textColumn.isLyricMissing() ? Math.max(0, reachSs) : reachSs;
        }

        @Override
        public double rightReachSs(PairDistance pairDistance) {
            if (textColumn.isRest()) {
                return textColumn.getRightExtentSs();
            }

            return textColumn.hasLyricText()
                ? (textColumn.getLyricTextWidthSs() + textColumn.getNoteheadWidthSs()) / 2
                : 0;
        }

        @Override
        public double textLeftXSs() {
            return textColumn.getNoteheadCenterXSs() - textColumn.getLyricTextWidthSs() / 2;
        }

        @Override
        public boolean leavesMelismaOpen() {
            return startsMelisma();
        }

        @Override
        public boolean opensExtender() {
            return leavesMelismaOpen();
        }
    }

    /**
     * @param textColumn the paired grace note
     */
    record GracePair(ElementColumn textColumn, ElementColumn host) implements LyricPlace {

        @Override
        public ElementColumn lastColumn() {
            return host;
        }

        @Override
        public double leftReachSs(PairDistance pairDistance) {
            return widestPairReachSs(pairDistance, syllable -> -syllable.leftOffsetSs());
        }

        @Override
        public double rightReachSs(PairDistance pairDistance) {
            var hostNoteheadWidthSs = host.getNoteheadWidthSs();

            return widestPairReachSs(pairDistance, syllable -> {
                var hostOriginSs = syllable.unionWidthSs() - hostNoteheadWidthSs;

                return syllable.rightInkSs() - hostOriginSs;
            });
        }

        @Override
        public double textLeftXSs() {
            return textColumn.getXSs() + graceSyllable(spacedUnionWidthSs()).leftOffsetSs();
        }

        @Override
        public boolean leavesMelismaOpen() {
            return startsMelisma() && pairMelisma() == PairMelisma.NONE;
        }

        @Override
        public boolean opensExtender() {
            return leavesMelismaOpen() || graceSyllable(spacedUnionWidthSs()).drawsMelisma();
        }

        /**
         * @param graceToHostDistanceSs from the origin of the grace note to the origin of the host
         * @return the width from the origin of the grace note to the right edge of the host's notehead
         */
        private double unionWidthSs(double graceToHostDistanceSs) {
            return host.getNoteheadWidthSs() + graceToHostDistanceSs;
        }

        private ColumnGap pairGap() {
            return ColumnGap.isolated(textColumn, host);
        }

        private double spacedUnionWidthSs() {
            // Measured from the final X of the two columns. Do not rebuild it from the ideal gap, which the
            // solver's optical correction, struts and compression all change.
            return unionWidthSs(host.getXSs() - textColumn.getXSs());
        }

        private GraceSyllable graceSyllable(double unionWidthSs) {
            return new GraceSyllable(
                textColumn.getLyricTextWidthSs(),
                textColumn.getLyricTextFirstGraphemeWidthSs(),
                textColumn.getNoteheadWidthSs(),
                unionWidthSs,
                pairMelisma());
        }

        private PairMelisma pairMelisma() {
            return new GracePairLyrics(textColumn.getLyric(), host.getLyric()).pairMelisma();
        }

        private double widestPairReachSs(
            PairDistance pairDistance, ToDoubleFunction<? super GraceSyllable> reachSs) {

            if (!textColumn.hasLyricText()) {
                return 0;
            }

            var pair = pairGap();
            var narrowestUnionSs = unionWidthSs(pair.strutSs());
            var widestUnionSs = switch (pairDistance) {
                case SPACED -> unionWidthSs(pair.naturalGraceHostDistanceSs());
                case OFFSET -> Double.POSITIVE_INFINITY;
            };

            // The room for a lyric is settled before the two notes stand at their final places, but where
            // the lyric of a pair is drawn depends on the distance between them. So the reach is the
            // largest at any distance they can have. The closest and the farthest distance are not
            // enough: the reach falls as the notes move apart, but it can rise again just past each
            // distance where the lyric is placed by another rule.
            var unionsPastRuleLimitsSs = graceSyllable(narrowestUnionSs)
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
    }

    /**
     * The syllable of a paired grace note and its host, which are one unioned column for lyric
     * layout. A pair that carries its own melisma ({@link PairMelisma#CARRIED}) draws an extender
     * at least {@link LyricMetrics#MIN_MELISMA_LENGTH_SS} long past the syllable.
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
         * From the grace note's origin. The melisma counts at its minimum length, even where it is
         * drawn longer, to the host's notehead.
         */
        double rightInkSs() {
            var syllableEndSs = leftOffsetSs() + syllableWidthSs;

            return drawsMelisma() ? syllableEndSs + LyricMetrics.MIN_MELISMA_LENGTH_SS : syllableEndSs;
        }

        /** Whether the pair carries its own melisma and the syllable leaves room to draw it. */
        boolean drawsMelisma() {
            return pairMelisma == PairMelisma.CARRIED && !spansUnion();
        }

        /**
         * A syllable at least as wide as the whole union already ends at or past the host's notehead
         * right edge, so the pair's melisma is not drawn.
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
                ? syllableWidthSs + LyricMetrics.MIN_MELISMA_LENGTH_SS
                : syllableWidthSs;
        }
    }
}
