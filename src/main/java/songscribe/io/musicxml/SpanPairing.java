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
package songscribe.io.musicxml;

import java.util.ArrayList;
import java.util.List;

import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.StartStopDiscontinue;
import org.audiveris.proxymusic.Wedge;
import org.audiveris.proxymusic.WedgeType;
import org.jspecify.annotations.Nullable;
import org.xml.sax.SAXException;

import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeLines;
import songscribe.dom.ElementInLine;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.MarkDamage;
import songscribe.dom.MarkEnds;
import songscribe.dom.PendingBeam;
import songscribe.dom.PendingEnding;
import songscribe.dom.PendingHairpin;
import songscribe.dom.PendingMarks;
import songscribe.dom.PendingTie;
import songscribe.dom.PendingTrill;
import songscribe.dom.PendingTuplet;
import songscribe.dom.UserOffset;

/**
 * Pairs the starts and the stops of the spans that the file states, and builds no span: each pair
 * goes to the load stages in the {@link PendingMarks}, which judge it once the song is complete.
 *
 * <p>The writer pairs every span mark it emits, so a mark that does not pair is damage, and so is
 * a pair on two lines: every span but a tie is within one line. A tie's end is derived from its
 * start, so a tie may cross a line.
 */
final class SpanPairing {

    private record WedgeStart(Hairpin.Kind kind, UserOffset offset) {}

    private record Open<S>(NoteSite opener, S start) {}

    private sealed interface OpenEnding {

        UserOffset offset();

        /**
         * @return the line a damage report names, {@code null} before the first line
         */
        @Nullable
        Line line();
    }

    /**
     * @param line the line the start was met on, {@code null} before the first line
     */
    private record AwaitingNote(UserOffset offset, @Nullable Line line) implements OpenEnding {}

    private record Anchored(ElementInLine anchor, UserOffset offset) implements OpenEnding {

        @Override
        public Line line() {
            return anchor.line();
        }
    }

    /**
     * The two ends of a span as the file states them, in document order, on any lines.
     */
    private record SpanEnds(ElementInLine opener, ElementInLine end) {}

    @FunctionalInterface
    private interface MarkerReader<S> {

        NoteMapper.SpanMarker<S> read(Note pmNote) throws SAXException;
    }

    @FunctionalInterface
    private interface Closer<S> {

        void close(S start, SpanEnds spanEnds, MarkEnds ends);
    }

    private final DroppedMarks dropped;

    // Every tuplet bracket the walk has closed, with no stated ratio when the file states
    // none — a mapper cannot build a Tuplet, since the beat a stated-less ratio derives from may
    // still change in a later measure while the walk is mid-part.
    private final List<PendingTuplet> pendingTuplets = new ArrayList<>();

    // A mapper does not build an Ending, since whether the range is well formed is a load stage's
    // question, not the walk's.
    private final List<PendingEnding> pendingEndings = new ArrayList<>();

    // A mapper does not build a Hairpin, since whether the range is well formed, and whether it
    // merges with another, is a load stage's question, not the walk's.
    private final List<PendingHairpin> pendingHairpins = new ArrayList<>();

    private final List<PendingBeam> pendingBeams = new ArrayList<>();

    private final List<PendingTrill> pendingTrills = new ArrayList<>();

    private final List<PendingTie> pendingTies = new ArrayList<>();

    SpanPairing(DroppedMarks dropped) {
        this.dropped = dropped;
    }

    /**
     * @return every tuplet, ending, hairpin, beam, trill and tie paired so far, unjudged
     */
    PendingMarks pendingMarks() {
        return new PendingMarks(
            pendingTuplets,
            pendingEndings,
            pendingHairpins,
            pendingBeams,
            pendingTrills,
            pendingTies);
    }

    /**
     * An ending is an intra-line span built on its {@code number="2"} stop. A start that no stop
     * pairs with is a damaged mark, as is a stop that no start pairs with, a pair on two lines,
     * and a pair with no note between its start and its stop.
     */
    void pairEndings(List<WalkedChild> children) throws SAXException {
        OpenEnding open = null;
        ElementInLine lastElement = null;

        for (var child : children) {
            if (child instanceof WalkedChild.NoteChild noteChild && open instanceof AwaitingNote awaiting) {
                open = new Anchored(noteChild.note().placed(), awaiting.offset());
            }

            if (child instanceof WalkedChild.BarlineChild barlineChild) {
                var marker = ProxyMusicAccess.endingMarker(barlineChild.barline());

                if (marker != null) {
                    var host = barlineChild.endingHost();
                    var type = marker.type();
                    var isStop = type == StartStopDiscontinue.STOP
                        || type == StartStopDiscontinue.DISCONTINUE;

                    if (marker.number() == EndingNumber.FIRST && type == StartStopDiscontinue.START) {
                        dropOpenEnding(open);
                        // A note-anchored start (a null host) defers to the next note, which the
                        // invisible barline carrying it always precedes — including across a
                        // line break.
                        var offset = MusicXmlUnits.readOffset(marker.relative());
                        open = host != null
                            ? new Anchored(host, offset)
                            : new AwaitingNote(offset, child.line());
                    } else if (marker.number() == EndingNumber.SECOND && isStop) {
                        if (open == null) {
                            dropped.dropDamaged(
                                ChangeHeading.ENDINGS_REMOVED, MarkDamage.NO_START, DroppedMarks.on(child.line()));
                        } else {
                            closeEnding(open, host != null ? host : lastElement);
                        }

                        open = null;
                    }

                    // A number="1" stop (the volta-1 split close) and a number="2" start
                    // (the volta-2 open) carry no state: the split is recomputed live
                    // from the element types between anchor and end.
                }
            }

            var childLastElement = child.lastElement();

            if (childLastElement != null) {
                lastElement = childLastElement;
            }
        }

        dropOpenEnding(open);
    }

