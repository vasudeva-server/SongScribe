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

import javax.swing.text.AbstractDocument;
// Disambiguates from javax.print.attribute.AttributeSet (also in java.desktop)
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;

import org.jspecify.annotations.Nullable;

import songscribe.ui.UIUtils;

/**
 * A document filter that judges each insertion and replacement as one {@link ProposedEdit}. A
 * removal is not judged.
 */
abstract class EditFilter extends DocumentFilter {

    /**
     * An insertion or a replacement that the document does not hold yet.
     *
     * @param attrs {@code null} to insert unattributed
     */
    record ProposedEdit(int offset, int length, String text, @Nullable AttributeSet attrs) {

        String prospectiveTextIn(Document doc) throws BadLocationException {
            var current = doc.getText(0, doc.getLength());
            return current.substring(0, offset) + text + current.substring(offset + length);
        }

        boolean fitsIn(Document doc, int maxChars) {
            return doc.getLength() - length + text.length() <= maxChars;
        }

        ProposedEdit withText(String replacement) {
            return new ProposedEdit(offset, length, replacement, attrs);
        }
    }

    /** What the user hears after an edit. */
    enum Signal {
        SILENT,
        BEEP
    }

    /** @param component its document is an {@link AbstractDocument} */
    final void installOn(JTextComponent component) {
        ((AbstractDocument) component.getDocument()).setDocumentFilter(this);
    }

    @Override
    public void insertString(
        FilterBypass fb,
        int offset,
        @Nullable String string,
        AttributeSet attr
    ) throws BadLocationException {
        // An insertion is a replacement of nothing, so one path serves both.
        replace(fb, offset, 0, string, attr);
    }

    @Override
    public void replace(
        FilterBypass fb,
        int offset,
        int length,
        @Nullable String text,
        AttributeSet attrs
    ) throws BadLocationException {
        // A null text is not a rejected edit: JTextComponent#replaceInputMethodText passes
        // it to mean "no text to insert," e.g. while clearing the selection a dead key is
        // about to compose over. The removal must still go through, and no filter judges a
        // removal — taking text out cannot break a rule about what may be in.
        if (text == null) {
            super.replace(fb, offset, length, null, attrs);
            return;
        }

        if (applyEdit(fb, new ProposedEdit(offset, length, text, attrs)) == Signal.BEEP) {
            UIUtils.beep();
        }
    }

    /**
     * An implementation puts {@code edit} in through {@link #accept}, changed or not, or refuses it
     * by not calling that.
     *
     * @return {@link Signal#BEEP} when the edit was refused, or when it went in changed in a way that
     *     the user should notice
     */
    protected abstract Signal applyEdit(FilterBypass fb, ProposedEdit edit) throws BadLocationException;

    protected final void accept(FilterBypass fb, ProposedEdit edit) throws BadLocationException {
        super.replace(fb, edit.offset(), edit.length(), edit.text(), edit.attrs());
    }
}
