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

package songscribe.font;

import java.awt.Font;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A face named the way a person reads it, rather than the way a font file spells it.
 * <p>
 * The names are for a person to read. Code that compares two styles uses {@link FaceStyle}.
 * Nothing here round-trips: a stored font name is resolved by {@link InstalledFonts#createFont}.
 */
public final class FontDescription {

    /** The style of a face that names no style of its own. */
    public static final String REGULAR_STYLE = "Regular";

    private static final Pattern OSF_PATTERN = Pattern.compile("OsF");
    private static final Pattern COMPOUND_STYLE_PATTERN = Pattern.compile(
        "\\b([SD]emi|Ultra|Extra)(Bold|Light|Heavy)"
    );
    private static final Pattern CAMEL_CASE_PATTERN = Pattern.compile(
        "(\\p{Ll})(\\p{Lu})"
    );

    private record Abbreviation(Pattern pattern, String expansion) {}

    private static final List<Abbreviation> ABBREVIATIONS =
        Arrays.asList(
            new Abbreviation(Pattern.compile("\\bIta?\\b"), "Italic"),
            new Abbreviation(Pattern.compile("\\bSC\\b"), "Small Caps"),
            new Abbreviation(Pattern.compile("\\b(?:Cn|Cond)\\b"), "Condensed"),
            new Abbreviation(Pattern.compile("\\bExt\\b"), "Extended"),
            new Abbreviation(Pattern.compile("\\bExp\\b"), "Expanded"),
            new Abbreviation(Pattern.compile("\\bDB\\b"), "Demi Bold"),
            new Abbreviation(Pattern.compile("\\bSupp\\b"), "Supplemental")
        );

    record ParsedFontName(String family, String style) {}

    private FontDescription() {}

    public static String full(DocumentFont documentFont) {
        var font = documentFont.resolve();
        return font.getFamily() + ' ' + style(font) + ' ' + documentFont.size().points() + " pt";
    }

    /**
     * The style of a face, named for a person and normalized.
     * <p>
     * Normalization is what makes two faces from different foundries comparable in a list:
     * abbreviations are expanded to whole words ({@code It} to {@code Italic}), run-together
     * camel case is split into words while compound weights stay one word ({@code SemiBoldIt}
     * to {@code Semibold Italic}), and a weight the family name already ends with is not said
     * twice — the {@code Source Sans 3 SemiBold} family's own face is {@value #REGULAR_STYLE}, not
     * {@code SemiBold}.
     *
     * @param font the face to describe
     * @return the normalized style description
     * @invariant the result is never empty; a face whose file declares no style, or whose style
     *            is entirely absorbed by the family name, is described as {@value #REGULAR_STYLE}
     */
    public static String style(Font font) {
        return FaceStyle.of(font).displayName();
    }

    /**
     * A PostScript name is usually {@code FamilyName-StyleName} or {@code FamilyName_StyleName}.
     * Hyphens in the style name are removed, and the style is empty when none is found.
     */
    static ParsedFontName parsePSName(String psName) {
        var parts = Arrays.asList(psName.split("_"));

        if (parts.size() > 1) {
            parts.set(1, parts.get(1).replace("-", ""));
            return new ParsedFontName(parts.getFirst(), parts.get(1));
        }

        parts = Arrays.asList(psName.split("-"));

        // A single part can still hold a style run onto the family, as in "DamascusBold". Only the
        // family that the face reports can tell the two apart, and it is not known here.
        if (parts.size() == 1) {
            return new ParsedFontName(parts.getFirst(), "");
        }

        // There may actually be a hyphen in the family name, only the last part is the styles
        return new ParsedFontName(
            String.join("-", parts.subList(0, parts.size() - 1)),
            parts.getLast()
        );
    }

    static String parseStyle(String style) {
        var result = OSF_PATTERN.matcher(style).replaceAll("Oldstyle Figures");

        // Normalize the capitalization of compond styles like "SemiBold" to "Semibold"
        // so that they don't become multiple words.
        result = COMPOUND_STYLE_PATTERN.matcher(result).replaceAll(
            matchResult ->
                matchResult.group(1) + matchResult.group(2).toLowerCase(Locale.ROOT)
        );

        result = CAMEL_CASE_PATTERN.matcher(result).replaceAll("$1 $2");

        for (var abbr : ABBREVIATIONS) {
            result = abbr.pattern().matcher(result).replaceAll(abbr.expansion());
        }

        return result;
    }
}
