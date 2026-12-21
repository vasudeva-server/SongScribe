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

package songscribe.layout;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Beam;
import songscribe.dom.Direction;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.dom.UserOffset;
import songscribe.engraving.Staff;
import songscribe.hit.HitRegistry;

/**
 * Immutable result of the layout engine containing all positioned elements for rendering, in
 * staff-space units. The {@link DecorationLayouts} it carries is written only by the stacking pass
 * that precedes construction. Use {@link Builder} to create instances.
 */
public final class LayoutResult {

    private final ColumnsByElement elementColumns;
    private final Map<Beam, BeamLayout> beamLayouts;
    private final Map<StaffElement, StemLayout> allStemLayouts;
    private final List<TieLayout> tieLayouts;
    private final DecorationLayouts decorationLayouts;
    private final Map<StaffElement, SlideLayout> slideLayouts;
    private final StaffHeader staffHeader;
    private final double contentAboveStaffSs;
    private final double contentBelowStaffSs;
    private final double markDepthBelowLyricsSs;

    /** 0, the middle staff line, when the line holds no annotation. */
    private final double lowestSquiggleYSs;

    private final Script script;
    private final LyricRowGeometry lyricRowGeometry;
    private final Map<StaffElement, List<LyricBoxLayout>> lyricBoxes;
    private final Map<StaffElement, LyricBoxLayout> lyricPlaceholders;
    private final List<LyricConnectorLayout> lyricConnectors;
    private final LyricLayoutBuilder.EnteringMark lyricMarkIntoNextLine;
    private final boolean overflowsStaffWidth;
    private final HitRegistry hitRegistry;
    private final LayoutHitTester hitTester;

    private LayoutResult(Builder builder) {
        elementColumns = builder.elementColumns;
        beamLayouts = Map.copyOf(builder.beamLayouts);

        var mergedStems = new HashMap<>(builder.stemLayouts);

        for (var beamLayout : builder.beamLayouts.values()) {
            mergedStems.putAll(beamLayout.stems());
        }

        allStemLayouts = Map.copyOf(mergedStems);
        tieLayouts = builder.tieLayouts.stream().sorted(TieLayout.LINE_ORDER).toList();
        decorationLayouts = builder.decorationLayouts.build();
        lowestSquiggleYSs = decorationLayouts.getDecorationLayoutsByType(AnnotationAttachment.class).stream()
            .mapToDouble(entry -> entry.getValue().lowestYSs() + AnnotationSquiggle.depthBelowBaselineSs())
            .max()
            .orElse(0);
        slideLayouts = Map.copyOf(builder.slideLayouts);
        staffHeader = builder.staffHeader;
        contentAboveStaffSs = builder.contentAboveStaffSs;
        contentBelowStaffSs = builder.contentBelowStaffSs;
        markDepthBelowLyricsSs = builder.markDepthBelowLyricsSs;
        script = builder.script;
        lyricRowGeometry = builder.lyricRowGeometry;
        var copiedBoxes = new HashMap<StaffElement, List<LyricBoxLayout>>(builder.lyricBoxes.size() * 2);

        for (var entry : builder.lyricBoxes.entrySet()) {
            copiedBoxes.put(entry.getKey(), List.copyOf(entry.getValue()));
        }

        lyricBoxes = Collections.unmodifiableMap(copiedBoxes);
        lyricPlaceholders = Map.copyOf(builder.lyricPlaceholders);
        lyricConnectors = List.copyOf(builder.lyricConnectors);
        lyricMarkIntoNextLine = builder.lyricMarkIntoNextLine;
        overflowsStaffWidth = builder.overflowsStaffWidth;
        // The registry is built from a finished result and attached with withHitRegistry, so a
        // freshly built one has nothing clickable yet.
        hitRegistry = HitRegistry.EMPTY;
        hitTester = new LayoutHitTester(this);
    }

