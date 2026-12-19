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

import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.FilterReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.xml.sax.InputSource;

import songscribe.UnitTest;
import songscribe.io.DamagedDocumentException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static songscribe.io.XmlFixtures.attr;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.DURATION;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.OCTAVE;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * The refusals of {@link MusicXmlParser#parse}, each of them a document that is a valid song with
 * one thing changed, and the promise that the caller's stream is never closed. The garbled-word
 * refusals are in {@link MusicXmlUnwrittenMarkReadTest}.
 */
class MusicXmlParserTest extends UnitTest {

    private static final String NOT_A_NUMBER = "xyz";
    private static final String ROOT_OF_ANOTHER_KIND = "score-timewise";
    private static final String OLDER_VERSION = "3.1";
    private static final String UNPARSEABLE_VERSION = "four";

    private static final String DOCUMENT = scoreWithMeasureBody(middleCEighth());

    /**
     * @param damaged the valid document with one change
     */
    private record RefusedDocumentCase(String description, String damaged) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static String withVersion(String version) {
        return DOCUMENT.replace(
            attr(MusicXmlTags.ATTR_VERSION, MusicXmlTags.VERSION_VALUE),
            attr(MusicXmlTags.ATTR_VERSION, version)
        );
    }

    static Stream<RefusedDocumentCase> refusedDocumentCases() {
        return Stream.of(
            new RefusedDocumentCase("a document that is cut off", DOCUMENT.substring(0, DOCUMENT.length() / 2)),
            new RefusedDocumentCase("a document with no element", ""),
            new RefusedDocumentCase("a document with a comment and no element", "<!-- nothing else -->"),
            new RefusedDocumentCase("a root that is not score-partwise",
                DOCUMENT.replace(MusicXmlTags.SCORE_PARTWISE, ROOT_OF_ANOTHER_KIND)),
            new RefusedDocumentCase("a root with no version",
                DOCUMENT.replace(attr(MusicXmlTags.ATTR_VERSION, MusicXmlTags.VERSION_VALUE), "")),
            new RefusedDocumentCase("a version that is no number", withVersion(UNPARSEABLE_VERSION)),
            new RefusedDocumentCase("a version older than this program reads", withVersion(OLDER_VERSION)),
            new RefusedDocumentCase("a number that does not parse",
                scoreWithMeasureBody(middleCEighth().replaceAll(
                    "<" + OCTAVE + ">[^<]*</" + OCTAVE + '>', element(OCTAVE, NOT_A_NUMBER)))),
            new RefusedDocumentCase("a decimal that does not parse",
                scoreWithMeasureBody(middleCEighth().replaceAll(
                    "<" + DURATION + ">[^<]*</" + DURATION + '>', element(DURATION, NOT_A_NUMBER)))),
            new RefusedDocumentCase("a decimal attribute that does not parse",
                scoreWithMeasureBody(middleCEighth().replaceFirst("<note", "<note " +
                    attr(MusicXmlTags.ATTR_RELATIVE_X, NOT_A_NUMBER))))
        );
    }

    @Test
    void testTheValidDocumentThatTheRefusalsAreMadeFromIsAccepted() {
        assertThatCode(() -> MusicXmlParser.parse(new InputSource(new StringReader(DOCUMENT))))
            .doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedDocumentCases")
    void testADamagedDocumentIsRefused(RefusedDocumentCase testCase) {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> MusicXmlParser.parse(new InputSource(new StringReader(testCase.damaged()))));
    }

    @Test
    void testASourceWithNoStreamIsRejected() {
        assertThatExceptionOfType(IllegalArgumentException.class)
            .isThrownBy(() -> MusicXmlParser.parse(new InputSource()));
    }

    /** Whether it was closed, whatever the parse made of the document. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("streamDocuments")
    void testTheCallersStreamIsNeverClosed(RefusedDocumentCase testCase) {
        var reader = new CloseRecordingReader(testCase.damaged());

        try {
            MusicXmlParser.parse(new InputSource(reader));
        } catch (DamagedDocumentException ignored) {
            // The refusal is not what this test is about.
        }

        assertThat(reader.closed).isFalse();
    }

    @Test
    void testTheCallersByteStreamIsNeverClosed() throws DamagedDocumentException {
        var closed = new AtomicBoolean(false);
        var stream = new FilterInputStream(new ByteArrayInputStream(DOCUMENT.getBytes(StandardCharsets.UTF_8))) {
            @Override
            public void close() throws IOException {
                closed.set(true);
                super.close();
            }
        };

        MusicXmlParser.parse(new InputSource(stream));

        assertThat(closed).isFalse();
    }

    static Stream<RefusedDocumentCase> streamDocuments() {
        return Stream.concat(
            Stream.of(new RefusedDocumentCase("an accepted document", DOCUMENT)),
            refusedDocumentCases()
        );
    }

    private static final class CloseRecordingReader extends FilterReader {

        private boolean closed = false;

        CloseRecordingReader(String text) {
            super(new StringReader(text));
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}
