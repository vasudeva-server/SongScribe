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

package songscribe.io.musicxml;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.EditRelay;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementWrite;
import songscribe.dom.LineRest;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteOffsetLimits;
import songscribe.dom.ReportedChange;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.SyllableEnd;
import songscribe.layout.LayoutResult;
import songscribe.layout.LineLayouts;
import songscribe.layout.OpeningNoteOffsetLimits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.atLineRest;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.gliding;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * The load, through {@link OpeningNoteOffsetLimits}, of a document in which a note that a beam, a tie,
 * a melisma or a glissando holds back carries a horizontal offset: an offset that would carry it too close to
 * its neighbor in the beam or the melisma, or leave its tie, the melisma line or the glissando no room, is replaced
 * by the offset that puts the note where layout draws it, and reported on the note; any other offset is kept and
 * not reported.
 */
class NoteOffsetReadTest extends UnitTest {

    /** Columns that layout places at one X agree to well under a pixel. */
    private static final double TOLERANCE_SS = 1.0e-6;

    /** Small enough that the note keeps the minimum gap from its neighbor. */
    private static final double SMALL_NUDGE_SS = 0.25;

    private static final double ROOMY_REST_SS = 4.0;

    private static final int GLISSANDO_TARGET_POSITION = 2;

    private enum Move {
        LEFT(-1),
        RIGHT(1);

        private final int sign;

        Move(int sign) {
            this.sign = sign;
        }
    }

