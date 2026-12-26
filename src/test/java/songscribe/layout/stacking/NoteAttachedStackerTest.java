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

package songscribe.layout.stacking;

import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Direction;
import songscribe.dom.ElementWrite;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.OffsetMark;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.Tie;
import songscribe.engraving.StaffPosition;
import songscribe.layout.LayoutResult;
import songscribe.layout.LineLayouts;
import songscribe.layout.ShapeProfile;
import songscribe.layout.TrillGeometry;
import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.StaffElementFactory.note;

/** How the marks of a note clear its tie, and how a trill clears the notes and the ties of its range. */
class NoteAttachedStackerTest extends UnitTest {

    private static final double STACKING_TOLERANCE_SS =
        2 * ShapeProfile.FLATNESS_SS + 2 * NoteAttachedStacker.TIE_FLATNESS_SS;

    private static final int TIED_NOTE_COUNT = 2;

    /**
     * Two tied notes at {@code position}, each with its own stem.
     *
     * @param holderIndex 0 when the first note holds the mark, and 1 when the second does
     */
    private record TiedPair(StaffPosition position, Direction firstStem, Direction secondStem, int holderIndex) {

        boolean isHeldByTheFirst() {
            return holderIndex == 0;
        }

        boolean hasBothStems(Direction stems) {
            return firstStem == stems && secondStem == stems;
        }

        boolean isAboveOrOnTheTopLineWithStemsDown() {
            return position.isAtOrAboveTopStaffLine() && hasBothStems(Direction.DOWN);
        }
    }

    private static Stream<TiedPair> allPairs() {
        return IntStream.rangeClosed(StaffPosition.MIN.value(), StaffPosition.MAX.value())
            .mapToObj(StaffPosition::new)
            .flatMap(position -> Stream.of(Direction.values())
                .flatMap(firstStem -> Stream.of(Direction.values())
                    .flatMap(secondStem -> IntStream.range(0, TIED_NOTE_COUNT)
                        .mapToObj(holderIndex -> new TiedPair(position, firstStem, secondStem, holderIndex)))));
    }

    /**
     * The ends of a tie on these lines are at the centers of the noteheads, so it passes the marks of its notes.
     * Its first note holds the mark, because the tie rises under the tip of an accent there.
     */
    static Stream<TiedPair> pairsOnOuterLines() {
        return allPairs()
            .filter(TiedPair::isHeldByTheFirst)
            .filter(pair -> pair.position().isOnLine())
            .filter(pair -> pair.isAboveOrOnTheTopLineWithStemsDown()
                || (pair.position().isAtOrBelowBottomStaffLine() && pair.hasBothStems(Direction.UP)));
    }

    static Stream<TiedPair> pairsAboveOrOnTheTopLine() {
        return allPairs().filter(TiedPair::isAboveOrOnTheTopLineWithStemsDown);
    }

    static Stream<TiedPair> pairsForATrill() {
        return pairsAboveOrOnTheTopLine().filter(TiedPair::isHeldByTheFirst);
    }

    /** The pairs whose articulation and tie are on one side of the notes. */
    static Stream<TiedPair> pairsForAnArticulation() {
        return allPairs().filter(pair -> {
            var tied = tiedNotes(pair);

            return tied.holder().articulationDirection() == tied.tie().arcDirection();
        });
    }

    /** The pairs whose tie is above the notes and reaches under the fermata, less those where it rests on the tie. */
    static Stream<TiedPair> pairsWhoseTieReachesUnderAFermata() {
        return allPairs()
            .filter(pair -> !pair.isAboveOrOnTheTopLineWithStemsDown())
            .filter(pair -> tiedNotes(pair).tie().arcDirection().isUp())
            .filter(pair -> !FermataOverTie.layOut(pair).tieBoundsUnderFermataSs().isEmpty());
    }

    /** @param tieBoundsUnderFermataSs the box of the ink of the tie under the X range of the fermata */
    private record FermataOverTie(Rectangle2D fermataRectSs, Rectangle2D tieBoundsUnderFermataSs) {

        static FermataOverTie layOut(TiedPair pair) {
            var fermata = new FermataAttachment();
            var result = layOutTie(pair, new ElementWrite.PutAttachment(fermata));
            var fermataRectSs = inkRectOf(result, fermata);
            var tieInkSs = result.tieLayouts().getFirst().inkSs();
            var tieBoundsSs = tieInkSs.getBounds2D();
            var inkUnderFermata = new Area(tieInkSs);
            inkUnderFermata.intersect(new Area(new Rectangle2D.Double(
                fermataRectSs.getMinX(), tieBoundsSs.getMinY(),
                fermataRectSs.getWidth(), tieBoundsSs.getHeight())));

            return new FermataOverTie(fermataRectSs, inkUnderFermata.getBounds2D());
        }

