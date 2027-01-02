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
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A rule by which a song cleans the raw text of one of its fields.
 *
 * <p>A line break is any line terminator of Unicode, with a carriage return and line feed as one.
 * A cleaned text holds each as a line feed.
 */
public enum TextRule {

    /**
     * The text without the characters that an XML 1.0 document cannot hold, and with no
     * white space at either end, as {@link String#strip()} defines white space. A no-break space
     * beside visible text stays.
     */
    PLAIN,

    /**
     * {@link #PLAIN}, and also: a run of spaces after a character that is not white space is one
     * space, two or more hyphens are an em dash, three or more dots are an ellipsis, and straight
     * quotes are curly. A quote opens at the start of a line, and after white space, a no-break
     * space, an opening bracket or an opening quote. After an en dash or an em dash it opens when
     * the next character that is not a quote is a letter or a digit, and so does a double quote
     * after a hyphen. Every other quote closes, so an apostrophe inside a word is {@code ’}, as are
     * both of {@code rock-'n'-roll}.
     */
    TYPOGRAPHIC,

    /**
     * {@link #TYPOGRAPHIC}, and also: each short A is the plain letter, {@code a} or {@code A}. A
     * short A is {@code ă} or {@code Ă}, as one character or as {@code a} or {@code A} followed by
     * a combining breve. One that a further combining mark follows is a different letter and stays.
     */
    TYPOGRAPHIC_PLAIN_A;

    public static final String LINE_FEED = "\n";

    private static final Pattern LINE_BREAK_PATTERN = Pattern.compile("\\R");

    private static final Pattern SHORT_A_PATTERN = Pattern.compile("(?:[\u0103\u0102]|[aA]\u0306)(?!\\p{M})");

    // The complement of the Char production of XML 1.0. A surrogate that is not in a pair is in it.
    private static final Pattern UNSTORABLE_CHARACTER_PATTERN = Pattern.compile(
        "[^\\t\\n\\r\\x{20}-\\x{D7FF}\\x{E000}-\\x{FFFD}\\x{10000}-\\x{10FFFF}]"
    );

    // These draw nothing and are neither white space, control nor format characters. U+2800 is
    // the blank braille pattern. The others are the assigned characters outside Cf that have the
    // Unicode property Default_Ignorable_Code_Point, listed because Pattern has no name for it.
    private static final String OTHER_UNDRAWN_CHARACTERS =
        "\\x{2800}"
            + "\\x{034F}\\x{115F}\\x{1160}\\x{17B4}\\x{17B5}\\x{180B}-\\x{180D}\\x{180F}\\x{3164}"
            + "\\x{FE00}-\\x{FE0F}\\x{FFA0}\\x{E0100}-\\x{E01EF}";

    private static final Pattern VISIBLE_CHARACTER_PATTERN = Pattern.compile(
        "[^\\p{IsWhite_Space}\\p{Cc}\\p{Cf}" + OTHER_UNDRAWN_CHARACTERS + ']'
    );

    // The marks are needed: in Devanagari and Bengali a vowel sign is a combining mark, so without
    // them a word is cut off after its first consonant. The zero-width non-joiner (U+200C) and joiner
    // (U+200D) are needed too: in those scripts they choose the shape of the letters before them, and
    // Unicode makes them format characters, neither letters nor marks.
    private static final String LETTERS_WITH_MARKS_AND_JOINERS = "\\p{L}[\\p{L}\\p{M}\\x{200C}\\x{200D}]*";

    private static final Pattern FIRST_WORD_PATTERN = Pattern.compile(
        "^\\p{IsWhite_Space}*("
            + LETTERS_WITH_MARKS_AND_JOINERS
            + "(?:['\u2019]" + LETTERS_WITH_MARKS_AND_JOINERS + ")*+)"
    );

    /**
     * @param text raw text, as typed or read from storage
     * @return {@code ""} when {@code text} has no {@linkplain #hasVisibleText visible text}
     * @invariant idempotent: {@code clean(clean(text))} equals {@code clean(text)}
     */
    public String clean(String text) {
        if (!hasVisibleText(text)) {
            return "";
        }

        var plain = removeUnstorableCharacters(withLineFeeds(text)).strip();

        return switch (this) {
            case PLAIN -> plain;
            case TYPOGRAPHIC -> Typography.apply(plain);
            case TYPOGRAPHIC_PLAIN_A -> withPlainA(Typography.apply(plain));
        };
    }

    /**
     * For a text in which neither a blank line nor an indent means anything.
     *
     * @param text raw text, as typed or read from storage
     * @return the lines of {@code text} that {@linkplain #hasVisibleText have visible text}, in order,
     *     each cleaned by this rule and separated by line feeds, or {@code ""} when {@code text} has
     *     no visible text
     * @invariant every line of the result has visible text, and none has white space, as
     *     {@link String#strip()} defines it, at either end
     * @invariant idempotent: {@code cleanEachLine(cleanEachLine(text))} equals
     *     {@code cleanEachLine(text)}
     */
    public String cleanEachLine(String text) {
        return visibleLines(text).map(this::clean).collect(Collectors.joining(LINE_FEED));
    }

