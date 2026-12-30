/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.font;

import java.awt.Font;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The style of a face, for comparison by code. {@link FontDescription} names a style for a person.
 *
 * @param words the normalized words of the style, in order; empty when the face states no style
 */
record FaceStyle(List<String> words) {

    private static final Pattern STYLE_PATTERN = Pattern.compile(
        "^(?:(?:Extra)?Light|Regular|Medium|Semi[Bb]old|(?:Extra)?Bold|Black|(?:Extra)" +
        "?Heavy|Thin|Italic" +
        "|Oblique|Condensed).*"
    );

    private static final String ITALIC = "italic";
    private static final String OBLIQUE = "oblique";
    private static final Set<String> SLANT_WORDS = Set.of(ITALIC, OBLIQUE);

    // "Regular" and "Roman" name the normal weight, and "MT" is the mark of a font maker
    // (Monotype), so a face and its italic can differ in them and still have the same weight.
    private static final Set<String> WORDS_WITH_NO_DISTINCT_WEIGHT = Set.of(
        lowerCase(FontDescription.REGULAR_STYLE), "roman", "mt"
    );

    FaceStyle {
        words = List.copyOf(words);
    }

    static FaceStyle of(Font face) {
        var parsed = FontDescription.parsePSName(face.getPSName());
        var family = face.getFamily();
        var styleWords = new ArrayList<>(parse(parsed.style()).words());
        var weightWords = parse(styleAfterFamily(parsed.family(), family)).words();
        var startsWithWeight = Collections.indexOfSubList(styleWords, weightWords) == 0;

        if (!startsWithWeight) {
            styleWords.addAll(0, weightWords);
        }

        // The last word of the family can be the first word of the style, e.g. the family is
        // "Source Sans 3 SemiBold" and the style is "SemiBold" or "SemiBold Italic".
        var lastFamilyWord = family.substring(family.lastIndexOf(' ') + 1);

        if (!styleWords.isEmpty() && lastFamilyWord.equalsIgnoreCase(styleWords.getFirst())) {
            styleWords.removeFirst();
        }

        return new FaceStyle(styleWords);
    }

    /** @param style the style part of a stored font name, which can be empty */
    static FaceStyle parse(String style) {
        if (style.isEmpty()) {
            return new FaceStyle(List.of());
        }

        return new FaceStyle(List.of(FontDescription.parseStyle(style).split(" ")));
    }

    /*
      A font file can run a weight onto the family part of its PostScript name, with or without a
      hyphen after it: "DamascusBold" in the family "Damascus", "OpenSansLight-Italic" in the
      family "Open Sans". Returns an empty text when what follows the family names no style.
    */
    private static String styleAfterFamily(String psFamily, String family) {
        var compactFamily = family.replace(" ", "");

        if (!psFamily.startsWith(compactFamily)) {
            return "";
        }

        var afterFamily = psFamily.substring(compactFamily.length());

        return STYLE_PATTERN.matcher(afterFamily).matches() ? afterFamily : "";
    }

    private static String lowerCase(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    String displayName() {
        return words.isEmpty() ? FontDescription.REGULAR_STYLE : String.join(" ", words);
    }

    /** Whether a word of the style contains {@code part}, without regard to letter case. */
    boolean names(String part) {
        var lowerCasePart = lowerCase(part);

        return words.stream().anyMatch(word -> lowerCase(word).contains(lowerCasePart));
    }

    boolean slanted() {
        return names(ITALIC) || names(OBLIQUE);
    }

    /** Whether this is the italic or oblique style of the same weight and width as {@code upright}. */
    boolean isItalicOf(FaceStyle upright) {
        return slanted()
            && !upright.slanted()
            && weightAndWidthWords().equals(upright.weightAndWidthWords());
    }

    private List<String> weightAndWidthWords() {
        return words.stream()
            .map(FaceStyle::lowerCase)
            .filter(word -> !SLANT_WORDS.contains(word))
            .filter(word -> !WORDS_WITH_NO_DISTINCT_WEIGHT.contains(word))
            .toList();
    }
}
