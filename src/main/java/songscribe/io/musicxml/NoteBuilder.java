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

import jakarta.xml.bind.JAXBElement;
import org.audiveris.proxymusic.AboveBelow;
import org.audiveris.proxymusic.Accidental;
import org.audiveris.proxymusic.Articulations;
import org.audiveris.proxymusic.Dynamics;
import org.audiveris.proxymusic.Empty;
import org.audiveris.proxymusic.Fermata;
import org.audiveris.proxymusic.Notations;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.Ornaments;
import org.audiveris.proxymusic.Pitch;
import org.audiveris.proxymusic.Slide;
import org.audiveris.proxymusic.Stem;
import org.audiveris.proxymusic.StemValue;
import org.audiveris.proxymusic.Tied;
import org.audiveris.proxymusic.TimeModification;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;

import songscribe.dom.AttachmentKind;
import songscribe.dom.DiatonicPitch;
import songscribe.dom.Dottable;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.dom.Stem.Auto;
import songscribe.dom.Stem.Forced;
import songscribe.dom.Tuplet;
import songscribe.error.RuntimeError;

// The document model's stem arms, imported by their nested names: the simple name Stem is the
// ProxyMusic <stem> node here.

/**
 * Builds one ProxyMusic {@link Note} from one {@link StaffElement}, and records the pair into
 * {@link BuildIndex}.
 *
 * <p>The children of {@code <notations>} are an unordered heterogeneous list, so this class keeps
 * them in rank order.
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

    // A staff position is half a staff space.
    private static final int TENTHS_PER_STAFF_POSITION = MusicXmlUnits.TENTHS_PER_STAFF_SPACE / 2;

    // The usual length of a stem, 3.5 staff spaces, from the notehead up to the tip.
    private static final int GRACE_STEM_EXTENSION_TENTHS = 35;

    private static final int MIDDLE_LINE_TO_TOP_LINE_TENTHS = 2 * MusicXmlUnits.TENTHS_PER_STAFF_SPACE;

    private NoteBuilder() {}

    /**
     * @param elementIndex the index of a note, a grace note or a rest
     */
    static Note buildNote(BuildContext context, Line line, int elementIndex) {
        var element = line.getElement(elementIndex);
        var type = element.getType();
        var value = type.requireNoteValue();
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

        // Every element with a note value is a note or a rest, and both take dots.
        var writtenDots = ((Dottable) element).dots();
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

        var dotCount = isGrace ? 0 : writtenDots.count();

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

        context.index().record(element, pmNote);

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
            default -> throw RuntimeError.exit(
                "No <notations> rank for " + member.getClass().getSimpleName());
        };
    }

    /**
     * A note can reach this twice, and both must land in the same element.
     */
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
                    members.add(switch (articulation.getType()) {
                        case ACCENT -> factory.createArticulationsAccent(placement);
                        case STACCATO -> factory.createArticulationsStaccato(placement);
                    });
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
            pmDynamics.getPOrPpOrPpp().add(dynamicMark(context, dynamic.getType()));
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
    }

    /**
     * {@code elementIndex} must be a breath mark, and the element before it must be a note or a
     * rest that is already built.
     */
    static void foldBreathMark(BuildContext context, Line line, int elementIndex) {
        if (elementIndex == 0) {
            throw RuntimeError.exit("Breath mark at line " + line.index() + " is the first element");
        }

        var precedingNote = context.index().noteOf(line.getElement(elementIndex - 1));
        var factory = context.factory();
        var pmBreathMark = factory.createBreathMark();
        pmBreathMark.setRelativeX(
            MusicXmlUnits.horizontalShiftTenths(line.getElement(elementIndex).getUserXOffset()));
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
            pmStem.setValue(StemValue.UP);
            // MusicXML states the tip of the stem from the top line, positive upward. A staff
            // position counts from the middle line, positive downward.
            pmStem.setDefaultY(BigDecimal.valueOf(
                element.getStaffPosition().value() * -TENTHS_PER_STAFF_POSITION
                    + GRACE_STEM_EXTENSION_TENTHS
                    - MIDDLE_LINE_TO_TOP_LINE_TENTHS));

            return pmStem;
        }

        return switch (element.stem()) {
            case Auto _ -> null;
            case Forced forced -> {
                var pmStem = context.factory().createStem();
                pmStem.setValue(forced.direction().isUp() ? StemValue.UP : StemValue.DOWN);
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

    /**
     * Must be wrapped by its factory method: a bare {@link Empty} in the list does not marshal.
     */
    private static JAXBElement<Empty> dynamicMark(
        BuildContext context, DynamicAttachment.DynamicType dynamicType) {
        var factory = context.factory();
        var empty = factory.createEmpty();

        return switch (dynamicType) {
            case PIANISSIMO -> factory.createDynamicsPp(empty);
            case PIANO -> factory.createDynamicsP(empty);
            case MEZZO_PIANO -> factory.createDynamicsMp(empty);
            case MEZZO_FORTE -> factory.createDynamicsMf(empty);
            case FORTE -> factory.createDynamicsF(empty);
            case FORTISSIMO -> factory.createDynamicsFf(empty);
        };
    }
}
