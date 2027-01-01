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
package songscribe.io.musicxml;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Consumer;

import org.audiveris.proxymusic.MarginType;
import org.audiveris.proxymusic.PageLayout;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ChangeReason;
import songscribe.dom.LineWidth;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PageSetupDraft;
import songscribe.dom.PaperSize;
import songscribe.dom.RecordedChange;
import songscribe.dom.Ss;
import songscribe.io.DamagedDocumentException;
import songscribe.io.DocumentValidation;
import songscribe.io.TagName;

/**
 * Reads the page setup that the head of a file states.
 *
 * @param unstatedPaper the paper of a file that states a line width and no margins
 */
record PageSetupMapper(PaperSize unstatedPaper) {

    /**
     * The size only names a paper, so a file whose size was rounded to two decimal places still names
     * it.
     */
    private static final double PAPER_TOLERANCE_SS = 0.01;

    /**
     * @param versoFirst the text of the {@link MiscellaneousField#VERSO_FIRST} field, or {@code null}
     *                   when the file has none
     * @param report     gets each change of what the file states
     */
    PageSetup read(PageLayout pageLayout, @Nullable String versoFirst, Consumer<RecordedChange> report)
        throws DamagedDocumentException {
        var marginElements = pageLayout.getPageMargins();

        if (marginElements.isEmpty()) {
            return centeringLine(pageLayout, report);
        }

        var paper = statedPaper(pageLayout);
        var stated = statedSetup(paper, marginElements, versoFirst);

        if (stated == null) {
            report.accept(RecordedChange.pageMarginsChanged(ChangeReason.General.PAGE_MARGINS_UNUSABLE));
            return PageSetup.ofNewSong(paper);
        }

        return PageSetup.ofFile(stated, report);
    }

    /**
     * For a file that states no margins, where {@code <page-width>} is the width of the lines.
     */
    private PageSetup centeringLine(PageLayout pageLayout, Consumer<RecordedChange> report)
        throws DamagedDocumentException {
        var lineWidth = DocumentValidation.convert(
            new TagName(MusicXmlTags.PAGE_WIDTH),
            requireLength(MusicXmlTags.PAGE_WIDTH, pageLayout.getPageWidth()),
            LineWidth::new);
        var judgment = MarginLimits.judge(unstatedPaper, PageMargins.centering(unstatedPaper, lineWidth));

        // The side margins are equal, and the top and the bottom margin are the default ones, so a margin
        // is too small only when the line is too wide.
        if (!judgment.tooSmall().isEmpty()) {
            report.accept(RecordedChange.pageMarginsChanged(ChangeReason.General.LINE_TOO_WIDE_FOR_PAGE));
        }

        if (judgment.isLineTooShort()) {
            report.accept(RecordedChange.pageMarginsChanged(ChangeReason.General.LINE_TOO_SHORT));
        }

        return new PageSetup(unstatedPaper, judgment.legal(), MarginMirroring.NONE);
    }

    private static PaperSize statedPaper(PageLayout pageLayout) throws DamagedDocumentException {
        var width = requireLength(MusicXmlTags.PAGE_WIDTH, pageLayout.getPageWidth());
        var height = requireLength(MusicXmlTags.PAGE_HEIGHT, pageLayout.getPageHeight());

        for (var paper : PaperSize.values()) {
            if (isLengthOfPaper(width, paper.width()) && isLengthOfPaper(height, paper.height())) {
                return paper;
            }
        }

        throw DocumentValidation.corrupt(
            "no paper is {} by {} staff spaces", width.value(), height.value());
    }

    private static boolean isLengthOfPaper(Ss stated, Ss ofPaper) {
        return Math.abs(stated.value() - ofPaper.value()) <= PAPER_TOLERANCE_SS;
    }

    private static Ss requireLength(String element, @Nullable BigDecimal tenths) throws DamagedDocumentException {
        return ProxyMusicAccess.require(
            MusicXmlUnits.statedSs(new TagName(element), tenths),
            HeaderMapper.missingElement(MusicXmlTags.PAGE_LAYOUT, element));
    }

    /**
     * @return {@code null} when the margins that the file states are incomplete or contradictory
     */
    private static @Nullable PageSetupDraft statedSetup(
        PaperSize paper, List<org.audiveris.proxymusic.PageMargins> marginElements, @Nullable String versoFirst)
        throws DamagedDocumentException {
        var marginsByType = new EnumMap<MarginType, PageMargins>(MarginType.class);
        var isUsable = true;

        // No early exit: a margin that is out of range refuses the file, also in an element that
        // comes after an unusable one.
        for (var element : marginElements) {
            var type = element.getType();
            var margins = statedMargins(element);

            if (type == null || margins == null || marginsByType.put(type, margins) != null) {
                isUsable = false;
            }
        }

        if (!isUsable) {
            return null;
        }

        var both = marginsByType.get(MarginType.BOTH);
        var odd = marginsByType.get(MarginType.ODD);
        var even = marginsByType.get(MarginType.EVEN);

        if (both != null) {
            var isAlone = odd == null && even == null && versoFirst == null;
            return isAlone ? new PageSetupDraft(paper, both, MarginMirroring.NONE) : null;
        }

        if (odd == null || !odd.withSidesExchanged().equals(even)) {
            return null;
        }

        if (versoFirst == null) {
            return new PageSetupDraft(paper, odd, MarginMirroring.FIRST_PAGE_RIGHT);
        }

        return MiscellaneousField.TRUE.equals(versoFirst)
            ? new PageSetupDraft(paper, odd.withSidesExchanged(), MarginMirroring.FIRST_PAGE_LEFT)
            : null;
    }

    /**
     * @return {@code null} when the element lacks one of the four margins
     */
    private static @Nullable PageMargins statedMargins(org.audiveris.proxymusic.PageMargins element)
        throws DamagedDocumentException {
        var top = MusicXmlUnits.statedSs(new TagName(MusicXmlTags.TOP_MARGIN), element.getTopMargin());
        var bottom = MusicXmlUnits.statedSs(new TagName(MusicXmlTags.BOTTOM_MARGIN), element.getBottomMargin());
        var left = MusicXmlUnits.statedSs(new TagName(MusicXmlTags.LEFT_MARGIN), element.getLeftMargin());
        var right = MusicXmlUnits.statedSs(new TagName(MusicXmlTags.RIGHT_MARGIN), element.getRightMargin());

        if (top == null || bottom == null || left == null || right == null) {
            return null;
        }

        return new PageMargins(top, bottom, left, right);
    }
}
