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
package songscribe.ui.dialog;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.MarginLimits;
import songscribe.dom.OpName;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetupDraft;
import songscribe.dom.PaperSize;
import songscribe.dom.Song;
import songscribe.ui.LocalizedMessage;

/**
 * The document half of {@link PageSetupDialog}: what it shows, what it may refuse, and what OK
 * writes. The value is a draft, because the margins that the user types can leave no line and no
 * height, which a page setup cannot hold.
 */
public final class PageSetupController extends SingleValueController<PageSetupDraft> {

    private final Song song;
    private final DisplayLength display;

    /**
     * @param display the unit of the lengths that a refusal names
     */
    public PageSetupController(Song song, DisplayLength display) {
        this.song = song;
        this.display = display;
    }

    @Override
    protected PageSetupDraft read() {
        return PageSetupDraft.of(song.getPageSetup());
    }

    /**
     * @return a failure exactly when the margins leave too short a line or too low a content, with the
     *     refusal of the line first. A setup that makes a line of music too full is valid.
     */
    @Override
    protected @Nullable ValidationFailure validate(PageSetupDraft values) {
        return refusalOf(values.paper(), values.margins(), display);
    }

    /**
     * @param margins each at least its least value
     * @return a failure exactly when the margins leave too short a line or too low a content, as
     *     {@link MarginLimits} judges; margins that break both limits get the refusal of the line
     */
    static @Nullable ValidationFailure refusalOf(PaperSize paper, PageMargins margins, DisplayLength display) {
        var judgment = MarginLimits.judge(paper, margins);

        if (judgment.isLineTooShort()) {
            return refusal(display.limitMessage(
                Strings.ALERT_PAGE_SETUP_LINE_TOO_SHORT, MarginLimits.LEAST_LINE_WIDTH));
        }

        if (judgment.isContentTooLow()) {
            return refusal(display.limitMessage(
                Strings.ALERT_PAGE_SETUP_CONTENT_TOO_SHORT, MarginLimits.LEAST_CONTENT_HEIGHT));
        }

        return null;
    }

    /**
     * @effects the song holds the page setup of {@code values}, as one undo step
     */
    @Override
    protected AfterCommit commit(PageSetupDraft values) {
        return AfterCommit.from(song.edit(
            OpName.of(Strings.ACTION_EDIT_OP_PAGE_SETUP),
            () -> song.setPageSetup(values.toPageSetup())));
    }

    private static ValidationFailure refusal(LocalizedMessage message) {
        return new ValidationFailure(Strings.ALERT_TITLE_PAGE_SETUP, message);
    }
}
