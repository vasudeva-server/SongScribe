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

import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * How a song cleans a raw text before it holds it. Every text of a song is cleaned by one of these
 * rules, and each rule gives {@code ""} for a text with no {@linkplain #hasVisibleText visible
 * text}.
 *
 * <p>A line break is any line terminator of Unicode, with a carriage return and line feed as one.
 * A cleaned text holds each as a line feed.
 */
public enum TextRule {

    /**
     * The text without the characters that {@link #removeUnstorableCharacters} removes, and with no
     * white space at either end, as {@link String#strip()} defines white space. A no-break space
     * beside visible text stays.
     */
    PLAIN,

    /**
     * {@link #PLAIN}, then each run of spaces after a character that is not white space becomes one
     * space, straight quotes become curly, two or more hyphens become an em dash, and three or more
     * dots become an ellipsis.
     */
    TYPOGRAPHIC,

    /**
     * {@link #TYPOGRAPHIC}, then each {@code ă} becomes {@code a} and each {@code Ă} becomes
     * {@code A}.
     */
    TYPOGRAPHIC_PLAIN_A;

    private static final Pattern LINE_BREAK_PATTERN = Pattern.compile("\\R");

    private static final String LINE_FEED = "\n";

    private static final Pattern MULTIPLE_SPACES_PATTERN = Pattern.compile("(?<=\\S) +");

    // Smart double quotes. Opening after whitespace / line start / a quote;
    // closing before whitespace / line end / closing punctuation; fallback = closing.
    //   "hi" → "hi"
    private static final Pattern OPENING_DOUBLE_QUOTE_PATTERN =
        Pattern.compile("(?<=\\s|^|\")\"", Pattern.MULTILINE);
    private static final Pattern CLOSING_DOUBLE_QUOTE_PATTERN =
        Pattern.compile("\"(?=\\s|$|[.,!?;:\"])", Pattern.MULTILINE);

    // Smart single quotes / apostrophes. Opening after whitespace / line start / a
    // quote; closing/apostrophe before whitespace / line end / closing punctuation
    // or an s/t/ll/ve/re contraction; fallback = apostrophe.
    //   'hello' → 'hello'    don't → don't    God's → God's
    // The lookbehind also accepts the curly left double quote (U+201C): the
    // double-quote pass runs first, so a single quote nested inside double quotes
    // ("'word'") sees a curly “ before it and must still open as ‘.
    private static final Pattern OPENING_SINGLE_QUOTE_PATTERN =
        Pattern.compile("(?<=\\s|^|\"|“)'", Pattern.MULTILINE);
    private static final Pattern CLOSING_SINGLE_QUOTE_PATTERN =
        Pattern.compile("'(?=\\s|$|[.,!?;:\"]|s\\b|t\\b|ll\\b|ve\\b|re\\b)", Pattern.MULTILINE);

    // Greedy collapse: two-or-more hyphens → one em dash; three-or-more dots → one ellipsis.
    //   -- / --- / ---- → —      ... / .... → …      (single "-" and spaced ". . ." untouched)
    private static final Pattern EM_DASH_PATTERN = Pattern.compile("-{2,}");
    private static final Pattern ELLIPSIS_PATTERN = Pattern.compile("\\.{3,}");

    private static final String OPENING_DOUBLE_QUOTE = "“";  // U+201C
    private static final String CLOSING_DOUBLE_QUOTE = "”";  // U+201D
    private static final String OPENING_SINGLE_QUOTE = "‘";  // U+2018
    private static final String CLOSING_SINGLE_QUOTE = "’";  // U+2019
    private static final String EM_DASH = "—";               // U+2014
    private static final String ELLIPSIS = "…";              // U+2026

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

    /**
     * @param text raw text, as typed or read from storage
     * @return {@code ""} when {@code text} has no {@linkplain #hasVisibleText visible text}
     * @invariant idempotent: {@code clean(clean(text))} equals {@code clean(text)}
     * @invariant under {@link #TYPOGRAPHIC_PLAIN_A} the result holds no {@code ă} and no {@code Ă}
     */
    public String clean(String text) {
        if (!hasVisibleText(text)) {
            return "";
        }

        var plain = removeUnstorableCharacters(withLineFeeds(text)).strip();

        return switch (this) {
            case PLAIN -> plain;
            case TYPOGRAPHIC -> typographic(plain);
            case TYPOGRAPHIC_PLAIN_A -> typographic(plain).replace("ă", "a").replace("Ă", "A");
        };
    }

    /**
     * @return whether {@code text} holds a character that shows on the page and that
     *     {@link #removeUnstorableCharacters} keeps. These do not show: white space, a control
     *     character, a format character such as a zero-width joiner, and any other character that
     *     draws nothing on its own, such as a Hangul filler, a variation selector or the blank
     *     braille pattern. A no-break space is white space here, though {@link String#isBlank()}
     *     takes it as text.
     */
    public static boolean hasVisibleText(String text) {
        return VISIBLE_CHARACTER_PATTERN.matcher(removeUnstorableCharacters(text)).find();
    }

    /**
     * @return the lines of {@code text} that {@linkplain #hasVisibleText have visible text}, in order,
     *     each {@linkplain String#stripTrailing() stripped at its end} and with no character that
     *     {@link #removeUnstorableCharacters} removes
     */
    public static Stream<String> visibleLines(String text) {
        return LINE_BREAK_PATTERN.splitAsStream(text)
            .filter(TextRule::hasVisibleText)
            .map(line -> removeUnstorableCharacters(line).stripTrailing());
    }

    public static boolean holdsLineBreak(String text) {
        return LINE_BREAK_PATTERN.matcher(text).find();
    }

    /**
     * @return {@code text} with each line break as one line feed
     */
    public static String withLineFeeds(String text) {
        return LINE_BREAK_PATTERN.matcher(text).replaceAll(LINE_FEED);
    }

    /**
     * Returns {@code text} without the characters that an XML 1.0 document cannot hold. A song file
     * with one of them does not open again, so no text of a song may hold one.
     *
     * @invariant every character that an XML 1.0 document can hold stays, in its order
     */
    static String removeUnstorableCharacters(String text) {
        return UNSTORABLE_CHARACTER_PATTERN.matcher(text).replaceAll("");
    }

    private static String typographic(String text) {
        // Leading-apostrophe elisions ('tis, '90s) are not disambiguated: the contextual rules
        // below are exact for well-formed input, and malformed input gets whatever they produce.
        var result = OPENING_DOUBLE_QUOTE_PATTERN.matcher(text).replaceAll(OPENING_DOUBLE_QUOTE);
        result = CLOSING_DOUBLE_QUOTE_PATTERN.matcher(result).replaceAll(CLOSING_DOUBLE_QUOTE);
        result = result.replace("\"", CLOSING_DOUBLE_QUOTE);

        result = OPENING_SINGLE_QUOTE_PATTERN.matcher(result).replaceAll(OPENING_SINGLE_QUOTE);
        result = CLOSING_SINGLE_QUOTE_PATTERN.matcher(result).replaceAll(CLOSING_SINGLE_QUOTE);
        result = result.replace("'", CLOSING_SINGLE_QUOTE);

        result = EM_DASH_PATTERN.matcher(result).replaceAll(EM_DASH);
        result = ELLIPSIS_PATTERN.matcher(result).replaceAll(ELLIPSIS);

        return MULTIPLE_SPACES_PATTERN.matcher(result).replaceAll(" ");
    }
}
