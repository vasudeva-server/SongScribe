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
import java.util.function.Function;

import org.audiveris.proxymusic.StartStopDiscontinue;
import org.audiveris.proxymusic.Wedge;
import org.audiveris.proxymusic.WedgeType;
import org.jspecify.annotations.Nullable;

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
import songscribe.io.DamagedDocumentException;

/**
 * Pairs the starts and the stops of the spans that the file states. The pairs it makes are not
 * judged here, and a mark that does not pair is reported as damage.
 *
 * <p>The writer pairs every span mark it emits, so a mark that does not pair is damage, and so is
 * a pair on two lines: every span but a tie is within one line. A tie's end is derived from its
 * start, so a tie may cross a line.
 */
final class SpanPairing {

    /**
     * A {@code <wedge>} that opens a hairpin and waits for its stop.
     */
    private record WedgeStart(Hairpin.Kind kind, UserOffset offset) {}

    /**
     * A span start waiting for its stop, with the note that stated it.
     */
    private record Open<S>(NoteSite opener, S start) {}

    /**
     * An {@code <ending>} start waiting for its stop.
     */
    private sealed interface OpenEnding {

        /**
         * @return the line a damage report names
         */
        Line line();
    }

    /**
     * An ending start that binds to the next note.
     *
     * @param line the line the start was met on
     */
    private record AwaitingNote(UserOffset offset, Line line) implements OpenEnding {}

    /**
     * An ending start bound to a bar, with no {@code <note>} met since.
     */
    private record AnchoredOnBar(ElementInLine anchor, UserOffset offset) implements OpenEnding {

        @Override
        public Line line() {
            return anchor.line();
        }
    }

    /**
     * An ending start bound to an element, with a {@code <note>} for its stop to bind to.
     *
     * @param lastNote the element of the last {@code <note>} met in the ending, which is the anchor
     *     when the start belongs to a note and no other note is met
     */
    private record Anchored(ElementInLine anchor, UserOffset offset, ElementInLine lastNote) implements OpenEnding {

        Anchored withLastNote(ElementInLine newLastNote) {
            return new Anchored(anchor, offset, newLastNote);
        }

        @Override
        public Line line() {
            return anchor.line();
        }
    }

    /**
     * The two ends of a span as the file states them, in document order, on any lines.
     */
    private record SpanEnds(ElementInLine opener, ElementInLine end) {}

    /**
     * Closes one kind of span over the ends that its start and its stop found.
     */
    @FunctionalInterface
    private interface Closer<S> {

        void close(S start, MarkEnds ends);
    }

    private final DroppedMarks dropped;

    // A mapper cannot build a Tuplet: a ratio that the file does not state derives from the beat,
    // which can still change in a later measure.
    private final List<PendingTuplet> pendingTuplets = new ArrayList<>();

    private final List<PendingEnding> pendingEndings = new ArrayList<>();

    private final List<PendingHairpin> pendingHairpins = new ArrayList<>();

    private final List<PendingBeam> pendingBeams = new ArrayList<>();

    private final List<PendingTrill> pendingTrills = new ArrayList<>();

    private final List<PendingTie> pendingTies = new ArrayList<>();

    SpanPairing(DroppedMarks dropped) {
        this.dropped = dropped;
    }

    PendingMarks pendingMarks(PendingMarks.LineStartMarks lineStartMarks) {
        return new PendingMarks(
            pendingTuplets,
            pendingEndings,
            pendingHairpins,
            pendingBeams,
            pendingTrills,
            pendingTies,
            lineStartMarks);
    }

