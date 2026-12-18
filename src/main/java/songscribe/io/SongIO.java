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
package songscribe.io;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import songscribe.Strings;
import songscribe.dom.Attribution;
import songscribe.dom.FileDate;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.LineDraft;
import songscribe.dom.MusicCredit;
import songscribe.dom.PendingMarks;
import songscribe.dom.Song;
import songscribe.dom.SongMetadata;
import songscribe.dom.SongNumber;
import songscribe.dom.SongSubtitle;
import songscribe.dom.SongTitle;

public final class SongIO {

    // version 1.0
    private static final String XML_SONG = "song";
    private static final String XML_COMPOSITION_LEGACY = "composition";
    private static final String XML_VERSION = "version";
    private static final String XML_KEYS = "keys";
    private static final String XML_KEYTYPE = "keytype";
    static final String XML_NUMBER = "number";
    static final String XML_TITLE = "songtitle";
    private static final String XML_LYRICS = "lyrics";
    private static final String XML_FOOTNOTES = "footnotes";

    // version 1.1
    private static final String XML_UNDERLYRICS = "underlyrics";
    private static final String XML_TRANSLATED_LYRICS = "translatedlyrics";
    private static final String XML_BANGLA_LYRICS = "banglalyrics";
    private static final String XML_PLACE = "place";
    private static final String XML_YEAR = "year";
    private static final String XML_MONTH = "month";
    private static final String XML_DAY = "day";

    // version 1.3
    private static final String XML_UNOFFICIAL_TRANSLATION =
        "unofficialTranslation";

    // version 2.9 — subtitle
    private static final String XML_SUBTITLE = "subtitle";

    private SongIO() {
    }

    public static class NewerVersionException extends SAXException {

        public NewerVersionException() {
            super("File version is newer than the application supports.");
        }
    }

    public static class DocumentReader extends DefaultHandler {

        private static final Logger LOG = LoggerFactory.getLogger(DocumentReader.class);

        private final LeafTagText leaf = new LeafTagText();

        /**
         * {@code null} until the {@code <song>} or {@code <composition>} element opens.
         */
        private @Nullable LegacyBodyReader body = null;

        private final Song song;

        private final ReaderChanges changes = new ReaderChanges();

        private String number = "";
        private String title = Strings.get(Strings.DOCUMENT_UNTITLED);
        private String place = "";
        private String year = "";
        @Nullable
        private Integer month = null;
        @Nullable
        private Integer day = null;
        private String lyrics = "";
        private String underLyrics = "";
        private String banglaLyrics = "";
        private String translatedLyrics = "";
        private String subtitle = "";
        private String footnotes = "";
        private boolean unofficialTranslation = false;
        // The song-level key an old file carried, held as its two tags until they can be
        // judged together. Only line 0 consumes it — see applyDocumentKeyToFirstLine.
        //
        // Each tag overwrites its own half, so a file carrying only one of them keeps the default
        // for the other: <keys>3</keys> with no <keytype> has always meant three flats. The halves
        // therefore default separately, both derived from the one default key so they cannot
        // drift apart from it.
        private int documentKeyAccidentalCount = Key.DEFAULT.accidentalCount();
        private LegacyKeyType documentKeyType = LegacyKeyType.forKey(Key.DEFAULT);

        /**
         * @param song empty, and in a load
         */
        public DocumentReader(Song song) {
            this.song = song;
        }

        private Key documentKey() throws SAXException {
            return documentKeyType.keyFor(LOG, documentKeyAccidentalCount);
        }

        /**
         * Line 0 has nothing to inherit from, so it alone needs the document-level key.
         */
        private void applyDocumentKeyToFirstLine(List<Line> lines) throws SAXException {
            var firstLine = lines.getFirst();

            if (firstLine.getKey() == null) {
                firstLine.setKey(documentKey());
            }
        }

        /**
         * Never fetches anything a {@code DOCTYPE} names.
         */
        @Override
        public InputSource resolveEntity(String publicId, String systemId) {
            return SafeXmlParser.emptyEntitySource();
        }

