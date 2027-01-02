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

import songscribe.font.DocumentFont;

/**
 * The controller behind {@link FontDialog}. Commits to itself rather than to any document;
 * {@link FontDialog#showDialog} reads {@link #getSelectedFont()} once the dialog closes.
 *
 * <p>Constructed per gesture and discarded with the dialog.
 */
final class FontDialogController extends DialogController<DocumentFont, DocumentFont> {

    private DocumentFont selectedFont;

    FontDialogController(DocumentFont initialFont) {
        selectedFont = initialFont;
    }

    @Override
    protected DocumentFont read() {
        return selectedFont;
    }

    @Override
    protected AfterCommit commit(DocumentFont font) {
        selectedFont = font;
        return AfterCommit.CLOSE;
    }

    /**
     * @return the font this controller was constructed with, unless OK was pressed
     */
    DocumentFont getSelectedFont() {
        return selectedFont;
    }
}
