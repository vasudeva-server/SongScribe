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
import javax.swing.text.JTextComponent;

import org.jspecify.annotations.Nullable;

import songscribe.dom.LineBudget;
import songscribe.dom.TextRule;
import songscribe.util.UIUtils;

/**
 * A filter that holds its document to a fixed number of lines, of which only the last may be
 * blank: that is the line the user is about to type. A blank line has no
 * {@linkplain TextRule#hasVisibleText visible text}. An insertion of nothing but line breaks
 * (pressing Enter) that breaks either rule is refused, and so is a blank one that would leave a
 * blank line ahead of another line. An insertion with text goes in, and then each break past
 * the limit becomes a space and each blank line goes, so the text is not lost.
 *
 * <p>A deletion is never refused, so it can leave a blank line ahead of another line. An
 * insertion of text on another line then takes it out.
 *
 * <p>Every line break that goes in becomes a line feed. The filter beeps whenever it refuses or
 * changes an edit, except when that conversion is the only change.
 *
 * <p>A beep is all a filter may do: {@link AbstractDocument} holds its write lock across the
 * call, and a modal dialog would pump the event queue inside it. An alert belongs to an
 * {@link javax.swing.InputVerifier}, which runs outside the write.
 */
public final class MaxLinesFilter extends EditFilter {

    private final LineBudget budget;

    private MaxLinesFilter(LineBudget budget) {
        this.budget = budget;
    }

    /**
     * @param field its document is an {@link AbstractDocument}
     */
    public static void install(JTextComponent field, LineBudget budget) {
        new MaxLinesFilter(budget).installOn(field);
    }

    @Override
    protected void applyEdit(FilterBypass fb, ProposedEdit edit) throws BadLocationException {
        var doc = fb.getDocument();

        // The document needs no such change, because everything written into it comes through
        // here.
        var normalized = edit.withText(TextRule.withLineFeeds(edit.text()));
        var prospective = normalized.prospectiveTextIn(doc);

        // Do not compare with the folded text instead. The fold drops a line of spaces that has
        // no line with visible text above it, so it would take out a space typed into an empty
        // field.
        if (budget.allowsWhileEditing(prospective)) {
            accept(fb, normalized);
            return;
        }

        var folded = budget.foldWhileEditing(prospective);

        // Nothing to preserve, so nothing goes in: the fold exists to keep text a refusal
        // would lose.
        if (isOnlyLineBreaks(normalized.text()) || isLostIn(folded, normalized, doc)) {
            UIUtils.beep();
            return;
        }

        // Let the edit through where the user made it, so the caret ends up after what they
        // typed or pasted, and take out what the fold drops as a second, separate edit. Doing
        // both at once means one replacement spanning to the end of the document, which
        // leaves the caret at the end rather than in the text.
        accept(fb, normalized);
        replaceDifference(fb, folded, normalized.attrs());
        UIUtils.beep();
    }

    private boolean isLostIn(String folded, ProposedEdit edit, Document doc) throws BadLocationException {
        if (edit.text().isEmpty()) {
            return false;
        }

        var withoutInsertion = edit.withText("").prospectiveTextIn(doc);

        return folded.equals(budget.foldWhileEditing(withoutInsertion));
    }

    private static void replaceDifference(
        FilterBypass fb,
        String folded,
        @Nullable AttributeSet attrs
    ) throws BadLocationException {
        var doc = fb.getDocument();
        var current = doc.getText(0, doc.getLength());

        // The stretch is found by comparing, and is not assumed to sit at the insertion: typing
        // a break ahead of an existing one makes the existing one surplus.
        var prefix = 0;

        while (prefix < current.length()
            && prefix < folded.length()
            && current.charAt(prefix) == folded.charAt(prefix)) {
            prefix++;
        }

        var suffix = 0;

        while (suffix < current.length() - prefix
            && suffix < folded.length() - prefix
            && current.charAt(current.length() - 1 - suffix) == folded.charAt(folded.length() - 1 - suffix)) {
            suffix++;
        }

        fb.replace(
            prefix,
            current.length() - prefix - suffix,
            folded.substring(prefix, folded.length() - suffix),
            attrs
        );
    }

    private static boolean isOnlyLineBreaks(String text) {
        return !text.isEmpty() && text.chars().allMatch(character -> character == '\n');
    }
}