    /**
     * @param end {@code null} when no element precedes the stop
     */
    private void closeEnding(OpenEnding open, @Nullable ElementInLine end) {
        if (!(open instanceof Anchored anchored) || end == null) {
            dropped.dropDamaged(ChangeHeading.ENDINGS_REMOVED, MarkDamage.UNBOUND, DroppedMarks.on(open.line()));
            return;
        }

        var ends = endsOnOneLine(ChangeHeading.ENDINGS_REMOVED, new SpanEnds(anchored.anchor(), end));

        if (ends != null) {
            pendingEndings.add(new PendingEnding(ends, open.offset()));
        }
    }

    /**
     * @param open {@code null} when none is open
     */
    private void dropOpenEnding(@Nullable OpenEnding open) {
        if (open != null) {
            dropped.dropDamaged(ChangeHeading.ENDINGS_REMOVED, MarkDamage.NO_END, DroppedMarks.on(open.line()));
        }
    }

    /**
     * Every wedge binds to the next note after it, including across a line break. A hairpin is an
     * intra-line span, so a pair on two lines is a damaged mark, as is a start that no stop pairs
     * with, a stop that no start pairs with, and a wedge that no note follows.
     */
    void pairHairpins(List<WalkedChild> children) throws SAXException {
        var pendingWedges = new ArrayList<Unbound<Wedge>>();
        Open<WedgeStart> open = null;

        for (var child : children) {
            if (child instanceof WalkedChild.DirectionChild directionChild) {
                for (var directionType : directionChild.direction().getDirectionType()) {
                    var wedge = directionType.getWedge();

                    if (wedge != null) {
                        pendingWedges.add(new Unbound<>(wedge, child.line()));
                    }
                }

                continue;
            }

            if (!(child instanceof WalkedChild.NoteChild noteChild) || pendingWedges.isEmpty()) {
                continue;
            }

            open = applyWedges(open, noteChild.note(), pendingWedges);
            pendingWedges.clear();
        }

        for (var pending : pendingWedges) {
            dropped.dropPending(ChangeHeading.HAIRPINS_REMOVED, MarkDamage.UNBOUND, pending);

            if (ProxyMusicAccess.wedgeType(pending.mark()) == WedgeType.STOP) {
                // The stop's own entry already stands for the hairpin it would have closed.
                open = null;
            }
        }

        dropDangling(ChangeHeading.HAIRPINS_REMOVED, open);
    }

    /**
     * When no hairpin is open, a note's start is applied before its stop, so a note carrying both
     * bounds a single-note hairpin. Otherwise the stop is applied first, so back-to-back
     * hairpins can share a note.
     */
    private @Nullable Open<WedgeStart> applyWedges(
        @Nullable Open<WedgeStart> open, NoteSite noteSite, List<Unbound<Wedge>> wedges
    ) throws SAXException {
        Open<WedgeStart> started = null;
        var hasStop = false;

        for (var pending : wedges) {
            var wedge = pending.mark();
            var wedgeType = ProxyMusicAccess.wedgeType(wedge);

            if (wedgeType == WedgeType.STOP) {
                hasStop = true;
                continue;
            }

            var kind = WedgeTypeMapping.fromMusicXml(wedgeType);

            dropDangling(ChangeHeading.HAIRPINS_REMOVED, started);
            started = new Open<>(noteSite, new WedgeStart(
                kind, MusicXmlUnits.readOffset(new RelativeTenths(wedge.getRelativeX(), wedge.getRelativeY()))));
        }

        if (started == null) {
            return closeHairpin(open, noteSite, hasStop);
        }

        if (open == null) {
            return closeHairpin(started, noteSite, hasStop);
        }

        dropDangling(ChangeHeading.HAIRPINS_REMOVED, closeHairpin(open, noteSite, hasStop));
        return started;
    }

