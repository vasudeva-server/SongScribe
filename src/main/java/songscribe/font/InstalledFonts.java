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
import java.awt.font.TextAttribute;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.FontUtils;
import org.jspecify.annotations.Nullable;

import songscribe.error.RuntimeError;
import songscribe.error.UserMessage;

/**
 * The faces installed on the host system, the resolution of a stored font name to one of them, and
 * the look and feel's label font.
 * <p>
 * Every installed face handed out from here has kerning switched on. The label font is as the look
 * and feel declares it.
 * <p>
 * The set of installed faces is read once, on first use, and never re-read: a face installed
 * while the application is running is not seen. Local faces the application ships must be
 * registered by {@link LocalFonts} before the first query.
 * <p>
 * Callable from any thread with no locking.
 */
public final class InstalledFonts {

    private InstalledFonts() {}

    /**
     * Every installed face, kerned, at the size the system reports it in. The list is never empty,
     * because a system with no fonts is a fatal error.
     *
     * @return the installed faces, in the order the graphics environment lists them
     */
    public static List<Font> getAllFonts() {
        return Holder.INSTANCE.all();
    }

    private static Set<String> getFamilyNames() {
        return Holder.INSTANCE.familyNames();
    }

    private static Map<String, Font> getPSFonts() {
        return Holder.INSTANCE.byPsName();
    }

    /**
     * Resolves a stored font name to an installed face at the requested size.
     * <p>
     * A stored name is not guaranteed to name an installed face: a document may have been written
     * on a machine with fonts this one does not have, and a hand-edited or older document may
     * store a display family such as {@code SignPainter} where a PostScript name is expected. The
     * method therefore always answers with a usable face, trying in turn:
     * <ol>
     *   <li>the installed face whose PostScript name is {@code psName};</li>
     *   <li>the PLAIN face of the installed family named {@code psName};</li>
     *   <li>the Source Sans 3 face closest to the weight and slant {@code psName} describes;</li>
     *   <li>the look-and-feel's label font.</li>
     * </ol>
     * The substitution is silent, so a caller cannot tell which step answered; a caller that
     * needs to know whether the exact face exists must ask {@link #getAllFonts()} itself.
     *
     * @param psName the PostScript name stored for the font, or the family name in an older document
     * @param size   the size of the returned face, in units of the space that it is drawn in, not in points
     *     on paper
     * @return a face at {@code size}, never null and never a face the system cannot draw
     * @invariant the returned face carries kerning unless the label font is the one that answered
     */
    public static Font createFont(String psName, float size) {
        var font = getPSFonts().get(psName);

        if (font == null) {
            font = findFamilyFont(psName);
        }

        if (font == null) {
            font = findClosestSourceSans3Font(psName);
        }

        if (font == null) {
            font = labelFont();
        }

        return font.deriveFont(size);
    }

    /**
     * The italic or oblique font that goes with {@code font}, at the same size.
     * <p>
     * The result has the same family and weight when such an italic or oblique face is installed.
     * Otherwise the weight can differ.
     *
     * @return {@code font} itself when it is already italic or oblique
     */
    public static Font italicOf(Font font) {
        var style = FaceStyle.of(font);

        if (font.isItalic() || style.slanted()) {
            return font;
        }

        var family = font.getFamily();

        for (var face : getAllFonts()) {
            if (face.getFamily().equals(family) && FaceStyle.of(face).isItalicOf(style)) {
                return face.deriveFont(font.getSize2D());
            }
        }

        // AWT gives a face without a weight constant, such as a medium one, the italic of another
        // weight, or a slanted copy when the family's own italic is a bundled face.
        return font.deriveFont(font.getStyle() | Font.ITALIC);
    }

    /**
     * The face of another family that is nearest in style to {@code face}, so that bold text stays bold
     * and italic text stays italic. {@link FaceStyle#nearestOf} states which one is nearest.
     *
     * @param family the name of an installed family
     */
    public static Font nearestFaceOf(Font face, String family) {
        var faces = getAllFonts().stream().filter(candidate -> candidate.getFamily().equals(family)).toList();
        var styles = faces.stream().map(FaceStyle::withFamilyWeight).toList();
        var nearest = FaceStyle.withFamilyWeight(face).nearestOf(styles);

        return faces.get(styles.indexOf(nearest));
    }

