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
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;

import org.audiveris.proxymusic.BeamValue;
import org.audiveris.proxymusic.LineType;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.Ornaments;
import org.audiveris.proxymusic.OverUnder;
import org.audiveris.proxymusic.StartStop;
import org.audiveris.proxymusic.StartStopContinue;
import org.audiveris.proxymusic.TiedType;
import org.jspecify.annotations.Nullable;

import songscribe.dom.Beam;
import songscribe.dom.BeamLevel;
import songscribe.dom.Hairpin;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.dom.Tie;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.dom.UserOffset;

// The Song-model span types, not their ProxyMusic namesakes. org.audiveris.proxymusic
// declares Beam, Tie and Tuplet too; none of those is named here, so the simple names belong
// to the document model and every ProxyMusic node of those types is created through the
// ObjectFactory and held in a var.

/**
 * Attaches to the finished {@code <note>} nodes everything that spans more than one node:
 * beams, ties, tuplets, trills, glissandos and hairpins. Every one of them anchors to a
 * {@code <note>}; the {@code <ending>}, which hangs on a {@code <barline>}, is attached by
 * {@link MeasureBuilder}.
 */
final class NoteSpanBuilder {

    /**
     * SongScribe has one span level, so the number never has to distinguish spans.
     */
    static final int SINGLE_SPAN_NUMBER = 1;

    private NoteSpanBuilder() {}

    /**
     * Members of <em>equal</em> rank in {@code <notations>} keep their arrival order, so the two
     * places where that matters ({@code <tied>} stop before start, {@code <slide>} stop before
     * start) are each resolved inside a single pass.
     */
    static void attach(BuildContext context, List<MeasureBuilder.LineOutput> lines) {
        applyBeams(context, lines);
        applyTies(context, lines);
        applyTuplets(context, lines);
        applyTrills(context, lines);
        applyGlissandos(context, lines);
        applyHairpins(context, lines);
    }

    /**
     * A grace note inside the span is not a member, so it gets no {@code <beam>}: the beam
     * passes over it.
     */
    private static void applyBeams(BuildContext context, List<MeasureBuilder.LineOutput> lines) {
        for (var entry : lines) {
            for (var beam : entry.line().spanRegistry().findSpans(Beam.class)) {
                for (var member : beam.members()) {
                    addBeams(context, member.note(), beamValues(member));
                }
            }
        }
    }

    private static void addBeams(
        BuildContext context, StaffElement element, EnumMap<BeamLevel, BeamValue> levelValues) {
        var pmNote = context.index().notes().get(element);

        if (pmNote == null) {
            return;
        }

        for (var levelValue : levelValues.entrySet()) {
            var beam = context.factory().createBeam();
            beam.setValue(levelValue.getValue());
            beam.setNumber(levelValue.getKey().number());
            pmNote.getBeam().add(beam);
        }
    }

    private static EnumMap<BeamLevel, BeamValue> beamValues(Beam.Member member) {
        var values = new EnumMap<BeamLevel, BeamValue>(BeamLevel.class);

        for (@Nullable BeamLevel level = BeamLevel.EIGHTH; level != null; level = level.next()) {
            var run = member.runAt(level);

            if (run == null) {
                continue;
            }

            values.put(level, run.isSingle() ? hookValue(member.stub()) : runValue(member.position(), run));
        }

        return values;
    }

    private static BeamValue hookValue(Beam.Stub stub) {
        return switch (stub) {
            case LEFT -> BeamValue.BACKWARD_HOOK;
            case RIGHT -> BeamValue.FORWARD_HOOK;
            case NONE -> throw new IllegalStateException("a member alone in a run always has a stub");
        };
    }

    private static BeamValue runValue(int position, Beam.MemberRun run) {
        if (position == run.first()) {
            return BeamValue.BEGIN;
        }

        if (position == run.last()) {
            return BeamValue.END;
        }

        return BeamValue.CONTINUE;
    }

    private static void applyTies(BuildContext context, List<MeasureBuilder.LineOutput> lines) {
        for (var entry : lines) {
            var line = entry.line();
            var count = line.elementCount();

            for (var i = 0; i < count; i++) {
                if (!(line.getElement(i) instanceof NoteElement note)) {
                    continue;
                }

                var pmNote = context.index().notes().get(note);

                if (pmNote == null) {
                    continue;
                }

                addTie(context, pmNote, note.incomingTie(), StartStop.STOP);
                addTie(context, pmNote, note.tie(), StartStop.START);
            }
        }
    }

    /**
     * {@code <tied orientation>} is write-forward: the reader ignores it.
     */
    private static void addTie(
            BuildContext context,
            Note pmNote,
            @Nullable Tie tie,
            StartStop end) {
        if (tie == null) {
            return;
        }

        var factory = context.factory();

        var pmTie = factory.createTie();
        pmTie.setType(end);
        pmNote.getTie().add(pmTie);

        var pmTied = factory.createTied();
        pmTied.setType(end == StartStop.START ? TiedType.START : TiedType.STOP);
        pmTied.setOrientation(tie.isAbove() ? OverUnder.OVER : OverUnder.UNDER);
        NoteBuilder.addNotation(context, pmNote, pmTied);
    }

    private static void applyTuplets(BuildContext context, List<MeasureBuilder.LineOutput> lines) {
        for (var entry : lines) {
            var line = entry.line();

            for (var tuplet : line.spanRegistry().findSpans(Tuplet.class)) {
                var range = tuplet.range();
                var offset = tuplet.getUserOffset();
                addTupletBracket(context, line.getElement(range.begin()), StartStop.START, offset);
                addTupletBracket(context, line.getElement(range.end()), StartStop.STOP, offset);
            }
        }
    }

