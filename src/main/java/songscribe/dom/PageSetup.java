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

import java.util.function.Consumer;

/**
 * The paper and the margins of a song, which give the width of its lines. Page indexes count from 0.
 *
 * @param margins legal for the paper, by {@link MarginLimits}
 * @invariant on each page, the left margin of {@link #marginsOn}, {@link #lineWidth} and the right margin
 *     of {@link #marginsOn} add up to the width of the paper, within the rounding of a sum
 */
public record PageSetup(PaperSize paper, PageMargins margins, MarginMirroring mirroring) {

    public PageSetup {
        if (!MarginLimits.judge(paper, margins).isLegal()) {
            throw new IllegalArgumentException("The margins are not legal on " + paper + ": " + margins);
        }
    }

    public static PageSetup ofNewSong(PaperSize paper) {
        return new PageSetup(paper, PageMargins.DEFAULT, MarginMirroring.NONE);
    }

    /**
     * @return the paper and the mirroring that the file states, with its margins made
     *     {@linkplain MarginLimits#legal legal}
     * @effects {@code report} gets one {@link ChangeReason.MarginTooSmall} for each margin below its
     *     least value, with the {@link MarginName} that the margin has with the mirroring of the file
     * @effects {@code report} gets one {@link ChangeReason.General#MARGINS_LEAVE_SHORT_LINE} when the
     *     line is too short with each margin at least its least value, and one
     *     {@link ChangeReason.General#MARGINS_LEAVE_LOW_CONTENT} when the content is then too low
     * @effects {@code report} gets nothing when the stated margins are legal
     */
    public static PageSetup ofFile(PageSetupDraft stated, Consumer<RecordedChange> report) {
        var paper = stated.paper();
        var mirroring = stated.mirroring();
        var judgment = MarginLimits.judge(paper, stated.margins());

        for (var position : judgment.tooSmall()) {
            report.accept(RecordedChange.pageMarginsChanged(
                new ChangeReason.MarginTooSmall(MarginName.of(position, mirroring))));
        }

        if (judgment.isLineTooShort()) {
            report.accept(RecordedChange.pageMarginsChanged(ChangeReason.General.MARGINS_LEAVE_SHORT_LINE));
        }

        if (judgment.isContentTooLow()) {
            report.accept(RecordedChange.pageMarginsChanged(ChangeReason.General.MARGINS_LEAVE_LOW_CONTENT));
        }

        return new PageSetup(paper, judgment.legal(), mirroring);
    }

    public Ss lineWidth() {
        return margins.widthLeftOn(paper);
    }

    public PageSide sideOf(int pageIndex) {
        return mirroring.sideOf(pageIndex);
    }

    /** The margins as they lie on the page: on a left-hand page, the left one is the outer margin. */
    public PageMargins marginsOn(int pageIndex) {
        return switch (sideOf(pageIndex)) {
            case RIGHT_HAND -> margins;
            case LEFT_HAND -> margins.withSidesExchanged();
        };
    }
}
