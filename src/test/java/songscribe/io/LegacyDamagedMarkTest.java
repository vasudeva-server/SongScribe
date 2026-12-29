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
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.EditRelay;
import songscribe.dom.LineRange;
import songscribe.dom.MarkDamage;
import songscribe.dom.ReportedChange;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.emptyTag;
import static songscribe.io.XmlFixtures.legacyDocument;
import static songscribe.io.XmlFixtures.legacyLine;
import static songscribe.io.XmlFixtures.legacyNote;
import static songscribe.io.XmlFixtures.readLegacy;

/**
 * What the legacy {@code .mssw} reader makes of a tuplet number that the file states, states wrongly
 * or leaves out, and of a dynamic that it states wrongly, and that the load reports what it changes;
 * and that an annotation with no text is dropped without cutting its line short.
 */
class LegacyDamagedMarkTest extends UnitTest {

    /** One line of three quavers, with the tuplets that {@code tuplets} states and {@code mark} on the first. */
    private static String document(String tuplets, String mark) {
        return legacyDocument("", legacyLine(
            element("tuplets", tuplets),
            legacyNote("QUAVER", mark),
            legacyNote("QUAVER"),
            legacyNote("QUAVER"),
            legacyNote("FINAL_DOUBLE_BARLINE")));
    }

    private static final LineRange FIRST_LINE = new LineRange(0, 0);

    /**
     * @param number   the text after the indices of the tuplet's two end notes
     * @param tuplets  the number of each tuplet of the line afterwards
     * @param reported the entries the load reports for the number, without the entry for a ratio
     *                 that the file does not record
     */
    private record NumberCase(
        String description, String number, List<TupletGrade> tuplets, List<ReportedChange> reported
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<NumberCase> numberCases() {
        return Stream.of(
            new NumberCase("no number is a triplet", "", List.of(TupletGrade.TRIPLET), List.of()),
            new NumberCase("a valid number other than three is kept", ",6", List.of(TupletGrade.SEXTUPLET), List.of()),
            new NumberCase("a number below every tuplet's removes it", ",1", List.of(), List.of(removed())),
            new NumberCase("a number above every tuplet's removes it", ",8", List.of(), List.of(removed())),
            new NumberCase("a number that cannot be read becomes a triplet", ",three",
                List.of(TupletGrade.TRIPLET), List.of(new ReportedChange(
                    ChangeHeading.TUPLETS_UPDATED, MarkDamage.UNREADABLE_TUPLET_NUMBER, FIRST_LINE)))
        );
    }

    private static ReportedChange removed() {
        return new ReportedChange(ChangeHeading.TUPLETS_REMOVED, MarkDamage.TUPLET_NUMBER, FIRST_LINE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("numberCases")
    void testATupletTakesTheNumberTheFileStatesAndANumberNoTupletHasIsReported(NumberCase testCase) throws Exception {
        var loaded = readLegacy(document("0,2" + testCase.number() + ';', ""));

        assertThat(EditRelay.open(loaded).getLine(0).spanRegistry().findSpans(Tuplet.class))
            .extracting(Tuplet::getGrade)
            .containsExactlyElementsOf(testCase.tuplets());
        assertThat(loaded.report().changes())
            .filteredOn(change -> !(change.reason() instanceof ChangeReason.RatioDerived))
            .containsExactlyElementsOf(testCase.reported());
    }

    @Test
    void testADynamicOfAnUnknownTypeIsDroppedAndReported() throws Exception {
        var loaded = readLegacy(document("", emptyTag("dynamic", "type", "UNKNOWN")));

        assertThat(EditRelay.open(loaded).getLine(0).getElement(0).findAttachment(AttachmentKind.DYNAMIC)).isNull();
        assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.DYNAMICS_REMOVED, MarkDamage.UNREADABLE, FIRST_LINE));
    }

    @Test
    void testAnAnnotationWithNoTextIsDroppedAndTheRestOfTheLineIsKept() throws Exception {
        var emptyAnnotation = element(AnnotationIO.XML_ANNOTATION, element(AnnotationIO.XML_NAME, ""));
        var unannotated = EditRelay.open(readLegacy(document("", ""))).getLine(0);

        var line = EditRelay.open(readLegacy(document("", emptyAnnotation))).getLine(0);

        assertThat(line.elementCount()).isEqualTo(unannotated.elementCount());
        assertThat(line.getElement(0).findAttachment(AttachmentKind.ANNOTATION)).isNull();
    }
}
