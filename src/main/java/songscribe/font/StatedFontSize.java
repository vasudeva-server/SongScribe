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
package songscribe.font;

import java.util.function.Consumer;

import songscribe.dom.ChangeReason;
import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;
import songscribe.dom.RecordedChange;

/**
 * The size of a font as a file states it, before it is held to the range of a role.
 *
 * @param points a size on paper, which need not be whole and can be infinite, but is not NaN. The
 *     constructor throws {@link IllegalArgumentException} for a size that is not greater than 0.
 */
public record StatedFontSize(double points) {

    public StatedFontSize {
        if (points <= 0) {
            throw new IllegalArgumentException("A stated font size is greater than 0, not " + points);
        }
    }

    /**
     * @throws IllegalArgumentException if {@code size} is not greater than 0
     */
    public static StatedFontSize of(DocPx size) {
        return new StatedFontSize(DocumentScale.docPxToPoints(size));
    }

    /**
     * The nearest whole size in points, where a half rounds up. When that size is outside the
     * {@link FontKey#sizes()} of {@code role}, the result is the nearest limit of that range.
     *
     * @invariant the result is in the range of {@code role}
     * @effects {@code report} gets one change, with the role and the limit, when the nearest whole size
     *     is outside the range. Otherwise it gets nothing, also when the size was rounded.
     */
    public FontSize nearestIn(FontKey role, Consumer<? super RecordedChange> report) {
        var range = role.sizes();
        var least = range.least().points();
        var greatest = range.greatest().points();
        var nearest = Math.round(points);

        if (nearest < least) {
            report.accept(RecordedChange.fontSizeChanged(role, ChangeReason.FontSizeLimit.LEAST));
        } else if (nearest > greatest) {
            report.accept(RecordedChange.fontSizeChanged(role, ChangeReason.FontSizeLimit.GREATEST));
        }

        // A cast to int would wrap a very large size.
        return new FontSize(Math.clamp(nearest, least, greatest));
    }
}