    /**
     * A note of a song, the way it is moved, and what the load reports when it is moved too far.
     *
     * @param unmovedSong gives a new song, with no note moved
     */
    private record MovedNote(
        String description,
        Supplier<Song> unmovedSong,
        ElementLocation location,
        Move move,
        NoteOffsetLimits.Cause cause
    ) {

        ChangeReason.General reason() {
            return switch (cause) {
                case BEAM -> ChangeReason.General.BEAMED_NOTE_TOO_CLOSE;
                case TIE -> ChangeReason.General.TIED_NOTE_NO_ROOM;
                case MELISMA -> ChangeReason.General.MELISMA_NO_ROOM;
                case GLISSANDO -> ChangeReason.General.GLISSANDO_NO_ROOM;
            };
        }

        Song songWithNoteMoved(double distanceSs) {
            var song = unmovedSong.get();
            var line = song.getLine(location.lineIndex());
            var offset = new ElementWrite.SetUserXOffset(new Ss(move.sign * distanceSs));
            song.withModification(() -> line.write(in(song), offset));

            return song;
        }

        NoteElement in(Song song) {
            return song.getLine(location.lineIndex()).noteAt(location.elementIndex());
        }

        double drawnXSs(Song song) {
            return layOut(song).getElementXSs(in(song));
        }

        LayoutResult layOut(Song song) {
            return LineLayouts.layOutInSong(song, location.lineIndex());
        }

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<MovedNote> movedNotes() {
        return Stream.of(
            new MovedNote("first note of a beam", NoteOffsetReadTest::beamedEighths,
                new ElementLocation(0, 0), Move.RIGHT, NoteOffsetLimits.Cause.BEAM),
            new MovedNote("anchor of a tie", NoteOffsetReadTest::tiedPair,
                new ElementLocation(0, 0), Move.RIGHT, NoteOffsetLimits.Cause.TIE),
            new MovedNote("end of a tie", NoteOffsetReadTest::tiedPair,
                new ElementLocation(0, 1), Move.LEFT, NoteOffsetLimits.Cause.TIE),
            new MovedNote("anchor of a tie before a line break", NoteOffsetReadTest::tiedPairAcrossALineBreak,
                new ElementLocation(0, 0), Move.RIGHT, NoteOffsetLimits.Cause.TIE),
            new MovedNote("end of a tie after a line break", NoteOffsetReadTest::tiedPairAcrossALineBreak,
                new ElementLocation(1, 0), Move.LEFT, NoteOffsetLimits.Cause.TIE),
            new MovedNote("end of a beam and anchor of a tie, toward the beam",
                NoteOffsetReadTest::beamedEighthsTiedToTheNextNote,
                new ElementLocation(0, 1), Move.LEFT, NoteOffsetLimits.Cause.BEAM),
            new MovedNote("end of a beam and anchor of a tie, toward the tie",
                NoteOffsetReadTest::beamedEighthsTiedToTheNextNote,
                new ElementLocation(0, 1), Move.RIGHT, NoteOffsetLimits.Cause.TIE),
            new MovedNote("note of the syllable that starts a melisma", NoteOffsetReadTest::melismaBeforeASyllable,
                new ElementLocation(0, 0), Move.RIGHT, NoteOffsetLimits.Cause.MELISMA),
            new MovedNote("note of the syllable after a melisma", NoteOffsetReadTest::melismaBeforeASyllable,
                new ElementLocation(0, 2), Move.LEFT, NoteOffsetLimits.Cause.MELISMA),
            new MovedNote("note inside a melisma", NoteOffsetReadTest::melismaBeforeASyllable,
                new ElementLocation(0, 1), Move.LEFT, NoteOffsetLimits.Cause.MELISMA),
            new MovedNote("note of a melisma before a line break", NoteOffsetReadTest::melismaAcrossALineBreak,
                new ElementLocation(0, 0), Move.RIGHT, NoteOffsetLimits.Cause.MELISMA),
            new MovedNote("note of the syllable after a melisma that enters its line",
                NoteOffsetReadTest::melismaAcrossALineBreak,
                new ElementLocation(1, 1), Move.LEFT, NoteOffsetLimits.Cause.MELISMA),
            new MovedNote("first note of a glissando", NoteOffsetReadTest::glissandoPair,
                new ElementLocation(0, 0), Move.RIGHT, NoteOffsetLimits.Cause.GLISSANDO),
            new MovedNote("second note of a glissando", NoteOffsetReadTest::glissandoPair,
                new ElementLocation(0, 1), Move.LEFT, NoteOffsetLimits.Cause.GLISSANDO),
            new MovedNote("first note of a beam and a glissando", NoteOffsetReadTest::beamedGlissandoPair,
                new ElementLocation(0, 0), Move.RIGHT, NoteOffsetLimits.Cause.GLISSANDO),
            new MovedNote("second note of a beam and a glissando", NoteOffsetReadTest::beamedGlissandoPair,
                new ElementLocation(0, 1), Move.LEFT, NoteOffsetLimits.Cause.GLISSANDO));
    }

    @Test
    void testTheMovedNotesCoverEveryCause() {
        assertThat(movedNotes().map(MovedNote::cause)).contains(NoteOffsetLimits.Cause.values());
    }

    @ParameterizedTest
    @MethodSource("movedNotes")
    void testAnOffsetThatIsTooLargeBecomesTheOffsetAtWhichTheNoteIsDrawnAndIsReported(MovedNote movedNote)
        throws Exception {
        var unmoved = movedNote.songWithNoteMoved(0);
        var spacedXSs = movedNote.drawnXSs(unmoved);
        var lineWidthSs = unmoved.getLineWidthSs().value();
        var nudged = movedNote.songWithNoteMoved(lineWidthSs);
        var drawnXSs = movedNote.drawnXSs(nudged);

        var loaded = parseResult(writeToString(nudged));
        var loadedSong = EditRelay.open(loaded);

        assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.NOTE_POSITIONS_CHANGED, movedNote.reason(), movedNote.location()));
        assertThat(movedNote.layOut(nudged).tieLayouts())
            .as("every tie of the file's line is drawn")
            .hasSameSizeAs(nudged.getLine(movedNote.location().lineIndex()).ownedTies());
        assertThat(movedNote.move().sign * (drawnXSs - spacedXSs))
            .as("the note moves the way of its offset, and never the other way")
            .isGreaterThanOrEqualTo(-TOLERANCE_SS)
            .isLessThan(lineWidthSs);
        assertThat(spacedXSs + movedNote.in(loadedSong).getUserXOffset().value())
            .as("the stored offset puts the note where the file's offset was drawn")
            .isCloseTo(drawnXSs, within(TOLERANCE_SS));
        assertThat(movedNote.drawnXSs(loadedSong))
            .as("the loaded note is drawn there")
            .isCloseTo(drawnXSs, within(TOLERANCE_SS));
        assertThat(parseResult(writeToString(loadedSong)).report().changes())
            .as("saving and opening again changes nothing more")
            .isEmpty();
    }

    @ParameterizedTest
    @MethodSource("movedNotes")
    void testASmallOffsetIsKeptAndNotReported(MovedNote movedNote) throws Exception {
        var nudged = movedNote.songWithNoteMoved(SMALL_NUDGE_SS);
        var storedSs = movedNote.in(nudged).getUserXOffset().value();

        var loaded = parseResult(writeToString(nudged));

        assertThat(loaded.report().changes()).isEmpty();
        assertThat(movedNote.in(EditRelay.open(loaded)).getUserXOffset().value()).isEqualTo(storedSs);
    }

    /** One line of three eighth notes on the middle line, under one beam. */
    private static Song beamedEighths() {
        return beamedSong(List.of(quaver(0, Stem.AUTO), quaver(0, Stem.AUTO), quaver(0, Stem.AUTO)));
    }

    /** Three eighth notes on the middle line: the first two under one beam, the last two tied. */
    private static Song beamedEighthsTiedToTheNextNote() {
        var tieAnchor = quaver(0, Stem.AUTO);
        var song = buildSong(line -> {
            line.append(quaver(0, Stem.AUTO));
            line.append(tieAnchor);
            line.append(quaver(0, Stem.AUTO));
        });
        var line = song.getLine(0);
        addInEdit(song, () -> beamOver(line, new ElementRange(0, 1)));

        return tied(tieAnchor, song);
    }

    /** Two crotchets of different pitches that a glissando joins. */
    private static Song glissandoPair() {
        return joinedByGlissando(note(0), note(GLISSANDO_TARGET_POSITION));
    }

    /** Two eighth notes of the pitches of {@link #glissandoPair} that a glissando and a beam join. */
    private static Song beamedGlissandoPair() {
        var song = joinedByGlissando(
            quaver(0, Stem.AUTO), quaver(GLISSANDO_TARGET_POSITION, Stem.AUTO));
        addInEdit(song, () -> beamOver(song.getLine(0), new ElementRange(0, 1)));

        return song;
    }

    /** One line, spaced widely enough that a small offset leaves room for the waves of the glissando. */
    private static Song joinedByGlissando(NoteElement first, NoteElement second) {
        return atLineRest(new LineRest(ROOMY_REST_SS), () -> buildSong(line -> {
            line.append(gliding(first));
            line.append(second);
        }));
    }

    private static Song tiedPair() {
        var anchor = crotchet();

        return tied(anchor, buildSong(line -> {
            line.append(anchor);
            line.append(crotchet());
        }));
    }

    private static Song tiedPairAcrossALineBreak() {
        var anchor = crotchet();

        return tied(anchor, buildSong(line -> line.append(anchor), line -> line.append(crotchet())));
    }

    /** One line: a melisma of two notes, then a syllable. */
    private static Song melismaBeforeASyllable() {
        return songOfLines(List.of(
            syllable("la", SyllableEnd.MELISMA),
            carrier(Lyric.Carrier.Kind.MELISMA_END),
            syllable("na", SyllableEnd.WORD_END)));
    }

    /** A melisma that runs onto the first note of the second line, then a syllable. */
    private static Song melismaAcrossALineBreak() {
        return songOfLines(
            List.of(syllable("la", SyllableEnd.MELISMA)),
            List.of(carrier(Lyric.Carrier.Kind.MELISMA_END), syllable("na", SyllableEnd.WORD_END)));
    }

    private static Song tied(NoteElement anchor, Song song) {
        song.withModification(() -> song.getLine(0).addTie(anchor));

        return song;
    }
}
