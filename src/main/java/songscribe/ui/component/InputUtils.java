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
import javax.swing.JTextField;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;

import org.jspecify.annotations.Nullable;

import songscribe.util.StringUtils;
import songscribe.util.UIUtils;

// Disambiguates from javax.print.attribute.AttributeSet (also in java.desktop)

public final class InputUtils {

    /** Sentinel passed as {@code maxChars} to impose no length limit. */
    public static final int NO_MAX_CHARS = Integer.MAX_VALUE;

    private static final String INTEGER_REGEX = "\\d+";

    private InputUtils() {}

    /**
     * @param component its document is an {@link AbstractDocument}
     */
    public static void addIntegerFilter(JTextComponent component, int maxChars) {
        ((AbstractDocument) component.getDocument())
            .setDocumentFilter(new CustomDocumentFilter(INTEGER_REGEX, maxChars));
    }

    /** Refuses an edit whose inserted text is not all digits. */
    static DocumentFilter integerFilter() {
        return new CustomDocumentFilter(INTEGER_REGEX, NO_MAX_CHARS);
    }

    /**
     * @param field its document is an {@link AbstractDocument}
     */
    public static void addDecimalFilter(JTextField field) {
        addDecimalFilter(field, NO_MAX_CHARS);
    }

    /**
     * @param field its document is an {@link AbstractDocument}
     */
    public static void addDecimalFilter(JTextField field, int maxChars) {
        var document = (AbstractDocument) field.getDocument();
        document.setDocumentFilter(new DecimalDocumentFilter(maxChars));
    }

    /**
     * @param field    its document is an {@link AbstractDocument}
     * @param maxLines at least 1
     */
    public static void addMaxLinesFilter(JTextComponent field, int maxLines) {
        ((AbstractDocument) field.getDocument()).setDocumentFilter(new MaxLinesDocumentFilter(maxLines));
    }

    /**
     * @param attrs {@code null} to insert unattributed, which is what a programmatic
     *              {@code setText} passes
     */
    public record ProposedEdit(int offset, int length, String text, @Nullable AttributeSet attrs) {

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

    /**
     * Base for this class's document filters.
     */
    public abstract static class EditFilter extends DocumentFilter {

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

            applyEdit(fb, new ProposedEdit(offset, length, text, attrs));
        }

        /** Beeps when it alters or refuses {@code edit}, which is the signal every filter here gives. */
        protected abstract void applyEdit(FilterBypass fb, ProposedEdit edit) throws BadLocationException;

        protected final void accept(FilterBypass fb, ProposedEdit edit) throws BadLocationException {
            super.replace(fb, edit.offset(), edit.length(), edit.text(), edit.attrs());
        }
    }

    public static final class DecimalDocumentFilter extends EditFilter {

        private static final Pattern DECIMAL_PATTERN = Pattern.compile("\\d*\\.?\\d*");

        private final int maxChars;

        private DecimalDocumentFilter(int maxChars) {
            this.maxChars = maxChars;
        }

        @Override
        protected void applyEdit(FilterBypass fb, ProposedEdit edit) throws BadLocationException {
            var doc = fb.getDocument();

            if (edit.fitsIn(doc, maxChars)
                && DECIMAL_PATTERN.matcher(edit.prospectiveTextIn(doc)).matches()) {
                accept(fb, edit);
            } else {
                UIUtils.beep();
            }
        }
    }

    public static final class CustomDocumentFilter extends EditFilter {

        private final Pattern pattern;
        private final int maxChars;

        private CustomDocumentFilter(String regex, int maxChars) {
            pattern = Pattern.compile(regex);
            this.maxChars = maxChars;
        }

        @Override
        protected void applyEdit(FilterBypass fb, ProposedEdit edit) throws BadLocationException {
            var text = edit.text();

            if ((text.isEmpty() || pattern.matcher(text).matches())
                && edit.fitsIn(fb.getDocument(), maxChars)) {
                accept(fb, edit);
            } else {
                UIUtils.beep();
            }
        }
    }

    /**
     * A filter that holds its document to a fixed number of lines. An insertion of nothing but
     * line breaks (pressing Enter) past the limit is refused; one carrying text goes in with the
     * surplus breaks folded away, so the text is not lost. A beep means a break was dropped.
     *
     * <p>A beep is all a filter may do: {@link AbstractDocument} holds its write lock across the
     * call, and a modal dialog would pump the event queue inside it. An alert belongs to an
     * {@link javax.swing.InputVerifier}, which runs outside the write.
     */
    public static final class MaxLinesDocumentFilter extends EditFilter {

        private final int maxLines;

        private MaxLinesDocumentFilter(int maxLines) {
            this.maxLines = maxLines;
        }

        @Override
        protected void applyEdit(FilterBypass fb, ProposedEdit edit) throws BadLocationException {
            var doc = fb.getDocument();

            // Fold the line endings of what is going in, not of the document, which holds none
            // because everything written into it comes through here. The comparison below then
            // answers "was a break dropped?" rather than "did anything change at all?" — so a
            // title pasted from a platform that ends its lines differently lands without a beep
            // claiming a break was refused.
            var normalized = edit.withText(StringUtils.normalizeLineEndings(edit.text()));
            var prospective = normalized.prospectiveTextIn(doc);
            var folded = StringUtils.foldSurplusLineBreaks(prospective, maxLines);

            if (folded.equals(prospective)) {
                accept(fb, normalized);
                return;
            }

            // Nothing to preserve, so nothing goes in: the fold exists to keep text a refusal
            // would lose, and an insertion of only breaks carries none.
            if (isOnlyLineBreaks(normalized.text())) {
                UIUtils.beep();
                return;
            }

            // Let the edit through where the user made it, so the caret ends up after what they
            // typed or pasted, and take the surplus break out as a second, separate edit. Doing
            // both at once means one replacement spanning to the end of the document, which
            // leaves the caret at the end rather than in the text.
            accept(fb, normalized);
            replaceDifference(fb, prospective, folded, normalized.attrs());
            UIUtils.beep();
        }

        /**
         * The stretch is found by comparing, not assumed to sit at the insertion: typing a break
         * ahead of an existing one makes the existing one surplus.
         */
        private static void replaceDifference(
            FilterBypass fb,
            String current,
            String folded,
            @Nullable AttributeSet attrs
        ) throws BadLocationException {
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
            return (
                !text.isEmpty() &&
                text.chars().allMatch(character -> character == '\n' || character == '\r')
            );
        }
    }
}
