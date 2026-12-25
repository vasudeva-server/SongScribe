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

import songscribe.dom.LineRest;

/**
 * The gap between two adjacent columns. A gap between a paired grace note and its host has no lyric
 * on either side: the one lyric of the pair lies across it.
 */
final class ColumnGap {

    /** How far a compressed line may tighten a grace→host gap below {@link GapKind#GRACE_HOST_REST_SS}. */
    private static final double GRACE_HOST_COMPRESSION_ALLOWANCE_SS = 0.5;  // 4px

    private final ElementColumn prev;
    private final ElementColumn curr;
    private final double lyricRequirementSs;

    private ColumnGap(ElementColumn prev, ElementColumn curr, double lyricRequirementSs) {
        this.prev = prev;
        this.curr = curr;
        this.lyricRequirementSs = lyricRequirementSs;
    }

    /**
     * @param gapIndex the index in {@code columns} of the column on the left of the gap, which is never
     *                 the last column
     */
    static ColumnGap at(List<ElementColumn> columns, int gapIndex) {
        return new ColumnGap(
            columns.get(gapIndex), columns.get(gapIndex + 1), requirementOfLyricsSs(columns, gapIndex));
    }

    /** The gap of two columns with no other column beside them. */
    static ColumnGap isolated(ElementColumn prev, ElementColumn curr) {
        return at(List.of(prev, curr), 0);
    }

    private static double requirementOfLyricsSs(List<ElementColumn> columns, int gapIndex) {
        // This must come before any reach is asked for: the reach of a pair is worked out from the gap
        // inside that pair, so asking for one here would never end.
        if (LyricPlace.startingAt(columns, gapIndex).isPair()) {
            return 0;
        }

        var lyricBefore = LyricPlace.endingAt(columns, gapIndex);
        var lyricAfter = LyricPlace.startingAt(columns, gapIndex + 1);
        var isMissingBefore = lyricBefore.isLyricMissing();
        var isMissingAfter = lyricAfter.isLyricMissing();

        if ((isMissingBefore && !lyricAfter.hasLyricText()) || (isMissingAfter && !lyricBefore.hasLyricText())) {
            return 0;
        }

        var rightReachSs = lyricBefore.rightReachSs();
        var leftReachSs = lyricAfter.leftReachSs();

        if (rightReachSs <= 0 && leftReachSs <= 0) {
            return 0;
        }

        if (isMissingBefore && isMissingAfter) {
            return rightReachSs + leftReachSs;
        }

        return rightReachSs + lyricBefore.gapAfterSs() + leftReachSs;
    }

    ElementColumn prev() {
        return prev;
    }

    ElementColumn curr() {
        return curr;
    }

    /**
     * The smallest distance allowed between the origins of the two columns, their syllables
     * included. It counts no hairpin between them.
     */
    double strutSs() {
        return Math.max(
            prev.touchingDistanceToSs(curr) + kind().minimumInkGapSs(),
            Math.max(
                lyricRequirementSs,
                Math.max(
                    glissandoReservationFloorSs(),
                    graceCompressionFloorSs())));
    }

    /**
     * The least distance between the two columns that keeps their lyrics apart. A lone syllable keeps
     * its room beside a column with no lyric. Two "?" stay clear of each other with no gap, and a "?"
     * beside a column with no text requires nothing.
     */
    double lyricRequirementSs() {
        return lyricRequirementSs;
    }

    /**
     * @return with its strut set, and with no lyric lift, optical correction or yielding room
     */
    Spring spring(LineRest lineRest) {
        return Spring.of(kind(), lineRest, leftInkSs()).withStrutAtLeastSs(strutSs());
    }

    private GapKind kind() {
        return GapKind.from(this);
    }

    /**
     * From origin to origin on a line with room to spare, which is the farthest apart that a solve
     * leaves a paired grace note and its host. A hairpin never widens the gap. Only for the gap
     * between those two: {@code prev} is the grace note.
     */
    double naturalGraceHostDistanceSs() {
        return Math.max(strutSs(), idealGraceHostDistanceSs() + OpticalSpacing.correctionSs(this));
    }

    /** From origin to origin, before any optical correction. */
    private double idealGraceHostDistanceSs() {
        return leftInkSs() + GapKind.GRACE_HOST_REST_SS;
    }

    /** Dots and falls are not counted, so that they never push the next column beyond the comfortable gap. */
    private double leftInkSs() {
        return prev.isGraceNote()
            ? prev.rightExtentTowardSs(curr)
            : prev.getRightExtentExcludingAugmentationSs();
    }

    private double glissandoReservationFloorSs() {
        // A projected line still holds a glissando that its edit removes by leaving no pitched note
        // directly after the first note.
        if (!prev.hasGlissando() || !curr.getElement().getType().isPitchedNote()) {
            return 0;
        }

        return prev.touchingDistanceToSs(curr) + SlideLayout.Glissando.MIN_RESERVATION_SS;
    }

    /** The gap may give a little, so that a fixed gap never makes a line too long that would fit otherwise. */
    private double graceCompressionFloorSs() {
        if (!prev.isGraceNote()) {
            return 0;
        }

        return idealGraceHostDistanceSs() - GRACE_HOST_COMPRESSION_ALLOWANCE_SS;
    }
}
