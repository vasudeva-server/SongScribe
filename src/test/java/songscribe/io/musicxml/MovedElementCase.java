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
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementWrite;
import songscribe.dom.Key;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;

import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.KEY;

/**
 * One kind of staff element that the user can move, in a song where no other element is moved.
 *
 * @param elements   builds the elements of the song's line
 * @param movedIndex the index in the line of the element that is moved
 * @param writtenOn  the element of the file that states the position; {@code null} when MusicXML
 *                   has no position for this kind
 */
record MovedElementCase(
    String description,
    Supplier<List<StaffElement>> elements,
    int movedIndex,
    @Nullable String writtenOn
) {

    static Stream<MovedElementCase> cases() {
        return Stream.of(
            new MovedElementCase("a note", () -> List.of(crotchet()), 0, MusicXmlTags.NOTE),
            new MovedElementCase(
                "a grace note", () -> List.of(graceQuaver(), crotchet()), 0, MusicXmlTags.NOTE),
            new MovedElementCase("a rest", () -> List.of(crotchetRest()), 0, MusicXmlTags.NOTE),
            new MovedElementCase(
                "a breath mark", () -> List.of(crotchet(), breathMark(), crotchet()), 1,
                MusicXmlTags.BREATH_MARK),
            new MovedElementCase(
                "a key change",
                () -> List.of(crotchet(), singleBarline(), keyChange(Key.ONE_SHARP), crotchet()), 2, KEY),
            new MovedElementCase(
                "a barline", () -> List.of(crotchet(), singleBarline(), crotchet()), 1, null));
    }

    Class<? extends StaffElement> kind() {
        return elements.get().get(movedIndex).getClass();
    }

    Song songWith(double xOffsetSs) {
        var line = elements.get();
        ElementWrite.writeDetached(line.get(movedIndex), new ElementWrite.SetUserXOffset(new Ss(xOffsetSs)));

        return songOfLines(line);
    }

    /** The moved element of a song that {@link #songWith} built, or of one read back from such a song. */
    StaffElement elementIn(Song song) {
        return song.getLine(0).getElement(movedIndex);
    }

    @Override
    public String toString() {
        return description;
    }
}
