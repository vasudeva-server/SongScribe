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
import songscribe.dom.ElementWrite;
import songscribe.dom.Key;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElement;

import static org.assertj.core.api.Assertions.assertThat;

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
 *       report on it; the mark takes no part in the song, and the marks of a token are the findings expected at its position in
 *       song order.</li>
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

    static Song song(String... notations) {
        return SongFactory.compactSong(Key.NO_ACCIDENTALS, (lineIndex, line, token) -> element(token), notations);
    }

    private static List<StaffElement> elementsInSongOrder(Song song) {
        var elements = new ArrayList<StaffElement>();

        for (var line : song.getLines()) {
            elements.addAll(line.getElements());
        }

        return elements;
    }

    static int positionOf(Song song, StaffElement element) {
        return elementsInSongOrder(song).indexOf(element);
    }

    private static List<Integer> markedPositions(String... notations) {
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

    record Found(int position, LintReason reason) {
    }

    static List<Found> found(Song song, List<LintFinding> findings) {
        return findings.stream()
                       .map(finding -> new Found(positionOf(song, finding.element()), finding.reason()))
                       .toList();
    }

    /**
     * @param reasons one reason for each mark of {@code notations}, in the same order
     */
    static List<Found> expected(List<LintReason> reasons, String... notations) {
        var positions = markedPositions(notations);

        if (positions.size() != reasons.size()) {
            throw new IllegalArgumentException(
                positions.size() + " marks in " + Arrays.toString(notations) + " but " + reasons.size()
                    + " reasons");
        }

        var expected = new ArrayList<Found>();

        for (var i = 0; i < positions.size(); i++) {
            expected.add(new Found(positions.get(i), reasons.get(i)));
        }

        return expected;
    }

    /** Fails unless {@code check} reports exactly the marks of {@code notations}, with {@code reasons}. */
    static void assertFlagsMarked(LintCheck check, List<LintReason> reasons, String... notations) {
        var song = song(notations);

        var findings = check.check(song, Script.LATIN);

        assertThat(found(song, findings))
            .containsExactlyInAnyOrderElementsOf(expected(reasons, notations));
    }

    static List<LintReason> reasonsOf(LintRule rule) {
        return Arrays.stream(LintReason.values())
                     .filter(reason -> reason.rule() == rule)
                     .toList();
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
            ElementWrite.writeDetached(element, new ElementWrite.PutAttachment(new AnnotationAttachment(
                Annotation.of(text.replace(TOKEN_LINE_BREAK, "\n"), Annotation.DEFAULT_ALIGNMENT, placement))));
        }

        return element;
    }
}