        @Override
        public void startElement(
            String uri,
            String localName,
            String qName,
            Attributes attributes
        ) throws SAXException {
            leaf.reset();

            if (body == null) {
                if (qName.equals(XML_SONG) || qName.equals(XML_COMPOSITION_LEGACY)) {
                    var versionText = attributes.getValue(XML_VERSION);

                    if (versionText == null) {
                        throw new SAXException("The <" + qName + "> element has no version attribute.");
                    }

                    body = LegacyBodyReader.forVersion(LegacyVersion.parse(versionText), song, changes);
                }
            } else if (!body.startElement(qName, attributes)) {
                leaf.open(qName);
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName)
                throws SAXException {
            // An element outside the song holds nothing to read. finishBuild refuses a document
            // that has no song.
            if (body == null) {
                return;
            }

            try {
                if (!body.endElement(qName)) {
                    leaf.close(qName, this::readSongTag);
                }
            } catch (RuntimeException e) {
                throw new SAXException(e.getMessage(), e);
            }
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            if (body != null && !body.characters(ch, start, length)) {
                leaf.append(ch, start, length);
            }
        }

        private void readSongTag(String tag, String str) throws SAXException {
            switch (tag) {
                case XML_KEYS -> documentKeyAccidentalCount =
                    DocumentValidation.parseIntOrThrow(LOG, XML_KEYS, str);
                case XML_KEYTYPE -> documentKeyType = LegacyKeyType.parse(LOG, str);
                case XML_NUMBER -> number = str;
                case XML_TITLE -> title =
                    str.isEmpty() ? Strings.get(Strings.DOCUMENT_UNTITLED) : str;
                case XML_SUBTITLE -> subtitle = str;
                case XML_PLACE -> place = str;
                case XML_YEAR -> year = str;
                case XML_MONTH -> month = DocumentValidation.parseIntOrThrow(LOG, XML_MONTH, str);
                case XML_DAY -> day = DocumentValidation.parseIntOrThrow(LOG, XML_DAY, str);
                case XML_LYRICS -> lyrics = str;
                case XML_UNDERLYRICS -> underLyrics = str;
                case XML_BANGLA_LYRICS -> banglaLyrics = str;
                case XML_TRANSLATED_LYRICS -> translatedLyrics = str;
                case XML_UNOFFICIAL_TRANSLATION -> {
                    DocumentValidation.requireTrue(LOG, XML_UNOFFICIAL_TRANSLATION, str);
                    unofficialTranslation = true;
                }
                case XML_FOOTNOTES -> footnotes = str;
            }
        }

        /**
         * Must be called once, after the parse. A lyric whose number names no script is dropped
         * rather than refusing the document.
         */
        PendingMarks finishBuild() throws SAXException {
            if (body == null) {
                throw new SAXException("The document has no <song> or <composition> element.");
            }

            var readLines = body.lines();

            // The key of the document belongs to the first line, so a file with no line needs one
            // here, and not only after the build.
            var drafts = readLines.isEmpty() ? List.of(new LineDraft(song)) : readLines;

            var ctx = new MigrationContext(song, changes, body.version());
            ctx.lines = drafts.stream().map(LineDraft::line).toList();
            ctx.lyrics = lyrics;

            MigrationPipeline.runPreAssembly(ctx);
            applyDocumentKeyToFirstLine(ctx.lines);

            song.setMetadata(new SongMetadata(
                SongNumber.ofFileText(number, song::report),
                new SongTitle(title),
                new SongSubtitle(subtitle),
                new Attribution(
                    place,
                    new MusicCredit(
                        Attribution.DEFAULT.music().credit().withFileDate(musicDate(), song::report),
                        Attribution.DEFAULT.music().arrangement()),
                    Attribution.DEFAULT.words(),
                    unofficialTranslation
                )
            ));

            var songTempo = body.songTempo();

            if (songTempo != null) {
                song.setTempo(songTempo);
            }

            song.setUnderLyrics(underLyrics);
            song.setBanglaLyrics(banglaLyrics);
            song.setTranslatedLyrics(translatedLyrics);
            song.setFootnotes(footnotes);
            song.setFonts(body.fonts());

            drafts.forEach(LineDraft::place);

            MigrationPipeline.runPostAssembly(ctx);

            changes.reportTo(song);

            return body.pendingMarks();
        }

        private FileDate musicDate() {
            return FileDate.from(new FileDate.Parts(year, month, day));
        }
    }
}
