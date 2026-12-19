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
import java.math.RoundingMode;
import java.util.List;

import org.audiveris.proxymusic.Direction;
import org.audiveris.proxymusic.DirectionType;
import org.audiveris.proxymusic.Empty;
import org.audiveris.proxymusic.LeftCenterRight;
import org.audiveris.proxymusic.Metronome;
import org.audiveris.proxymusic.ObjectFactory;
import org.audiveris.proxymusic.WedgeType;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;

import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.ElementLocation;
import songscribe.dom.Hairpin;
import songscribe.dom.QuarterNotesPerMinute;
import songscribe.dom.StaffElement;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.TempoMarking;
import songscribe.dom.UserOffset;

/**
 * Builds the {@code <direction>} nodes of the {@link org.audiveris.proxymusic.ScorePartwise}
 * graph: tempo marks, metric modulations, hairpin wedges and text annotations.
 *
 * <p><b>Every {@code <direction>} belongs immediately before the {@code <note>} it marks, and
 * the reader binds a direction to the next note.</b> MusicXML 4.0 has no other binding: a
 * direction emitted after its note binds to the following one.
 */
final class DirectionBuilder {

    /**
     * The model has one hairpin level, so the number never has to distinguish wedges.
     */
    private static final int WEDGE_NUMBER = 1;

    private static final int MAX_SOUND_TEMPO_DECIMAL_PLACES = 6;

    // The <metronome-relation> symbol between the two metric-modulation note groups; "equals" is
    // the only value the schema defines.
    private static final String RELATION_EQUALS = "equals";

    private DirectionBuilder() {}

    /**
     * The {@code <sound tempo>} is write-forward. A hidden tempo still emits beat-unit and
     * per-minute, so the visible tempo survives.
     *
     * @param offset {@link UserOffset#NONE} for the song's own tempo, which the user cannot move
     */
    static Direction buildTempoDirection(BuildContext context, Tempo tempo, UserOffset offset) {
        var beatUnit = BeatUnitMapping.toMusicXml(tempo.beat());
        var factory = context.factory();
        var direction = factory.createDirection();
        direction.getDirectionType().add(buildMetronomeDirectionType(factory, tempo, beatUnit, offset));

        var description = tempo.marking().description();

        if (!description.isEmpty()) {
            direction.getDirectionType().add(buildWordsDirectionType(factory, description, offset));
        }

        setSoundTempo(context, direction, tempo.quarterNotesPerMinute());

        return direction;
    }

    /**
     * Returns {@code null} when the element carries no tempo change and no beat change. A beat
     * change states the speed in force at {@code location}, which is the element's own place in
     * the song.
     */
    static @Nullable Direction buildElementMetronomeDirection(
            BuildContext context, StaffElement element, ElementLocation location) {
        return switch (element.findAttachment(AttachmentKind.METRONOME)) {
            case null -> null;
            case TempoChangeAttachment tempoChange ->
                buildTempoDirection(context, tempoChange.getTempo(), tempoChange.getUserOffset());
            case BeatChangeAttachment beatChange -> {
                var direction = buildMetricModulationDirection(context, beatChange);
                setSoundTempo(context, direction, context.tempoMap().quarterNotesPerMinuteAt(location));

                yield direction;
            }
        };
    }

    /**
     * {@code <sound tempo>} is write-forward only: the reader recovers the visible tempo from
     * {@code <metronome>} and ignores this playback value.
     */
    private static void setSoundTempo(
            BuildContext context, Direction direction, QuarterNotesPerMinute speed) {
        var sound = context.factory().createSound();
        var tempo = new BigDecimal(speed.numerator()).divide(
            new BigDecimal(speed.denominator()), MAX_SOUND_TEMPO_DECIMAL_PLACES, RoundingMode.HALF_UP);
        sound.setTempo(tempo.stripTrailingZeros());
        direction.setSound(sound);
    }

    private static DirectionType buildMetronomeDirectionType(
            ObjectFactory factory, Tempo tempo, BeatUnitMapping.BeatUnitEntry beatUnit, UserOffset offset) {
        var metronome = factory.createMetronome();
        MusicXmlUnits.writeOffset(offset, relative -> {
            metronome.setRelativeX(relative.x());
            metronome.setRelativeY(relative.y());
        });

        if (tempo.marking() instanceof TempoMarking.TextOnly) {
            metronome.setPrintObject(YesNo.NO);
        }

        metronome.setBeatUnit(beatUnit.token());
        addDots(factory, metronome.getBeatUnitDot(), beatUnit.dotCount());

        var perMinute = factory.createPerMinute();
        perMinute.setValue(Integer.toString(tempo.beatsPerMinute().value()));
        metronome.setPerMinute(perMinute);

        var directionType = factory.createDirectionType();
        directionType.setMetronome(metronome);

        return directionType;
    }

