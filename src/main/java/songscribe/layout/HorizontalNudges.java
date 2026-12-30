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
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import songscribe.dom.Beam;
import songscribe.dom.ElementInLine;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteOffsetLimits.Cause;
import songscribe.dom.NoteOffsetLimits.LimitedOffset;
import songscribe.dom.Ss;
import songscribe.engraving.LyricMetrics;

/**
 * The notator's horizontal nudges of a line's columns, each the element's stored offset, with the
 * nudge of a note that a beam, a tie, a melisma or a glissando holds back limited.
 *
 * <p>A nudge moves the column, not the element within it, so the note and everything drawn with it
 * stay together. Apart from the cases below, a nudge is not checked for overlap; the notator owns it.
 *
 * <p>The exceptions are a beam, a tie, a melisma and a glissando. The members of a beam, nudged, stand in line
 * order, and so do the two notes of a tie, each at least the minimum ink gap of {@link GapKind#NORMAL}
 * right of the ink of the one before it. The stems of a beam then reach {@link BeamScoring#solve}
 * strictly increasing in X, as it requires, and a tie has room between its notes.
 *
 * <p>The notes of a melisma and the first note after its end keep that order and that gap too, from the
 * note of the held syllable, which is the host where a paired grace note holds it. This holds for the
 * part of a melisma on this line, also one that enters or leaves it. As for a beam and a tie, only notes
 * are kept apart: a rest or a barline between two of them neither counts nor is limited.
 *
 * <p>The note of a syllable
 * that starts a melisma, and the note of the next syllable, stand far enough apart that the melisma line
 * between them is at least {@value LyricMetrics#MIN_MELISMA_LENGTH_SS} long, or as long as spacing left it
 * when that is shorter.
 *
 * <p>Two notes that a glissando joins stay at least the space of
 * {@value SlideLayout.Glissando#MIN_WAVES_WHEN_SPACED} waves apart. Where a beam also joins them, they keep
 * the larger of the beam's distance and the glissando's, and a note that this holds back is reported as held
 * back by the glissando.
 *
 * <p>Only a nudge that would carry its note closer than that to the neighbor it moves toward is limited,
 * so the note stops at that distance from the neighbor's final place. A note with no nudge stays where
 * spacing put it, and no note is pushed by another's nudge. When the nudges of two such neighbors move
 * them toward each other, both are limited, each in proportion to its nudge, so the pair ends at that
 * distance.
 *
 * <p>A note whose tie crosses a line break is limited by the place where the tie enters or leaves the
 * line, so that the half keeps at least {@value TieLayout#MIN_HALF_WIDTH_SS} staff space. Where a melisma
 * line crosses a line break, the note at its end on this line leaves it the same length as between two
 * notes, under the same condition. Where the tie or the melisma line leaves the line, the note is limited
 * only when that place does not move with the music. No nudge is limited to the far side of where spacing
 * put the note.
 *
 * <p>The limit holds whenever a line is laid out, not only when a file opens, because a script
 * switch or an edit that tightens the line can bring a stored offset within the gap again.
 */
final class HorizontalNudges {

    private final LineColumns lineColumns;

    /** A column with no entry stands where its stored offset puts it. */
    private final Map<ElementColumn, HeldBack> heldBackColumns = new IdentityHashMap<>();

    private HorizontalNudges(LineColumns lineColumns) {
        this.lineColumns = lineColumns;
    }

    /**
     * Two columns that a beam, a tie, a melisma or a glissando keeps apart, in line order.
     *
     * @param minDistanceSs from origin to origin, never more than spacing left between them
     * @param cause         what links them
     */
    private record Link(ElementColumn left, ElementColumn right, double minDistanceSs, Cause cause) {

        /** @param wantedDistanceSs the least distance on a line where spacing leaves it */
        static Link of(ElementColumn left, ElementColumn right, double wantedDistanceSs, Cause cause) {
            var spacedDistanceSs = right.getSpacedXSs() - left.getSpacedXSs();

            return new Link(left, right, Math.min(wantedDistanceSs, spacedDistanceSs), cause);
        }