        double gapSs() {
            return tieBoundsUnderFermataSs.getMinY() - fermataRectSs.getMaxY();
        }
    }

    /** Nothing but the tie holds the fermata out: no stem points up, and the notes are not inside the staff. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsAboveOrOnTheTopLine")
    void testAFermataRestsOnTheTieOfItsNote(TiedPair pair) {
        assertThat(FermataOverTie.layOut(pair).gapSs())
            .isCloseTo(NoteAttachedStacker.FERMATA_PADDING_SS, within(STACKING_TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsWhoseTieReachesUnderAFermata")
    void testAFermataClearsTheTieOfItsNoteByItsPadding(TiedPair pair) {
        assertThat(FermataOverTie.layOut(pair).gapSs())
            .isGreaterThanOrEqualTo(NoteAttachedStacker.FERMATA_PADDING_SS - STACKING_TOLERANCE_SS);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsForAnArticulation")
    void testTheInkOfAnAccentClearsTheTieOfItsNoteByItsPadding(TiedPair pair) {
        var accent = new Articulation(ArticulationType.ACCENT);
        var result = layOutTie(pair, new ElementWrite.PutArticulation(accent));
        var accentRectSs = inkRectOf(result, accent);
        var tie = result.tieLayouts().getFirst();
        // The pairs are those where the articulation is on the side of the tie.
        var side = tie.side();
        var ink = ArticulationType.ACCENT.ink();
        var inkBoundsSs = ink.boundsSs(side);

        assertClearsByPadding(
            ink.outlineSs(side),
            accentRectSs.getMinX() - inkBoundsSs.leftSs(),
            accentRectSs.getMinY() - inkBoundsSs.topSs(),
            -side.ySign() * NoteAttachedStacker.ACCENT_PADDING_SS,
            tie.inkSs());
    }

    /** The accent is a wedge, so its ink clears the tie and its box does not. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsOnOuterLines")
    void testATieEntersTheBoxOfTheAccentThatClearsIt(TiedPair pair) {
        var accent = new Articulation(ArticulationType.ACCENT);
        var result = layOutTie(pair, new ElementWrite.PutArticulation(accent));

        assertThat(new Area(result.tieLayouts().getFirst().inkSs()).intersects(inkRectOf(result, accent))).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsForAnArticulation")
    void testAStaccatoClearsTheTieOfItsNoteByItsPadding(TiedPair pair) {
        var staccato = new Articulation(ArticulationType.STACCATO);
        var result = layOutTie(pair, new ElementWrite.PutArticulation(staccato));
        var staccatoRectSs = inkRectOf(result, staccato);
        var tie = result.tieLayouts().getFirst();
        // The dot is round, so the room around it is a wider circle.
        var reachSs = staccatoRectSs.getWidth() / 2
            + NoteAttachedStacker.STACCATO_PADDING_SS - STACKING_TOLERANCE_SS;
        var overlap = new Area(tie.inkSs());
        overlap.intersect(new Area(new Ellipse2D.Double(
            staccatoRectSs.getCenterX() - reachSs, staccatoRectSs.getCenterY() - reachSs,
            2 * reachSs, 2 * reachSs)));

        assertThat(overlap.isEmpty()).as("the tie keeps the padding from the dot").isTrue();
    }

    /** A trill stands above the staff only, so the pairs are those whose tie is above the notes. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsForATrill")
    void testTheTrSignOfATrillClearsTheTieOfItsNoteByItsPadding(TiedPair pair) {
        var line = tiedNotes(pair).line();
        var trill = addInEdit(line.getSong(), () -> trillOver(line, new ElementRange(0, 1)));
        var result = LineLayouts.layOut(line);
        var trillRectSs = inkRectOf(result, trill);
        var glyph = BravuraFont.glyphOutline(SMuFLGlyph.ORNAMENT_TRILL);
        var glyphBoundsSs = glyph.getBounds2D();
        var glyphLeftSs = TrillGeometry.glyphLeftXSs(result.requireElementColumn(line.getElement(0)));
        var tieInk = result.tieLayouts().getFirst().inkSs();

        assertReachesUnder(
            tieInk,
            new Rectangle2D.Double(glyphLeftSs, 0, glyphBoundsSs.getWidth(), glyphBoundsSs.getHeight()));
        assertClearsByPadding(
            glyph,
            glyphLeftSs - glyphBoundsSs.getMinX(),
            trillRectSs.getMaxY() - glyphBoundsSs.getMaxY(),
            NoteAttachedStacker.TRILL_SCRIPT_PADDING_SS,
            tieInk);
    }

    /**
     * Three notes above the staff, under one trill.
     *
     * @param tiedToNext the indexes of the notes that are tied to the note after them
     */
    private record TrilledNotes(String description, List<Integer> positions, List<Integer> tiedToNext) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<TrilledNotes> trilledNotes() {
        return Stream.of(
            new TrilledNotes("the highest note first", List.of(-9, -6, -6), List.of()),
            new TrilledNotes("the highest note in the middle", List.of(-6, -9, -6), List.of()),
            new TrilledNotes("the highest note last", List.of(-6, -6, -9), List.of()),
            new TrilledNotes("the later two notes tied and higher", List.of(-6, -9, -9), List.of(1)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("trilledNotes")
    void testATrillStandsAboveEveryNoteAndTieOfItsRange(TrilledNotes trilled) {
        var notes = trilled.positions().stream().map(position -> note(position)).toList();
        var song = buildSong(draft -> {
            notes.forEach(draft::append);
            trilled.tiedToNext().forEach(index -> draft.line().addTie(notes.get(index)));
        });
        var line = song.getLine(0);
        var trill = addInEdit(song, () -> trillOver(line, new ElementRange(0, notes.size() - 1)));

        var result = LineLayouts.layOut(line);
        var trillBottomSs = inkRectOf(result, trill).getMaxY();

        assertThat(notes).allSatisfy(note -> assertThat(trillBottomSs)
            .isLessThan(note.getStaffPosition().toSs() + note.getType().getNoteheadTopOffsetSs()));
        assertThat(result.tieLayouts())
            .hasSameSizeAs(trilled.tiedToNext())
            .allSatisfy(tie -> assertThat(trillBottomSs).isLessThan(tie.inkSs().getBounds2D().getMinY()));
    }

    private static void assertReachesUnder(Shape tieInkSs, Rectangle2D markRectSs) {
        var tieBoundsSs = tieInkSs.getBounds2D();

        assertThat(tieBoundsSs.getMinX() < markRectSs.getMaxX() && markRectSs.getMinX() < tieBoundsSs.getMaxX())
            .as("the fixture reaches the case only if the tie passes under the mark")
            .isTrue();
    }

    /**
     * Fails unless {@code mark}, moved to where it stands and then by its padding toward the tie, is
     * still clear of the tie.
     *
     * @param paddingTowardTieSs the padding, signed toward the tie
     */
    private static void assertClearsByPadding(
        Shape mark, double xSs, double ySs, double paddingTowardTieSs, Shape tieInkSs) {

        var shortOfPaddingSs = paddingTowardTieSs - Math.signum(paddingTowardTieSs) * STACKING_TOLERANCE_SS;
        var overlap = new Area(tieInkSs);
        overlap.intersect(new Area(
            AffineTransform.getTranslateInstance(xSs, ySs + shortOfPaddingSs).createTransformedShape(mark)));

        assertThat(overlap.isEmpty()).as("a mark moved by its padding toward the tie still clears it").isTrue();
    }

    private static Rectangle2D inkRectOf(LayoutResult result, OffsetMark mark) {
        return result.decorationLayouts().requireDecorationLayout(mark).inkRectSs();
    }

    /** @param holder the note that holds the mark */
    private record TiedNotes(Line line, NoteElement holder, Tie tie) {}

    private static TiedNotes tiedNotes(TiedPair pair) {
        var position = pair.position().value();
        var first = note(position, new Stem.Forced(pair.firstStem()));
        var second = note(position, new Stem.Forced(pair.secondStem()));
        var line = buildSong(draft -> {
            draft.append(first);
            draft.append(second);
            draft.line().addTie(first);
        }).getLine(0);
        var tie = first.tie();
        assertThat(tie).isNotNull();

        return new TiedNotes(line, pair.isHeldByTheFirst() ? first : second, tie);
    }

    private static LayoutResult layOutTie(TiedPair pair, ElementWrite<? super NoteElement> addMark) {
        var tied = tiedNotes(pair);
        var line = tied.line();
        line.getSong().withModification(() -> line.write(tied.holder(), addMark));

        return LineLayouts.layOut(line);
    }
}
