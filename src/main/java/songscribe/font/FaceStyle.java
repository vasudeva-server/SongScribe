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
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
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

    private static final int REGULAR_WEIGHT = 400;
    private static final int MEDIUM_WEIGHT = 500;

    // The weight classes of the OpenType specification (usWeightClass in the OS/2 table), with the
    // names that font makers give them. "Demi" is here also because the style "Demi Bold" has two
    // words. "W0" to "W9" are the weights that Japanese fonts, such as Hiragino, state as numbers.
    private static final Map<String, Integer> WEIGHTS = Map.ofEntries(
        Map.entry("w0", 50),
        Map.entry("ultrathin", 50),
        Map.entry("w1", 100),
        Map.entry("hairline", 100),
        Map.entry("thin", 100),
        Map.entry("w2", 200),
        Map.entry("extralight", 200),
        Map.entry("ultralight", 200),
        Map.entry("w3", 300),
        Map.entry("light", 300),
        Map.entry("w4", REGULAR_WEIGHT),
        Map.entry("w5", MEDIUM_WEIGHT),
        Map.entry("medium", MEDIUM_WEIGHT),
        Map.entry("w6", 600),
        Map.entry("demi", 600),
        Map.entry("demibold", 600),
        Map.entry("semibold", 600),
        Map.entry("w7", 700),
        Map.entry("bold", 700),
        Map.entry("w8", 800),
        Map.entry("extrabold", 800),
        Map.entry("ultrabold", 800),
        Map.entry("w9", 900),
        Map.entry("black", 900),
        Map.entry("heavy", 900),
        Map.entry("extraheavy", 950),
        Map.entry("ultraheavy", 950)
    );

    FaceStyle {
        words = List.copyOf(words);
    }

    /** The style without a weight that the name of the family ends with. */
    static FaceStyle of(Font face) {
        var styleWords = statedWords(face);

        // The last word of the family can be the first word of the style, e.g. the family is
        // "Source Sans 3 SemiBold" and the style is "SemiBold" or "SemiBold Italic".
        if (!styleWords.isEmpty() && lastWordOfFamily(face).equalsIgnoreCase(styleWords.getFirst())) {
            styleWords.removeFirst();
        }

        return new FaceStyle(styleWords);
    }

    /** The style with a weight that the name of the family ends with, as in "Source Sans 3 SemiBold". */
    static FaceStyle withFamilyWeight(Font face) {
        var styleWords = statedWords(face);
        var lastFamilyWord = lastWordOfFamily(face);

        if (isWeight(lastFamilyWord) && styleWords.stream().noneMatch(FaceStyle::isWeight)) {
            styleWords.addFirst(lastFamilyWord);
        }

        return new FaceStyle(styleWords);
    }

    private static List<String> statedWords(Font face) {
        var parsed = FontDescription.parsePSName(face.getPSName());
        var styleWords = new ArrayList<>(parse(parsed.style()).words());
        var weightWords = parse(styleAfterFamily(parsed.family(), face.getFamily())).words();
        var startsWithWeight = Collections.indexOfSubList(styleWords, weightWords) == 0;

        if (!startsWithWeight) {
            styleWords.addAll(0, weightWords);
        }

        return styleWords;
    }

    private static String lastWordOfFamily(Font face) {
        var family = face.getFamily();
        return family.substring(family.lastIndexOf(' ') + 1);
    }

    private static boolean isWeight(String word) {
        return WEIGHTS.containsKey(lowerCase(word));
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

    /**
     * The style among {@code candidates} that is nearest to this one. Each rule decides only between
     * the styles that the rules before it leave equal:
     *
     * <ol>
     *   <li>A style that is slanted exactly when this one is comes before one that is not. Italic and
     *       oblique are both slanted.
     *   <li>The nearest weight comes first. A style that names no weight is regular.
     *   <li>Of two weights that are equally near, the heavier one comes first when this style is heavier
     *       than medium, and the lighter one otherwise. So semibold gives bold, and medium gives regular.
     *   <li>A style with the same words besides weight and slant, such as "Condensed", comes before one
     *       with others.
     *   <li>The first one in {@code candidates} comes first.
     * </ol>
     *
     * @param candidates at least one style
     * @invariant the result is one of {@code candidates}
     */
    FaceStyle nearestOf(List<FaceStyle> candidates) {
        var ownWeight = weight();
        var ownWidthWords = widthWords();

        var nearness = Comparator
            .comparing((FaceStyle style) -> style.slanted() != slanted())
            .thenComparing(style -> Math.abs(style.weight() - ownWeight))
            .thenComparing(style -> ownWeight > MEDIUM_WEIGHT ? -style.weight() : style.weight())
            .thenComparing(style -> !style.widthWords().equals(ownWidthWords));

        return Collections.min(candidates, nearness);
    }

    private int weight() {
        return words.stream()
            .map(word -> WEIGHTS.get(lowerCase(word)))
            .filter(Objects::nonNull)
            .findFirst()
            .orElse(REGULAR_WEIGHT);
    }

    private List<String> widthWords() {
        return weightAndWidthWords().stream().filter(word -> !isWeight(word)).toList();
    }

    private List<String> weightAndWidthWords() {
        return words.stream()
            .map(FaceStyle::lowerCase)
            .filter(word -> !SLANT_WORDS.contains(word))
            .filter(word -> !WORDS_WITH_NO_DISTINCT_WEIGHT.contains(word))
            .toList();
    }
}