    private static DirectionType buildWordsDirectionType(
            ObjectFactory factory, String text, UserOffset offset) {
        var words = factory.createFormattedTextId();
        words.setValue(text);
        MusicXmlUnits.writeOffset(offset, relative -> {
            words.setRelativeX(relative.x());
            words.setRelativeY(relative.y());
        });

        var directionType = factory.createDirectionType();
        directionType.getWordsOrSymbol().add(words);

        return directionType;
    }

    /**
     * The reader distinguishes this from the tempo form by {@code <metronome-note>} vs
     * {@code <beat-unit>}.
     *
     * <p>The generated {@code Metronome} cannot express this form in a schema-valid order,
     * whatever the construction order; {@code MusicXmlSerializer} restores it when the graph
     * becomes text.
     */
    private static Direction buildMetricModulationDirection(
            BuildContext context, BeatChangeAttachment attachment) {
        var beatChange = attachment.getBeatChange();
        var factory = context.factory();
        var metronome = factory.createMetronome();
        MusicXmlUnits.writeOffset(
            attachment.getUserOffset(), relative -> {
            metronome.setRelativeX(relative.x());
            metronome.setRelativeY(relative.y());
        });

        addMetronomeNote(factory, metronome, beatChange.duration());
        metronome.setMetronomeRelation(RELATION_EQUALS);
        addMetronomeNote(factory, metronome, beatChange.beat());

        var directionType = factory.createDirectionType();
        directionType.setMetronome(metronome);

        var direction = factory.createDirection();
        direction.getDirectionType().add(directionType);

        return direction;
    }

    private static void addMetronomeNote(
            ObjectFactory factory, Metronome metronome, BeatUnit duration) {
        var beatUnit = BeatUnitMapping.toMusicXml(duration);
        var metronomeNote = factory.createMetronomeNote();
        metronomeNote.setMetronomeType(beatUnit.token());
        addDots(factory, metronomeNote.getMetronomeDot(), beatUnit.dotCount());
        metronome.getMetronomeNote().add(metronomeNote);
    }

    private static void addDots(ObjectFactory factory, List<Empty> dots, int dotCount) {
        for (var dot = 0; dot < dotCount; dot++) {
            dots.add(factory.createEmpty());
        }
    }

    /**
     * Belongs immediately before the hairpin's anchor note.
     */
    static Direction buildHairpinStartDirection(BuildContext context, Hairpin hairpin) {
        return buildWedgeDirection(context, WedgeTypeMapping.toMusicXml(hairpin.getKind()), hairpin.getUserOffset());
    }

    /**
     * Belongs immediately before the hairpin's end note: a stop wedge binds forward like a start
     * wedge.
     */
    static Direction buildHairpinStopDirection(BuildContext context, Hairpin hairpin) {
        return buildWedgeDirection(context, WedgeType.STOP, hairpin.getUserOffset());
    }

    private static Direction buildWedgeDirection(BuildContext context, WedgeType type, UserOffset offset) {
        var factory = context.factory();
        var wedge = factory.createWedge();
        wedge.setType(type);
        wedge.setNumber(WEDGE_NUMBER);
        MusicXmlUnits.writeOffset(offset, relative -> {
            wedge.setRelativeX(relative.x());
            wedge.setRelativeY(relative.y());
        });

        var directionType = factory.createDirectionType();
        directionType.setWedge(wedge);

        var direction = factory.createDirection();
        direction.getDirectionType().add(directionType);

        return direction;
    }

    /**
     * @return {@code null} when the element carries no annotation
     */
    static @Nullable Direction buildElementAnnotationDirection(
            BuildContext context, StaffElement element) {
        var annotationAttachment = element.findAttachment(AttachmentKind.ANNOTATION);

        if (annotationAttachment == null) {
            return null;
        }

        var annotation = annotationAttachment.getAnnotation();

        var factory = context.factory();
        var alignment = AnnotationXml.toXml(annotation.alignment());

        var words = factory.createFormattedTextId();
        words.setValue(annotation.text());
        words.setHalign(alignment);
        words.setJustify(LeftCenterRight.LEFT);
        MusicXmlUnits.writeOffset(
            annotationAttachment.getUserOffset(), relative -> {
            words.setRelativeX(relative.x());
            words.setRelativeY(relative.y());
        });

        var directionType = factory.createDirectionType();
        directionType.getWordsOrSymbol().add(words);

        var direction = factory.createDirection();
        direction.getDirectionType().add(directionType);
        direction.setPlacement(AnnotationXml.toXml(annotation.placement()));

        return direction;
    }
}
