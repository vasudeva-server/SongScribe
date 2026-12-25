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
 * The gap between two adjacent columns, with the lyric on each side of it. A gap between a paired
 * grace note and its host has no lyric on either side: the one lyric of the pair lies across it.
 */
final class ColumnGap {

    /** How far a compressed line may tighten a grace→host gap below {@link GapKind#GRACE_HOST_REST_SS}. */
    private static final double GRACE_HOST_COMPRESSION_ALLOWANCE_SS = 0.5;  // 4px

    private final ElementColumn prev;
    private final ElementColumn curr;
    private final LyricPlace lyricBefore;
    private final LyricPlace lyricAfter;

    private ColumnGap(ElementColumn prev, ElementColumn curr, LyricPlace lyricBefore, LyricPlace lyricAfter) {
        this.prev = prev;
        this.curr = curr;
        this.lyricBefore = lyricBefore;
        this.lyricAfter = lyricAfter;
    }

    /**
     * @param gapIndex the index in {@code columns} of the column on the left of the gap, which is never
     *                 the last column
     */
    static ColumnGap at(List<ElementColumn> columns, int gapIndex) {
        var currIndex = gapIndex + 1;

        return new ColumnGap(
            columns.get(gapIndex),
            columns.get(currIndex),
            LyricPlace.endingAt(columns, gapIndex),
            LyricPlace.startingAt(columns, currIndex));
    }

    /** The gap of two columns with no other column beside them. */
    static ColumnGap isolated(ElementColumn prev, ElementColumn curr) {
        return at(pairOf(prev, curr), 0);
    }

    ElementColumn prev() {
        return prev;
    }

    ElementColumn curr() {
        return curr;
    }

    /**
     * The smallest distance allowed between the origins of the two columns, their syllables
     * included. It counts no hairpin between them, and no other column: when {@code prev} hosts a
     * paired grace note, the syllable of that grace note is not counted.
     */
    double strutSs() {
        return Math.max(
            prev.minimumSpacingToSs(curr),
            Math.max(
                lyricRequirementSs(),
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
        if (isInsidePair()) {
            return 0;
        }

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

    /**
     * @return with its strut set, and with no lyric lift, optical correction or yielding room
     */
    Spring spring(LineRest lineRest) {
        return Spring.of(GapKind.from(prev, curr), lineRest, leftInkSs()).withStrutAtLeastSs(strutSs());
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

    private boolean isInsidePair() {
        return LyricPlace.startingAt(pairOf(prev, curr), 0).isPair();
    }

    /**
     * The non-whitespace part of the gap's base rest, which {@link SpringSpacer} excludes from
     * whitespace levelling. Augmentation is excluded so dots and falls never push the next column
     * beyond the comfortable gap; the collision strut, which uses the full extents, keeps the
     * glyphs apart.
     */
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

        return prev.rightExtentTowardSs(curr)
            - curr.getLeftExtentSs()
            + SlideLayout.Glissando.MIN_RESERVATION_SS;
    }

    /**
     * Allows {@link #GRACE_HOST_COMPRESSION_ALLOWANCE_SS} of give, so a fixed grace gap cannot turn
     * an otherwise-fittable line infeasible. Measured from the <em>uncorrected</em> ideal
     * distance, since {@link OpticalSpacing} shifts rests without touching struts.
     */
    private double graceCompressionFloorSs() {
        if (!prev.isGraceNote()) {
            return 0;
        }

        return idealGraceHostDistanceSs() - GRACE_HOST_COMPRESSION_ALLOWANCE_SS;
    }

    private static List<ElementColumn> pairOf(ElementColumn prev, ElementColumn curr) {
        return List.of(prev, curr);
    }
}