    private LayoutResult(LayoutResult source, HitRegistry hitRegistry) {
        elementColumns = source.elementColumns;
        beamLayouts = source.beamLayouts;
        allStemLayouts = source.allStemLayouts;
        tieLayouts = source.tieLayouts;
        decorationLayouts = source.decorationLayouts;
        lowestSquiggleYSs = source.lowestSquiggleYSs;
        slideLayouts = source.slideLayouts;
        staffHeader = source.staffHeader;
        contentAboveStaffSs = source.contentAboveStaffSs;
        contentBelowStaffSs = source.contentBelowStaffSs;
        markDepthBelowLyricsSs = source.markDepthBelowLyricsSs;
        script = source.script;
        lyricRowGeometry = source.lyricRowGeometry;
        lyricBoxes = source.lyricBoxes;
        lyricPlaceholders = source.lyricPlaceholders;
        lyricConnectors = source.lyricConnectors;
        lyricMarkIntoNextLine = source.lyricMarkIntoNextLine;
        overflowsStaffWidth = source.overflowsStaffWidth;
        this.hitRegistry = hitRegistry;
        // The copy answers hit tests against itself, not against source.
        hitTester = new LayoutHitTester(this);
    }

    /**
     * The hit registry is computed last, so it is attached to a built result without laying the
     * line out, or copying its maps, a second time.
     */
    LayoutResult withHitRegistry(HitRegistry hitRegistry) {
        return new LayoutResult(this, hitRegistry);
    }

    /**
     * @return null if the element was not laid out
     */
    public @Nullable ElementColumn getElementColumn(StaffElement element) {
        return elementColumns.find(element);
    }

    /**
     * @param element an element of the line this result lays out
     */
    public ElementColumn requireElementColumn(StaffElement element) {
        return elementColumns.require(element);
    }

    /**
     * @param element an element of the line this result lays out
     */
    public double getElementXSs(StaffElement element) {
        return elementColumns.require(element).getXSs();
    }

    /**
     * @param element an element this result laid out
     * @return a new rectangle in the hit registry's line-local, midline-relative staff spaces
     */
    public Rectangle2D.Double elementHitRectSs(StaffElement element) {
        return ElementHitGeometry.elementHitRectSs(getElementXSs(element), element);
    }

    /**
     * @return null if not computed
     */
    public @Nullable BeamLayout getBeamLayout(Beam beam) {
        return beamLayouts.get(beam);
    }

    /**
     * @return null for an element with no stem, and for a note that is not an element of the line,
     *     such as the insertion preview; every stemmed note of the line has one
     */
    public @Nullable StemLayout getStemLayout(StaffElement element) {
        return allStemLayouts.get(element);
    }

    /**
     * @return the tie layouts, in {@link TieLayout#LINE_ORDER}; unmodifiable
     */
    public List<TieLayout> tieLayouts() {
        return tieLayouts;
    }

    /**
     * Null when the note owns no slide, or when the slide has no drawable geometry — a connecting
     * glissando too short to render.
     */
    public @Nullable SlideLayout getSlideLayout(StaffElement note) {
        return slideLayouts.get(note);
    }

    public DecorationLayouts decorationLayouts() {
        return decorationLayouts;
    }

    /**
     * @return {@link HitRegistry#EMPTY} if nothing on the line is clickable
     */
    public HitRegistry getHitRegistry() {
        return hitRegistry;
    }

    public StaffHeader staffHeader() {
        return staffHeader;
    }

    /**
     * Unfloored: a line with nothing above its staff returns 0. A <em>spacing</em> value, not the
     * staff's position; for that use {@link #staffTopYSsInLine}.
     */
    public double getContentAboveStaffSs() {
        return contentAboveStaffSs;
    }

    /**
     * Unfloored: a line with nothing below its staff returns 0. A <em>spacing</em> value, not the
     * lyric anchor: the row is placed by {@link LyricRowGeometry#baselineBelowStaffSs} instead.
     */
    public double getContentBelowStaffSs() {
        return contentBelowStaffSs;
    }

    public double aboveMidlineSs() {
        return Staff.STAFF_HALF_SS + contentAboveStaffSs;
    }

    /** Reaches the bottom of the lyric band, and past it the lowest mark under it. */
    public double belowMidlineSs() {
        return Staff.STAFF_HALF_SS
            + lyricRowGeometry.bandBottomBelowStaffSs(contentBelowStaffSs)
            + markDepthBelowLyricsSs;
    }

    /** Covers only this line's own content; the gap to the next line belongs to the parent layout manager. */
    public double lineHeightSs() {
        return aboveMidlineSs() + belowMidlineSs();
    }

