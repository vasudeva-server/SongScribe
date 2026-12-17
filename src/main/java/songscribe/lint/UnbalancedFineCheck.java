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
import java.util.List;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import songscribe.dom.AttachmentKind;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;

/**
 * The check of {@link LintRule#UNBALANCED_FINE}: every Fine stands where the song can end, and
 * every Fine and every reference to one come in a pair, the Fine first.
 *
 * <p>An element's annotation is the one text annotation it carries. Two kinds of annotation
 * take part, and every other annotation is ignored:
 *
 * <ul>
 *   <li>A <em>Fine</em> is an annotation whose whole text, without surrounding whitespace, is
 *       {@value #FINE_TEXT} in any case: {@code Fine} and {@code FINE} are both a Fine.</li>
 *   <li>A <em>reference</em> is any other annotation whose text holds {@value #FINE_TEXT} as a
 *       whole word, in any case. {@code D.C. al Fine}, {@code D.C. al fine} and
 *       {@code al Fine.} are references; {@code Finest} is not.</li>
 * </ul>
 *
 * <p>The reference test is deliberately the bare word: any annotation with {@value #FINE_TEXT}
 * as a whole word, in any case, is taken to refer to a Fine, whatever else it says. So
 * {@code a fine tone} with no Fine before it is a finding.
 *
 * <p>Each finding carries the mark {@link LintMark.FlaggedAnnotation} on the annotated
 * element, and one element may carry several:
 *
 * <ul>
 *   <li>{@link LintReason#FINE_NOT_ON_BAR} on a Fine on an element that is not a
 *       barline or a repeat.</li>
 *   <li>{@link LintReason#FINE_ON_LAST_BAR} on a Fine on a barline or a repeat that is
 *       the last element of the song: the last element of the last line that has elements. The
 *       song ends there anyway. A Fine on a last element that is not a barline or a repeat gets
 *       only the reason above.</li>
 *   <li>{@link LintReason#FINE_NOT_REFERENCED} on a Fine with no reference after it in
 *       song order. One reference answers every Fine before it. A Fine on the last element of
 *       the song is never flagged with this reason, because nothing can follow it.</li>
 *   <li>{@link LintReason#FINE_REFERENCE_WITHOUT_FINE} on a reference with no Fine
 *       before it in song order.</li>
 * </ul>
 */
final class UnbalancedFineCheck implements LintCheck {

    private static final String FINE_TEXT = "fine";

    private static final Pattern REFERENCE_PATTERN = Pattern.compile("\\bfine\\b", Pattern.CASE_INSENSITIVE);

    /**
     * Finds every misplaced or unmatched Fine, and every reference with no Fine, in
     * {@code song}.
     *
     * @param song the song to examine; read only
     * @return the findings
     * @invariant a song with no Fine and no reference gives no finding
     * @invariant a Fine on a bar before the last element, followed later by a reference, gives
     *     no finding, and neither does that reference
     */
    @Override
    public List<LintFinding> check(Song song, Script activeScript) {
        return new Pass(lastElementOf(song)).run(song);
    }

    private static final class Pass {

        private final @Nullable StaffElement lastElement;
        private final List<LintFinding> findings = new ArrayList<>();
        private final List<StaffElement> unreferencedFines = new ArrayList<>();
        private boolean fineSeen = false;

        Pass(@Nullable StaffElement lastElement) {
            this.lastElement = lastElement;
        }

        List<LintFinding> run(Song song) {
            for (var line : song.getLines()) {
                line.getElements().forEach(this::visit);
            }

            for (var fine : unreferencedFines) {
                flag(fine, LintReason.FINE_NOT_REFERENCED);
            }

            return findings;
        }

        private void visit(StaffElement element) {
            var attachment = element.findAttachment(AttachmentKind.ANNOTATION);

            if (attachment == null) {
                return;
            }

            var annotation = attachment.getAnnotation();
            var lines = annotation.lines();

            if (lines.size() == 1 && lines.getFirst().strip().equalsIgnoreCase(FINE_TEXT)) {
                visitFine(element);
            } else if (REFERENCE_PATTERN.matcher(annotation.text()).find()) {
                visitReference(element);
            }
        }

        private void visitFine(StaffElement element) {
            fineSeen = true;

            var isLast = element == lastElement;

            if (!element.getType().isBar()) {
                flag(element, LintReason.FINE_NOT_ON_BAR);
            } else if (isLast) {
                flag(element, LintReason.FINE_ON_LAST_BAR);
            }

            if (!isLast) {
                unreferencedFines.add(element);
            }
        }

        private void visitReference(StaffElement element) {
            if (!fineSeen) {
                flag(element, LintReason.FINE_REFERENCE_WITHOUT_FINE);
            }

            unreferencedFines.clear();
        }

        private void flag(StaffElement element, LintReason reason) {
            findings.add(new LintFinding(reason, new LintMark.FlaggedAnnotation(element)));
        }
    }

    private static @Nullable StaffElement lastElementOf(Song song) {
        var lines = song.getLines();

        for (var i = lines.size() - 1; i >= 0; i--) {
            var elements = lines.get(i).getElements();

            if (!elements.isEmpty()) {
                return elements.getLast();
            }
        }

        return null;
    }
}
