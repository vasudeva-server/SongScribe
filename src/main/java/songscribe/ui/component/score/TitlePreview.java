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

import java.awt.Font;

import songscribe.dom.Ss;
import songscribe.layout.MeasuredText;

/** Shows unsaved title or subtitle text, wrapped as the page wraps it. */
public final class TitlePreview extends MeasuredTextPreview {

    /**
     * What a preview shows.
     *
     * @param font sized in document pixels
     */
    public record Content(String text, Font font, Ss wrapWidthSs) {}

    private final TitleKind kind;

    public TitlePreview(TitleKind kind, Content content) {
        super(measured(kind, content));
        this.kind = kind;
    }

    public void setContent(Content content) {
        setText(measured(kind, content));
    }

    private static MeasuredText measured(TitleKind kind, Content content) {
        return kind.block(content.text(), content.font(), content.wrapWidthSs()).text();
    }
}
