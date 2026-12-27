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

import songscribe.dom.Annotation;
import songscribe.dom.Direction;

/**
 * The text state of the annotation dialog: the full text, and the placement that decides how much
 * of it shows.
 *
 * <p>While the placement does not {@linkplain Annotation#allowsSeveralLines allow several lines},
 * only the first line shows. The lines after it are hidden, not discarded: they show again when
 * the placement allows several lines, unless the shown text was edited in between. What OK saves is
 * the text in the text area, so a hidden line is never saved.
 *
 * <p>An immutable value: every change returns a draft, and the receiver is unchanged.
 *
 * @param fullText  the text, hidden lines included
 * @param placement the placement the draft shows its text for
 */
record AnnotationDraft(String fullText, Direction placement) {

    /**
     * Returns the full text when the placement allows several lines, and otherwise
     * {@link Annotation#firstLine Annotation.firstLine} of it.
     */
    String shownText() {
        return Annotation.allowsSeveralLines(placement) ? fullText : Annotation.firstLine(fullText);
    }

    /**
     * The full text is unchanged, so a switch to a placement that allows one line hides the lines
     * after the first, and a switch back with no edit in between shows them all again.
     */
    AnnotationDraft withPlacement(Direction placement) {
        return new AnnotationDraft(fullText, placement);
    }

    /**
     * Returns the draft after the shown text became {@code text}.
     *
     * <p>When {@code text} equals {@link #shownText()}, the full text is unchanged, so a shown text
     * the user left unchanged discards no hidden line. Otherwise the full text becomes
     * {@code text}, which discards any hidden line.
     */
    AnnotationDraft withEdit(String text) {
        if (text.equals(shownText())) {
            return this;
        }

        return new AnnotationDraft(text, placement);
    }

    /**
     * Returns a draft whose full text is {@code preset}, with no hidden line kept from this one.
     */
    AnnotationDraft withPreset(String preset) {
        return new AnnotationDraft(preset, placement);
    }
}
