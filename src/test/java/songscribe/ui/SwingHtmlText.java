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

package songscribe.ui;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import javax.swing.text.BadLocationException;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;

/** The lines of text that Swing shows for a piece of HTML. */
final class SwingHtmlText {

    private static final char NON_BREAKING_SPACE = '\u00A0';

    private SwingHtmlText() {
    }

    /** The lines, without the leading and trailing blank ones; a non-breaking space reads as a space. */
    static List<String> linesOf(String html) throws IOException, BadLocationException {
        var kit = new HTMLEditorKit();
        var document = (HTMLDocument) kit.createDefaultDocument();
        kit.read(new StringReader(html), document, 0);
        var text = new StringBuilder(document.getText(0, document.getLength()));

        // A <br> is a space in the document's text, told apart only by its element.
        for (var offset = 0; offset < text.length(); offset++) {
            var elementName = document.getCharacterElement(offset).getName();

            if (elementName.equals(HTML.Tag.BR.toString())) {
                text.setCharAt(offset, '\n');
            }
        }

        // strip() leaves a non-breaking space, so the spaces that the HTML keeps survive it.
        return text.toString()
            .strip()
            .replace(NON_BREAKING_SPACE, ' ')
            .lines()
            .toList();
    }
}