    private static void addTupletBracket(
            BuildContext context, StaffElement element, StartStop type, UserOffset offset) {
        var pmNote = context.index().notes().get(element);

        if (pmNote == null) {
            return;
        }

        var pmTuplet = context.factory().createTuplet();
        pmTuplet.setType(type);
        pmTuplet.setNumber(SINGLE_SPAN_NUMBER);
        MusicXmlUnits.writeOffset(offset, relative -> {
            pmTuplet.setRelativeX(relative.x());
            pmTuplet.setRelativeY(relative.y());
        });
        NoteBuilder.addNotation(context, pmNote, pmTuplet);
    }

    private static void applyTrills(BuildContext context, List<MeasureBuilder.LineOutput> lines) {
        var notes = context.index().notes();

        for (var entry : lines) {
            for (var trill : entry.line().spanRegistry().findSpans(Trill.class)) {
                var anchorNote = notes.get(trill.getAnchorElement());
                var endNote = notes.get(trill.getEndElement());
                var offset = trill.getUserOffset();

                if (anchorNote != null) {
                    addTrillMark(context, anchorNote);
                    addWavyLine(context, anchorNote, StartStopContinue.START, offset);
                }

                if (endNote != null) {
                    addWavyLine(context, endNote, StartStopContinue.STOP, offset);
                }
            }
        }
    }

    private static void addTrillMark(BuildContext context, Note pmNote) {
        var factory = context.factory();
        ornamentsOf(context, pmNote).getTrillMarkOrTurnOrDelayedTurn()
            .add(factory.createOrnamentsTrillMark(factory.createEmptyTrillSound()));
    }

    private static void addWavyLine(
            BuildContext context, Note pmNote, StartStopContinue type, UserOffset offset) {
        var factory = context.factory();
        var wavyLine = factory.createWavyLine();
        wavyLine.setType(type);
        wavyLine.setNumber(SINGLE_SPAN_NUMBER);
        MusicXmlUnits.writeOffset(offset, relative -> {
            wavyLine.setRelativeX(relative.x());
            wavyLine.setRelativeY(relative.y());
        });
        ornamentsOf(context, pmNote).getTrillMarkOrTurnOrDelayedTurn()
            .add(factory.createOrnamentsWavyLine(wavyLine));
    }

    /**
     * A note reached twice by one trill grows one element rather than two.
     */
    private static Ornaments ornamentsOf(BuildContext context, Note pmNote) {
        for (var member : NoteBuilder.notationsOf(context, pmNote).getTiedOrSlurOrTuplet()) {
            if (member instanceof Ornaments ornaments) {
                return ornaments;
            }
        }

        var created = context.factory().createOrnaments();
        NoteBuilder.addNotation(context, pmNote, created);

        return created;
    }

    /**
     * Glissandos are intra-line: a dangling one on the last note of a line emits no stop.
     */
    private static void applyGlissandos(BuildContext context, List<MeasureBuilder.LineOutput> lines) {
        for (var entry : lines) {
            var emitted = entry.emitted();

            for (var i = 0; i < emitted.size(); i++) {
                var source = emitted.get(i);

                if (!(source instanceof NoteElement note && note.hasGlissando())) {
                    continue;
                }

                var targetIndex = i + 1;

                // The stop always lands on the true host: a glissando may start on a grace note,
                // but it never terminates on one.
                if (targetIndex < emitted.size()) {
                    var target = emitted.get(targetIndex);

                    if (!target.getType().isGraceNote()) {
                        addSlide(context, target, StartStop.STOP);
                    }
                }

                addSlide(context, source, StartStop.START);
            }
        }
    }

    private static void addSlide(BuildContext context, StaffElement element, StartStop type) {
        var pmNote = context.index().notes().get(element);

        if (pmNote == null) {
            return;
        }

        var slide = context.factory().createSlide();
        slide.setType(type);
        slide.setLineType(LineType.SOLID);

        NoteBuilder.addNotation(context, pmNote, slide);
    }

    /**
     * Stops precede starts on a note that carries both, so one hairpin's close and the next
     * one's open keep a natural order.
     */
    private static void applyHairpins(BuildContext context, List<MeasureBuilder.LineOutput> lines) {
        for (var entry : lines) {
            var line = entry.line();

            // Only the indices that actually carry a hairpin get an entry — a long line with one
            // crescendo should not allocate a list per element.
            var starting = new HashMap<Integer, List<Hairpin>>();
            var ending = new HashMap<Integer, List<Hairpin>>();

            for (var hairpin : line.spanRegistry().findSpans(Hairpin.class)) {
                var range = hairpin.range();
                starting.computeIfAbsent(range.begin(), unusedKey -> new ArrayList<>()).add(hairpin);
                ending.computeIfAbsent(range.end(), unusedKey -> new ArrayList<>()).add(hairpin);
            }

            if (starting.isEmpty()) {
                continue;
            }

            var count = line.elementCount();
            var outputs = entry.elements();

            for (var i = 0; i < count; i++) {
                for (var hairpin : ending.getOrDefault(i, List.of())) {
                    outputs.get(i).insertWedge(DirectionBuilder.buildHairpinStopDirection(context, hairpin));
                }

                for (var hairpin : starting.getOrDefault(i, List.of())) {
                    outputs.get(i).insertWedge(DirectionBuilder.buildHairpinStartDirection(context, hairpin));
                }
            }
        }
    }
}
