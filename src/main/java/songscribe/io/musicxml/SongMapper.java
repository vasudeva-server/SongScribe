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
import org.xml.sax.SAXException;

import songscribe.dom.RefusedSongException;
import songscribe.dom.SongLoad;
import songscribe.dom.Ss;
import songscribe.io.DamagedDocumentException;
import songscribe.util.Utils;

/**
 * Turns an unmarshalled {@link ScorePartwise} graph into a loaded song.
 *
 * <p>Takes no {@code File}: it never learns where the bytes came from. A caller that needs a
 * document name in a message passes a {@code String}.
 */
final class SongMapper {

    private SongMapper() {
    }

    static SongLoad.LoadedSong map(
        MusicXmlSerializer.ParsedDocument document, Ss lineWidth
    ) throws SAXException, RefusedSongException {
        checkFormat(document);

        var score = document.score();

        // Before any mapping, so no Song is built from a document this program did not write.
        // Both gates read what unmarshalling already produced: a file too damaged to unmarshal
        // has failed before either runs, and a SongScribe file whose content is corrupt still
        // passes here and reports the corruption a mapper finds.
        HeaderMapper.checkProvenance(score);

        var header = HeaderMapper.read(score, lineWidth);

        return SongLoad.run(header.storedLayout(), song -> {
            header.applyTo(song);

            return MeasureMapper.map(score, song, SupportedFeature.declaredIn(ProxyMusicAccess.supports(score)));
        });
    }

    private static void checkFormat(
        MusicXmlSerializer.ParsedDocument document
    ) throws DamagedDocumentException {
        var rootElement = document.rootElement();

        if (!MusicXmlTags.SCORE_PARTWISE.equals(rootElement)) {
            throw new DamagedDocumentException("root <" + rootElement + '>');
        }

        var version = document.version();

        if (version == null) {
            throw new DamagedDocumentException("missing version attribute");
        }

        int comparison;

        try {
            comparison = Utils.compareVersions(version, MusicXmlTags.VERSION_VALUE);
        } catch (NumberFormatException e) {
            throw new DamagedDocumentException("unparseable version '" + version + '\'');
        }

        if (comparison < 0) {
            throw new DamagedDocumentException(
                "unsupported MusicXML version '" + version +
                "'; requires " + MusicXmlTags.VERSION_VALUE + " or later"
            );
        }
    }

}
