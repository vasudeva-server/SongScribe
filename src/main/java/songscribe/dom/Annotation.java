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

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import songscribe.util.Copyable;

/**
 * A piece of text placed above or below a note — {@code dolce}, {@code cresc.}, {@code Fine}.
 *
 * <p>{@link #lines()} is never empty. No line is blank, and no line has trailing white space.
 * An annotation placed {@link Direction#UP} has exactly one line; one placed
 * {@link Direction#DOWN} may have several.
 *
 * <p>An annotation is an immutable value, compared by value. A hand-placed vertical offset
 * belongs to the attachment holding it ({@link LineElement#getUserYOffsetSs()}), not to the
 * annotation.
 */
public record Annotation(List<String> lines, Alignment alignment, Direction placement)
    implements Copyable<Annotation> {

    /**
     * The horizontal alignment of the text against the note it is on.
     */
    public enum Alignment {
        LEFT,
        CENTER,
        RIGHT
    }

    public static final Alignment DEFAULT_ALIGNMENT = Alignment.LEFT;

    public static final Direction DEFAULT_PLACEMENT = Direction.UP;

    private static final Pattern LINE_BREAK = Pattern.compile("\\R");

    private static final String LINE_SEPARATOR = "\n";

    /**
     * Normalizes {@code lines} in this order: splits any element that holds a line break into
     * separate lines; strips the trailing white space of each line; removes every blank line; and,
     * when {@code placement} is {@link Direction#UP}, keeps only the first line. Throws
     * {@link IllegalArgumentException} when no line remains.
     */
    public Annotation {
        var normalized = lines.stream().flatMap(Annotation::nonBlankLines).toList();

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Annotation text must hold a non-blank line");
        }

        lines = placement == Direction.UP
            ? List.of(normalized.getFirst())
            : List.copyOf(normalized);
    }

    /**
     * Converts the text form, in which any line break separates lines.
     *
     * @param text {@link #hasText(String) hasText(text)} is true; otherwise this throws
     *             {@link IllegalArgumentException}
     */
    public static Annotation of(String text, Alignment alignment, Direction placement) {
        return new Annotation(List.of(text), alignment, placement);
    }

    /**
     * Converts the text form with {@link #DEFAULT_ALIGNMENT} and {@link #DEFAULT_PLACEMENT}.
     *
     * @param text {@link #hasText(String) hasText(text)} is true; otherwise this throws
     *             {@link IllegalArgumentException}
     */
    public static Annotation of(String text) {
        return of(text, DEFAULT_ALIGNMENT, DEFAULT_PLACEMENT);
    }

    /**
     * Whether {@code text} holds at least one non-blank line: the one rule for when the text form
     * makes an annotation.
     */
    public static boolean hasText(String text) {
        return nonBlankLines(text).findAny().isPresent();
    }

    /**
     * Returns the first non-blank line of {@code text}, with its trailing white space stripped, or
     * the empty string when {@code text} has no non-blank line.
     */
    public static String firstLine(String text) {
        return nonBlankLines(text).findFirst().orElse("");
    }

    /**
     * Returns the text form: the lines joined with {@code \n}.
     */
    public String text() {
        return String.join(LINE_SEPARATOR, lines);
    }

    private static Stream<String> nonBlankLines(String text) {
        return LINE_BREAK.splitAsStream(text)
            .map(String::stripTrailing)
            .filter(line -> !line.isEmpty());
    }

    @Override
    public Annotation copy() {
        return this;
    }
}
