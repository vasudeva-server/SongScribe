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

import org.jspecify.annotations.Nullable;

import songscribe.util.Copyable;
import songscribe.util.StringUtils;

/**
 * A piece of text placed above or below a note — {@code dolce}, {@code cresc.}, {@code Fine}.
 *
 * <p>{@link #lines()} is never empty. Every line {@linkplain StringUtils#hasVisibleText has
 * visible text}, so the annotation can be seen and clicked, and no line has trailing white space or a
 * character that {@link StringUtils#removeUnstorableCharacters} removes.
 * An annotation placed {@link Direction#UP} has exactly one line; one placed
 * {@link Direction#DOWN} may have several.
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

    private static final String LINE_SEPARATOR = "\n";

    /**
     * An element of {@code lines} that holds a line break is several lines. When
     * {@code placement} does not {@linkplain #allowsSeveralLines allow several lines}, the lines
     * after the first are discarded.
     *
     * @param lines holds at least one line that {@linkplain StringUtils#hasVisibleText has visible
     *              text} once its elements are split at line breaks; otherwise this throws
     *              {@link IllegalArgumentException}
     */
    public Annotation {
        var normalized = lines.stream().flatMap(StringUtils::visibleLines).toList();

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Annotation text must hold a line with visible text");
        }

        lines = allowsSeveralLines(placement)
            ? List.copyOf(normalized)
            : List.of(normalized.getFirst());
    }

    public static boolean allowsSeveralLines(Direction placement) {
        return placement == Direction.DOWN;
    }

    /**
     * True when {@code text} holds a line break, which is where the constructor splits it into
     * lines.
     */
    public static boolean holdsLineBreak(String text) {
        return StringUtils.LINE_BREAK_PATTERN.matcher(text).find();
    }

    /**
     * @param text {@link #hasText(String) hasText(text)} is true; otherwise this throws
     *             {@link IllegalArgumentException}
     */
    public static Annotation of(String text, Alignment alignment, Direction placement) {
        return new Annotation(List.of(text), alignment, placement);
    }

    /**
     * @param text {@link #hasText(String) hasText(text)} is true; otherwise this throws
     *             {@link IllegalArgumentException}
     */
    public static Annotation of(String text) {
        return of(text, DEFAULT_ALIGNMENT, DEFAULT_PLACEMENT);
    }

    /**
     * @return {@code null} when {@code text} is null or {@link #hasText(String) hasText(text)} is
     *     false: there is then no annotation
     */
    public static @Nullable Annotation from(@Nullable String text, Alignment alignment, Direction placement) {
        return text == null || !hasText(text) ? null : of(text, alignment, placement);
    }

    /**
     * True when at least one line of {@code text} {@linkplain StringUtils#hasVisibleText has
     * visible text}, which is exactly the text that {@link #of(String)} accepts.
     */
    public static boolean hasText(String text) {
        return StringUtils.hasVisibleText(text);
    }

    /**
     * Returns the first line of {@code text} that {@linkplain StringUtils#hasVisibleText has
     * visible text}, as an annotation holds it, or the empty string when there is none.
     */
    public static String firstLine(String text) {
        return StringUtils.visibleLines(text).findFirst().orElse("");
    }

    /**
     * The lines joined with {@code \n}.
     */
    public String text() {
        return String.join(LINE_SEPARATOR, lines);
    }

    @Override
    public Annotation copy() {
        return this;
    }
}