    /** Requires the look and feel to be installed. */
    public static Font labelFont() {
        return UIManager.getFont("Label.font");
    }

    /*
      Resolves a font by family name when the PS-name lookup misses — a hand-edited or
      older document may store a display family (e.g. "SignPainter") rather than a
      PostScript name. Returns a kerned PLAIN face of that family, or null when the family
      is not installed. Only the family is known here (weight/style are not carried), so
      the PLAIN face is used.
    */
    @Nullable
    private static Font findFamilyFont(String family) {
        if (!getFamilyNames().contains(family)) {
            return null;
        }

        return deriveKernedFont(new Font(family, Font.PLAIN, 1));
    }

    /*
      Derives the closest Source Sans 3 SongScribe PostScript name from an arbitrary
      font name that was not found in the PS fonts map.
      Returns null if no Source Sans 3 SongScribe face is registered.
    */
    @Nullable
    private static Font findClosestSourceSans3Font(String psName) {
        var style = FaceStyle.parse(FontDescription.parsePSName(psName).style());
        var suffix = resolveSourceSans3Suffix(style);
        return getPSFonts().get(SourceSans3Font.PS_PREFIX + suffix);
    }

    /*
      Maps a style to the appropriate Source Sans 3 SongScribe PostScript suffix.
      Weight precedence: semibold > medium > bold > slant only > regular. When the
      style is italic or oblique and also names a weight, "Italic" is appended.
    */
    private static String resolveSourceSans3Suffix(FaceStyle style) {
        var isSemiBold = style.names("semibold");
        var isMedium = style.names("medium");
        // "semibold" also contains "bold", so exclude it to keep the flags independent
        // of the branch order below.
        var isBold = style.names("bold") && !isSemiBold;
        var isItalic = style.slanted();

        String weightSuffix;

        if (isSemiBold) {
            weightSuffix = "SemiBold";
        } else if (isMedium) {
            weightSuffix = "Medium";
        } else if (isBold) {
            weightSuffix = "Bold";
        } else if (isItalic) {
            return "Italic";
        } else {
            weightSuffix = "Regular";
        }

        if (isItalic) {
            return weightSuffix + "Italic";
        }

        return weightSuffix;
    }

    /**
     * Package-private: kerning is a promise this package makes about every face it hands out.
     */
    static Font deriveKernedFont(Font font) {
        var attributes = new HashMap<TextAttribute, Object>();
        attributes.put(TextAttribute.KERNING, TextAttribute.KERNING_ON);
        return font.deriveFont(attributes);
    }

    /*
      Asks the graphics environment for its faces and builds the two indexes over them in the
      same pass, so the answer is complete before anything can be read from it.
    */
    private static Faces readInstalledFaces() {
        var fonts = FontUtils.getAllFonts();

        if (fonts == null || fonts.length == 0) {
            throw RuntimeError.exit(
                "Could not load system fonts",
                new UserMessage("SongScribe could not load the fonts installed on your system and must quit.")
            );
        }

        var families = new HashSet<String>();
        var fontsByPsName = new HashMap<String, Font>();
        var kernedFonts = new ArrayList<Font>(fonts.length);

        for (var font : fonts) {
            families.add(font.getFamily());
            var kernedFont = deriveKernedFont(font);
            kernedFonts.add(kernedFont);
            fontsByPsName.put(font.getPSName(), kernedFont);
        }

        return new Faces(
            List.copyOf(kernedFonts),
            Set.copyOf(families),
            Map.copyOf(fontsByPsName)
        );
    }

    /**
     * The values of {@code byPsName} are exactly the elements of {@code all}; all three are
     * immutable.
     */
    private record Faces(List<Font> all, Set<String> familyNames, Map<String, Font> byPsName) {}

    /**
     * Initialization-on-demand holder: a partially built index would answer with the wrong face
     * rather than fail, so the read must happen exactly once.
     */
    private static final class Holder {
        static final Faces INSTANCE = readInstalledFaces();
    }
}
