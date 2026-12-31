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

import java.math.BigDecimal;
import java.math.BigInteger;

import org.audiveris.proxymusic.AboveBelow;
import org.audiveris.proxymusic.Accidental;
import org.audiveris.proxymusic.Articulations;
import org.audiveris.proxymusic.Dynamics;
import org.audiveris.proxymusic.Fermata;
import org.audiveris.proxymusic.Notations;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.Ornaments;
import org.audiveris.proxymusic.OtherNotation;
import org.audiveris.proxymusic.Pitch;
import org.audiveris.proxymusic.Slide;
import org.audiveris.proxymusic.StartStopSingle;
import org.audiveris.proxymusic.Stem;
import org.audiveris.proxymusic.Tied;
import org.audiveris.proxymusic.TimeModification;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;

import songscribe.dom.AttachmentKind;
import songscribe.dom.DiatonicPitch;
import songscribe.dom.Direction;
import songscribe.dom.DottableElement;
import songscribe.dom.Line;
import songscribe.dom.LinePlace;
import songscribe.dom.NoteElement;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.dom.Stem.Auto;
import songscribe.dom.Stem.Forced;
import songscribe.dom.Tuplet;
import songscribe.engraving.Staff;
import songscribe.engraving.StemMetrics;
import songscribe.error.RuntimeError;

// The document model's stem arms, imported by their nested names: the simple name Stem is the
// ProxyMusic <stem> node here.

/**
 * Builds one ProxyMusic {@link Note} from one {@link StaffElement}.
 */
final class NoteBuilder {

    // Order of the <notations> children. The schema accepts any order (the content model is an
    // unbounded choice), so this ranking is what fixes the emitted order.
    private static final int ORDER_TIED = 0;
    private static final int ORDER_SLIDE = 1;
    private static final int ORDER_TUPLET = 2;
    private static final int ORDER_ORNAMENTS = 3;
    private static final int ORDER_ARTICULATIONS = 4;
    private static final int ORDER_DYNAMICS = 5;
    private static final int ORDER_FERMATA = 6;
    private static final int ORDER_OTHER_NOTATION = 7;

    private NoteBuilder() {}

    /**
     * @param elementIndex the index of a note, a grace note or a rest
     */
    static Note buildNote(BuildContext context, Line line, int elementIndex) {
        var element = line.getElement(elementIndex);
        var type = element.getType();
        var dottable = (DottableElement) element;
        var value = dottable.noteValue();
        var typeToken = NoteTypeMapping.toMusicXml(value);
        var factory = context.factory();
        var pmNote = factory.createNote();
        var isGrace = type.isGraceNote();

        // The tuplet this element belongs to, which both <duration> and <time-modification>
        // need. It is a property of the element's position in the line, not of a span walk:
        // every member of the group carries the same time modification.
        //
        // A grace note may sit inside the span without joining the group: it keeps its written
        // value and takes no <time-modification>.
        var tuplet = isGrace ? null : line.spanRegistry().findTupletAt(elementIndex);

        // relative-x is the user's own horizontal offset, emitted only when non-zero, and
        // declared by SupportedFeature.NOTE_RELATIVE_X. No default-x: an element
        // carries no layout position, and layout is solved from scratch on load.
        pmNote.setRelativeX(MusicXmlUnits.horizontalShiftTenths(element.getUserXOffset()));

        // <grace slash="no"/> — no steal-time-following: SongScribe gives grace notes zero
        // playback duration and never shortens the host, so emitting a steal would
        // misrepresent the song.
        if (isGrace) {
            var grace = factory.createGrace();
            grace.setSlash(YesNo.NO);
            pmNote.setGrace(grace);
        }

        var writtenDots = dottable.dots();
        var note = element instanceof NoteElement pitched ? pitched : null;

        if (note == null) {
            pmNote.setRest(factory.createRest());
        } else {
            pmNote.setPitch(buildPitch(context, note));
        }

        // <duration> is the *performed* duration, which is what MusicXML means by it: a tuplet
        // member sounds shorter than its <type> says. A grace note has none, because SongScribe
        // gives it no playback time and never takes time from the host note.
        if (type.isDuration()) {
            pmNote.setDuration(BigDecimal.valueOf(Ticks.performed(value, writtenDots, tuplet)));
        }

        var noteType = factory.createNoteType();
        noteType.setValue(typeToken);
        pmNote.setType(noteType);

        var dotCount = writtenDots.count();

        for (var i = 0; i < dotCount; i++) {
            pmNote.getDot().add(factory.createEmptyPlacement());
        }

        if (note != null) {
            pmNote.setAccidental(buildAccidental(context, note));
        }

        if (tuplet != null) {
            pmNote.setTimeModification(buildTimeModification(context, tuplet));
        }

        if (note != null) {
            pmNote.setStem(buildStem(context, note));
        }

        buildNotations(context, element, pmNote);

        return pmNote;
    }