        static Link clearOfInk(ElementColumn left, ElementColumn right, Cause cause) {
            return of(left, right, left.touchingDistanceToSs(right) + GapKind.NORMAL.minimumInkGapSs(), cause);
        }
    }

    /**
     * A column that stands short of where its stored offset would put it.
     *
     * @param offsetSs how far right of the X that spacing solved the column stands, negative for left
     */
    private record HeldBack(double offsetSs, Cause cause) {}

    /**
     * What a line's lyrics need before the nudges are applied.
     *
     * @param edges its limits are what {@link LineCrossingLimits#forLyrics} gives for the columns as they
     *              stand
     */
    record LyricRoom(LyricLayoutBuilder.LineEdges edges, LyricWidths widths) {}

    /**
     * @param lineColumns their spacing is solved
     * @param tieLimits   what {@link LineCrossingLimits#forTies} gives for {@code lineColumns} as they stand
     */
    static HorizontalNudges of(LineColumns lineColumns, LineCrossingLimits tieLimits, LyricRoom lyricRoom) {
        var horizontalNudges = new HorizontalNudges(lineColumns);
        horizontalNudges.keepRoomForBrokenTies(tieLimits);
        horizontalNudges.keepRoomForBrokenMelismas(lyricRoom);
        horizontalNudges.keepApart(horizontalNudges.linksInLineOrder(lyricRoom));

        return horizontalNudges;
    }

    /** @return the links in the line order of their left columns */
    private List<Link> linksInLineOrder(LyricRoom lyricRoom) {
        var linksByLeftColumn = Stream
            .of(
                beamLinks(),
                tieLinks(),
                melismaNoteLinks(lyricRoom),
                melismaLineLinks(lyricRoom),
                glissandoLinks())
            .flatMap(links -> links)
            .collect(Collectors.groupingBy(Link::left));

        return lineColumns.columns().stream()
            .flatMap(column -> linksByLeftColumn.getOrDefault(column, List.of()).stream())
            .toList();
    }

    private Stream<Link> beamLinks() {
        return lineColumns.line().spanRegistry().findSpans(Beam.class).stream()
            .flatMap(beam -> {
                var columns = beam.members().stream()
                    .map(Beam.Member::note)
                    .map(lineColumns::require)
                    .toList();

                return IntStream.range(1, columns.size())
                    .mapToObj(i -> Link.clearOfInk(columns.get(i - 1), columns.get(i), Cause.BEAM));
            });
    }

    private Stream<Link> tieLinks() {
        return lineColumns.line().ownedTies().stream()
            .filter(placement -> placement.holdsAnchor() && placement.holdsEnd())
            .map(placement -> {
                var tie = placement.tie();

                return Link.clearOfInk(
                    lineColumns.require(tie.anchor()), lineColumns.require(tie.end()), Cause.TIE);
            });
    }

    private Stream<Link> melismaNoteLinks(LyricRoom lyricRoom) {
        var columns = lineColumns.columns();
        var starts = LyricPlace.ofSyllables(columns).stream()
            .filter(LyricPlace::startsMelisma)
            .map(syllable -> columns.indexOf(syllable.lastColumn()));

        if (lyricRoom.edges().enteringMark() == LyricLayoutBuilder.EnteringMark.EXTENDER) {
            var enteringStart = IntStream.range(0, columns.size())
                .filter(index -> columns.get(index).getElement() instanceof NoteElement)
                .findFirst();

            // A syllable on the first note, or an end on a rest before it, leaves the melisma no note.
            if (enteringStart.isPresent()
                && !(columns.get(enteringStart.getAsInt()).lyricSlot() instanceof ElementColumn.MeasuredSyllable)
                && columns.subList(0, enteringStart.getAsInt()).stream().noneMatch(LyricPlace::endsMelisma)) {
                starts = Stream.concat(starts, Stream.of(enteringStart.getAsInt()));
            }
        }

        return starts.flatMap(this::linksThroughMelisma);
    }

