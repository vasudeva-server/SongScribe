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

import org.audiveris.proxymusic.ScorePartwise;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import songscribe.dom.PendingMarks;
import songscribe.dom.SongLoad;
import songscribe.dom.StrandedKeyChangeException;
import songscribe.font.DocumentFonts;
import songscribe.io.DocumentValidation;
import songscribe.io.LoadWarning;
import songscribe.io.ReaderBuild;
import songscribe.util.Utils;

/**
 * Turns an unmarshalled {@link ScorePartwise} graph into a loaded song.
 *
 * <p>Takes no {@code File}: it never learns where the bytes came from. A caller that needs a
 * document name in a message passes a {@code String}.
 */
final class SongMapper {

    private static final Logger LOG = LoggerFactory.getLogger(SongMapper.class);

    private record Build(PendingMarks marks, DocumentFonts fonts, List<LoadWarning> warnings)
        implements ReaderBuild {
    }

    private SongMapper() {
    }

    static SongLoad.LoadedSong<? extends ReaderBuild> map(
        MusicXmlSerializer.ParsedDocument document
    ) throws SAXException, StrandedKeyChangeException {
        checkFormat(document);

        var score = document.score();

        // Before any mapping, so no Song is built from a document this program did not write.
        // Both gates read what unmarshalling already produced: a file too damaged to unmarshal
        // has failed before either runs, and a SongScribe file whose content is corrupt still
        // passes here and reports the corruption a mapper finds.
        HeaderMapper.checkProvenance(score);

        return SongLoad.run(song -> {
            var fonts = HeaderMapper.map(score, song);
            var marks = MeasureMapper.map(score, song, SupportedFeature.declaredIn(score));

            DocumentValidation.requireSpeedsInRange(LOG, song);

            return new Build(marks, fonts, List.of());
        });
    }

    private static void checkFormat(
        MusicXmlSerializer.ParsedDocument document
    ) throws MusicXmlReader.InvalidFormatException {
        var rootElement = document.rootElement();

        if (!MusicXmlTags.SCORE_PARTWISE.equals(rootElement)) {
            throw new MusicXmlReader.InvalidFormatException("root <" + rootElement + '>');
        }

        var version = document.version();

        if (version == null) {
            throw new MusicXmlReader.InvalidFormatException("missing version attribute");
        }

        int comparison;

        try {
            comparison = Utils.compareVersions(version, MusicXmlTags.VERSION_VALUE);
        } catch (NumberFormatException e) {
            throw new MusicXmlReader.InvalidFormatException("unparseable version '" + version + '\'');
        }

        if (comparison < 0) {
            throw new MusicXmlReader.InvalidFormatException(
                "unsupported MusicXML version '" + version +
                "'; requires " + MusicXmlTags.VERSION_VALUE + " or later"
            );
        }
    }

}