    /**
     * A note holds one {@code <notations>}: attach through here, never by adding a second to the
     * note.
     */
    static Notations notationsOf(BuildContext context, Note pmNote) {
        var notations = pmNote.getNotations();

        if (!notations.isEmpty()) {
            return notations.getFirst();
        }

        var created = context.factory().createNotations();
        notations.add(created);

        return created;
    }

    /**
     * Members of equal rank keep their insertion order, so a tie chain's
     * {@code <tied type="stop">} stays before its {@code <tied type="start">}.
     */
    static void addNotation(BuildContext context, Note pmNote, Object member) {
        var members = notationsOf(context, pmNote).getTiedOrSlurOrTuplet();
        var order = notationOrder(member);

        for (var i = 0; i < members.size(); i++) {
            if (notationOrder(members.get(i)) > order) {
                members.add(i, member);
                return;
            }
        }

        members.add(member);
    }

    private static int notationOrder(Object member) {
        return switch (member) {
            case Tied ignored -> ORDER_TIED;
            case Slide ignored -> ORDER_SLIDE;
            case org.audiveris.proxymusic.Tuplet ignored -> ORDER_TUPLET;
            case Ornaments ignored -> ORDER_ORNAMENTS;
            case Articulations ignored -> ORDER_ARTICULATIONS;
            case Dynamics ignored -> ORDER_DYNAMICS;
            case Fermata ignored -> ORDER_FERMATA;
            case OtherNotation ignored -> ORDER_OTHER_NOTATION;
            default -> throw RuntimeError.exit(
                "No <notations> rank for " + member.getClass().getSimpleName());
        };
    }

    private static Articulations articulationsOf(BuildContext context, Note pmNote) {
        for (var member : notationsOf(context, pmNote).getTiedOrSlurOrTuplet()) {
            if (member instanceof Articulations articulations) {
                return articulations;
            }
        }

        var created = context.factory().createArticulations();
        addNotation(context, pmNote, created);

        return created;
    }

    private static void buildNotations(BuildContext context, StaffElement element, Note pmNote) {
        var factory = context.factory();

        if (element instanceof NoteElement note) {
            var articulations = note.getArticulations();
            var hasFall = note.hasFall();

            if (!articulations.isEmpty() || hasFall) {
                var members = articulationsOf(context, pmNote).getAccentOrStrongAccentOrStaccato();

                for (var articulation : articulations) {
                    var placement = factory.createEmptyPlacement();
                    MusicXmlUnits.writeOffset(articulation.getUserOffset(), relative -> {
                        placement.setRelativeX(relative.x());
                        placement.setRelativeY(relative.y());
                    });
                    members.add(ArticulationMapping.toMusicXml(factory, articulation.getType(), placement));
                }

                if (hasFall) {
                    members.add(factory.createArticulationsFalloff(factory.createEmptyLine()));
                }
            }
        }

        var dynamic = element.findAttachment(AttachmentKind.DYNAMIC);

        if (dynamic != null) {
            var pmDynamics = factory.createDynamics();
            pmDynamics.setPlacement(AboveBelow.ABOVE);
            MusicXmlUnits.writeOffset(dynamic.getUserOffset(), relative -> {
                pmDynamics.setRelativeX(relative.x());
                pmDynamics.setRelativeY(relative.y());
            });
            pmDynamics.getPOrPpOrPpp().add(DynamicMapping.toMusicXml(context.factory(), dynamic.getType()));
            addNotation(context, pmNote, pmDynamics);
        }

        var fermata = element.findAttachment(AttachmentKind.FERMATA);

        if (fermata != null) {
            var pmFermata = factory.createFermata();
            MusicXmlUnits.writeOffset(fermata.getUserOffset(), relative -> {
                pmFermata.setRelativeX(relative.x());
                pmFermata.setRelativeY(relative.y());
            });
            addNotation(context, pmNote, pmFermata);
        }

        if (LinePlace.of(element) == LinePlace.LINE_START) {
            var pmLineStart = factory.createOtherNotation();
            pmLineStart.setType(StartStopSingle.SINGLE);
            pmLineStart.setPrintObject(YesNo.NO);
            pmLineStart.setValue(MusicXmlTags.LYRIC_LINE_START);
            addNotation(context, pmNote, pmLineStart);
        }
    }