    /**
     * @param startIndex the index of the first note of a melisma on this line
     * @return the links of each two neighboring notes, from that note to the first note after the melisma
     */
    private Stream<Link> linksThroughMelisma(int startIndex) {
        var columns = lineColumns.columns();
        var links = new ArrayList<Link>();
        var previousNote = columns.get(startIndex);
        var hasEnded = LyricPlace.endsMelisma(previousNote);

        for (var column : columns.subList(startIndex + 1, columns.size())) {
            if (column.getElement() instanceof NoteElement) {
                links.add(Link.clearOfInk(previousNote, column, Cause.MELISMA));

                if (hasEnded || column.lyricSlot() instanceof ElementColumn.MeasuredSyllable) {
                    break;
                }

                previousNote = column;
            }

            // A rest can end a melisma.
            hasEnded |= LyricPlace.endsMelisma(column);
        }

        return links.stream();
    }

    private Stream<Link> melismaLineLinks(LyricRoom lyricRoom) {
        var links = new ArrayList<Link>();
        var syllables = LyricPlace.ofSyllables(lineColumns.columns());

        for (var i = 0; i < syllables.size(); i++) {
            var syllable = syllables.get(i);

            if (syllable.startsMelisma() && i + 1 < syllables.size()) {
                var next = syllables.get(i + 1);

                links.add(Link.of(
                    syllable.lastColumn(),
                    next.textColumn(),
                    syllable.minMelismaDistanceToSs(next, lyricRoom.widths()),
                    Cause.MELISMA));
            }
        }

        return links.stream();
    }

    private Stream<Link> glissandoLinks() {
        var columns = lineColumns.columns();

        return IntStream.range(1, columns.size())
            .filter(i -> columns.get(i - 1).slidesInto(columns.get(i)))
            .mapToObj(i -> {
                var left = columns.get(i - 1);
                var right = columns.get(i);

                return Link.of(left, right, left.minGlissandoDistanceToSs(right), Cause.GLISSANDO);
            });
    }

    /**
     * Must run before {@link #keepApart}, which reads the final place of the note at each end of a run of
     * links.
     */
    private void keepRoomForBrokenTies(LineCrossingLimits tieLimits) {
        for (var placement : lineColumns.line().ownedTies()) {
            if (!placement.holdsEnd()) {
                if (tieLimits.exitAnchor() == LineEndAnchor.MUSIC) {
                    continue;
                }

                var column = lineColumns.require(placement.tie().anchor());
                limitRightwardNudge(column, TieLayout.maxAnchorXSs(placement, column, tieLimits), Cause.TIE);
            } else if (!placement.holdsAnchor()) {
                var column = lineColumns.require(placement.tie().end());
                limitLeftwardNudge(column, TieLayout.minEndXSs(placement, column, tieLimits), Cause.TIE);
            }
        }
    }

    /** Must run before {@link #keepApart}, as {@link #keepRoomForBrokenTies} must. */
    private void keepRoomForBrokenMelismas(LyricRoom lyricRoom) {
        var columns = lineColumns.columns();
        var edges = lyricRoom.edges();
        var limits = edges.limits();
        var syllables = LyricPlace.ofSyllables(columns);

        if (edges.enteringMark() == LyricLayoutBuilder.EnteringMark.EXTENDER && !syllables.isEmpty()) {
            var first = syllables.getFirst();
            var minXSs = limits.entryXSs()
                + LyricMetrics.MIN_MELISMA_LENGTH_SS
                + first.minDistanceFromMelismaEndSs(lyricRoom.widths());
            limitLeftwardNudge(first.textColumn(), minXSs, Cause.MELISMA);
        }

        var open = LyricPlace.openAtLineEnd(columns);

        if (open != null && open.leavesMelismaOpen() && limits.exitAnchor() != LineEndAnchor.MUSIC) {
            var maxXSs = limits.exitXSs()
                - LyricMetrics.MIN_MELISMA_LENGTH_SS
                - open.rightReachSs(LyricPlace.PairDistance.OFFSET);
            limitRightwardNudge(open.lastColumn(), maxXSs, Cause.MELISMA);
        }
    }

