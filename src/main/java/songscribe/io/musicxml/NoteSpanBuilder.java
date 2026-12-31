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
import songscribe.dom.Tie;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.dom.UserOffset;

// The Song-model span types, not their ProxyMusic namesakes. org.audiveris.proxymusic
// declares Beam, Tie and Tuplet too; none of those is named here, so the simple names belong
// to the document model and every ProxyMusic node of those types is created through the
// ObjectFactory and held in a var.

/**
 * Attaches to the finished {@code <note>} nodes everything that spans more than one node.
 */
final class NoteSpanBuilder {

    /**
     * SongScribe has one span level, so the number never has to distinguish spans.
     */
    static final int SINGLE_SPAN_NUMBER = 1;

    private NoteSpanBuilder() {}

    static void attach(BuildContext context, MeasureBuilder.ScoreOutput score) {
        applyBeams(context, score);
        applyTies(context, score);
        applyTuplets(context, score);
        applyTrills(context, score);
        applyGlissandos(context, score);
        applyHairpins(context, score.lines());
    }

    private static void applyBeams(BuildContext context, MeasureBuilder.ScoreOutput score) {
        var writtenNotes = score.writtenNotes();

        for (var entry : score.lines()) {
            for (var beam : entry.line().spanRegistry().findSpans(Beam.class)) {
                for (var run : beam.runs()) {
                    switch (run) {
                        case Beam.MemberRun.Shared shared -> {
                            var members = shared.members();
                            var lastPosition = members.size() - 1;

                            for (var i = 0; i <= lastPosition; i++) {
                                BeamValue value;

                                if (i == 0) {
                                    value = BeamValue.BEGIN;
                                } else if (i == lastPosition) {
                                    value = BeamValue.END;
                                } else {
                                    value = BeamValue.CONTINUE;
                                }

                                addBeam(context, writtenNotes.noteOf(members.get(i).note()), shared.level(), value);
                            }
                        }
                        case Beam.MemberRun.Stub stub -> addBeam(
                            context,
                            writtenNotes.noteOf(stub.member().note()),
                            stub.level(),
                            hookValue(stub.side()));
                    }
                }
            }
        }
    }

    private static void addBeam(BuildContext context, Note pmNote, BeamLevel level, BeamValue value) {
        var beam = context.factory().createBeam();
        beam.setValue(value);
        beam.setNumber(level.number());
        pmNote.getBeam().add(beam);
    }

    private static BeamValue hookValue(Beam.StubSide side) {
        return switch (side) {
            case LEFT -> BeamValue.BACKWARD_HOOK;
            case RIGHT -> BeamValue.FORWARD_HOOK;
        };
    }

    private static void applyTies(BuildContext context, MeasureBuilder.ScoreOutput score) {
        var writtenNotes = score.writtenNotes();

        for (var entry : score.lines()) {
            var line = entry.line();
            var count = line.elementCount();

            for (var i = 0; i < count; i++) {
                if (!(line.getElement(i) instanceof NoteElement note)) {
                    continue;
                }

                var pmNote = writtenNotes.noteOf(note);

                addTie(context, pmNote, note.incomingTie(), StartStop.STOP);
                addTie(context, pmNote, note.tie(), StartStop.START);
            }
        }
    }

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
        // SongScribe's reader ignores this attribute. It is there for other programs.
        pmTied.setOrientation(tie.arcDirection().isUp() ? OverUnder.OVER : OverUnder.UNDER);
        NoteBuilder.addNotation(context, pmNote, pmTied);
    }

    private static void applyTuplets(BuildContext context, MeasureBuilder.ScoreOutput score) {
        var writtenNotes = score.writtenNotes();

        for (var entry : score.lines()) {
            var line = entry.line();

            for (var tuplet : line.spanRegistry().findSpans(Tuplet.class)) {
                var range = tuplet.range();
                var offset = tuplet.getUserOffset();
                addTupletBracket(
                    context, writtenNotes.noteOf(line.getElement(range.begin())), StartStop.START, offset);
                addTupletBracket(
                    context, writtenNotes.noteOf(line.getElement(range.end())), StartStop.STOP, offset);
            }
        }
    }

    private static void addTupletBracket(
            BuildContext context, Note pmNote, StartStop type, UserOffset offset) {
        var pmTuplet = context.factory().createTuplet();
        pmTuplet.setType(type);
        pmTuplet.setNumber(SINGLE_SPAN_NUMBER);
        MusicXmlUnits.writeOffset(offset, relative -> {
            pmTuplet.setRelativeX(relative.x());
            pmTuplet.setRelativeY(relative.y());
        });
        NoteBuilder.addNotation(context, pmNote, pmTuplet);
    }

    private static void applyTrills(BuildContext context, MeasureBuilder.ScoreOutput score) {
        var writtenNotes = score.writtenNotes();

        for (var entry : score.lines()) {
            for (var trill : entry.line().spanRegistry().findSpans(Trill.class)) {
                var anchorNote = writtenNotes.noteOf(trill.getAnchorElement());
                var endNote = writtenNotes.noteOf(trill.getEndElement());
                var offset = trill.getUserOffset();

                addTrillMark(context, anchorNote);
                addWavyLine(context, anchorNote, StartStopContinue.START, offset);
                addWavyLine(context, endNote, StartStopContinue.STOP, offset);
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
     * Every note with a glissando is directly followed by a pitched note on its line, which the
     * song keeps true.
     */
    private static void applyGlissandos(BuildContext context, MeasureBuilder.ScoreOutput score) {
        var writtenNotes = score.writtenNotes();

        for (var entry : score.lines()) {
            var noteElements = entry.noteElements();

            for (var i = 0; i < noteElements.size(); i++) {
                var source = noteElements.get(i);

                if (!(source instanceof NoteElement note && note.hasGlissando())) {
                    continue;
                }

                addSlide(context, writtenNotes.noteOf(noteElements.get(i + 1)), StartStop.STOP);
                addSlide(context, writtenNotes.noteOf(source), StartStop.START);
            }
        }
    }

    private static void addSlide(BuildContext context, Note pmNote, StartStop type) {
        var slide = context.factory().createSlide();
        slide.setType(type);
        slide.setLineType(LineType.WAVY);

        NoteBuilder.addNotation(context, pmNote, slide);
    }

    private static void applyHairpins(BuildContext context, List<MeasureBuilder.LineOutput> lines) {
        for (var entry : lines) {
            var hairpins = entry.line().spanRegistry().findSpans(Hairpin.class);
            var outputs = entry.elements();

            // An end must come before a start on the same note, so that the file never has
            // two hairpins open at the same time.
            for (var hairpin : hairpins) {
                MeasureBuilder.NoteContent.of(outputs.get(hairpin.range().end()))
                    .insertWedge(DirectionBuilder.buildHairpinStopDirection(context, hairpin));
            }

            for (var hairpin : hairpins) {
                MeasureBuilder.NoteContent.of(outputs.get(hairpin.range().begin()))
                    .insertWedge(DirectionBuilder.buildHairpinStartDirection(context, hairpin));
            }
        }
    }
}
