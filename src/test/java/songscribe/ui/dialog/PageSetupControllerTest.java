/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.dialog;

import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.DocumentScale;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PageSetupDraft;
import songscribe.dom.PaperSize;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.layout.LineLayouts;
import songscribe.undo.SongUndo;
import songscribe.util.LengthUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.layout.LineLayouts.songWithLongSyllable;

class PageSetupControllerTest extends UnitTest {

    private static final DisplayLength DISPLAY = new DisplayLength(LengthUnit.CENTIMETERS);

    private static final double TOO_FULL_SIDE_INCHES = 1.5;

    /** A least length that a refusal names, with the message that names it. */
    private record Refusal(Strings.BinaryKey<Number, String> message, Ss least) {}

    private static final Refusal LINE = new Refusal(
        Strings.ALERT_PAGE_SETUP_LINE_TOO_SHORT, MarginLimits.LEAST_LINE_WIDTH);

    private static final Refusal CONTENT = new Refusal(
        Strings.ALERT_PAGE_SETUP_CONTENT_TOO_SHORT, MarginLimits.LEAST_CONTENT_HEIGHT);

    private record ValidateCase(
        String description, double top, double bottom, double left, double right, @Nullable Refusal refusal) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<ValidateCase> validateCases() {
        return Stream.of(
            new ValidateCase("a line below the least width", 0.5, 0.75, 2, 2, LINE),
            new ValidateCase("side margins that leave no line", 0.5, 0.75, 4.5, 4.5, LINE),
            new ValidateCase("a content below the least height", 4.5, 5, 0.5, 0.5, CONTENT),
            new ValidateCase("both limits broken", 4.5, 5, 2, 2, LINE),
            new ValidateCase("a line of exactly the least width", 0.5, 0.75, 1.75, 1.75, null),
            new ValidateCase("a content of exactly the least height", 4.5, 4.5, 0.5, 0.5, null),
            new ValidateCase("a setup that makes a line too full",
                0.5, 0.75, TOO_FULL_SIDE_INCHES, TOO_FULL_SIDE_INCHES, null));
    }

    private static Song songOfCrotchets(int count) {
        return buildSong(line -> {
            for (var i = 0; i < count; i++) {
                line.append(crotchet());
            }
        });
    }

    /**
     * A song whose one line holds as many crotchets as its line width takes, which is more than the line
     * between two margins of {@link #TOO_FULL_SIDE_INCHES} takes.
     */
    private static Song songWithFullLine() {
        var count = 1;

        while (!LineLayouts.layOut(songOfCrotchets(count + 1).getLine(0)).overflowsStaffWidth()) {
            count++;
        }

        var fullCount = count;
        var narrowWidthSs = PaperSize.LETTER.width().value()
            - 2 * DocumentScale.inchesToSs(TOO_FULL_SIDE_INCHES).value();
        var narrowed = atLineWidth(narrowWidthSs, () -> songOfCrotchets(fullCount));
        assertThat(LineLayouts.layOut(narrowed.getLine(0)).overflowsStaffWidth()).isTrue();

        return songOfCrotchets(fullCount);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("validateCases")
    void testOnlyAShortLineOrALowContentIsRefused(ValidateCase testCase) {
        var song = songWithFullLine();
        var controller = new PageSetupController(song, DISPLAY);
        var draft = new PageSetupDraft(
            PaperSize.LETTER,
            margins(testCase.top(), testCase.bottom(), testCase.left(), testCase.right()),
            MarginMirroring.NONE);

        var outcome = controller.ops().submit().apply(draft);

        var refusal = testCase.refusal();

        if (refusal == null) {
            assertThat(outcome).isEqualTo(AfterCommit.CLOSE);
        } else {
            assertThat(outcome).isEqualTo(new ValidationFailure(
                Strings.ALERT_TITLE_PAGE_SETUP,
                DISPLAY.limitMessage(refusal.message(), refusal.least())));
        }
    }

    @Test
    void testAnOkIsOneUndoStepThatRestoresThePageSetupAndTheLineWidth() {
        var song = songWithLongSyllable();
        var controller = new PageSetupController(song, DISPLAY);
        var before = song.getPageSetup();
        var lineWidthBefore = song.getLineWidthSs();
        var after = new PageSetup(PaperSize.A4, margins(1, 1, 1.25, 0.5), MarginMirroring.FIRST_PAGE_LEFT);

        try (var undo = new SongUndo(song, messageCenter)) {
            var outcome = controller.ops().submit().apply(PageSetupDraft.of(after));

            assertThat(outcome).isEqualTo(AfterCommit.CLOSE);
            assertThat(song.getPageSetup()).isEqualTo(after);
            assertThat(song.getLineWidthSs()).isEqualTo(after.lineWidth());

            undo.history().undo();

            assertThat(undo.history().canUndo()).as("an undo step after one undo").isFalse();
            assertThat(song.getPageSetup()).isEqualTo(before);
            assertThat(song.getLineWidthSs()).isEqualTo(lineWidthBefore);
        }
    }

    private static PageMargins margins(double top, double bottom, double left, double right) {
        return new PageMargins(
            DocumentScale.inchesToSs(top), DocumentScale.inchesToSs(bottom),
            DocumentScale.inchesToSs(left), DocumentScale.inchesToSs(right));
    }
}
