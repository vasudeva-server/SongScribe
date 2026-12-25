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

package songscribe.layout;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Beam;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteOffsetLimits.Cause;
import songscribe.dom.NoteOffsetLimits.LimitedOffset;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;

/**
 * The notator's horizontal nudges of a line's columns, each the element's stored offset, with the
 * nudge of a beamed or tied note limited.
 *
 * <p>A nudge moves the column, not the element within it, so the note and everything drawn with it
 * stay together. As with {@link DecorationLayouts.Builder#applyUserOffsets}, it lands after spacing
 * is solved, no collision pass re-runs, and the notator owns any overlap.
 *
 * <p>The exceptions are a beam and a tie. The members of a beam, nudged, stand in line order, and so do
 * the two notes of a tie, each at least {@link HorizontalSpacingCalculator#calculateMinimumColumnSpacingSs}
 * right of the one before it. The stems of a beam then reach {@link BeamScoring#solve} strictly
 * increasing in X, as it requires, and a tie has room between its notes. Only a nudge that would carry its
 * note closer than that to the neighbor it moves toward is limited, so the note stops at that gap from the
 * neighbor's final place. A note with no nudge stays where spacing put it, and no note is
 * pushed by another's nudge. When the nudges of two such neighbors move them toward each other, both
 * are limited, each in proportion to its nudge, so the pair ends at that gap.
 *
 * <p>A note whose tie crosses a line break is limited by the place where the tie enters or leaves the
 * line, so that the half keeps at least {@value TieLayout#MIN_HALF_WIDTH_SS} staff space. Where the tie
 * leaves the line, the note is limited only when that place does not move with the music. No nudge is
 * limited to the far side of where spacing put the note.
 *
 * <p>The limit holds whenever a line is laid out, not only when a file opens, because a script
 * switch or an edit that tightens the line can bring a stored offset within the gap again.
 */
final class HorizontalNudges {

    private final LineColumns lineColumns;

    /** Holds every column. */
    private final Map<ElementColumn, Nudge> nudges = new IdentityHashMap<>();

    private HorizontalNudges(LineColumns lineColumns) {
        this.lineColumns = lineColumns;
    }

    /**
     * The notes of one beam or one tie that stand in one line.
     *
     * @param notes in line order; a single note when the tie crosses a line break
     * @param cause which of the two joins them
     */
    private record JoinedNotes(List<NoteElement> notes, Cause cause) {}

    /**
     * Two columns that a beam or a tie keeps in line order.
     *
     * @param cause which of the two links them
     */
    private record Link(ElementColumn left, ElementColumn right, Cause cause) {

        double minimumSpacingSs() {
            return HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs(left, right);
        }
    }

    /**
     * @param offsetSs   how far right of the X that spacing solved the column stands, negative for left
     * @param heldBackBy {@code null} when the column stands where its stored offset puts it
     */
    private record Nudge(double offsetSs, @Nullable Cause heldBackBy) {}

    /**
     * @param lineColumns each at the X that spacing solved, with no nudge applied
     * @param tieLimits   what {@link LineCrossingLimits#forTies} gives for {@code lineColumns} as they stand
     */
    static HorizontalNudges of(LineColumns lineColumns, LineCrossingLimits tieLimits) {
        var horizontalNudges = new HorizontalNudges(lineColumns);

        for (var column : lineColumns.columns()) {
            horizontalNudges.nudges.put(column, new Nudge(storedNudgeSs(column), null));
        }

        horizontalNudges.keepRoomForBrokenTies(tieLimits);
        horizontalNudges.keepApart(horizontalNudges.linksInLineOrder());

        return horizontalNudges;
    }

    /** @return whether a stored offset moves a note of {@code line} that a beam or a tie can hold back */
    static boolean hasNudgedJoinedNote(Line line) {
        return joinedNotes(line)
            .flatMap(joined -> joined.notes().stream())
            .anyMatch(note -> note.getUserXOffset().value() != 0);
    }

    /** Every note that a limit can touch is in one of these, so a line with no nudged note here has no limit. */
    private static Stream<JoinedNotes> joinedNotes(Line line) {
        var beams = line.spanRegistry().findSpans(Beam.class).stream()
            .map(beam -> new JoinedNotes(beam.members().stream().map(Beam.Member::note).toList(), Cause.BEAM));
        var ties = line.ownedTies().stream()
            .map(placement -> new JoinedNotes(notesHeldBy(placement), Cause.TIE));

        return Stream.concat(beams, ties);
    }

    private static List<NoteElement> notesHeldBy(Line.TiePlacement placement) {
        var tie = placement.tie();

        if (!placement.holdsEnd()) {
            return List.of(tie.anchor());
        }

        if (!placement.holdsAnchor()) {
            return List.of(tie.end());
        }

        return List.of(tie.anchor(), tie.end());
    }

    /** @return the links in the line order of their left columns, at most one for each left column */
    private List<Link> linksInLineOrder() {
        var linksByLeftColumn = new IdentityHashMap<ElementColumn, Link>();

        // No column gets a second link here, because the app never beams the two notes of a tie together.
        joinedNotes(lineColumns.line()).forEach(joined -> {
            var columns = joined.notes().stream().map(lineColumns::require).toList();

            for (var i = 1; i < columns.size(); i++) {
                var left = columns.get(i - 1);
                linksByLeftColumn.put(left, new Link(left, columns.get(i), joined.cause()));
            }
        });

        return lineColumns.columns().stream()
            .flatMap(column -> Stream.ofNullable(linksByLeftColumn.get(column)))
            .toList();
    }

