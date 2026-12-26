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
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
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
import songscribe.engraving.StaffPosition;
import songscribe.layout.LayoutResult;
import songscribe.layout.LineLayouts;
import songscribe.layout.TrillGeometry;
import songscribe.shape.AccentShape;
import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.StaffElementFactory.note;

/** How the marks of a note clear its tie. */
class NoteAttachedStackerTest extends UnitTest {

    /** Stacking reserves a tie as chords, and a mark as a flattened outline, which lie this close to the curves. */
    private static final double STACKING_TOLERANCE_SS = 0.02;

    /** Two tied notes at {@code position}, both with their stems toward {@code stems}. */
    private record TiedPair(StaffPosition position, Direction stems) {}

    private static Stream<TiedPair> tiedPairs(IntPredicate positions, Direction stems) {
        return IntStream.rangeClosed(StaffPosition.MIN.value(), StaffPosition.MAX.value())
            .filter(positions)
            .mapToObj(position -> new TiedPair(new StaffPosition(position), stems));
    }

    /** The ends of a tie on these lines are at the centers of the noteheads, so it passes the marks of its notes. */
    static Stream<TiedPair> pairsOnOuterLines() {
        return Stream.concat(
            tiedPairs(
                position -> position <= -StaffPosition.OUTERMOST_STAFF_LINE_SP
                    && new StaffPosition(position).isOnLine(),
                Direction.DOWN),
            tiedPairs(
                position -> position >= StaffPosition.OUTERMOST_STAFF_LINE_SP
                    && new StaffPosition(position).isOnLine(),
                Direction.UP));
    }

    static Stream<TiedPair> allPairs() {
        return Stream.of(Direction.values()).flatMap(stems -> tiedPairs(position -> true, stems));
    }

    static Stream<TiedPair> pairsAboveOrOnTheTopLine() {
        return tiedPairs(position -> position <= -StaffPosition.OUTERMOST_STAFF_LINE_SP, Direction.DOWN);
    }

    /** An invariant of stacking a mark after the tie of its note: it clears the tie by its padding, and no more. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsAboveOrOnTheTopLine")
    void testAFermataRestsOnTheTieOfItsNote(TiedPair pair) {
        var fermata = new FermataAttachment();
        var result = layOutTie(pair, new ElementWrite.PutAttachment(fermata)).layout();
        var fermataRectSs = inkRectOf(result, fermata);
        var inkUnderFermata = new Area(result.tieLayouts().getFirst().inkSs());
        var inkBoundsSs = inkUnderFermata.getBounds2D();
        inkUnderFermata.intersect(new Area(new Rectangle2D.Double(
            inkBoundsSs.getMinX(), inkBoundsSs.getMinY(),
            fermataRectSs.getMaxX() - inkBoundsSs.getMinX(), inkBoundsSs.getHeight())));

        assertThat(inkUnderFermata.getBounds2D().getMinY() - fermataRectSs.getMaxY())
            .isCloseTo(NoteAttachedStacker.FERMATA_PADDING_SS, within(STACKING_TOLERANCE_SS));
    }

    /** The accent is a wedge, so its ink clears the tie and its box does not. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairsOnOuterLines")
    void testTheInkOfAnAccentClearsTheTieOfItsNoteByItsPadding(TiedPair pair) {
        var accent = new Articulation(ArticulationType.ACCENT);
        var result = layOutTie(pair, new ElementWrite.PutArticulation(accent)).layout();
        var accentRectSs = inkRectOf(result, accent);
        var tie = result.tieLayouts().getFirst();
        var wedge = AccentShape.accent();
        var wedgeBoundsSs = wedge.getBounds2D();

        assertThat(new Area(tie.inkSs()).intersects(accentRectSs)).as("the tie enters the box of the accent").isTrue();
        assertClearsByPadding(
            wedge,
            accentRectSs.getMinX() - wedgeBoundsSs.getMinX(),
            accentRectSs.getMinY() - wedgeBoundsSs.getMinY(),
            -tie.side().ySign() * NoteAttachedStacker.ACCENT_PADDING_SS,
            tie.inkSs());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("allPairs")
    void testAStaccatoClearsTheTieOfItsNoteByItsPadding(TiedPair pair) {
        var staccato = new Articulation(ArticulationType.STACCATO);
        var result = layOutTie(pair, new ElementWrite.PutArticulation(staccato)).layout();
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
    @MethodSource("pairsAboveOrOnTheTopLine")
    void testTheTrSignOfATrillClearsTheTieOfItsNoteByItsPadding(TiedPair pair) {
        var tied = layOutTie(pair, null);
        var line = tied.line();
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

    private record TiedLine(Line line, LayoutResult layout) {}

    private static TiedLine layOutTie(TiedPair pair, @Nullable ElementWrite<? super NoteElement> addMark) {
        var position = pair.position().value();
        var stem = new Stem.Forced(pair.stems());
        var anchor = note(position, stem);
        var song = buildSong(draft -> {
            draft.append(anchor);
            draft.append(note(position, stem));
            draft.line().addTie(anchor);
        });
        var line = song.getLine(0);

        if (addMark != null) {
            song.withModification(() -> line.write(anchor, addMark));
        }

        return new TiedLine(line, LineLayouts.layOut(line));
    }
}
