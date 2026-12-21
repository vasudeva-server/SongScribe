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

import java.util.Arrays;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BeatUnit;
import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;
import songscribe.io.musicxml.BeatUnitMapping.BeatUnitEntry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * {@link BeatUnitMapping#fromMusicXml} reads every pair of word and dot count that
 * {@link BeatUnitMapping#toMusicXml} writes as its beat unit, and refuses every other pair of a
 * MusicXML note-type word and a dot count.
 */
class BeatUnitMappingTest extends UnitTest {

    private static final TagName BEAT_UNIT_ELEMENT = new TagName(MusicXmlTags.BEAT_UNIT);

    /** MusicXML allows any dot count; every count past the most that a beat unit writes is refused alike. */
    static Stream<BeatUnitEntry> unwrittenPairs() {
        var written = Arrays.stream(BeatUnit.values()).map(BeatUnitMapping::toMusicXml).toList();
        var mostWrittenDots = written.stream().mapToInt(BeatUnitEntry::dotCount).max().orElseThrow();

        return NoteTypeMappingTest.MUSICXML_NOTE_TYPES.stream()
            .flatMap(word -> IntStream.rangeClosed(0, mostWrittenDots + 1)
                .mapToObj(dotCount -> new BeatUnitEntry(word, dotCount)))
            .filter(pair -> !written.contains(pair));
    }

    @ParameterizedTest
    @EnumSource(BeatUnit.class)
    void testEveryWrittenPairReadsAsItsBeatUnit(BeatUnit unit) throws DamagedDocumentException {
        var written = BeatUnitMapping.toMusicXml(unit);

        assertThat(BeatUnitMapping.fromMusicXml(written.token(), written.dotCount(), BEAT_UNIT_ELEMENT))
            .isSameAs(unit);
    }

    @ParameterizedTest
    @MethodSource("unwrittenPairs")
    void testEveryOtherPairIsRefused(BeatUnitEntry pair) {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> BeatUnitMapping.fromMusicXml(pair.token(), pair.dotCount(), BEAT_UNIT_ELEMENT));
    }
}
