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

package songscribe.lint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Direction;
import songscribe.dom.Key;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElement;

/**
 * Songs for the lint check tests, written as notation and read back as a flat list of elements.
 *
 * <p>A notation is whitespace-separated tokens, one element each, of the grammar
 * {@link SongFactory#compactElement} reads, decorated as follows:
 *
 * <ul>
 *   <li>a token followed by {@code @text} carries that text as its annotation, with each
 *       underscore standing for a space and each {@value #TOKEN_LINE_BREAK} for a line break. An
 *       annotation with a line break is placed below the staff, because one above it has a
 *       single line;</li>
 *   <li>a token ends in one {@value #FINDING_MARK} for each finding a check is expected to
 *       report on it; the mark takes no part in the song (see {@link #markedPositions}).</li>
 * </ul>
 *
 * <p>Several notations make a song of several lines, one line each.
 */
final class LintSongs {

    private static final char FINDING_MARK = '!';

    private static final String ANNOTATION_SEPARATOR = "@";

    private static final String TOKEN_SPACE = "_";

    private static final String TOKEN_LINE_BREAK = "/";

    private LintSongs() {
    }

    /**
     * A song of one line per notation.
     *
     * @param notations one notation per line, in song order
     * @return the song
     */
    static Song song(String... notations) {
        return SongFactory.compactSong(Key.NO_ACCIDENTALS, (lineIndex, line, token) -> element(token), notations);
    }

    /**
     * The elements of {@code song}, line by line, in the order a lint check walks them.
     *
     * @param song the song to read
     * @return every element of every line
     */
    static List<StaffElement> elementsInSongOrder(Song song) {
        var elements = new ArrayList<StaffElement>();

        for (var line : song.getLines()) {
            elements.addAll(line.getElements());
        }

        return elements;
    }

    /**
     * The position of {@code element} in {@code song}'s song order.
     *
     * @param song    the song holding the element
     * @param element an element of {@code song}, found by identity
     * @return its index in {@link #elementsInSongOrder}
     */
    static int positionOf(Song song, StaffElement element) {
        var elements = elementsInSongOrder(song);

        for (var i = 0; i < elements.size(); i++) {
            //noinspection ObjectEquality
            if (elements.get(i) == element) {
                return i;
            }
        }

        throw new IllegalArgumentException("not an element of the song: " + element);
    }

    /**
     * The song positions that {@code notations} mark as wrong: a token followed by one
     * {@value #FINDING_MARK} per finding it is expected to carry.
     *
     * @param notations the notations of {@link #song}, one per line
     * @return one position per mark, in song order
     */
    static List<Integer> markedPositions(String... notations) {
        var positions = new ArrayList<Integer>();
        var position = 0;

        for (var notation : notations) {
            for (var token : SongFactory.compactTokens(notation)) {
                var markCount = token.length() - stripMarks(token).length();

                for (var i = 0; i < markCount; i++) {
                    positions.add(position);
                }

                position++;
            }
        }

        return positions;
    }

    /**
     * A finding as a test reads it: where it sits in song order, its reason, and the kind of mark it
     * carries.
     */
    record Found(int position, LintReason reason, Class<? extends LintMark> markType) {
    }

    /**
     * The findings as a test reads them.
     *
     * @param song     the song the findings are about
     * @param findings the findings of a check
     * @return one {@link Found} per finding, in the order given
     */
    static List<Found> found(Song song, List<LintFinding> findings) {
        return findings.stream()
                       .map(finding -> new Found(
                           positionOf(song, finding.mark().element()),
                           finding.reason(),
                           finding.mark().getClass()))
                       .toList();
    }

    /**
     * The findings that {@code notations} mark as expected, each with its reason.
     *
     * @param markType the kind of mark every expected finding carries
     * @param reasons  the reason of each finding, one per mark of {@code notations} and in the same
     *                 order
     * @param notations the notations of {@link #song}, one per line
     * @return one {@link Found} per mark
     * @throws IllegalArgumentException when the marks and the reasons differ in number
     */
    static List<Found> expected(Class<? extends LintMark> markType, List<LintReason> reasons, String... notations) {
        var positions = markedPositions(notations);

        if (positions.size() != reasons.size()) {
            throw new IllegalArgumentException(
                positions.size() + " marks in " + Arrays.toString(notations) + " but " + reasons.size()
                    + " reasons");
        }

        var expected = new ArrayList<Found>();

        for (var i = 0; i < positions.size(); i++) {
            expected.add(new Found(positions.get(i), reasons.get(i), markType));
        }

        return expected;
    }

    private static String stripMarks(String token) {
        var end = token.length();

        while (end > 0 && token.charAt(end - 1) == FINDING_MARK) {
            end--;
        }

        return token.substring(0, end);
    }

    private static StaffElement element(String markedToken) {
        var token = stripMarks(markedToken);
        var separatorIndex = token.indexOf(ANNOTATION_SEPARATOR);
        var name = separatorIndex < 0 ? token : token.substring(0, separatorIndex);
        var element = SongFactory.compactElement(name);

        if (separatorIndex >= 0) {
            var text = token.substring(separatorIndex + ANNOTATION_SEPARATOR.length()).replace(TOKEN_SPACE, " ");
            var placement = text.contains(TOKEN_LINE_BREAK) ? Direction.DOWN : Annotation.DEFAULT_PLACEMENT;
            element.putAttachment(new AnnotationAttachment(
                Annotation.of(text.replace(TOKEN_LINE_BREAK, "\n"), Annotation.DEFAULT_ALIGNMENT, placement)));
        }

        return element;
    }
}
