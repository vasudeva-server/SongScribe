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

package songscribe.dom;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What a song says about itself, apart from its music and its words.
 */
public record SongMetadata(SongNumber number, SongTitle title, SongSubtitle subtitle, Attribution attribution) {

    private static final Pattern DIACRITICS_PATTERN = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    // Windows or macOS refuses these characters in a file name, and the save window reads a slash
    // as a folder boundary. White space, a line break of the title included, goes with them so that
    // no run of spaces is left. Windows also refuses a straight double quote, which a title never
    // holds.
    private static final Pattern FILE_NAME_GAP_PATTERN = Pattern.compile("[\\p{IsWhite_Space}/\\\\:*?<>|]+");

    private static final String FILE_NAME_NUMBER_FORMAT = "%03d";

    public String numberedTitle() {
        return title.numbered(number);
    }

    /**
     * @return the name, without an extension, for the file of a song that has none: the title
     *     without diacritics, after the number padded with zeros to three digits when the song has
     *     one, with a space between them. Empty when the song has no number and its title leaves
     *     nothing.
     * @invariant one space stands for each run of white space and of the characters
     *     {@code / \ : * ? < > |} in the title, and the result neither starts nor ends with one
     * @invariant the result is in Unicode normalization form NFC
     */
    public String suggestedFileName() {
        var decomposed = Normalizer.normalize(title.text(), Normalizer.Form.NFD);
        var withoutDiacritics = DIACRITICS_PATTERN.matcher(decomposed).replaceAll("");
        var plainTitle = Normalizer.normalize(withoutDiacritics, Normalizer.Form.NFC);
        var titleInFileName = FILE_NAME_GAP_PATTERN.matcher(plainTitle).replaceAll(" ").strip();

        if (!(number instanceof SongNumber.Numbered numbered)) {
            return titleInFileName;
        }

        var numberInFileName = String.format(Locale.ROOT, FILE_NAME_NUMBER_FORMAT, numbered.value());

        return titleInFileName.isEmpty() ? numberInFileName : numberInFileName + ' ' + titleInFileName;
    }
}
