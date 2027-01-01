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

package songscribe.dom;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.layout.OpeningNoteOffsetLimits;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.quavers;
import static songscribe.dom.SpanFactory.TRIPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.ratioOf;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * After an edit or a load, no text dynamic stands between the two ends of a hairpin, and no fermata
 * stands on an element of a tuplet, its two ends and a grace note included. Each one is removed and
 * reported, and the span stays. A dynamic on either end of the hairpin stays, and so does a fermata
 * just before or just after the tuplet.
 */
class SpanAttachmentRuleTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    private static final ElementRange HAIRPIN = new ElementRange(0, 3);

    /** Covers a grace note, and has a quaver before it and one after it. */
    private static final ElementRange TRIPLET = new ElementRange(1, 4);

    @Test
    void testAnEditThatPutsADynamicBetweenTheEndsOfAHairpinRemovesAndReportsIt() {
        var song = buildSong(line -> hairpinLine().forEach(line::append));
        var line = song.getLine(FIRST_LINE);
        addWithoutTracking(song, () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, HAIRPIN));

        ReportRecorder.whileEditing(line, edited -> putOnEveryElement(edited, SpanAttachmentRuleTest::forte), reports -> {
            assertDynamicsOnTheEndsOnly(line);
            assertThat(reports.reports()).singleElement()
                .satisfies(SpanAttachmentRuleTest::assertBothInnerRemovalsReported);
        });
    }

    @Test
    void testALoadRemovesAndReportsADynamicBetweenTheEndsOfAHairpin() throws RefusedSongException {
        var loaded = loadMarked(hairpinLine(), SpanAttachmentRuleTest::forte, line ->
            PendingMarksFactory.hairpins(List.of(
                new PendingHairpin(Hairpin.Kind.CRESCENDO, MarkEnds.in(line, HAIRPIN), UserOffset.NONE))));

        assertDynamicsOnTheEndsOnly(EditRelay.open(loaded).getLine(FIRST_LINE));
        assertBothInnerRemovalsReported(loaded.report().changes());
    }

    @Test
    void testAnEditThatPutsAFermataInsideATupletKeepsTheTupletAndRemovesAndReportsTheFermata() {
        var song = buildSong(line -> tripletLine().forEach(line::append));
        var line = song.getLine(FIRST_LINE);
        addWithoutTracking(song, () -> tripletOver(line, TRIPLET, NoteValue.EIGHTH));

        ReportRecorder.whileEditing(line, edited -> putOnEveryElement(edited, FermataAttachment::new), reports -> {
            assertTripletKeptWithFermatasOnlyAroundIt(line);
            assertThat(reports.reports()).singleElement()
                .satisfies(SpanAttachmentRuleTest::assertEveryFermataOfTheTripletReported);
        });
    }

    @Test
    void testALoadKeepsATupletAndRemovesAndReportsEachFermataInsideIt() throws RefusedSongException {
        var ratio = ratioOf(TRIPLET_NORMAL_NOTES, NoteValue.EIGHTH);
        var loaded = loadMarked(tripletLine(), FermataAttachment::new, line ->
            PendingMarksFactory.tuplets(List.of(
                new PendingTuplet(MarkEnds.in(line, TRIPLET), TupletGrade.TRIPLET, ratio, UserOffset.NONE))));

        assertTripletKeptWithFermatasOnlyAroundIt(EditRelay.open(loaded).getLine(FIRST_LINE));
        assertEveryFermataOfTheTripletReported(loaded.report().changes());
    }

    private static List<? extends StaffElement> hairpinLine() {
        return quavers(HAIRPIN.size());
    }

    private static List<StaffElement> tripletLine() {
        return List.of(quaver(), quaver(), graceQuaver(), quaver(), quaver(), quaver());
    }

    private static Attachment forte() {
        return new DynamicAttachment(DynamicType.FORTE);
    }

    private static void putOnEveryElement(Line line, Supplier<? extends Attachment> mark) {
        for (var element : line.getElements()) {
            line.write(element, new ElementWrite.PutAttachment(mark.get()));
        }
    }

    /** Loads a song of one line of {@code elements}, each with a {@code mark}. */
    private static SongLoad.LoadedSong loadMarked(
        List<? extends StaffElement> elements, Supplier<? extends Attachment> mark, Function<Line, PendingMarks> spansOn
    ) throws RefusedSongException {
        return SongLoad.<RuntimeException, RuntimeException>run(
            SongFactory.testPageSetup(), SongFactory.testLayout(), new OpeningNoteOffsetLimits(), song -> {
                SongFactory.addLines(song, line -> {
                    for (var element : elements) {
                        element.putAttachment(mark.get());
                        line.append(element);
                    }
                });

                return spansOn.apply(song.getLine(FIRST_LINE));
            });
    }

    private static void assertDynamicsOnTheEndsOnly(Line line) {
        // A load ends the song with a barline, so only the elements of the hairpin are read.
        assertThat(line.getElements(HAIRPIN))
            .extracting(element -> element.findAttachment(AttachmentKind.DYNAMIC) != null)
            .containsExactly(true, false, false, true);
    }

    private static void assertBothInnerRemovalsReported(List<ReportedChange> changes) {
        var removal = new ReportedChange(
            ChangeHeading.DYNAMICS_REMOVED,
            ChangeReason.General.DYNAMIC_INSIDE_HAIRPIN,
            ReportedChanges.onLine(FIRST_LINE));
        assertThat(changes).containsExactly(removal, removal);
    }

    private static void assertTripletKeptWithFermatasOnlyAroundIt(Line line) {
        assertThat(line.spanRegistry().findSpans(Tuplet.class))
            .extracting(Tuplet::range)
            .containsExactly(TRIPLET);

        // A load ends the song with a barline, which is not read.
        assertThat(line.getElements(new ElementRange(TRIPLET.begin() - 1, TRIPLET.end() + 1)))
            .extracting(element -> element.findAttachment(AttachmentKind.FERMATA) != null)
            .containsExactly(true, false, false, false, false, true);
    }

    private static void assertEveryFermataOfTheTripletReported(List<ReportedChange> changes) {
        var removal = new ReportedChange(
            ChangeHeading.FERMATAS_REMOVED,
            ChangeReason.General.FERMATA_INSIDE_TUPLET,
            ReportedChanges.onLine(FIRST_LINE));
        assertThat(changes).hasSize(TRIPLET.size()).containsOnly(removal);
    }
}
