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

import org.audiveris.proxymusic.ScorePartwise;

import songscribe.dom.NoteOffsetLimits;
import songscribe.dom.PaperSize;
import songscribe.dom.RefusedSongException;
import songscribe.dom.SongLoad;
import songscribe.io.DamagedDocumentException;

/**
 * Turns an unmarshalled {@link ScorePartwise} graph into a loaded song.
 */
final class SongMapper {

    private SongMapper() {
    }

    /**
     * @param unstatedPaper the paper of a file without {@code <page-margins>}
     */
    static SongLoad.LoadedSong map(ScorePartwise score, PaperSize unstatedPaper, NoteOffsetLimits offsetLimits)
        throws DamagedDocumentException, RefusedSongException {
        var features = SupportedFeature.declaredIn(ProxyMusicAccess.supports(score));
        var header = HeaderMapper.read(score, unstatedPaper, features);

        return SongLoad.run(header.pageSetup(), header.storedLayout(), offsetLimits, song -> {
            header.applyTo(song);

            return MeasureMapper.map(score, song, features);
        });
    }

}
