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
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.NoteValue;
import songscribe.io.DamagedDocumentException;
import songscribe.io.TagName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * {@link NoteTypeMapping#fromMusicXml} reads every word that {@link NoteTypeMapping#toMusicXml}
 * writes as its note value, and refuses every other MusicXML note-type word.
 */
class NoteTypeMappingTest extends UnitTest {

    /** Every word of the MusicXML {@code note-type-value} type, from the MusicXML 4.0 schema. */
    static final List<String> MUSICXML_NOTE_TYPES = List.of(
        "1024th", "512th", "256th", "128th", "64th", "32nd", "16th",
        "eighth", "quarter", "half", "whole", "breve", "long", "maximum");

    private static final TagName TYPE_ELEMENT = new TagName(MusicXmlTags.TYPE);

    private static List<String> writtenNoteTypes() {
        return Arrays.stream(NoteValue.values()).map(NoteTypeMapping::toMusicXml).toList();
    }

    static Stream<String> unwrittenNoteTypes() {
        var written = writtenNoteTypes();

        return MUSICXML_NOTE_TYPES.stream().filter(word -> !written.contains(word));
    }

    @Test
    void testTheNoteTypeWordsHoldEveryWrittenWord() {
        assertThat(MUSICXML_NOTE_TYPES).containsAll(writtenNoteTypes());
    }

    @ParameterizedTest
    @EnumSource(NoteValue.class)
    void testEveryWrittenWordReadsAsItsNoteValue(NoteValue value) throws DamagedDocumentException {
        assertThat(NoteTypeMapping.fromMusicXml(NoteTypeMapping.toMusicXml(value), TYPE_ELEMENT)).isSameAs(value);
    }

    @ParameterizedTest
    @MethodSource("unwrittenNoteTypes")
    void testEveryOtherWordIsRefused(String word) {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> NoteTypeMapping.fromMusicXml(word, TYPE_ELEMENT));
    }
}
