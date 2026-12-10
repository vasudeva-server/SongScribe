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
 * <p>An annotation placed {@link Direction#UP} has one line, so while the placement is {@code UP}
 * only the first line shows. The lines after it are hidden, not discarded: they show again when
 * the placement returns to {@link Direction#DOWN}, unless the shown text was edited in between.
 *
 * <p>An immutable value: every change returns a draft, and the receiver is unchanged.
 *
 * @param fullText  the text, hidden lines included
 * @param placement the placement the draft shows its text for
 */
record AnnotationDraft(String fullText, Direction placement) {

    /**
     * Starts a draft that shows {@code text} as {@code placement} allows.
     */
    static AnnotationDraft of(String text, Direction placement) {
        return new AnnotationDraft(text, placement);
    }

    /**
     * Returns the text the dialog shows: for {@link Direction#DOWN}, the full text; for
     * {@link Direction#UP}, {@link Annotation#firstLine Annotation.firstLine} of it.
     */
    String shownText() {
        return placement == Direction.UP ? Annotation.firstLine(fullText) : fullText;
    }

    /**
     * Returns a draft with {@code placement}. The full text is unchanged, so a switch from
     * {@link Direction#DOWN} to {@link Direction#UP} hides the lines after the first, and a switch
     * back with no edit in between shows them all again.
     */
    AnnotationDraft withPlacement(Direction placement) {
        return new AnnotationDraft(fullText, placement);
    }

    /**
     * Returns the draft after the shown text became {@code text}.
     *
     * <p>When {@code text} equals {@link #shownText()}, this returns {@code this}, so a shown text
     * the user left unchanged discards no hidden line. Otherwise the full text becomes {@code text}: while
     * the placement is {@link Direction#UP}, that discards the hidden lines.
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

    /**
     * Returns the text that OK saves, which is always {@link #shownText()}: a hidden line is
     * never saved.
     */
    String savedText() {
        return shownText();
    }
}
