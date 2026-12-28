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

package songscribe.e2e;

import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.Beam;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementType;
import songscribe.dom.LineRange;
import songscribe.dom.MarkDamage;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.e2e.SongFixture.Place;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.e2e.AttachmentDialogDriver.TEMPO_CHANGE;

/**
 * What the song changes on its own, and how the Messages panel tells the user.
 * <p>
 * An attachment that its element cannot hold is taken: on an edit that turns its note into a
 * barline, and on the load of an old file; which element holds which attachment is unit-tested. A
 * barline left first in a line is removed, and one Undo restores it. Opening a file whose beamed
 * note carries a stored horizontal offset that would carry it past the next note of its beam gives
 * the note the offset that stops it short of that note, names the note in the panel and opens the
 * song modified; how far the offset is limited is unit-tested. A paste inside a hairpin takes the
 * dynamic of the pasted note, a paste inside a trill removes the trill, and a tuplet made over other
 * tuplets replaces them; the panel reports each.
 */
class ChangeReportTest extends E2ETest {

    private static final LineRange FIRST_LINE_RANGE = new LineRange(ScoreDriver.FIRST_LINE, ScoreDriver.FIRST_LINE);

    /** Columns that layout places at one X agree to well under a pixel. */
    private static final double TOLERANCE_SS = 1.0e-6;