    /**
     * The floored counterpart of {@link #aboveMidlineSs}, which drives component bounds and the
     * staff's placement within them. A consumer of a line's geometry uses the painted pair and a
     * consumer of the gap between two lines' content uses the measured pair; mixing them puts the
     * staff at a different offset than the layout manager reserved for it, which draws the line
     * clear of its own bounds.
     */
    public double paintAboveMidlineSs() {
        return Math.max(aboveMidlineSs(), LineSpacing.MIN_ABOVE_MIDLINE_SS);
    }

    /**
     * The floored counterpart of {@link #belowMidlineSs}; see {@link #paintAboveMidlineSs}. It
     * also holds the {@link AnnotationSquiggle} under the lowest annotation, with or without a lint
     * finding, so a finding never moves the score and the squiggle is not clipped.
     */
    public double paintBelowMidlineSs() {
        return Math.max(Math.max(belowMidlineSs(), lowestSquiggleYSs), LineSpacing.MIN_BELOW_MIDLINE_SS);
    }

    /** The height its bounds need for nothing it draws to be clipped; use this for sizing, not {@link #lineHeightSs}. */
    public Ss paintLineHeightSs() {
        return new Ss(paintAboveMidlineSs() + paintBelowMidlineSs());
    }

    /**
     * Derived from {@link #paintAboveMidlineSs}, not from {@code contentAboveStaffSs}: this is a
     * <em>geometry</em> query, and {@code LineComponent} draws the staff at the painted midline.
     */
    public double staffTopYSsInLine() {
        return paintAboveMidlineSs() - Staff.STAFF_HALF_SS;
    }

    /** Anchored on the painted midline for the reason given in {@link #staffTopYSsInLine}. */
    public double staffBottomYSsInLine() {
        return paintAboveMidlineSs() + Staff.STAFF_HALF_SS;
    }

    /**
     * Driven by this line's own below-staff content, so lyrics hug each line individually. One row
     * per line, not per script: whichever script is active sits on this baseline.
     */
    public double lyricBaselineYSsInLine() {
        return staffBottomYSsInLine() + lyricRowGeometry.baselineBelowStaffSs(contentBelowStaffSs);
    }

    /** The one script whose lyrics this line is laid out for. */
    public Script script() {
        return script;
    }

    /** At most one, for {@link #script()}. */
    public List<LyricBoxLayout> getLyricBoxes(StaffElement element) {
        var boxes = lyricBoxes.get(element);
        return boxes != null ? boxes : List.of();
    }

    /**
     * The placeholder takes no space.
     *
     * @return null when the element has a syllable or cannot bear one
     */
    public @Nullable LyricBoxLayout getLyricPlaceholder(StaffElement element) {
        return lyricPlaceholders.get(element);
    }

    /**
     * @param box a syllable box ({@link #getLyricBoxes}) or a placeholder box
     *            ({@link #getLyricPlaceholder}) of this result
     * @return a new rectangle in the hit registry's line-local, midline-relative staff spaces
     */
    public Rectangle2D lyricBoxRectSs(LyricBoxLayout box) {
        // The lyric boxes are the one geometry source in line-top origin. paintAboveMidlineSs()
        // is the distance from the top of the line's component to the staff midline, so
        // subtracting it puts the row in the midline-relative space every other region uses.
        var rowTopYSs = lyricAreaBaseYSs() - paintAboveMidlineSs();
        return new Rectangle2D.Double(box.xSs(), rowTopYSs, box.widthSs(), lyricRowGeometry.lyricBoxHeightSs());
    }

    /**
     * The maximum rather than the last column's edge: a wide trailing extent anywhere in the chain
     * still has to be cleared. The renderer and the hit test place the cautionary key signature
     * past it and must agree to the pixel.
     *
     * @return the rightmost solved column edge, or 0 when the chain holds no columns
     */
    public double contentRightEdgeSs() {
        return elementColumns.columns().stream()
            .mapToDouble(ElementColumn::getRightEdgeXSs)
            .max()
            .orElse(0);
    }

    public @Nullable Line hitTestHeaderKeyEdit(double mouseXSs, Line line) {
        return hitTester.hitTestHeaderKeyEdit(mouseXSs, line);
    }

