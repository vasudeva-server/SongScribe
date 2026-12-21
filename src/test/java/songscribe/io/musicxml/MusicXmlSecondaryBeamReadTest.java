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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Beam;
import songscribe.dom.NoteElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.StaffElementFactory.dottedQuaver;
import static songscribe.dom.StaffElementFactory.semiquaver;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * A beam group written with secondary levels, with or without a hook, reads back as one beam over
 * the same notes: a secondary beam level neither opens, closes nor drops a beam span.
 */
class MusicXmlSecondaryBeamReadTest extends UnitTest {

    private static final int FIRST_LINE_INDEX = 0;

    @ParameterizedTest(name = "{0}")
    @MethodSource("groups")
    void testASecondaryBeamLevelDoesNotBoundTheBeamSpan(String description, Supplier<List<NoteElement>> notes)
        throws Exception {
        var song = beamedSong(notes.get());
        var written = song.getLine(FIRST_LINE_INDEX).spanRegistry().getSpans();

        var result = parseResult(writeToString(song));

        var read = result.song().getLine(FIRST_LINE_INDEX).spanRegistry().getSpans();
        assertThat(read).singleElement().isInstanceOf(Beam.class);
        assertThat(read.getFirst().range()).isEqualTo(written.getFirst().range());
        assertThat(result.report().changes()).isEmpty();
    }

    static Stream<Object[]> groups() {
        Supplier<List<NoteElement>> sharedLevels = () -> List.of(semiquaver(), semiquaver(), semiquaver());
        Supplier<List<NoteElement>> hookedLevel = () -> List.of(dottedQuaver(), semiquaver());

        return Stream.of(
            new Object[]{"semiquavers share the secondary level", sharedLevels},
            new Object[]{"a lone semiquaver is a hook", hookedLevel}
        );
    }
}
