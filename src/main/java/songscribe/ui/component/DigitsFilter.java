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

import java.util.regex.Pattern;
import javax.swing.text.BadLocationException;

import songscribe.util.UIUtils;

/** Refuses an edit whose inserted text is not all digits, or that would pass a length limit. */
final class DigitsFilter extends EditFilter {

    /** Sentinel passed as {@code maxChars} to impose no length limit. */
    static final int NO_MAX_CHARS = Integer.MAX_VALUE;

    private static final Pattern DIGITS = Pattern.compile("\\d+");

    private final int maxChars;

    DigitsFilter(int maxChars) {
        this.maxChars = maxChars;
    }

    @Override
    protected void applyEdit(FilterBypass fb, ProposedEdit edit) throws BadLocationException {
        var text = edit.text();

        if ((text.isEmpty() || DIGITS.matcher(text).matches())
            && edit.fitsIn(fb.getDocument(), maxChars)) {
            accept(fb, edit);
        } else {
            UIUtils.beep();
        }
    }
}
