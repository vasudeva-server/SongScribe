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

package songscribe.ui.component.score;

import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.font.FontKey;
import songscribe.layout.PageFooter;
import songscribe.layout.PageGeometry;
import songscribe.layout.PageNumbering;
import songscribe.ui.ViewScale;
import songscribe.ui.ViewScale.ZoomPercent;

/** Page stacks of a new song, for tests. */
final class PageStacks {

    private PageStacks() {}

    static PageStack of(PaperSize paperSize, ZoomPercent percent, int pageCount) {
        var footer = PageFooter.withNumbersIn(FontKey.PAGE_NUMBER.builtInFont().resolve());
        var geometry = new PageGeometry(PageSetup.ofNewSong(paperSize), footer);
        var footerRows = geometry.footerRows(PageNumbering.EVERY_SONG, pageCount);

        return new PageStack(footerRows, geometry, ViewScale.at(percent));
    }
}