    public @Nullable Line hitTestCautionaryKeyEdit(double mouseXSs, Line line) {
        return hitTester.hitTestCautionaryKeyEdit(mouseXSs, line);
    }

    public @Nullable KeyChangeElement hitTestMidLineKeyEdit(double mouseXSs, Line line) {
        return hitTester.hitTestMidLineKeyEdit(mouseXSs, line);
    }

    // Built on staffBottomYSsInLine() so the hit-test row rides the same painted frame as the
    // baseline LyricTextRenderer draws at. Anchoring this on contentAboveStaffSs would put the
    // clickable row above the visible text on any line short enough to hit the floor.
    private double lyricAreaBaseYSs() {
        return staffBottomYSsInLine() + lyricRowGeometry.rowTopBelowStaffSs(contentBelowStaffSs);
    }

    /** The Y is the line's single lyric baseline. */
    public LyricAnchor getLyricAnchor(StaffElement element) {
        var boxes = getLyricBoxes(element);
        var baselineYSs = lyricBaselineYSsInLine();

        if (!boxes.isEmpty()) {
            var box = boxes.getFirst();
            var centerXSs = box.xSs() + box.widthSs() / 2.0;
            return new LyricAnchor(new Ss(centerXSs), new Ss(baselineYSs));
        }

        var centerXSs = requireElementColumn(element).getNoteheadCenterXSs();
        return new LyricAnchor(new Ss(centerXSs), new Ss(baselineYSs));
    }

    public List<LyricConnectorLayout> getLyricConnectors() {
        return lyricConnectors;
    }

    public LyricLayoutBuilder.EnteringMark getLyricMarkIntoNextLine() {
        return lyricMarkIntoNextLine;
    }

    /**
     * True when this line's content could not fit the staff width even with every gap compressed
     * to its collision floor. The columns were placed on those floors, and the tail runs past the
     * staff, where the component's bounds clip it.
     */
    public boolean overflowsStaffWidth() {
        return overflowsStaffWidth;
    }

    /**
     * @return {@code null} when no element's glyph body contains the X
     */
    public @Nullable Integer findElementAtXSs(double mouseXSs, Line line) {
        return hitTester.findElementAtXSs(mouseXSs, line);
    }

    public int findInsertionIndex(double mouseXSs, Line line) {
        return hitTester.findInsertionIndex(mouseXSs, line);
    }

    public double calculateInsertionXSs(
        int insertionIndex,
        double mouseXSs,
        StaffElement previewElement,
        Line line,
        boolean betweenElementsOnly) {

        return hitTester.calculateInsertionXSs(
            insertionIndex, mouseXSs, previewElement, line, betweenElementsOnly);
    }

    public static Builder builder(
        StaffHeader staffHeader, LyricMeasurement lyricMeasurement, ColumnsByElement elementColumns) {
        return new Builder(staffHeader, lyricMeasurement, elementColumns);
    }

    @Override
    public String toString() {
        return String.format(
            "LayoutResult{columns=%d, decorations=%d, hitRegions=%d, contentAbove=%.1f, contentBelow=%.1f}",
            elementColumns.size(),
            decorationLayouts.size(),
            hitRegistry.regions().size(),
            contentAboveStaffSs,
            contentBelowStaffSs
        );
    }

    /**
     * A stem's two ends, Y down in staff spaces from the middle line. The end at the notehead lies
     * at the notehead's center. For a member of a beamed group, the tip lies on the beam's outer
     * edge at the member's column. For any other stem, the tip lies the standard stem length from
     * the notehead's center, extended until it reaches the middle line when the stem points toward
     * it, and shortened when the stem is forced against its natural direction; a grace stem keeps
     * the grace length. The renderer draws the stem to these ends, pulling only a beamed stem's tip
     * back inside its beam.
     *
     * @param frenchShorteningLevels Number of beam levels (not staff spaces) the <em>drawn</em> stem
     *                   stops short of the outer beam under French beaming; 0 for unbeamed notes. See
     *                   {@link BeamMath#frenchBeamShortening}. The stored tip is unaffected.
     */
    public record StemLayout(double topYSs, double bottomYSs, int frenchShorteningLevels) {

