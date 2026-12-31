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

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.Direction;
import songscribe.dom.ElementLocation;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Hairpin;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Slide;
import songscribe.dom.Ss;
import songscribe.e2e.SongFixture.Place;
import songscribe.hit.HitTarget;
import songscribe.layout.DecorationLayout;
import songscribe.layout.DecorationLayouts;
import songscribe.layout.LineStartMarkLayout;
import songscribe.ui.ZoomStop;
import songscribe.ui.renderer.ScoreColors;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.containsColor;
import static songscribe.e2e.ScoreDriver.FIRST_LINE;
import static songscribe.e2e.ScoreDriver.MIDDLE_STAFF_LINE;
import static songscribe.e2e.ScoreDriver.SECOND_LINE;
import static songscribe.e2e.ScoreDriver.THIRD_LINE;

/**
 * What selecting a decoration or another mark of the score does.
 * <p>
 * Delete removes a selected decoration from the element that holds it, and Undo puts back one equal
 * to it; one row is an attachment, one an articulation and one a slide, because the three are
 * selected through different targets; that each kind is removed and restored is unit-tested.
 * <p>
 * An undo or a redo that removes the notation a selected decoration names deselects it: the
 * selection is revalidated after every change, on the line the change was made on and across lines.
 * The edit that spans lines is the redo of the deletion of a whole line. Which targets stay live
 * through a change is unit-tested.
 * <p>
 * The marks that differ from an ordinary decoration: a tie is drawn by two lines, a grace note's
 * glissando refuses a selection, and a lyric takes a click in note input. Delete erases a selected
 * lyric's syllable and keeps its note. Slash starts and stops a line of the lyrics at a selected
 * lyric, note or rest.
 */
class ScoreMarkSelectionTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);
    private final UndoDriver undo = new UndoDriver(app);

    /**
     * One kind of decoration.
     *
     * @param description     names the parameterized case
     * @param decorationClass the class of the decoration that the fixture holds on the target
     * @param target          answers the target of that decoration in the loaded fixture
     */
    private record DeleteCase(
        String description,
        Class<?> decorationClass,
        Function<HitRegionDriver, HitTarget.Selectable> target
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @Test
    void testAClickBetweenANoteAndTheArticulationBelowItSelectsTheArticulationAndAClickUnderItDoesNot() {
        score.loadFixture(SongFixture.ARTICULATION_BELOW_NOTE);
        var note = SongFixture.ARTICULATION_BELOW_NOTE.at(Place.ACCENT_NOTE);
        var target = hitRegions.articulationTarget(note, ArticulationType.ACCENT);
        score.enterSelectMode();
        // The gap between an accent and its note is a few pixels only at a high zoom, where the note
        // is no longer in view.
        score.zoomTo(ZoomStop.PERCENT_400);
        score.scrollToAQuarterOfTheViewWidth(note);

        Function<DecorationLayouts, DecorationLayout.Plain> accent = layouts -> layouts.requirePlain(
            ((NoteElement) score.song().elementAt(note)).getArticulations().iterator().next());

        app.clickAt(pointByMark(note.lineIndex(), accent, Direction.UP, ClickSide.IN_THE_GAP));

        assertThat(hitRegions.selectedTarget()).as("a click in the gap selects the accent").isEqualTo(target);

        app.clickAt(pointByMark(note.lineIndex(), accent, Direction.UP, ClickSide.BEYOND_THE_MARK));

        assertThat(hitRegions.selectedTarget()).as("a click under the accent deselects it").isNull();
    }

    @Test
    void testAClickBetweenAHairpinAndTheStaffSelectsTheHairpinAndAClickOverItDoesNot() {
        score.loadFixture(SongFixture.HAIRPINS);
        score.enterSelectMode();
        Function<DecorationLayouts, DecorationLayout.Plain> hairpin =
            layouts -> layouts.plainsOf(Hairpin.class).getFirst().getValue();

        app.clickAt(pointByMark(FIRST_LINE, hairpin, Direction.DOWN, ClickSide.IN_THE_GAP));

        assertThat(hitRegions.selectedTarget())
            .as("a click in the gap selects the hairpin")
            .isInstanceOf(HitTarget.Hairpin.class);

        app.clickAt(pointByMark(FIRST_LINE, hairpin, Direction.DOWN, ClickSide.BEYOND_THE_MARK));

        assertThat(hitRegions.selectedTarget()).as("a click over the hairpin deselects it").isNull();
    }

    /** Where a click lands beside a mark, in relation to the gap between it and what it stands clear of. */
    private enum ClickSide {
        IN_THE_GAP,
        BEYOND_THE_MARK
    }

    /**
     * A point beside the ink of a mark: halfway across the gap, or as far past the other side of the
     * ink as that gap is deep.
     *
     * @param towardSupport from the mark to the note or the staff that it stands clear of
     */
    private Point pointByMark(
        int lineIndex,
        Function<DecorationLayouts, DecorationLayout.Plain> mark,
        Direction towardSupport,
        ClickSide side
    ) {
        return AppDriver.readOnEventThread(() -> {
            var lineComponent = score.lineComponentOf(lineIndex);
            var layout = mark.apply(lineComponent.requireLayoutResult().decorationLayouts());
            var inkSs = layout.inkRectSs();
            var gapSs = layout.clearance().depthSs();
            var gapEdgeYSs = towardSupport.isUp() ? inkSs.getMinY() : inkSs.getMaxY();
            var farEdgeYSs = towardSupport.isUp() ? inkSs.getMaxY() : inkSs.getMinY();
            var ySs = switch (side) {
                case IN_THE_GAP -> gapEdgeYSs + towardSupport.ySign() * gapSs / 2;
                case BEYOND_THE_MARK -> farEdgeYSs - towardSupport.ySign() * gapSs;
            };

            return score.layoutCenterOnScreen(
                lineComponent, new Rectangle2D.Double(inkSs.getCenterX(), ySs, 0, 0));
        });
    }

    static Stream<DeleteCase> deleteCases() {
        return Stream.of(
            new DeleteCase(
                "fermata",
                FermataAttachment.class,
                regions -> regions.attachmentTarget(
                    SongFixture.DECORATED_NOTES.at(Place.FERMATA_NOTE), AttachmentKind.FERMATA)),
            new DeleteCase(
                "articulation",
                Articulation.class,
                regions -> regions.articulationTarget(
                    SongFixture.DECORATED_NOTES.at(Place.ACCENT_NOTE), ArticulationType.ACCENT)),
            new DeleteCase(
                "slide",
                Slide.class,
                regions -> regions.slideTarget(
                    SongFixture.DECORATED_NOTES.at(Place.FALL_NOTE)))
        );
    }

    /**
     * One edit made while a decoration is selected.
     *
     * @param description   names the parameterized case
     * @param arrange       builds the song and selects the decoration, and answers its target
     * @param edit          the edit made while the decoration is selected
     */
    private record RevalidationCase(
        String description,
        Function<ScoreMarkSelectionTest, HitTarget.Selectable> arrange,
        Consumer<ScoreMarkSelectionTest> edit
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<RevalidationCase> revalidationCases() {
        return Stream.of(
            new RevalidationCase(
                "undo of the edit that added a fermata",
                ScoreMarkSelectionTest::selectAFermataAddedByTheLastEdit,
                test -> test.undo.undo()),
            new RevalidationCase(
                "redo of the deletion of the line that holds an annotation",
                ScoreMarkSelectionTest::selectAnAnnotationOfARestoredLine,
                test -> test.undo.redo())
        );
    }

    @Test
    void testDeselectInTheMenuIsEnabledForASelectedMarkAndClearsIt() {
        score.loadFixture(SongFixture.DECORATED_NOTES);
        var note = SongFixture.DECORATED_NOTES.at(Place.FERMATA_NOTE);
        hitRegions.selectDecoration(
            FIRST_LINE, hitRegions.attachmentTarget(note, AttachmentKind.FERMATA));
        assertThat(app.isEnabled(AppDriver.actions().deselectAction)).as("a selected mark enables Deselect").isTrue();

        app.clickMenuItem(AppDriver.actions().deselectAction);

        assertThat(hitRegions.selectedTarget()).as("Deselect clears the mark").isNull();
        assertThat(app.isEnabled(AppDriver.actions().deselectAction)).as("nothing is left to deselect").isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("revalidationCases")
    void testAnEditThatRemovesASelectedDecorationsNotationDeselectsIt(RevalidationCase testCase) {
        var target = testCase.arrange().apply(this);
        assertThat(hitRegions.selectedTarget()).as("the arrangement selects the decoration").isEqualTo(target);

        testCase.edit().accept(this);

        assertThat(hitRegions.selectedTarget()).as("no target is selected").isNull();
    }

    private HitTarget.Selectable selectAFermataAddedByTheLastEdit() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var note = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        score.selectNote(note);
        app.clickMenuItem(AppDriver.actions().fermataAction);

        return hitRegions.selectDecoration(
            FIRST_LINE, hitRegions.attachmentTarget(note, AttachmentKind.FERMATA));
    }

    private HitTarget.Selectable selectAnAnnotationOfARestoredLine() {
        score.loadFixture(SongFixture.ANNOTATION_ABOVE_EMPTY_LINE);
        score.selectLine(FIRST_LINE);
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));
        undo.undo();
        var annotatedNote = SongFixture.ANNOTATION_ABOVE_EMPTY_LINE.at(Place.ANNOTATED_NOTE);

        return hitRegions.selectDecoration(
            FIRST_LINE, hitRegions.attachmentTarget(annotatedNote, AttachmentKind.ANNOTATION));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deleteCases")
    void testDeleteRemovesASelectedDecorationAndUndoPutsBackAnEqualOne(DeleteCase testCase) {
        score.loadFixture(SongFixture.DECORATED_NOTES);
        var target = hitRegions.selectDecoration(FIRST_LINE, testCase.target().apply(hitRegions));
        assertThat(hitRegions.selectedTarget()).as("the click selects the decoration").isEqualTo(target);
        var before = decorationOn(target);
        assertThat(before).as("the element holds the decoration").isInstanceOf(testCase.decorationClass());

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));
        assertThat(decorationOn(target)).as("after Delete the element holds none").isNull();

        undo.undo();
        assertThat(decorationOn(target)).as("after Undo the element holds one equal to it")
            .usingRecursiveComparison()
            .withStrictTypeChecking()
            .isEqualTo(before);
    }

    /** The decoration that {@code target} names, or {@code null} when its element holds none. */
    private static @Nullable Object decorationOn(HitTarget.Selectable target) {
        return GuiActionRunner.execute(() -> switch (target) {
            case HitTarget.Attachment(var element, var kind) -> element.findAttachment(kind);
            case HitTarget.Articulation(var note, var type) -> note.findArticulation(type);
            case HitTarget.Slide slideTarget -> slideTarget.note().getSlide();
            default -> throw new AssertionError("not a decoration: " + target);
        });
    }

    /**
     * One mark that spans notes.
     *
     * @param description names the parameterized case
     * @param fixture     the song that holds the mark
     * @param lineIndex   the line of the fixture that draws the mark
     * @param target      answers the target of the mark in the loaded fixture
     */
    private record SpanMarkCase(
        String description,
        SongFixture fixture,
        int lineIndex,
        Function<HitRegionDriver, HitTarget.Selectable> target
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<SpanMarkCase> spanMarkCases() {
        var fixture = SongFixture.SPAN_MARKS;

        return Stream.of(
            new SpanMarkCase(
                "beam",
                fixture,
                FIRST_LINE,
                regions -> regions.beamTarget(fixture.at(Place.BEAMED_TUPLET_NOTE))),
            new SpanMarkCase(
                "tuplet bracket",
                fixture,
                FIRST_LINE,
                regions -> regions.tupletTarget(fixture.at(Place.BRACKETED_TUPLET_NOTE))),
            new SpanMarkCase(
                "tuplet number without a bracket",
                fixture,
                FIRST_LINE,
                regions -> regions.tupletTarget(fixture.at(Place.BEAMED_TUPLET_NOTE))),
            new SpanMarkCase(
                "trill",
                fixture,
                SECOND_LINE,
                regions -> regions.trillTarget(fixture.at(Place.TRILL_NOTE))),
            new SpanMarkCase(
                "ending",
                fixture,
                THIRD_LINE,
                regions -> regions.endingTarget(fixture.at(Place.ENDING_NOTE))),
            new SpanMarkCase(
                "hairpin",
                SongFixture.HAIRPINS,
                FIRST_LINE,
                regions -> regions.hairpinTarget(SongFixture.HAIRPINS.at(Place.FIRST_NOTE))),
            new SpanMarkCase(
                "glissando",
                SongFixture.BEAMS_STEMS_AND_SLIDES,
                FIRST_LINE,
                regions -> regions.slideTarget(SongFixture.BEAMS_STEMS_AND_SLIDES.at(Place.GLISSANDO_NOTE)))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spanMarkCases")
    void testAClickOnAMarkThatSpansNotesSelectsItAndDrawsItSelected(SpanMarkCase testCase) {
        score.loadFixture(testCase.fixture());

        var target = hitRegions.selectDecoration(testCase.lineIndex(), testCase.target().apply(hitRegions));

        assertThat(hitRegions.selectedTarget()).as("the click selects the mark").isEqualTo(target);
        assertThat(hasSelectionColor(testCase.lineIndex(), hitRegions.boundsInLine(testCase.lineIndex(), target)))
            .as("the mark's own box is drawn selected").isTrue();
    }

    @Test
    void testATieAcrossALineBreakSelectedFromOneHalfIsDrawnSelectedByBothLines() {
        score.loadFixture(SongFixture.TIE_ACROSS_LINE_BREAK);
        var tie = hitRegions.tieTarget(SongFixture.TIE_ACROSS_LINE_BREAK.at(Place.LAST_NOTE_OF_FIRST_LINE));

        hitRegions.selectDecoration(SECOND_LINE, tie);

        assertThat(hitRegions.selectedTarget()).as("the click selects the tie").isEqualTo(tie);
        assertThat(hasSelectionColor(FIRST_LINE)).as("the first line draws its half selected").isTrue();
        assertThat(hasSelectionColor(SECOND_LINE)).as("the second line draws its half selected").isTrue();

        score.deselectAll();

        assertThat(hasSelectionColor(FIRST_LINE)).as("nothing else of the first line has the color").isFalse();
        assertThat(hasSelectionColor(SECOND_LINE)).as("nothing else of the second line has the color").isFalse();
    }

    @Test
    void testAClickOnAFallDrawsItInTheSelectionColor() {
        score.loadFixture(SongFixture.DECORATED_NOTES);

        var fallNote = SongFixture.DECORATED_NOTES.at(Place.FALL_NOTE);
        var fall = hitRegions.slideTarget(fallNote);

        hitRegions.selectDecoration(FIRST_LINE, fall);

        assertThat(hitRegions.selectedTarget()).as("the click selects the fall").isEqualTo(fall);
        assertThat(hasSelectionColor(FIRST_LINE, hitRegions.fallBoundsInLine(fallNote)))
            .as("the fall's own box is drawn selected").isTrue();
    }

    @Test
    void testAClickOnAGraceNotesGlissandoWarnsAndSelectsNothing() {
        score.loadFixture(SongFixture.GRACE_PAIR);
        score.enterSelectMode();

        app.clickAt(hitRegions.screenPointOf(FIRST_LINE, new HitTarget.GraceGlissando()));

        var alert = dialogs.awaitAlert();
        assertThat(dialogs.messageOf(alert)).as("the alert gives the reason")
            .contains(Strings.WARNING_GRACE_GLISSANDO_NOT_SELECTABLE.get());
        alert.okButton().click();
        app.pause();

        assertThat(hitRegions.selectedTarget()).as("nothing is selected").isNull();
        assertThat(hasSelectionColor(FIRST_LINE)).as("nothing is drawn selected").isFalse();
    }

    @Test
    void testInNoteInputThePointerOverALyricShowsNoPreviewAndAClickSelectsTheLyric() {
        score.loadFixture(SongFixture.BELOW_STAFF_ANNOTATION);
        var elementsBefore = score.elementCount(FIRST_LINE);
        var lyric = hitRegions.lyricTarget(
            SongFixture.BELOW_STAFF_ANNOTATION.at(Place.FIRST_NOTE), Script.LATIN);
        score.enterEditMode();
        app.robot().moveMouse(score.insertionPoint(FIRST_LINE, MIDDLE_STAFF_LINE));
        app.pause();
        assertThat(score.previewHover()).as("the preview has a place on the staff").isNotNull();
        assertThat(score.isGhostShowing()).as("the staff shows the preview").isTrue();

        var lyricPoint = hitRegions.screenPointOf(FIRST_LINE, lyric);
        app.robot().moveMouse(lyricPoint);
        app.pause();
        assertThat(score.previewHover()).as("the lyric shows no preview").isNull();

        app.clickAt(lyricPoint);
        assertThat(hitRegions.selectedTarget()).as("the click selects the lyric").isEqualTo(lyric);
        assertThat(score.elementCount(FIRST_LINE)).as("the click enters no note").isEqualTo(elementsBefore);
    }

    @Test
    void testDeleteErasesASelectedLyricAndUndoPutsItBack() {
        score.loadFixture(SongFixture.BELOW_STAFF_ANNOTATION);
        score.enterSelectMode();
        var note = SongFixture.BELOW_STAFF_ANNOTATION.at(Place.FIRST_NOTE);
        var elementsBefore = score.elementCount(FIRST_LINE);
        var before = lyrics.lyricNotationOfElement(note);
        var lyric = hitRegions.lyricTarget(note, Script.LATIN);
        app.clickAt(hitRegions.screenPointOf(FIRST_LINE, lyric));
        assertThat(hitRegions.selectedTarget()).as("the click selects the lyric").isEqualTo(lyric);

        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));
        assertThat(lyrics.lyricNotationOfElement(note)).as("Delete erases the syllable").isNotEqualTo(before);
        assertThat(score.elementCount(FIRST_LINE)).as("the note stays").isEqualTo(elementsBefore);
        assertThat(hitRegions.selectedTarget()).as("nothing is selected").isNull();

        undo.undo();
        assertThat(lyrics.lyricNotationOfElement(note)).as("Undo puts the syllable back").isEqualTo(before);
    }

    @Test
    void testSlashWithALyricSelectedStartsALineAndDrawsItsMarkAndUndoRestoresTheLine() {
        var fixture = SongFixture.LYRIC_LINE_STARTS;
        score.loadFixture(fixture);
        var cleanTitle = undo.cleanTitle();
        var before = lyrics.lineStartNotation();
        var note = fixture.at(Place.THIRD_NOTE_OF_SECOND_LINE);
        assertThat(hasLineStartMark(note)).as("the note has no mark").isFalse();
        hitRegions.selectDecoration(SECOND_LINE, hitRegions.lyricTarget(note, Script.LATIN));

        app.pressShortcut(AppDriver.actions().lineStartAction);

        assertThat(lyrics.lineStartNotation()).as("a line starts at the selected syllable, behind a barline")
            .containsExactly(before.getFirst(), "*N=five N=six | *N=seven N=eight F");
        var noteBehindBarline = new ElementLocation(SECOND_LINE, note.elementIndex() + 1);
        assertThat(hasLineStartMark(noteBehindBarline)).as("the mark is drawn in its color").isTrue();

        undo.undo();

        assertThat(lyrics.lineStartNotation()).as("one Undo restores the line").isEqualTo(before);
        assertThat(hasLineStartMark(note)).as("the mark goes").isFalse();
        undo.assertUnmodified(cleanTitle, "after Undo");
    }

    @Test
    void testSlashWithANoteSelectedStartsALineAndASecondSlashStopsIt() {
        var fixture = SongFixture.LYRIC_LINE_STARTS;
        score.loadFixture(fixture);
        var before = lyrics.lineStartNotation();
        score.selectNote(fixture.at(Place.THIRD_NOTE_OF_SECOND_LINE));

        app.pressShortcut(AppDriver.actions().lineStartAction);

        assertThat(lyrics.lineStartNotation()).as(
                "a line starts at the selected note, behind a barline")
            .containsExactly(before.getFirst(), "*N=five N=six | *N=seven N=eight F");

        app.pressShortcut(AppDriver.actions().lineStartAction);

        assertThat(lyrics.lineStartNotation()).as("the note stays selected, and its line start " +
                "goes")
            .isEqualTo(before);
    }

    @Test
    void testSlashWithALyricSelectedInNoteInputStartsALineAndASecondSlashStopsIt() {
        var fixture = SongFixture.LYRIC_LINE_STARTS;
        score.loadFixture(fixture);
        var before = lyrics.lineStartNotation();
        var lyric = hitRegions.lyricTarget(
            fixture.at(Place.THIRD_NOTE_OF_SECOND_LINE),
            Script.LATIN
        );
        score.enterEditMode();
        app.clickAt(hitRegions.screenPointOf(SECOND_LINE, lyric));
        assertThat(hitRegions.selectedTarget()).as("the click selects the lyric").isEqualTo(lyric);

        app.pressShortcut(AppDriver.actions().lineStartAction);

        assertThat(lyrics.lineStartNotation()).as(
                "a line starts at the selected lyric, behind a barline")
            .containsExactly(before.getFirst(), "*N=five N=six | *N=seven N=eight F");

        app.pressShortcut(AppDriver.actions().lineStartAction);

        assertThat(lyrics.lineStartNotation()).as(
            "the lyric stays selected, and its line start goes").isEqualTo(before);
    }

    @Test
    void testSlashWithARestSelectedStopsTheLineThatStartsThereAndASecondSlashStartsIt() {
        var fixture = SongFixture.LYRIC_LINE_START_AT_REST;
        score.loadFixture(fixture);
        var before = lyrics.lineStartNotation();
        var rest = fixture.at(Place.LINE_START_REST);
        var noteAfterRest = fixture.at(Place.NOTE_AFTER_LINE_START_REST);
        assertThat(hasLineStartMarkUnder(rest, noteAfterRest)).as("the starting rest has the mark").isTrue();
        assertThat(hasLineStartMark(noteAfterRest)).as("the syllable behind it has none").isFalse();
        score.selectNote(rest);

        app.pressShortcut(AppDriver.actions().lineStartAction);

        assertThat(lyrics.lineStartNotation()).as("the line start goes, and its barline with it")
            .containsExactly("*R N=one N=two R N=strengths R N=stretched F");
        assertThat(hasLineStartMarkUnder(oneElementBefore(rest), oneElementBefore(noteAfterRest)))
            .as("the mark goes").isFalse();

        app.pressShortcut(AppDriver.actions().lineStartAction);

        assertThat(lyrics.lineStartNotation()).as("the rest stays selected, and the line starts there again")
            .isEqualTo(before);
        assertThat(hasLineStartMarkUnder(rest, noteAfterRest)).as("the mark is back under the rest").isTrue();
    }

    private static ElementLocation oneElementBefore(ElementLocation location) {
        return new ElementLocation(location.lineIndex(), location.elementIndex() - 1);
    }

    /** Whether the color of the mark is in the space that the mark takes, left of the syllable of the note. */
    private boolean hasLineStartMark(ElementLocation note) {
        var syllable = syllableBoundsInLine(note);
        var markWidth = AppDriver.readOnEventThread(() -> ScoreDriver.scoreView().getViewScale()
            .toViewPx(new Ss(LineStartMarkLayout.REACH_LEFT_OF_CONTENT_SS))
            .sizePx());

        return hasLineStartMark(
            note.lineIndex(), new Rectangle(syllable.x - markWidth, syllable.y, markWidth, syllable.height));
    }

    /**
     * Whether the color of the mark is in the lyric row under the rest.
     *
     * @param noteWithSyllable gives the place of the lyric row
     */
    private boolean hasLineStartMarkUnder(ElementLocation rest, ElementLocation noteWithSyllable) {
        var restBounds = score.elementBoundsInLine(rest);
        var syllable = syllableBoundsInLine(noteWithSyllable);

        return hasLineStartMark(
            rest.lineIndex(), new Rectangle(restBounds.x, syllable.y, restBounds.width, syllable.height));
    }

    private Rectangle syllableBoundsInLine(ElementLocation note) {
        return hitRegions.boundsInLine(note.lineIndex(), hitRegions.lyricTarget(note, Script.LATIN));
    }

    private boolean hasLineStartMark(int lineIndex, Rectangle boundsInLine) {
        return containsColor(
            capture(score.lineComponentOf(lineIndex)), boundsInLine, ScoreColors.getLineStartMarkColor());
    }

    private boolean hasSelectionColor(int lineIndex) {
        var lineComponent = score.lineComponentOf(lineIndex);
        var image = capture(lineComponent);

        return containsColor(
            image, new Rectangle(image.getWidth(), image.getHeight()), ScoreColors.getSelectionColor());
    }

    private boolean hasSelectionColor(int lineIndex, Rectangle boundsInLine) {
        var lineComponent = score.lineComponentOf(lineIndex);

        return containsColor(capture(lineComponent), boundsInLine, ScoreColors.getSelectionColor());
    }
}