    private @Nullable Open<WedgeStart> closeHairpin(
        @Nullable Open<WedgeStart> open, NoteSite noteSite, boolean hasStop
    ) {
        if (!hasStop) {
            return open;
        }

        if (open == null) {
            dropOrphanStop(ChangeHeading.HAIRPINS_REMOVED, noteSite);
            return null;
        }

        var ends = endsOnOneLine(
            ChangeHeading.HAIRPINS_REMOVED, new SpanEnds(open.opener().placed(), noteSite.placed()));

        if (ends != null) {
            var start = open.start();
            pendingHairpins.add(new PendingHairpin(start.kind(), ends, start.offset()));
        }

        return null;
    }

    /**
     * Each kind of span is paired over the part's whole note list in document order rather than
     * line by line, which is what lets a tie cross a line boundary, and what lets a beam, tuplet
     * or trill pair split across one be seen as one damaged mark.
     */
    void pairNoteSpans(List<NoteSite> notes) throws SAXException {
        readTies(notes);
        pair(notes, ChangeHeading.BEAMS_REMOVED, NoteMapper::beamMarker,
            (start, spanEnds, ends) -> pendingBeams.add(new PendingBeam(ends)));
        pair(notes, ChangeHeading.TUPLETS_REMOVED, NoteMapper::tupletMarker, this::closeTuplet);
        pair(notes, ChangeHeading.TRILLS_REMOVED, NoteMapper::trillMarker,
            (offset, spanEnds, ends) -> pendingTrills.add(new PendingTrill(ends, offset)));
    }

    /**
     * The end is derived, not read from the file.
     */
    private void readTies(List<NoteSite> notes) {
        for (var note : notes) {
            if (NoteMapper.startsTie(note.pmNote())) {
                pendingTies.add(new PendingTie(note.placed()));
            }
        }
    }

    /**
     * A note's start is taken before its stop, so a note carrying both bounds a span of one note.
     *
     * @param heading names the kind of span in a damage report
     */
    private <S> void pair(List<NoteSite> notes, ChangeHeading heading, MarkerReader<S> reader, Closer<S> closer)
        throws SAXException {
        Open<S> open = null;

        for (var note : notes) {
            var marker = reader.read(note.pmNote());
            var start = marker.start();

            if (start != null) {
                dropDangling(heading, open);
                open = new Open<>(note, start);
            }

            if (!marker.stops()) {
                continue;
            }

            if (open == null) {
                dropOrphanStop(heading, note);
                continue;
            }

            var spanEnds = new SpanEnds(open.opener().placed(), note.placed());
            var ends = endsOnOneLine(heading, spanEnds);

            if (ends != null) {
                closer.close(open.start(), spanEnds, ends);
            }

            open = null;
        }

        dropDangling(heading, open);
    }

    /**
     * The reader judges only the pairing and the ratio's form; the tuplet load pass judges the
     * rest once the song is complete.
     *
     * <p>The ratio cannot be read when {@code <actual-notes>} names no
     * {@link songscribe.dom.TupletGrade}, or when a {@code <normal-type>} comes without a positive
     * {@code <normal-notes>}.
     */
    private void closeTuplet(NoteMapper.TupletStart start, SpanEnds spanEnds, MarkEnds ends) {
        switch (start.time()) {
            case NoteMapper.TupletRatio ratio ->
                pendingTuplets.add(new PendingTuplet(ends, ratio.grade(), ratio.statedNormalTime(), start.offset()));
            case NoteMapper.UnreadableTupletTime unreadable ->
                dropped.dropDamaged(ChangeHeading.TUPLETS_REMOVED, unreadable.damage(), through(spanEnds));
            case null -> dropped.dropDamaged(ChangeHeading.TUPLETS_REMOVED, MarkDamage.TUPLET_NUMBER, through(spanEnds));
        }
    }

    /**
     * @return {@code null} when the two are in different lines, which it has then reported as damage
     *     under {@code heading}
     */
    private @Nullable MarkEnds endsOnOneLine(ChangeHeading heading, SpanEnds spanEnds) {
        var ends = MarkEnds.of(spanEnds.opener(), spanEnds.end());

        if (ends == null) {
            dropped.dropDamaged(heading, MarkDamage.LINE_BREAK, through(spanEnds));
        }

        return ends;
    }

    /**
     * @param open {@code null} when nothing is open
     */
    private void dropDangling(ChangeHeading heading, @Nullable Open<?> open) {
        if (open != null) {
            dropped.dropDamaged(heading, MarkDamage.NO_END, DroppedMarks.on(open.opener().line()));
        }
    }

    private void dropOrphanStop(ChangeHeading heading, NoteSite stop) {
        dropped.dropDamaged(heading, MarkDamage.NO_START, DroppedMarks.on(stop.line()));
    }

    private static ChangeLines through(SpanEnds spanEnds) {
        return new ChangeLines(spanEnds.opener().line(), spanEnds.end().line());
    }
}
