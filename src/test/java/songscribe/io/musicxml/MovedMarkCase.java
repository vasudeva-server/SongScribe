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

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Attachment;
import songscribe.dom.Beam;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.ElementFixtures;
import songscribe.dom.Ending;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
import songscribe.dom.OffsetMark;
import songscribe.dom.Song;
import songscribe.dom.Span;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.TempoMarking;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.dom.UserOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.ENDING;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.TUPLET;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.WEDGE;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.WORDS;

/**
 * One kind of mark that the user can move, in a song where it is the only mark.
 *
 * @param songWith  builds the song, with the mark moved by the offset
 * @param marksOn   the marks of the line that the mark is on
 * @param writtenOn how many times each element that states the position of the mark is in the file;
 *                  empty when MusicXML has no position for the mark
 */
record MovedMarkCase(
    String description,
    Class<? extends OffsetMark> kind,
    Function<UserOffset, Song> songWith,
    Function<Line, Collection<? extends OffsetMark>> marksOn,
    Map<String, Integer> writtenOn
) {

    private static final String DYNAMICS = "dynamics";
    private static final String FERMATA = "fermata";

    private static final int BRACKETS_OF_AN_ENDING = 4;

    /** Not the first note, because the first element of a song holds no tempo change or beat change. */
    private static final int MARKED_NOTE = 1;

    private static final ElementRange TWO_NOTES = new ElementRange(0, 1);
    private static final ElementRange THREE_NOTES = new ElementRange(0, 2);
    private static final ElementRange NOTE_TO_NOTE_AFTER_REPEAT = new ElementRange(1, 5);
    private static final ElementRange TWO_QUAVERS = new ElementRange(6, 7);

    static Stream<MovedMarkCase> cases() {
        return Stream.of(attachmentCases(), articulationCases(), spanCases()).flatMap(Function.identity());
    }

    /** The one mark of a song that {@link #songWith} built, or of one read back from such a song. */
    OffsetMark markIn(Song song) {
        var marks = marksOn.apply(song.getLine(0));
        assertThat(marks).hasSize(1);

        return marks.iterator().next();
    }

    @Override
    public String toString() {
        return description;
    }

    private static Stream<MovedMarkCase> attachmentCases() {
        return Stream.of(
            attachmentCase(
                "a dynamic", () -> new DynamicAttachment(DynamicAttachment.DynamicType.FORTE),
                Map.of(DYNAMICS, 1)),
            attachmentCase("a fermata", FermataAttachment::new, Map.of(FERMATA, 1)),
            attachmentCase(
                "a tempo change with a description",
                () -> new TempoChangeAttachment(new Tempo(
                    BeatUnit.MINIM, Tempo.DEFAULT.beatsPerMinute(), new TempoMarking.Metronome("Slow"))),
                Map.of(MusicXmlTags.METRONOME, 1, WORDS, 1)),
            attachmentCase(
                "a beat change",
                () -> new BeatChangeAttachment(new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET)),
                Map.of(MusicXmlTags.METRONOME, 1)),
            attachmentCase(
                "an annotation", () -> new AnnotationAttachment(Annotation.of("dolce")), Map.of(WORDS, 1)));
    }

    private static MovedMarkCase attachmentCase(
        String description, Supplier<Attachment> builder, Map<String, Integer> writtenOn
    ) {
        return new MovedMarkCase(
            description,
            builder.get().getClass(),
            offset -> {
                var attachment = builder.get();
                attachment.setUserOffset(offset);

                return songWithMarkedNote(note -> ElementFixtures.putAttachment(note, attachment));
            },
            line -> line.getElement(MARKED_NOTE).getAttachments(),
            writtenOn);
    }

    private static Stream<MovedMarkCase> articulationCases() {
        return Stream.of(ArticulationType.values()).map(type -> new MovedMarkCase(
            "the articulation " + type,
            Articulation.class,
            offset -> {
                var articulation = new Articulation(type);
                articulation.setUserOffset(offset);

                return songWithMarkedNote(note -> ElementFixtures.putArticulation(note, articulation));
            },
            line -> ((NoteElement) line.getElement(MARKED_NOTE)).getArticulations(),
            Map.of(elementOf(type), 1)));
    }

    private static String elementOf(ArticulationType type) {
        return switch (type) {
            case ACCENT -> MusicXmlTags.ACCENT;
            case STACCATO -> MusicXmlTags.STACCATO;
        };
    }

    private static Song songWithMarkedNote(Consumer<NoteElement> addMark) {
        var note = crotchet();
        addMark.accept(note);

        return songOfLines(List.of(crotchet(), note));
    }

    private static Stream<MovedMarkCase> spanCases() {
        return Stream.of(
            crescendo(),
            spanCase("a trill", Trill.class, line -> trillOver(line, TWO_NOTES), Map.of(MusicXmlTags.WAVY_LINE, 2)),
            spanCase(
                "a tuplet", Tuplet.class, line -> tripletOver(line, THREE_NOTES, NoteValue.QUARTER),
                Map.of(TUPLET, 2)),
            spanCase(
                "an ending", Ending.class, line -> endingOver(line, NOTE_TO_NOTE_AFTER_REPEAT),
                Map.of(ENDING, BRACKETS_OF_AN_ENDING)),
            spanCase("a beam", Beam.class, line -> beamOver(line, TWO_QUAVERS), Map.of()));
    }

    static MovedMarkCase crescendo() {
        return spanCase(
            "a hairpin", Hairpin.class, line -> hairpinOver(line, Hairpin.Kind.CRESCENDO, THREE_NOTES),
            Map.of(WEDGE, 2));
    }

    /**
     * @param place builds the span over the elements of {@link #spannedElements}, not yet added
     */
    private static MovedMarkCase spanCase(
        String description,
        Class<? extends Span<?>> kind,
        Function<Line, Span<?>> place,
        Map<String, Integer> writtenOn
    ) {
        return new MovedMarkCase(
            description,
            kind,
            offset -> {
                var song = songOfLines(spannedElements());

                addInEdit(song, () -> {
                    var span = place.apply(song.getLine(0));
                    span.setUserOffset(offset);

                    return span;
                });

                return song;
            },
            line -> line.spanRegistry().getSpans(),
            writtenOn);
    }

    /** The elements that {@link #TWO_NOTES} and the ranges beside it are on. */
    private static List<StaffElement> spannedElements() {
        return List.of(
            crotchet(), crotchet(), crotchet(), repeatRight(), crotchet(), crotchet(), quaver(), quaver());
    }
}
