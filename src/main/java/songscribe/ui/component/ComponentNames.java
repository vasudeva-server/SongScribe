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

package songscribe.ui.component;

import songscribe.layout.TextBlockKind;
import songscribe.ui.component.score.TitleKind;

/**
 * The names by which an e2e test finds components of the main window. Production code and tests
 * both refer to these constants, so a changed name cannot leave a test looking for the old one.
 */
public final class ComponentNames {
    private static final String TITLE_PREFIX = "title-";
    private static final String TEXT_BLOCK_PREFIX = "text-block-";
    public static final String TITLE_BAR_LABEL = "title-bar-label";
    public static final String ZOOM_PERCENT_BUTTON = "btn-zoom-percent";
    public static final String PAGE_INDICATOR_BUTTON = "btn-page-indicator";
    public static final String PAGE_COUNT_LABEL = "label-page-count";

    public static String title(TitleKind kind) {
        return TITLE_PREFIX + kind;
    }

    public static String textBlock(TextBlockKind kind) {
        return TEXT_BLOCK_PREFIX + kind;
    }

    private ComponentNames() {}
}