        /**
         * @param direction the stem's own direction
         * @return the end away from the notehead
         */
        public double tipYSs(Direction direction) {
            return direction.isUp() ? topYSs : bottomYSs;
        }
    }

    /**
     * @param direction  The direction every stem of the group points ({@link Beam#direction()})
     * @param thickeningSs Extra beam thickness from the {@code 1/cos(angle)} raster correction (ss);
     *                   added symmetrically to the nominal {@code BEAM_DEPTH}
     */
    public record BeamLayout(
        BeamLine line,
        Direction direction,
        double thickeningSs,
        Map<StaffElement, StemLayout> stems) {}

    /**
     * The outer edge of a beam group's outermost beam: a straight line in layout space, Y-down
     * positive. Each member's stem ends on it at the stem's center.
     *
     * @param originXSs the beam's left end, the outer edge of its first stem
     * @param slope     the line's Y-down rise per unit of X (dimensionless)
     */
    public record BeamLine(double originXSs, double originYSs, double slope) {

        public double yAtSs(double xSs) {
            return originYSs + slope * (xSs - originXSs);
        }
    }

    /**
     * The outer and inner curves form a filled lens when rendered as a closed path: the outer cubic
     * from start to end, then the inner in reverse. A half running off an edge of the line is a
     * complete arc over its own width that returns to the baseline at the edge.
     */
    public record TieLayout(
        Line.TiePlacement placement,
        double startXSs, double startYSs,
        double endXSs, double endYSs,
        double cp1XSs, double cp1YSs,
        double cp2XSs, double cp2YSs,
        double innerCp1XSs, double innerCp1YSs,
        double innerCp2XSs, double innerCp2YSs) {

        /** The order {@link Line#ownedTies} lists them. */
        public static final Comparator<TieLayout> LINE_ORDER = Comparator
            .<TieLayout>comparingInt(layout -> layout.placement().range().begin())
            .thenComparing(layout -> layout.placement().holdsAnchor());
    }

    /**
     * Exactly one component is ever populated: a note owns at most one slide.
     *
     * @param glissando  the connecting glissando's endpoints, or null when the note owns a fall
     * @param fallBounds the fall glyph's axis-aligned drawn rect, or null when the note owns a
     *                   glissando
     */
    public record SlideLayout(
        SlideGeometry.@Nullable Endpoints glissando,
        Rectangle2D.@Nullable Double fallBounds) {

        public static SlideLayout ofGlissando(SlideGeometry.Endpoints endpoints) {
            return new SlideLayout(endpoints, null);
        }

        public static SlideLayout ofFall(Rectangle2D.Double bounds) {
            return new SlideLayout(null, bounds);
        }
    }