    /**
     * Must run before {@link #keepApart}, which reads the final place of the note at each end of a run of
     * links. On a line that overflows, spacing can put a note past the bound, and no nudge carries it farther.
     */
    private void keepRoomForBrokenTies(LineCrossingLimits tieLimits) {
        for (var placement : lineColumns.line().ownedTies()) {
            if (!placement.holdsEnd()) {
                if (tieLimits.exitAnchor() == LineEndAnchor.MUSIC) {
                    continue;
                }

                var column = lineColumns.require(placement.tie().anchor());
                var maxXSs = Math.max(column.getXSs(), TieLayout.maxAnchorXSs(placement, column, tieLimits));
                limitRightwardNudge(column, maxXSs, Cause.TIE);
            } else if (!placement.holdsAnchor()) {
                var column = lineColumns.require(placement.tie().end());
                var minXSs = Math.min(column.getXSs(), TieLayout.minEndXSs(placement, column, tieLimits));
                limitLeftwardNudge(column, minXSs, Cause.TIE);
            }
        }
    }

    /**
     * @return in line order, each note that stands short of where its stored offset would put it, however
     *     little
     */
    List<LimitedOffset> limitedOffsets() {
        var limitedOffsets = new ArrayList<LimitedOffset>();

        for (var column : lineColumns.columns()) {
            var nudge = nudgeOf(column);
            var cause = nudge.heldBackBy();

            if (cause != null) {
                limitedOffsets.add(new LimitedOffset(column.getElement(), new Ss(nudge.offsetSs()), cause));
            }
        }

        return limitedOffsets;
    }

    LineColumns lineColumns() {
        return lineColumns;
    }

    /**
     * @param element an element of the line these nudges were computed for
     * @return how far the element's column stands right of the X that spacing solved for it,
     *     negative for a column left of it
     */
    double limitedNudgeSs(StaffElement element) {
        return limitedNudgeSs(lineColumns.require(element));
    }

    /**
     * Call it once, on columns that still stand at the X that spacing solved.
     */
    void apply() {
        for (var column : lineColumns.columns()) {
            column.setXSs(column.getXSs() + limitedNudgeSs(column));
        }
    }

    private double limitedNudgeSs(ElementColumn column) {
        return nudgeOf(column).offsetSs();
    }

    private Nudge nudgeOf(ElementColumn column) {
        var nudge = nudges.get(column);

        if (nudge == null) {
            throw new IllegalStateException("no nudge for " + column + " in the line being laid out");
        }

        return nudge;
    }

    private static double storedNudgeSs(ElementColumn column) {
        return column.getElement().getUserXOffset().value();
    }

    private double nudgedXSs(ElementColumn column) {
        return column.getXSs() + limitedNudgeSs(column);
    }

    private void holdBackAt(ElementColumn column, double xSs, Cause cause) {
        nudges.put(column, new Nudge(xSs - column.getXSs(), cause));
    }

    private void limitRightwardNudge(ElementColumn column, double maxXSs, Cause cause) {
        if (storedNudgeSs(column) > 0 && nudgedXSs(column) > maxXSs) {
            holdBackAt(column, maxXSs, cause);
        }
    }

    private void limitLeftwardNudge(ElementColumn column, double minXSs, Cause cause) {
        if (storedNudgeSs(column) < 0 && nudgedXSs(column) < minXSs) {
            holdBackAt(column, minXSs, cause);
        }
    }

    /**
     * A rightward nudge is limited by the column after it and a leftward one by the column before
     * it, so the facing pairs are settled first; after that, each column a rightward pass limits
     * depends only on columns to its right, and each one a leftward pass limits only on columns to
     * its left. A rightward column never faces a leftward column to its left, since those move
     * apart, which no gap can close.
     *
     * @param links in line order
     */
    private void keepApart(List<Link> links) {
        for (var link : links) {
            limitFacingPair(link);
        }

        for (var link : links.reversed()) {
            limitRightwardNudge(link.left(), nudgedXSs(link.right()) - link.minimumSpacingSs(), link.cause());
        }

        for (var link : links) {
            limitLeftwardNudge(link.right(), nudgedXSs(link.left()) + link.minimumSpacingSs(), link.cause());
        }
    }

    /**
     * Each column gives back a share of the shortfall in proportion to its nudge, so neither is
     * carried back past where spacing put it: the pair stood at least the gap apart there, so the
     * shortfall is never more than the two nudges together.
     */
    private void limitFacingPair(Link link) {
        var left = link.left();
        var right = link.right();
        var leftNudgeSs = storedNudgeSs(left);
        var rightNudgeSs = storedNudgeSs(right);

        if (leftNudgeSs <= 0 || rightNudgeSs >= 0) {
            return;
        }

        var shortfallSs = link.minimumSpacingSs() - (nudgedXSs(right) - nudgedXSs(left));

        if (shortfallSs <= 0) {
            return;
        }

        var approachSs = leftNudgeSs - rightNudgeSs;
        holdBackAt(left, nudgedXSs(left) - shortfallSs * leftNudgeSs / approachSs, link.cause());
        holdBackAt(right, nudgedXSs(right) - shortfallSs * rightNudgeSs / approachSs, link.cause());
    }
}