    /**
     * @return whether {@code text} holds a character that shows on the page and that an XML 1.0
     *     document can hold. These do not show: white space, a control character, a format character
     *     such as a zero-width joiner, and any other character that draws nothing on its own, such as
     *     a Hangul filler, a variation selector or the blank braille pattern. A no-break space is
     *     white space here, though {@link String#isBlank()} takes it as text.
     */
    public static boolean hasVisibleText(String text) {
        return VISIBLE_CHARACTER_PATTERN.matcher(removeUnstorableCharacters(text)).find();
    }

    /**
     * @return the lines of {@code text} that {@linkplain #hasVisibleText have visible text}, in order,
     *     each {@linkplain String#stripTrailing() stripped at its end} and with no character that an
     *     XML 1.0 document cannot hold
     */
    public static Stream<String> visibleLines(String text) {
        return LINE_BREAK_PATTERN.splitAsStream(text)
            .filter(TextRule::hasVisibleText)
            .map(line -> removeUnstorableCharacters(line).stripTrailing());
    }

    public static boolean holdsLineBreak(String text) {
        return LINE_BREAK_PATTERN.matcher(text).find();
    }

    public static String withLineFeeds(String text) {
        return LINE_BREAK_PATTERN.matcher(text).replaceAll(LINE_FEED);
    }

    /**
     * White space at the start of {@code text}, a no-break space included, is skipped. A word is an
     * unbroken run of letters, each with the combining marks, zero-width joiners and zero-width
     * non-joiners that follow it. An apostrophe, straight or curly, is a part of the word when a
     * letter comes after it and a letter, with what follows it, comes before it.
     *
     * @return the word that {@code text} starts with, or {@code ""} when anything other than a letter
     *     comes first after the white space
     */
    public static String firstWord(String text) {
        var matcher = FIRST_WORD_PATTERN.matcher(text);
        return matcher.find() ? matcher.group(1) : "";
    }

    private static String withPlainA(String text) {
        // The canonical decomposition of a letter with a breve starts with the letter without it.
        return SHORT_A_PATTERN.matcher(text)
            .replaceAll(shortA -> Normalizer.normalize(shortA.group(), Normalizer.Form.NFD).substring(0, 1));
    }

    // A song file with a character that an XML 1.0 document cannot hold does not open again.
    private static String removeUnstorableCharacters(String text) {
        return UNSTORABLE_CHARACTER_PATTERN.matcher(text).replaceAll("");
    }

    private static final class Typography {

        private static final Pattern EM_DASH_PATTERN = Pattern.compile("-{2,}");
        private static final Pattern ELLIPSIS_PATTERN = Pattern.compile("\\.{3,}");
        private static final Pattern MULTIPLE_SPACES_PATTERN = Pattern.compile("(?<=\\P{javaWhitespace}) +");

        private static final char OPENING_DOUBLE_QUOTE = '\u201C';
        private static final char CLOSING_DOUBLE_QUOTE = '\u201D';
        private static final char OPENING_SINGLE_QUOTE = '\u2018';
        private static final char CLOSING_SINGLE_QUOTE = '\u2019';
        private static final char EN_DASH = '\u2013';
        private static final char EM_DASH = '\u2014';
        private static final String ELLIPSIS = "\u2026";

        private static String apply(String text) {
            // The dashes come first, because a quote looks at the dash before it.
            var dashed = EM_DASH_PATTERN.matcher(text).replaceAll(String.valueOf(EM_DASH));
            var result = ELLIPSIS_PATTERN.matcher(curlQuotes(dashed)).replaceAll(ELLIPSIS);

            return MULTIPLE_SPACES_PATTERN.matcher(result).replaceAll(" ");
        }

        // Leading-apostrophe elisions ('tis, '90s) are not disambiguated: they open, like any quote
        // in that place.
        private static String curlQuotes(String text) {
            var result = new StringBuilder(text);

            for (var i = 0; i < result.length(); i++) {
                switch (result.charAt(i)) {
                    case '"' -> result.setCharAt(i, opensAt(result, i) ? OPENING_DOUBLE_QUOTE : CLOSING_DOUBLE_QUOTE);
                    case '\'' -> result.setCharAt(i, opensAt(result, i) ? OPENING_SINGLE_QUOTE : CLOSING_SINGLE_QUOTE);
                    default -> {}
                }
            }

            return result.toString();
        }

        /**
         * @param text whose quotes before {@code index} are already curly
         */
        private static boolean opensAt(CharSequence text, int index) {
            if (index == 0) {
                return true;
            }

            var before = text.charAt(index - 1);

            return switch (before) {
                case '(', '[', '{', OPENING_DOUBLE_QUOTE, OPENING_SINGLE_QUOTE -> true;
                case EN_DASH, EM_DASH -> wordFollows(text, index);
                // A single quote after a hyphen is an elision, as in rock-'n'-roll.
                case '-' -> text.charAt(index) == '"' && wordFollows(text, index);
                default -> Character.isWhitespace(before) || Character.isSpaceChar(before);
            };
        }

        private static boolean wordFollows(CharSequence text, int index) {
            for (var i = index + 1; i < text.length(); i++) {
                if (!isQuote(text.charAt(i))) {
                    return Character.isLetterOrDigit(Character.codePointAt(text, i));
                }
            }

            return false;
        }

        private static boolean isQuote(char character) {
            return switch (character) {
                case '"', '\'', OPENING_DOUBLE_QUOTE, CLOSING_DOUBLE_QUOTE, OPENING_SINGLE_QUOTE,
                    CLOSING_SINGLE_QUOTE -> true;
                default -> false;
            };
        }
    }
}