    /**
     * Positioned bounds of a single decoration. Each kind is its own member, recorded
     * and read back through the typed entries of {@link DecorationLayouts.Builder}, so a reader
     * never has to ask which member it holds.
     */
    public sealed interface DecorationLayout
        permits DecorationLayout.Plain, DecorationLayout.Typeset, DecorationLayout.Sloped,
                DecorationLayout.Volta {

        double xSs();

        double ySs();

        double widthSs();

        double heightSs();

        double marginSs();

        /**
         * The drawn box of the decoration, with nothing added. For a {@link Sloped} tuplet bracket
         * the box does not follow the tilt.
         */
        default Rectangle2D.Double inkRectSs() {
            return new Rectangle2D.Double(xSs(), ySs(), widthSs(), heightSs());
        }

        default double highestYSs() {
            return ySs();
        }

        default double lowestYSs() {
            return ySs() + heightSs();
        }

        /**
         * Each member implements this itself, so a component added to one of them cannot be
         * silently dropped here and make a nudged decoration vanish from the score.
         */
        DecorationLayout shiftedBy(UserOffset offset);

        record Plain(
            double xSs,
            double ySs,
            double widthSs,
            double heightSs,
            double marginSs) implements DecorationLayout {

            @Override
            public Plain shiftedBy(UserOffset offset) {
                return new Plain(xSs + offset.xSs().value(), ySs + offset.ySs().value(), widthSs, heightSs, marginSs);
            }
        }

        /**
         * The bounds are the content's own, so the box hit testing and vertical stacking measured is
         * the box the renderer draws into.
         *
         * @param <C> the kind of content laid out
         */
        record Typeset<C extends DecorationContent>(
            double xSs,
            double ySs,
            double widthSs,
            double heightSs,
            double marginSs,
            C content) implements DecorationLayout {

            public static <C extends DecorationContent> Typeset<C> of(Plain placed, C content) {
                return new Typeset<>(
                    placed.xSs(), placed.ySs(), placed.widthSs(), placed.heightSs(),
                    placed.marginSs(), content);
            }

            @Override
            public Typeset<C> shiftedBy(UserOffset offset) {
                return new Typeset<>(
                    xSs + offset.xSs().value(), ySs + offset.ySs().value(), widthSs, heightSs, marginSs, content);
            }
        }

        /** {@code dySs} is the bracket line's rise over {@code widthSs}, from {@code xSs}; negative means an ascending contour. */
        record Sloped(
            double xSs,
            double ySs,
            double dySs,
            double widthSs,
            double heightSs,
            double marginSs) implements DecorationLayout {

            /** The slope holds past both ends, so an X outside the run extrapolates it. */
            public double topYAtSs(double xSs) {
                // widthSs is always positive: the stacker floors it at TupletGeometry.MIN_SPAN_WIDTH_SS.
                return ySs + dySs / widthSs * (xSs - this.xSs);
            }

            @Override
            public double highestYSs() {
                return Math.min(ySs, ySs + dySs);
            }

            @Override
            public double lowestYSs() {
                return Math.max(ySs, ySs + dySs) + heightSs;
            }

            @Override
            public Sloped shiftedBy(UserOffset offset) {
                return new Sloped(
                    xSs + offset.xSs().value(), ySs + offset.ySs().value(), dySs, widthSs, heightSs, marginSs);
            }
        }

        /**
         * The brackets are layout output, derived from the columns of the line they were laid out
         * on, so they live here rather than on the ending. The horizontal bounds are the outer
         * edges of the brackets' ink, so they are derived from the pair rather than stored beside it.
         *
         * @param brackets the ending's two brackets, in the line's layout space
         */
        record Volta(
            double ySs,
            double heightSs,
            double marginSs,
            BracketRange.Pair brackets) implements DecorationLayout {

            /**
             * @param placed only its Y, height and margin are carried, because the horizontal bounds
             *               are the outer edges of the brackets' ink
             */
            public static Volta of(Plain placed, BracketRange.Pair brackets) {
                return new Volta(placed.ySs(), placed.heightSs(), placed.marginSs(), brackets);
            }

            @Override
            public double xSs() {
                return brackets.first().x1Ss() - EndingBracketGeometry.HALF_STROKE_SS;
            }

            @Override
            public double widthSs() {
                return brackets.second().x2Ss() + EndingBracketGeometry.HALF_STROKE_SS - xSs();
            }

            @Override
            public Volta shiftedBy(UserOffset offset) {
                return new Volta(ySs + offset.ySs().value(), heightSs, marginSs, brackets.shiftedBy(offset.xSs().value()));
            }
        }
    }

    public record LyricAnchor(Ss centerXSs, Ss baselineYSs) {}

    /**
     * Builder for creating {@link LayoutResult} instances incrementally. The staff header, the
     * lyric measurement and the line's columns are taken at construction, so a builder cannot exist without
     * them.
     */
    public static final class Builder {

        private final ColumnsByElement elementColumns;
        private final Map<Beam, BeamLayout> beamLayouts;
        private final Map<StaffElement, StemLayout> stemLayouts;
        private final List<TieLayout> tieLayouts;
        private final DecorationLayouts.Builder decorationLayouts;
        private final Map<StaffElement, SlideLayout> slideLayouts;
        private final StaffHeader staffHeader;
        private double contentAboveStaffSs = 0;
        private double contentBelowStaffSs = 0;
        private double markDepthBelowLyricsSs = 0;
        private final Script script;
        private final LyricRowGeometry lyricRowGeometry;
        private final Map<StaffElement, List<LyricBoxLayout>> lyricBoxes;
        private final Map<StaffElement, LyricBoxLayout> lyricPlaceholders;
        private final List<LyricConnectorLayout> lyricConnectors;
        private LyricLayoutBuilder.EnteringMark lyricMarkIntoNextLine = LyricLayoutBuilder.EnteringMark.NONE;
        private boolean overflowsStaffWidth = false;