    /**
     * @return in line order, each note that stands short of where its stored offset would put it, however
     *     little
     */
    List<LimitedOffset> limitedOffsets() {
        var limitedOffsets = new ArrayList<LimitedOffset>();
        var columns = lineColumns.columns();

        for (var i = 0; i < columns.size(); i++) {
            var heldBack = heldBackColumns.get(columns.get(i));

            if (heldBack != null) {
                limitedOffsets.add(new LimitedOffset(
                    ElementInLine.at(lineColumns.line(), i), new Ss(heldBack.offsetSs()), heldBack.cause()));
            }
        }

        return limitedOffsets;
    }

    void apply() {
        for (var column : lineColumns.columns()) {
            column.setNudgeSs(limitedNudgeSs(column));
        }
    }

    private double limitedNudgeSs(ElementColumn column) {
        var heldBack = heldBackColumns.get(column);

        return heldBack == null ? column.getElement().getUserXOffset().value() : heldBack.offsetSs();
    }

    private double nudgedXSs(ElementColumn column) {
        return column.getSpacedXSs() + limitedNudgeSs(column);
    }

    private void holdBackAt(ElementColumn column, double xSs, Cause cause) {
        heldBackColumns.put(column, new HeldBack(xSs - column.getSpacedXSs(), cause));
    }

    /** @param maxXSs can be left of where spacing put the column, which then stays there */
    private void limitRightwardNudge(ElementColumn column, double maxXSs, Cause cause) {
        var reachableMaxXSs = Math.max(column.getSpacedXSs(), maxXSs);

        if (limitedNudgeSs(column) > 0 && nudgedXSs(column) > reachableMaxXSs) {
            holdBackAt(column, reachableMaxXSs, cause);
        }
    }

    /** @param minXSs can be right of where spacing put the column, which then stays there */
    private void limitLeftwardNudge(ElementColumn column, double minXSs, Cause cause) {
        var reachableMinXSs = Math.min(column.getSpacedXSs(), minXSs);

        if (limitedNudgeSs(column) < 0 && nudgedXSs(column) < reachableMinXSs) {
            holdBackAt(column, reachableMinXSs, cause);
        }
    }

    /** @param links in the line order of their left columns */
    private void keepApart(List<Link> links) {
        // A rightward nudge is limited by the linked columns after it and a leftward one by those before
        // it, so the facing pairs are settled first; after that, each column a rightward pass limits
        // depends only on columns to its right, and each one a leftward pass limits only on columns to
        // its left. A rightward column never faces a leftward column to its left, since those move
        // apart, which no gap can close.
        for (var link : links) {
            limitFacingPair(link);
        }

        for (var link : links.reversed()) {
            limitRightwardNudge(link.left(), nudgedXSs(link.right()) - link.minDistanceSs(), link.cause());
        }

        for (var link : links) {
            limitLeftwardNudge(link.right(), nudgedXSs(link.left()) + link.minDistanceSs(), link.cause());
        }
    }

    private void limitFacingPair(Link link) {
        var left = link.left();
        var right = link.right();

        // What the earlier limits left of each stored offset. A share of a stored offset could carry a
        // note that is already held back past where spacing put it.
        var leftNudgeSs = limitedNudgeSs(left);
        var rightNudgeSs = limitedNudgeSs(right);

        if (leftNudgeSs <= 0 || rightNudgeSs >= 0) {
            return;
        }

        var shortfallSs = link.minDistanceSs() - (nudgedXSs(right) - nudgedXSs(left));

        if (shortfallSs <= 0) {
            return;
        }

        // Each column gives back a share of the shortfall in proportion to its nudge, so neither is
        // carried back past where spacing put it: the pair stood at least the gap apart there, so the
        // shortfall is never more than the two nudges together.
        var approachSs = leftNudgeSs - rightNudgeSs;
        holdBackAt(left, nudgedXSs(left) - shortfallSs * leftNudgeSs / approachSs, link.cause());
        holdBackAt(right, nudgedXSs(right) - shortfallSs * rightNudgeSs / approachSs, link.cause());
    }
}