    /**
     * The element before the breath mark must be a note or a rest.
     *
     * @param precedingNote the {@code <note>} that element wrote
     */
    static void foldBreathMark(BuildContext context, StaffElement breathMark, Note precedingNote) {
        var factory = context.factory();
        var pmBreathMark = factory.createBreathMark();
        pmBreathMark.setRelativeX(MusicXmlUnits.horizontalShiftTenths(breathMark.getUserXOffset()));
        articulationsOf(context, precedingNote).getAccentOrStrongAccentOrStaccato()
            .add(factory.createArticulationsBreathMark(pmBreathMark));
    }

    /**
     * {@code <alter>} is emitted only when the note actually sounds altered; a natural sign is an
     * accidental, not an alteration.
     */
    private static Pitch buildPitch(BuildContext context, NoteElement element) {
        var spelling = DiatonicPitch.at(element.getStaffPosition().value());
        var alterSemitones = PitchSpelling.soundingAlterFor(element);
        var pmPitch = context.factory().createPitch();

        pmPitch.setStep(PitchSpelling.toMusicXml(spelling.pitchClass()));

        if (alterSemitones != 0) {
            pmPitch.setAlter(BigDecimal.valueOf(alterSemitones));
        }

        pmPitch.setOctave(spelling.octave());

        return pmPitch;
    }

    /**
     * Returns {@code null} when {@code element} draws no accidental.
     */
    private static @Nullable Accidental buildAccidental(BuildContext context, NoteElement element) {
        var accidental = element.accidentalState().drawn();

        if (accidental == null) {
            return null;
        }

        var pmAccidental = context.factory().createAccidental();
        pmAccidental.setValue(AccidentalMapping.toMusicXml(accidental));

        return pmAccidental;
    }

    /**
     * Returns {@code null} when the stem direction is automatic and the reader can derive it.
     */
    private static @Nullable Stem buildStem(BuildContext context, NoteElement element) {
        if (element.getType().isGraceNote()) {
            var pmStem = context.factory().createStem();
            pmStem.setValue(StemMapping.toMusicXml(Direction.UP));
            // MusicXML states the tip of the stem from the top line, positive upward. The metrics
            // count from the middle line, positive downward.
            var tipAboveTopLineSs = -StemMetrics.graceStemTopYSs(element.getStaffPosition()) - Staff.STAFF_HALF_SS;
            pmStem.setDefaultY(MusicXmlUnits.ssAsTenths(new Ss(tipAboveTopLineSs)));

            return pmStem;
        }

        return switch (element.stem()) {
            case Auto _ -> null;
            case Forced forced -> {
                var pmStem = context.factory().createStem();
                pmStem.setValue(StemMapping.toMusicXml(forced.direction()));
                yield pmStem;
            }
        };
    }

    private static TimeModification buildTimeModification(BuildContext context, Tuplet tuplet) {
        var factory = context.factory();
        var ratio = tuplet.getRatio();
        var value = ratio.noteValue().value();
        var timeModification = factory.createTimeModification();

        timeModification.setActualNotes(BigInteger.valueOf(tuplet.getGrade().number()));
        timeModification.setNormalNotes(BigInteger.valueOf(ratio.normalNotes()));
        timeModification.setNormalType(NoteTypeMapping.toMusicXml(value));

        var normalDots = timeModification.getNormalDot();

        for (var i = 0; i < ratio.noteValue().dots().count(); i++) {
            normalDots.add(factory.createEmpty());
        }

        return timeModification;
    }
}