        Builder(StaffHeader staffHeader, LyricMeasurement lyricMeasurement, ColumnsByElement elementColumns) {
            this.staffHeader = staffHeader;
            script = lyricMeasurement.script();
            lyricRowGeometry = lyricMeasurement.metrics().rowGeometry();
            this.elementColumns = elementColumns;
            beamLayouts = new HashMap<>();
            stemLayouts = new HashMap<>();
            tieLayouts = new ArrayList<>();
            decorationLayouts = new DecorationLayouts.Builder();
            slideLayouts = new HashMap<>();
            lyricBoxes = new HashMap<>();
            lyricPlaceholders = new HashMap<>();
            lyricConnectors = new ArrayList<>();
        }

        public ColumnsByElement columnsByElement() {
            return elementColumns;
        }

        /**
         * @param contentAboveStaffSs the true extent of this line's content above the staff top;
         *                            not the staff top's Y position within the line
         */
        public Builder setContentAboveStaffSs(double contentAboveStaffSs) {
            this.contentAboveStaffSs = contentAboveStaffSs;
            return this;
        }

        /**
         * Must never be negative: 0 means nothing below the staff, which places the lyric row by
         * {@link LineSpacing#EMPTY_BELOW_STAFF_LYRIC_INSET_SS} instead.
         */
        public Builder setContentBelowStaffSs(double contentBelowStaffSs) {
            this.contentBelowStaffSs = contentBelowStaffSs;
            return this;
        }

        public Builder setMarkDepthBelowLyricsSs(double markDepthBelowLyricsSs) {
            this.markDepthBelowLyricsSs = markDepthBelowLyricsSs;
            return this;
        }

        public LyricRowGeometry lyricRowGeometry() {
            return lyricRowGeometry;
        }

        public Builder addLyricBox(StaffElement element, LyricBoxLayout box) {
            lyricBoxes.computeIfAbsent(element, e -> new ArrayList<>()).add(box);
            return this;
        }

        public Builder addLyricPlaceholder(StaffElement element, LyricBoxLayout placeholder) {
            lyricPlaceholders.put(element, placeholder);
            return this;
        }

        public Builder addLyricConnector(LyricConnectorLayout connector) {
            lyricConnectors.add(connector);
            return this;
        }

        public Builder setLyricMarkIntoNextLine(LyricLayoutBuilder.EnteringMark lyricMarkIntoNextLine) {
            this.lyricMarkIntoNextLine = lyricMarkIntoNextLine;
            return this;
        }

        /**
         * @param overflowsStaffWidth true when the content could not fit the staff width even at
         *                            its collision floors, so the tail of the line runs past the
         *                            staff
         */
        public Builder setOverflowsStaffWidth(boolean overflowsStaffWidth) {
            this.overflowsStaffWidth = overflowsStaffWidth;
            return this;
        }

        public Builder putBeamLayout(Beam beam, BeamLayout beamLayout) {
            beamLayouts.put(beam, beamLayout);
            return this;
        }

        public Builder putStemLayout(StaffElement element, StemLayout stemLayout) {
            stemLayouts.put(element, stemLayout);
            return this;
        }

        /**
         * @param tieLayout a line adds at most one per tie it draws
         */
        public Builder addTieLayout(TieLayout tieLayout) {
            tieLayouts.add(tieLayout);
            return this;
        }

        public Builder putSlideLayout(StaffElement note, SlideLayout slideLayout) {
            slideLayouts.put(note, slideLayout);
            return this;
        }

        public DecorationLayouts.Builder decorationLayouts() {
            return decorationLayouts;
        }

        public List<TieLayout> tieLayouts() {
            return Collections.unmodifiableList(tieLayouts);
        }

        /**
         * @return null if not yet computed
         */
        public @Nullable StemLayout getStemLayout(StaffElement element) {
            for (var beamLayout : beamLayouts.values()) {
                var stemLayout = beamLayout.stems().get(element);

                if (stemLayout != null) {
                    return stemLayout;
                }
            }

            return stemLayouts.get(element);
        }

        public LayoutResult build() {
            return new LayoutResult(this);
        }
    }
}
