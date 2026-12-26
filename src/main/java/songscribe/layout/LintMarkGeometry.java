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

import java.awt.geom.Rectangle2D;

import songscribe.dom.AttachmentKind;
import songscribe.error.RuntimeError;
import songscribe.lint.LintMark;

/** The rectangle that a lint mark covers on its line. */
public final class LintMarkGeometry {

    private LintMarkGeometry() {
    }

    /**
     * The box is in the layout space of {@link songscribe.hit.HitRegistry}, before the registry's
     * inclusive edge margin.
     *
     * @param mark a mark on an element of the line that {@code layoutResult} lays out
     */
    public static Rectangle2D boundsSs(LintMark mark, LayoutResult layoutResult) {
        return switch (mark) {
            case LintMark.Flagged flagged -> ElementHitGeometry.elementHitRectSs(layoutResult, flagged.element());

            case LintMark.FlaggedAnnotation flaggedAnnotation -> {
                var annotation = flaggedAnnotation.element().findAttachment(AttachmentKind.ANNOTATION);

                if (annotation == null) {
                    throw RuntimeError.exit("layout has no annotation for lint mark: " + mark);
                }

                yield layoutResult.decorationLayouts().requireAnnotation(annotation).inkRectSs();
            }

            case LintMark.MissingLyric missingLyric -> {
                var placeholder = layoutResult.getLyricPlaceholder(missingLyric.element());

                if (placeholder == null) {
                    throw RuntimeError.exit("layout draws no \"?\" for lint mark: " + mark);
                }

                yield layoutResult.lyricBoxRectSs(placeholder);
            }
        };
    }
}