    void pairEndings(List<WalkedChild> children) throws DamagedDocumentException {
        OpenEnding open = null;

        for (var child : children) {
            if (child instanceof WalkedChild.NoteChild noteChild) {
                var noteElement = noteChild.note().placed();

                if (open instanceof AwaitingNote awaiting) {
                    open = new Anchored(noteElement, awaiting.offset(), noteElement);
                } else if (open instanceof AnchoredOnBar onBar) {
                    open = new Anchored(onBar.anchor(), onBar.offset(), noteElement);
                } else if (open instanceof Anchored anchored) {
                    open = anchored.withLastNote(noteElement);
                }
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
                            ? new AnchoredOnBar(host, offset)
                            : new AwaitingNote(offset, barlineChild.line());
                    } else if (marker.number() == EndingNumber.SECOND && isStop) {
                        switch (open) {
                            case null -> dropped.dropDamaged(
                                ChangeHeading.ENDINGS_REMOVED, MarkDamage.NO_START, ChangeLines.on(barlineChild.line()));
                            case AwaitingNote awaiting -> dropUnboundEnding(awaiting);
                            case AnchoredOnBar onBar -> {
                                if (host != null) {
                                    closeEnding(new SpanEnds(onBar.anchor(), host), onBar.offset());
                                } else {
                                    dropUnboundEnding(onBar);
                                }
                            }
                            case Anchored anchored -> closeEnding(
                                new SpanEnds(anchored.anchor(), host != null ? host : anchored.lastNote()),
                                anchored.offset());
                        }

                        open = null;
                    }

                    // A number="1" stop (the volta-1 split close) and a number="2" start
                    // (the volta-2 open) carry no state: the split is recomputed live
                    // from the element types between anchor and end.
                }
            }
        }

        dropOpenEnding(open);
    }

    private void closeEnding(SpanEnds spanEnds, UserOffset offset) {
        var ends = endsOnOneLine(ChangeHeading.ENDINGS_REMOVED, spanEnds);

        if (ends != null) {
            pendingEndings.add(new PendingEnding(ends, offset));
        }
    }

    private void dropUnboundEnding(OpenEnding open) {
        dropped.dropDamaged(ChangeHeading.ENDINGS_REMOVED, MarkDamage.UNBOUND, ChangeLines.on(open.line()));
    }

    /**
     * @param open {@code null} when none is open
     */
    private void dropOpenEnding(@Nullable OpenEnding open) {
        if (open != null) {
            dropped.dropDamaged(ChangeHeading.ENDINGS_REMOVED, MarkDamage.NO_END, ChangeLines.on(open.line()));
        }
    }

    /**
     * Every wedge binds to the next note after it, including across a line break; a wedge that no
     * note follows is a damaged mark.
     */
    void pairHairpins(List<WalkedChild> children) throws DamagedDocumentException {
        var pendingWedges = new ArrayList<Unbound<Wedge>>();
        Open<WedgeStart> open = null;

        for (var child : children) {
            if (child instanceof WalkedChild.DirectionChild directionChild) {
                for (var wedge : directionChild.content().wedges()) {
                    pendingWedges.add(new Unbound<>(wedge, directionChild.line()));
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
     * With no hairpin open, a note carrying both a start and a stop bounds a one-note hairpin;
     * otherwise back-to-back hairpins can share a note.
     */
    private @Nullable Open<WedgeStart> applyWedges(
        @Nullable Open<WedgeStart> open, NoteSite noteSite, List<Unbound<Wedge>> wedges
    ) throws DamagedDocumentException {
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
     * Pairs over the whole part rather than line by line: a tie may cross a line, and a beam,
     * tuplet or trill split across a line is one damaged mark.
     */
    void pairNoteSpans(List<NoteSite> notes) {
        readTies(notes);
        pair(notes, ChangeHeading.BEAMS_REMOVED, note -> note.spans().beam(),
            (start, ends) -> pendingBeams.add(new PendingBeam(ends)));
        pair(notes, ChangeHeading.TUPLETS_REMOVED, note -> note.spans().tuplet(), this::closeTuplet);
        pair(notes, ChangeHeading.TRILLS_REMOVED, note -> note.spans().trill(),
            (offset, ends) -> pendingTrills.add(new PendingTrill(ends, offset)));
    }

    private void readTies(List<NoteSite> notes) {
        for (var note : notes) {
            if (note.spans().startsTie()) {
                pendingTies.add(new PendingTie(note.placed()));
            }
        }
    }

    /**
     * A note carrying both a start and a stop bounds a span of one note.
     */
    private <S> void pair(
        List<NoteSite> notes,
        ChangeHeading heading,
        Function<NoteSite, NoteMapper.SpanMarker<S>> markerOf,
        Closer<S> closer
    ) {
        Open<S> open = null;

        for (var note : notes) {
            var marker = markerOf.apply(note);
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

            var ends = endsOnOneLine(heading, new SpanEnds(open.opener().placed(), note.placed()));

            if (ends != null) {
                closer.close(open.start(), ends);
            }

            open = null;
        }

        dropDangling(heading, open);
    }

    /**
     * The ratio cannot be read when the start has no {@code <time-modification>}, when
     * {@code <actual-notes>} names no {@link songscribe.dom.TupletGrade}, or when a
     * {@code <normal-type>} comes without a positive {@code <normal-notes>}.
     */
    private void closeTuplet(NoteMapper.TupletStart start, MarkEnds ends) {
        switch (start.time()) {
            case NoteMapper.TupletRatio ratio ->
                pendingTuplets.add(new PendingTuplet(ends, ratio.grade(), ratio.statedNormalTime(), start.offset()));
            case NoteMapper.UnreadableTupletTime unreadable ->
                dropped.dropDamaged(ChangeHeading.TUPLETS_REMOVED, unreadable.damage(), ChangeLines.on(ends.line()));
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
            dropped.dropDamaged(heading, MarkDamage.NO_END, ChangeLines.on(open.opener().line()));
        }
    }

    private void dropOrphanStop(ChangeHeading heading, NoteSite stop) {
        dropped.dropDamaged(heading, MarkDamage.NO_START, ChangeLines.on(stop.line()));
    }

    private static ChangeLines through(SpanEnds spanEnds) {
        return new ChangeLines(spanEnds.opener().line(), spanEnds.end().line());
    }
}
