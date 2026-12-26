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
 * (pressing Enter) that breaks either rule is refused. So is any other insertion without visible
 * text of which nothing would remain. Every other insertion goes in, and then each break past the
 * limit becomes a space and each blank line goes.
 *
 * <p>A deletion is never refused, so it can leave a blank line ahead of another line. An
 * insertion that goes in on another line then takes it out.
 *
 * <p>Every line break that goes in becomes a line feed. The filter beeps whenever it refuses or
 * changes an edit, except when that conversion is the only change.
 *
 * <p>After an edit that goes in, the caret is after the inserted text, also when the filter
 * changed the edit.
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

        // Each correction is an edit of its own, because one replacement across several corrections
        // moves the caret off the inserted text.
        accept(fb, normalized);
        correctTo(fb, folded, normalized.attrs());
        UIUtils.beep();
    }

    private boolean isLostIn(String folded, ProposedEdit edit, Document doc) throws BadLocationException {
        if (edit.text().isEmpty()) {
            return false;
        }

        var withoutInsertion = edit.withText("").prospectiveTextIn(doc);

        return folded.equals(budget.foldWhileEditing(withoutInsertion));
    }

    /** @param folded what {@link LineBudget#foldWhileEditing} gives for the text of the document */
    private static void correctTo(
        FilterBypass fb,
        String folded,
        @Nullable AttributeSet attrs
    ) throws BadLocationException {
        var doc = fb.getDocument();
        var typedLines = doc.getText(0, doc.getLength()).split("\n", -1);
        var lineEnd = doc.getLength();
        var foldedEnd = folded.length();
        var isLineKeptBelow = false;

        // From the end to the start, so that no correction moves the lines still to be compared.
        for (var i = typedLines.length - 1; i >= 0; i--) {
            var line = typedLines[i];
            var lineStart = lineEnd - line.length();

            // Only the last line can be blank and stay, and then it is a line of its own.
            var isKept = TextRule.hasVisibleText(line)
                || (i == typedLines.length - 1 && folded.endsWith('\n' + line));

            if (isKept) {
                if (isLineKeptBelow) {
                    foldedEnd--;

                    if (folded.charAt(foldedEnd) == ' ') {
                        turnBreakIntoSpace(fb, lineEnd, attrs);
                    }
                }

                foldedEnd -= line.length();
                isLineKeptBelow = true;
            } else if (isLineKeptBelow) {
                // The break ahead of the line stays, because it can be the end of the inserted
                // text, and the caret is then after it.
                fb.remove(lineStart, line.length() + 1);
            } else {
                var start = Math.max(0, lineStart - 1);
                fb.remove(start, lineEnd - start);
            }

            lineEnd = lineStart - 1;
        }
    }

    private static void turnBreakIntoSpace(
        FilterBypass fb,
        int breakOffset,
        @Nullable AttributeSet attrs
    ) throws BadLocationException {
        // Swing moves a caret that is at the offset of an insertion past it. With the space after
        // the break, a caret ahead of the break stays there, and one after the break stays after
        // the space.
        fb.insertString(breakOffset + 1, " ", attrs);
        fb.remove(breakOffset, 1);
    }

    private static boolean isOnlyLineBreaks(String text) {
        return !text.isEmpty() && text.chars().allMatch(character -> character == '\n');
    }
}
