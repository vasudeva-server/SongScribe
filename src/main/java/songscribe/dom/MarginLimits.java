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

import java.util.Arrays;
import java.util.List;

/**
 * What makes the margins of a page legal: each is at least its least value, and together they leave a
 * wide line and tall content. Margins that give exactly a limit are legal.
 */
public final class MarginLimits {

    private static final double LEAST_LINE_WIDTH_INCHES = 5;

    /** The room of a title and one line of music with tempo, attribution and lyrics. */
    private static final double LEAST_CONTENT_HEIGHT_INCHES = 2;

    /** The least width of a line. */
    public static final Ss LEAST_LINE_WIDTH = DocumentScale.inchesToSs(LEAST_LINE_WIDTH_INCHES);

    /** The least height between the top and the bottom margin. */
    public static final Ss LEAST_CONTENT_HEIGHT = DocumentScale.inchesToSs(LEAST_CONTENT_HEIGHT_INCHES);

    private MarginLimits() {}

    /**
     * What is wrong with the margins of a page, and the margins that correct it.
     *
     * @param tooSmall         the margins below their {@link #least} value, in the order of
     *                         {@link MarginPosition}
     * @param isLineTooShort   whether the line is narrower than {@link #LEAST_LINE_WIDTH} with each margin
     *                         at least its least value
     * @param isContentTooLow  whether the content is lower than {@link #LEAST_CONTENT_HEIGHT} with each
     *                         margin at least its least value
     * @param legal            the judged margins themselves when nothing is wrong with them
     */
    public record Judgment(
        List<MarginPosition> tooSmall, boolean isLineTooShort, boolean isContentTooLow, PageMargins legal) {

        public Judgment {
            tooSmall = List.copyOf(tooSmall);
        }

        public boolean isLegal() {
            return tooSmall.isEmpty() && !isLineTooShort && !isContentTooLow;
        }
    }

    /** Two margins on opposite sides of the page: top and bottom, or left and right. */
    private record OppositeMargins(Ss first, Ss second) {

        /**
         * @param least each is at most the margin that it limits, and their sum is at most {@code sum}
         * @param sum   less than the sum of the two margins
         */
        private OppositeMargins reducedTo(double sum, OppositeMargins least) {
            // Half of what is to go, first + second - sum, is taken from the first margin.
            var reducedFirst = (sum + first.value() - second.value()) / 2;
            var newFirst = Math.clamp(reducedFirst, least.first.value(), sum - least.second.value());

            return new OppositeMargins(new Ss(newFirst), new Ss(sum - newFirst));
        }
    }

    public static Ss least(MarginPosition position) {
        return switch (position) {
            case BOTTOM -> PageMargins.LEAST_BOTTOM_MARGIN;
            case TOP, LEFT, RIGHT -> PageMargins.PRINTABLE_MARGIN;
        };
    }

    /**
     * Judges any margins, negative ones included. In the legal margins of the result, a margin below its
     * least value becomes its least value. When the line is then too short, the left and the right margin
     * become smaller by the same amount, until the line has exactly its least width. When one of the two
     * reaches its least value, the other gives the rest. The top and the bottom margin do the same for
     * the height of the content.
     *
     * @invariant every legal margin is at least its {@link #least} value
     * @invariant the legal margins leave a line of at least {@link #LEAST_LINE_WIDTH} and a content of at
     *     least {@link #LEAST_CONTENT_HEIGHT}
     * @invariant margins with which nothing is wrong are equal to the legal margins
     * @invariant the legal left and right margin do not depend on the top and the bottom margin, nor
     *     these on them
     */
    public static Judgment judge(PaperSize paper, PageMargins margins) {
        var tooSmall = Arrays.stream(MarginPosition.values())
            .filter(position -> !isLargeEnough(position, margins))
            .toList();
        var raised = raised(margins);
        var isLineTooShort = !raised.widthLeftOn(paper).isAtLeast(LEAST_LINE_WIDTH);
        var isContentTooLow = !raised.heightLeftOn(paper).isAtLeast(LEAST_CONTENT_HEIGHT);
        var vertical = new OppositeMargins(raised.top(), raised.bottom());
        var horizontal = new OppositeMargins(raised.left(), raised.right());

        if (isContentTooLow) {
            vertical = vertical.reducedTo(
                paper.height().value() - LEAST_CONTENT_HEIGHT.value(),
                new OppositeMargins(least(MarginPosition.TOP), least(MarginPosition.BOTTOM)));
        }

        if (isLineTooShort) {
            horizontal = horizontal.reducedTo(
                paper.width().value() - LEAST_LINE_WIDTH.value(),
                new OppositeMargins(least(MarginPosition.LEFT), least(MarginPosition.RIGHT)));
        }

        var legal = new PageMargins(vertical.first(), vertical.second(), horizontal.first(), horizontal.second());

        return new Judgment(tooSmall, isLineTooShort, isContentTooLow, legal);
    }

    /** The {@linkplain Judgment#legal legal margins} of {@link #judge}. */
    public static PageMargins legal(PaperSize paper, PageMargins margins) {
        return judge(paper, margins).legal();
    }

    private static boolean isLargeEnough(MarginPosition position, PageMargins margins) {
        return margins.at(position).isAtLeast(least(position));
    }

    /** The result can leave the line too short or the content too low. */
    private static PageMargins raised(PageMargins margins) {
        return PageMargins.of(
            position -> isLargeEnough(position, margins) ? margins.at(position) : least(position));
    }
}
