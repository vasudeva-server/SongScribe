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

import org.audiveris.proxymusic.Articulations;
import org.audiveris.proxymusic.Note;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.ElementWrite;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.build;

/**
 * A breath mark is written on the note before it, among that note's articulations.
 */
class MusicXmlBreathMarkTest extends UnitTest {

    private static final int ARTICULATIONS_ON_ONE_NOTE = 1;
    private static final int STACCATO_AND_BREATH_MARK = 2;

    @Test
    void testABreathMarkAfterAnArticulatedNoteJoinsThatNotesArticulations() {
        var note = crotchet();
        ElementWrite.writeDetached(note, new ElementWrite.PutArticulation(new Articulation(ArticulationType.STACCATO)));
        var song = songOfLines(List.of(note, breathMark()));

        var articulations = build(song).getPart().stream()
            .flatMap(part -> part.getMeasure().stream())
            .flatMap(measure -> measure.getNoteOrBackupOrForward().stream())
            .filter(Note.class::isInstance)
            .map(Note.class::cast)
            .flatMap(pmNote -> pmNote.getNotations().stream())
            .flatMap(notations -> notations.getTiedOrSlurOrTuplet().stream())
            .filter(Articulations.class::isInstance)
            .map(Articulations.class::cast)
            .toList();

        assertThat(articulations).hasSize(ARTICULATIONS_ON_ONE_NOTE);
        assertThat(articulations.get(0).getAccentOrStrongAccentOrStaccato()).hasSize(STACCATO_AND_BREATH_MARK);
    }
}
