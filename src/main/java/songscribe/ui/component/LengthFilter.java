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
package songscribe.ui.component;

import javax.swing.text.BadLocationException;

/** Refuses an edit after which the text would not be a {@link LengthText} in the making. */
final class LengthFilter extends EditFilter {

    @Override
    protected Signal applyEdit(FilterBypass fb, ProposedEdit edit) throws BadLocationException {
        if (LengthText.isPartial(edit.prospectiveTextIn(fb.getDocument()))) {
            accept(fb, edit);
            return Signal.SILENT;
        }

        return Signal.BEEP;
    }
}