    private final DialogDriver dialogs = new DialogDriver(app);
    private final MessagesPanelDriver messages = new MessagesPanelDriver(score);
    private final UndoDriver undo = new UndoDriver(score);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));

    @AfterEach
    void forgetTheOpenedFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testANoteThatBecomesABarlineLosesItsMarksAndOneUndoRestoresThem() {
        score.loadFixture(SongFixture.FERMATA_AND_TEMPO_CHANGE_ON_SECOND_NOTE);
        var markedNote = SongFixture.FERMATA_AND_TEMPO_CHANGE_ON_SECOND_NOTE.at(Place.MARKED_NOTE);
        var tempoChange = attachments.valueAt(TEMPO_CHANGE, markedNote);
        assertThat(tempoChange).as("the note holds a tempo change").isNotNull();

        score.enterEditMode();
        score.selectBarline(ElementType.SINGLE_BARLINE);
        app.clickAt(score.elementScreenPoint(markedNote));

        assertThat(typeAt(markedNote)).as("the note becomes a barline").isEqualTo(ElementType.SINGLE_BARLINE);
        assertThat(messages.drawnChangeRows()).containsExactlyInAnyOrder(
            firstLineRow(ChangeHeading.FERMATAS_REMOVED, ChangeReason.General.BAR_CANNOT_HOLD),
            firstLineRow(ChangeHeading.TEMPO_CHANGES_REMOVED, ChangeReason.General.BAR_CANNOT_HOLD));

        undo.undo();

        assertThat(typeAt(markedNote)).as("one Undo restores the note").isEqualTo(ElementType.CROTCHET);
        assertThat(attachments.valueAt(TEMPO_CHANGE, markedNote)).as("one Undo restores the tempo change")
            .isEqualTo(tempoChange);
        assertThat(hasFermata(markedNote)).as("one Undo restores the fermata").isTrue();
    }

    @Test
    void testOpeningAnOldFileListsTheMarksThatTheLoadTook() throws Exception {
        score.newSong();

        app.openFile(Fixtures.legacyFile(SongFixture.ATTACHMENTS_ON_BAR_AND_BREATH_MARK.fileName()));

        assertThat(messages.isMessagesPanelVisible()).as("opening the file shows the panel").isTrue();
        assertThat(messages.drawnChangeRows()).containsExactlyInAnyOrder(
            firstLineRow(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.WRONG_ELEMENT),
            firstLineRow(ChangeHeading.FERMATAS_REMOVED, MarkDamage.WRONG_ELEMENT));
    }

    private static List<String> firstLineRow(ChangeHeading heading, ChangeReason reason) {
        return lineRow(FIRST_LINE_RANGE, heading, reason);
    }

    private static List<String> lineRow(LineRange line, ChangeHeading heading, ChangeReason reason) {
        return List.of(heading.text(), Strings.get(Strings.REPORT_LOCATION_LINE, line.firstLineNumber()),
            reason.text());
    }

    private ElementType typeAt(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> score.song().elementAt(location).getType());
    }

    private boolean hasFermata(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> score.song().elementAt(location)
                .findAttachment(AttachmentKind.FERMATA) != null);
    }

    @Test
    void testABarlineLeftFirstIsRemovedAndOneUndoRestoresIt() {
        score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);
        var before = score.elementTypes(ScoreDriver.FIRST_LINE);
        assertThat(before.get(SongFixture.BARLINE_BETWEEN_NOTES.at(Place.BARLINE).elementIndex()))
            .isEqualTo(ElementType.SINGLE_BARLINE);

        score.selectNote(SongFixture.BARLINE_BETWEEN_NOTES.at(Place.FIRST_NOTE));
        app.clickMenuItem(AppDriver.actions().deleteAction);

        assertThat(score.elementTypes(ScoreDriver.FIRST_LINE))
            .as("deleting the first note removes the barline left first")
            .containsExactly(ElementType.CROTCHET);
        assertThat(messages.changeRowCount()).as("the panel lists the removal").isEqualTo(1);
        assertThat(messages.findings()).as("the note that is left has a lyric, so there are no findings").isEmpty();

        app.clickMenuItem(AppDriver.actions().undoAction);

        assertThat(score.elementTypes(ScoreDriver.FIRST_LINE))
            .as("one Undo restores the note and the barline").isEqualTo(before);
        assertThat(messages.changeRowCount()).as("the Undo leaves no change row").isZero();
    }

    /**
     * Each nudged note is limited by the note after it, at the minimum gap, so its place does not
     * depend on how far its offset reaches; the other two notes stay where spacing puts them, which
     * the line with no offset shows, since an offset moves its note only after spacing.
     */
    @Test
    void testOpeningAFileWhoseBeamedNoteIsNudgedPastTheNextStopsTheNoteBeforeItAndReportsIt() throws Exception {
        var fixture = SongFixture.BEAMED_TRIPLETS_NUDGED_PAST_NEIGHBORS;
        score.newSong();

        app.openFile(Fixtures.file(fixture.fileName()));

        var nearerNudge = fixture.at(Place.FIRST_NOTE);
        var fartherNudge = fixture.at(Place.FIRST_NOTE_OF_SECOND_LINE);
        var spacedXSs = memberXSs(fixture.at(Place.FIRST_NOTE_OF_THIRD_LINE));
        var nearerXSs = memberXSs(nearerNudge);
        var fartherXSs = memberXSs(fartherNudge);

        assertThat(messages.drawnChangeRows()).containsExactlyInAnyOrder(changedRow(nearerNudge), changedRow(fartherNudge));
        assertThat(undo.isModified()).as("the song opens modified").isTrue();

        for (var nudged : List.of(nearerNudge, fartherNudge)) {
            assertThat(spacedXSs.getFirst() + firstMemberOffsetSs(nudged))
                .as("the offset on line %d puts its note where it is drawn", nudged.lineIndex())
                .isCloseTo(memberXSs(nudged).getFirst(), within(TOLERANCE_SS));
        }

        for (var nudgedXSs : List.of(nearerXSs, fartherXSs)) {
            assertThat(nudgedXSs.get(1)).as("the second note stays").isCloseTo(spacedXSs.get(1), within(TOLERANCE_SS));
            assertThat(nudgedXSs.get(2)).as("the third note stays").isCloseTo(spacedXSs.get(2), within(TOLERANCE_SS));
            assertThat(nudgedXSs.getFirst())
                .as("the nudged note moves right, at most to the minimum gap from the second")
                .isGreaterThanOrEqualTo(spacedXSs.getFirst() - TOLERANCE_SS)
                .isLessThan(nudgedXSs.get(1));
        }

        assertThat(fartherXSs.getFirst())
            .as("a farther offset stops the note at the same place")
            .isCloseTo(nearerXSs.getFirst(), within(TOLERANCE_SS));
    }

    @Test
    void testADynamicNotePastedInsideAHairpinArrivesWithoutItAndOneUndoRemovesTheNote() {
        var fixture = SongFixture.HAIRPINS;
        score.loadFixture(fixture);
        var before = score.elementTypes(ScoreDriver.FIRST_LINE);
        var secondNote = fixture.at(Place.SECOND_NOTE);
        score.copyWithShortcut(fixture.at(Place.DYNAMIC_NOTE));
        score.startPaste();

        app.clickAt(score.insertionPointBefore(secondNote, ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(score.elementTypes(ScoreDriver.FIRST_LINE)).as("the note is pasted").hasSize(before.size() + 1);
        assertThat(hasDynamic(secondNote)).as("the pasted note has no dynamic").isFalse();
        assertThat(messages.drawnChangeRows())
            .containsOnly(firstLineRow(ChangeHeading.DYNAMICS_REMOVED, ChangeReason.General.DYNAMIC_INSIDE_HAIRPIN));

        undo.undo();

        assertThat(score.elementTypes(ScoreDriver.FIRST_LINE)).as("one Undo removes the note").isEqualTo(before);
    }

    @Test
    void testANotePastedInsideATrillRemovesItReportsItAndOneUndoRestoresIt() {
        var fixture = SongFixture.SPAN_MARKS;
        score.loadFixture(fixture);
        var trillNote = fixture.at(Place.TRILL_NOTE);
        var lineIndex = trillNote.lineIndex();
        var before = score.elementTypes(lineIndex);
        assertThat(hasTrill(trillNote)).as("the note starts a trill").isTrue();
        score.copyWithShortcut(trillNote);
        score.startPaste();

        app.clickAt(score.insertionPointAfter(trillNote, ScoreDriver.MIDDLE_STAFF_LINE));

        assertThat(score.elementTypes(lineIndex)).as("the note is pasted").hasSize(before.size() + 1);
        assertThat(hasTrill(trillNote)).as("the trill is removed").isFalse();
        assertThat(messages.drawnChangeRows()).containsOnly(lineRow(
            new LineRange(lineIndex, lineIndex), ChangeHeading.TRILLS_REMOVED, ChangeReason.General.PASTE_STRADDLED));

        undo.undo();

        assertThat(score.elementTypes(lineIndex)).as("one Undo removes the note").isEqualTo(before);
        assertThat(hasTrill(trillNote)).as("one Undo restores the trill").isTrue();
    }

    private boolean hasTrill(ElementLocation anchor) {
        return AppDriver.readOnEventThread(() -> score.song().getLine(anchor.lineIndex()).spanRegistry().getSpans()
            .stream()
            .anyMatch(span -> span instanceof Trill
                && span.getAnchorElement() == score.song().elementAt(anchor)));
    }

    @Test
    void testATupletOverTwoTupletsReplacesThemReportsItAndOneUndoRestoresThem() {
        var fixture = SongFixture.SPAN_MARKS;
        score.loadFixture(fixture);
        var first = fixture.at(Place.REST_FIRST_TUPLET_START);
        var last = fixture.at(Place.REST_IN_MIDDLE_TUPLET_END);
        var triplet = AppDriver.actions().tupletAction(TupletGrade.TRIPLET);
        var tupletsBefore = tupletsWithin(first, last);
        assertThat(tupletsBefore).as("the selection holds two tuplets").hasSize(2);
        score.selectRange(first, last);
        app.fillMenu(Strings.get(Strings.MENU_NOTATION_TUPLET));
        assertThat(app.isEnabled(triplet)).as("the menu offers a number that fits the selection").isTrue();
        assertThat(app.isMenuItemChecked(triplet)).as("two tuplets are not exactly one").isFalse();

        app.clickMenuItem(triplet);

        assertThat(isOneTupletOver(first, last)).as("one tuplet replaces the two").isTrue();
        assertThat(app.isMenuItemChecked(triplet)).as("the selection is exactly the new tuplet").isTrue();
        assertThat(messages.drawnChangeRows())
            .containsOnly(firstLineRow(ChangeHeading.TUPLETS_REMOVED, ChangeReason.General.REPLACED));

        undo.undo();

        assertThat(tupletsWithin(first, last)).as("one Undo restores the two tuplets").isEqualTo(tupletsBefore);
        assertThat(app.isMenuItemChecked(triplet)).as("after Undo").isFalse();
        assertThat(undo.canUndo()).as("the command is one undo step").isFalse();
    }

    private boolean hasDynamic(ElementLocation location) {
        return AppDriver.readOnEventThread(() -> score.song().elementAt(location)
                .findAttachment(AttachmentKind.DYNAMIC) != null);
    }

    private boolean isOneTupletOver(ElementLocation first, ElementLocation last) {
        return AppDriver.readOnEventThread(() -> {
            var spans = score.song().getLine(first.lineIndex()).spanRegistry();
            var tuplet = spans.findTupletAt(first.elementIndex());

            //noinspection ObjectEquality
            return tuplet != null && tuplet == spans.findTupletAt(last.elementIndex());
        });
    }

    private record TupletPlace(int firstIndex, int lastIndex, TupletGrade grade) {}

    /** @return the tuplets of the line that lie from {@code first} to {@code last}, in order */
    private List<TupletPlace> tupletsWithin(ElementLocation first, ElementLocation last) {
        return AppDriver.readOnEventThread(() -> {
            var line = score.song().getLine(first.lineIndex());

            return line.spanRegistry().getSpans().stream()
                .filter(Tuplet.class::isInstance)
                .map(Tuplet.class::cast)
                .map(tuplet -> new TupletPlace(
                    line.getElementIndex(tuplet.getAnchorElement()),
                    line.getElementIndex(tuplet.getEndElement()),
                    tuplet.getGrade()))
                .filter(place -> place.firstIndex() >= first.elementIndex()
                    && place.lastIndex() <= last.elementIndex())
                .sorted(Comparator.comparingInt(TupletPlace::firstIndex))
                .toList();
        });
    }

    private static List<String> changedRow(ElementLocation note) {
        return List.of(
            ChangeHeading.NOTE_POSITIONS_CHANGED.text(),
            Strings.get(Strings.REPORT_LOCATION_ELEMENT, note.lineNumber(), note.elementNumber()),
            ChangeReason.General.BEAMED_NOTE_TOO_CLOSE.text());
    }

    /** @param firstMember the first note of a beam */
    private List<Double> memberXSs(ElementLocation firstMember) {
        var layout = score.layoutResultOf(firstMember.lineIndex());

        return AppDriver.readOnEventThread(
            () -> requireBeamAt(firstMember).members().stream()
                .map(member -> layout.getElementXSs(member.note()))
                .toList());
    }

    private double firstMemberOffsetSs(ElementLocation firstMember) {
        return AppDriver.readOnEventThread(
            () -> requireBeamAt(firstMember).members().getFirst().note().getUserXOffset().value());
    }

    private Beam requireBeamAt(ElementLocation location) {
        var beam = score.song().getLine(location.lineIndex()).spanRegistry().findBeamAt(location.elementIndex());

        if (beam == null) {
            throw new AssertionError("no beam at " + location);
        }

        return beam;
    }
}
