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

import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.AttachmentKind;
import songscribe.dom.NoteElement;
import songscribe.dom.Syllabic;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.annotationDirection;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * A lyric syllable or an annotation whose text is blank has no text to keep. The mark is dropped
 * with no report entry, the note it sat on stays, and the rest of the document is read.
 */
class MusicXmlBlankTextReadTest extends UnitTest {

    private static final int FIRST_LINE_INDEX = 0;
    private static final int FIRST_ELEMENT_INDEX = 0;
    private static final String BLANK = "   ";
    private static final String ANNOTATION_TEXT = "dolce";
    private static final String LYRIC_NUMBER = "1";

    private record BlankCase(String name, Supplier<String> xml, Predicate<NoteElement> hasMark) {

        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<BlankCase> blankCases() {
        return Stream.of(
            new BlankCase("a blank syllable",
                () -> scoreWithMeasureBody(middleCEighth(blankLyric())),
                note -> !note.getLyrics().isEmpty()),
            new BlankCase("a blank annotation",
                () -> scoreWithMeasureBody(annotationDirection().replace(ANNOTATION_TEXT, BLANK) + middleCEighth()),
                note -> note.findAttachment(AttachmentKind.ANNOTATION) != null));
    }

    private static String blankLyric() {
        return openTag(
                MusicXmlRoundTripSupport.LYRIC, MusicXmlTags.ATTR_NUMBER, LYRIC_NUMBER)
            + element(MusicXmlTags.SYLLABIC, SyllabicMapping.toMusicXml(Syllabic.SINGLE).value())
            + element(MusicXmlRoundTripSupport.LYRIC_TEXT, BLANK)
            + closeTag(MusicXmlRoundTripSupport.LYRIC);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("blankCases")
    void testABlankMarkIsDroppedWithNoReportAndItsNoteStays(BlankCase blankCase) throws Exception {
        var loaded = parseResult(blankCase.xml().get());

        var element = loaded.song().getLine(FIRST_LINE_INDEX).getElement(FIRST_ELEMENT_INDEX);
        assertThat(element).isInstanceOf(NoteElement.class);
        assertThat(blankCase.hasMark().test((NoteElement) element)).isFalse();
        assertThat(loaded.report().isEmpty()).isTrue();
    }
}
