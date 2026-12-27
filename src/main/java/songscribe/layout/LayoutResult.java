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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Beam;
import songscribe.dom.BeamLevel;
import songscribe.dom.Direction;
import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;
import songscribe.dom.ElementType;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Ss;
import songscribe.dom.StaffElement;
import songscribe.engraving.BeamMetrics;
import songscribe.engraving.Staff;
import songscribe.error.RuntimeError;

/** Immutable result of laying out one line. */
public final class LayoutResult {

    /** The room a painted line needs above its midline for the pointer to reach every staff position. */
    private static final double MIN_ABOVE_MIDLINE_SS = Staff.STAFF_HALF_SS + Staff.MIN_ABOVE_STAFF_SS;

    /** The room a painted line needs below its midline for the pointer to reach every staff position. */
    private static final double MIN_BELOW_MIDLINE_SS = Staff.STAFF_HALF_SS + Staff.MIN_BELOW_STAFF_SS;

    /**
     * A pixel constant is safe in layout geometry only because {@link DocumentScale} does not
     * vary with on-screen zoom.
     */
    private static final DocPx MIN_HIT_SIZE = new DocPx(8);

    private final HorizontalPlacement placement;
    private final Map<Beam, BeamLayout> beamLayouts;
    private final Map<NoteElement, StemLayout> allStemLayouts;
    private final List<TieLayout> tieLayouts;
    private final DecorationLayouts decorationLayouts;
    private final Map<NoteElement, SlideLayout> slideLayouts;
    private final LineHeights heights;
    private final double paintBelowMidlineSs;
    private final LyricMeasurement lyricMeasurement;
    private final LyricLayoutBuilder.Result lyricLayout;

    private LayoutResult(Builder builder, LyricLayoutBuilder.Result lyricLayout, LineHeights heights) {
        placement = builder.placement;
        beamLayouts = Map.copyOf(builder.beamLayouts);

        allStemLayouts = Map.copyOf(builder.stemLayouts);
        tieLayouts = List.copyOf(builder.tieLayouts);
        decorationLayouts = builder.decorationLayouts.build();
        slideLayouts = Map.copyOf(builder.slideLayouts);
        this.heights = heights;
        lyricMeasurement = builder.lyricMeasurement;
        this.lyricLayout = lyricLayout;

        // Last, because belowMidlineSs() reads heights and lyricMeasurement.
        paintBelowMidlineSs = decorationLayouts.annotations().values().stream()
            .mapToDouble(layout -> layout.lowestYSs() + AnnotationSquiggle.depthBelowBaselineSs())
            .reduce(Math.max(belowMidlineSs(), MIN_BELOW_MIDLINE_SS), Math::max);
    }

    /**
     * @return null if the element was not laid out
     */
    public @Nullable ElementColumn getElementColumn(StaffElement element) {
        return lineColumns().find(element);
    }

    /**
     * @param element an element of the line this result lays out
     */
    public ElementColumn requireElementColumn(StaffElement element) {
        return lineColumns().require(element);
    }

    LineColumns lineColumns() {
        return placement.lineColumns();
    }

    HorizontalPlacement placement() {
        return placement;
    }

    /**
     * @param element an element of the line this result lays out
     * @return the X at which the element is drawn, its stored offset included
     */
    public double getElementXSs(StaffElement element) {
        return requireElementColumn(element).getXSs();
    }

    /**
     * @param element an element of the line this result lays out
     * @return the X that spacing solved for the element, before its stored offset moved it
     */
    double spacedXSs(StaffElement element) {
        return requireElementColumn(element).getSpacedXSs();
    }

    /**
     * True only for the bar that ends the song, and for a bar in front of a cautionary key signature,
     * on a line that fits the staff. Such a bar keeps its place when the music in front of it moves. An
     * offset that the notator gave the bar does not change the answer.
     */
    public boolean isPinnedAtStaffEnd(StaffElement element) {
        return element == placement.pinnedElement();
    }

    /** @param beam a beam of the line this result lays out */
    public BeamLayout requireBeamLayout(Beam beam) {
        var beamLayout = beamLayouts.get(beam);

        if (beamLayout == null) {
            throw RuntimeError.exit("No beam layout is computed for " + beam);
        }

        return beamLayout;
    }

    /**
     * @param note a note of the line this result lays out, whose type satisfies
     *             {@link ElementType#isNoteWithStem()}
     */
    public StemLayout requireStemLayout(NoteElement note) {
        return requireStemLayout(allStemLayouts.get(note), note);
    }

    private static StemLayout requireStemLayout(@Nullable StemLayout stemLayout, NoteElement note) {
        if (stemLayout == null) {
            throw RuntimeError.exit("No stem layout is computed for " + note);
        }

        return stemLayout;
    }

    /**
     * @return a layout for each of {@link Line#ownedTies} that has room on the line; unmodifiable
     */
    public List<TieLayout> tieLayouts() {
        return tieLayouts;
    }

    /**
     * @return null when the note owns no slide, or when its glissando is not drawn because it is too
     *     short or leads to no note
     */
    public @Nullable SlideLayout getSlideLayout(NoteElement note) {
        return slideLayouts.get(note);
    }

    public DecorationLayouts decorationLayouts() {
        return decorationLayouts;
    }

    public StaffHeader staffHeader() {
        return placement.staffHeader();
    }

    /** @return {@code null} when the line draws no cautionary key signature */
    public CautionaryKeySignature.@Nullable Placement cautionaryPlacement() {
        return placement.cautionaryPlacement();
    }

    /**
     * The greatest index at which an element can be inserted on the line: the index of the bar that
     * closes it, which is the terminal or a bar in front of a cautionary key signature, or the element
     * count when no bar does.
     */
    int lastInsertionIndex() {
        var line = lineColumns().line();

        // Nothing is inserted behind the bar that closes the line, on a line that overflows the staff
        // either, so this does not ask whether the layout pins the bar.
        return cautionaryPlacement() instanceof CautionaryKeySignature.Placement.AccidentalsOnly
            ? line.elementCount() - 1
            : line.effectiveElementCount();
    }

    LineHeights heights() {
        return heights;
    }

    /**
     * Reaches the highest content drawn on the line, and never less than the top of the staff. Each mark
     * counts where the user's offset puts it. The signs of a key change and of a cautionary key signature
     * do not count, because they reserve room for marks and not for the line.
     */
    public double aboveMidlineSs() {
        return Staff.STAFF_HALF_SS + heights.contentAboveStaffSs();
    }

    /** Reaches the bottom of the lyric band, and past it the lowest mark under it. */
    public double belowMidlineSs() {
        return Staff.STAFF_HALF_SS
            + lyricRowGeometry().bandBottomBelowStaffSs(heights.contentBelowStaffSs())
            + heights.markDepthBelowLyricsSs();
    }

    /**
     * {@link #aboveMidlineSs}, but never less than what lets the pointer reach every staff position.
     * Size and place the component of a line with the painted pair, and measure the gap between the
     * content of two lines with the measured pair: mixing them puts the staff at another offset than
     * the one reserved for it, which draws the line clear of its own bounds.
     */
    public double paintAboveMidlineSs() {
        return Math.max(aboveMidlineSs(), MIN_ABOVE_MIDLINE_SS);
    }

    /**
     * The floored counterpart of {@link #belowMidlineSs}; see {@link #paintAboveMidlineSs}. It
     * also holds the {@link AnnotationSquiggle} under the lowest annotation, with or without a lint
     * finding, so a finding never moves the score and the squiggle is not clipped.
     */
    public double paintBelowMidlineSs() {
        return paintBelowMidlineSs;
    }

    /** The height its bounds need for nothing it draws to be clipped. */
    public Ss paintLineHeightSs() {
        return new Ss(paintAboveMidlineSs() + paintBelowMidlineSs());
    }

    /** The Y is measured from the top of the painted line. */
    private double staffBottomYSsInLine() {
        return paintAboveMidlineSs() + Staff.STAFF_HALF_SS;
    }

    /**
     * The Y is measured from the top of the painted line. A line has one baseline, whatever script is
     * active.
     */
    public double lyricBaselineYSsInLine() {
        return staffBottomYSsInLine() + lyricRowGeometry().baselineBelowStaffSs(heights.contentBelowStaffSs());
    }

    /** The one script whose lyrics this line is laid out for. */
    public Script script() {
        return lyricMeasurement.script();
    }

    LyricMeasurement lyricMeasurement() {
        return lyricMeasurement;
    }

    private LyricRowGeometry lyricRowGeometry() {
        return lyricMeasurement.metrics().rowGeometry();
    }

    /**
     * @return the box of the element's syllable in {@link #script()}, or {@code null} when the
     *     element has none
     */
    public @Nullable LyricBoxLayout getLyricBox(StaffElement element) {
        return lyricLayout.boxes().get(element);
    }

    /**
     * @return {@code null} unless a lyric is missing at the element
     *     ({@link songscribe.dom.StaffElementRun#isSyllableMissingAt}) in {@link #script()}
     */
    public @Nullable LyricBoxLayout getLyricPlaceholder(StaffElement element) {
        return lyricLayout.placeholders().get(element);
    }

    /**
     * @param box a syllable box ({@link #getLyricBox}) or a placeholder box
     *            ({@link #getLyricPlaceholder}) of this result
     * @return a new rectangle in layout space
     */
    public Rectangle2D lyricBoxRectSs(LyricBoxLayout box) {
        // The lyric boxes are the one geometry source in line-top origin. paintAboveMidlineSs()
        // is the distance from the top of the line's component to the staff midline, so
        // subtracting it puts the row in the midline-relative space every other region uses.
        var rowTopYSs = lyricAreaBaseYSs() - paintAboveMidlineSs();
        return new Rectangle2D.Double(box.xSs(), rowTopYSs, box.widthSs(), lyricRowGeometry().lyricBoxHeightSs());
    }

    /**
     * The rectangle that takes a click on an element.
     *
     * @param element an element of the line this result lays out
     * @return a new rectangle
     * @invariant it covers the element's {@linkplain StaffElement#getGlyphWidthSs() glyph width}: for a
     *     note the notehead, not its accidental, flag or augmentation dots, and for a key change every
     *     accidental of the signature
     * @invariant it is never too small to click: the rectangle of a narrow element reaches equally far
     *     past both of its sides
     */
    public Rectangle2D.Double elementHitRectSs(StaffElement element) {
        var elementXSs = getElementXSs(element);
        var elementType = element.getType();

        // From the element, not from its type: a mid-line key change's type width is only a
        // floor, and a hit rect built from it would leave every accidental past the first
        // unclickable.
        var naturalWidthSs = element.getGlyphWidthSs();
        var naturalHeightSs = elementType.getFullElementHeightSs();

        // Layout space puts the staff midline at Y = 0, so the element's Y is the seat of its ink
        // alone.
        var elementYSs = element.seatSp().toSs();
        var topOffsetSs = elementType.getNoteheadTopOffsetSs();
        var minHitSizeSs = DocumentScale.toSs(MIN_HIT_SIZE).value();

        var xExpansionSs = Math.max(0, (minHitSizeSs - naturalWidthSs) / 2);
        var yExpansionSs = Math.max(0, (minHitSizeSs - naturalHeightSs) / 2);

        return new Rectangle2D.Double(
            elementXSs - xExpansionSs,
            elementYSs + topOffsetSs - yExpansionSs,
            naturalWidthSs + 2 * xExpansionSs,
            naturalHeightSs + 2 * yExpansionSs
        );
    }

    /** The Y is measured from the top of the painted line. */
    private double lyricAreaBaseYSs() {
        // Built on staffBottomYSsInLine() so the hit-test row rides the same painted frame as the
        // baseline LyricTextRenderer draws at. Anchoring this on the content above the staff would put
        // the clickable row above the visible text on any line short enough to hit the floor.
        return staffBottomYSsInLine() + lyricRowGeometry().rowTopBelowStaffSs(heights.contentBelowStaffSs());
    }

    /**
     * @return an anchor centered on the box of the element's syllable, or on its notehead when it has
     *     none, at the line's one lyric baseline
     */
    public LyricAnchor getLyricAnchor(StaffElement element) {
        var box = getLyricBox(element);
        var centerXSs = box != null
            ? box.xSs() + box.widthSs() / 2.0
            : requireElementColumn(element).getNoteheadCenterXSs();

        return new LyricAnchor(new Ss(centerXSs), new Ss(lyricBaselineYSsInLine()));
    }

    public List<LyricConnectorLayout> getLyricConnectors() {
        return lyricLayout.connectors();
    }

    public LyricLayoutBuilder.EnteringMark getLyricMarkIntoNextLine() {
        return lyricLayout.markIntoNextLine();
    }

    /**
     * True when this line's content could not fit the staff width even with every gap compressed
     * to its collision floor. The end of the line's content then lies past the end of the staff.
     */
    public boolean overflowsStaffWidth() {
        return placement.staffFit() == StaffFit.OVERFLOWS;
    }

    static Builder builder(LyricMeasurement lyricMeasurement, HorizontalPlacement placement) {
        return new Builder(lyricMeasurement, placement);
    }

    @Override
    public String toString() {
        return String.format(
            "LayoutResult{columns=%d, decorations=%d, contentAbove=%.1f, contentBelow=%.1f}",
            lineColumns().size(),
            decorationLayouts.size(),
            heights.contentAboveStaffSs(),
            heights.contentBelowStaffSs()
        );
    }

    /**
     * The tip of a stem, which is its end away from the notehead; the other end is at the
     * notehead's center. For a member of a beamed group, the tip lies on the beam's outer edge at
     * the member's column. For any other stem, the tip lies the standard stem length from the
     * notehead's center, extended until it reaches the middle line when the stem points toward it,
     * and shortened when the stem is forced against its natural direction; a grace stem keeps the
     * grace length.
     *
     * @param frenchShorteningLevels Number of beam levels (not staff spaces) the <em>drawn</em> stem
     *                   stops short of the outer beam under French beaming; 0 for unbeamed notes. See
     *                   {@link BeamMath#frenchBeamShortening}. The stored tip is unaffected.
     */
    public record StemLayout(double tipYSs, int frenchShorteningLevels) {

        /**
         * The stem of a note that no beam joins, whether or not the note is on a line.
         *
         * @param note its type satisfies {@link ElementType#isNoteWithStem()}
         */
        public static StemLayout unbeamed(NoteElement note) {
            return new StemLayout(
                note.getStaffPosition().toSs() + StemGeometry.unbeamedStemTipYSs(note), 0);
        }
    }

    /**
     * The drawn geometry of one beam group, in layout space.
     *
     * @param direction  The direction every stem of the group points ({@link Beam#direction()})
     * @param thickeningSs Extra thickness, in staff spaces, that an angled beam needs to look as thick
     *                   as a level one.
     */
    public record BeamLayout(
        BeamLine line,
        Direction direction,
        double thickeningSs,
        Map<NoteElement, StemLayout> stems) {

        private static final double HALF_BEAM_THICKNESS_SS = BeamMetrics.BEAM_THICKNESS_SS / 2.0;

        /** @return the Y, at {@code xSs}, of the edge of the beam at {@code level} that is toward the stem tips */
        public double outerEdgeYSs(BeamLevel level, double xSs) {
            // The primary beam sits on the stem tip; each level further in steps one translation
            // toward the noteheads.
            var translationsFromTip = level.number() - BeamLevel.EIGHTH.number();

            return line.yAtSs(xSs)
                + direction.opposite().ySign() * translationsFromTip * BeamMetrics.beamTranslationSs(thickeningSs);
        }

        /** @return the Y, at {@code xSs}, of the edge of the beam at {@code level} that is toward the note heads */
        public double innerEdgeYSs(BeamLevel level, double xSs) {
            return outerEdgeYSs(level, xSs) + depthSs();
        }

        /** @return the Y of a beam's inner edge less that of its outer edge, at any X and level */
        private double depthSs() {
            return direction.opposite().ySign() * (BeamMetrics.BEAM_THICKNESS_SS + thickeningSs);
        }

        /**
         * A stem drawn this far short of its tip ends at the center of the beam that lies
         * {@link StemLayout#frenchShorteningLevels} levels in from the primary one, at any
         * thickening, so it does not show past the outer edge of an angled beam.
         *
         * @param stem the layout of a member of this beam
         */
        public double stemInsetSs(StemLayout stem) {
            return HALF_BEAM_THICKNESS_SS + thickeningSs / 2.0
                + stem.frenchShorteningLevels() * BeamMetrics.beamTranslationSs(thickeningSs);
        }
    }

    /**
     * The outer edge of a beam group's outermost beam: a straight line. Each member's stem ends on it at
     * the stem's center.
     *
     * @param originXSs the beam's left end, the outer edge of its first stem
     * @param slope     the change of Y per unit of X
     */
    public record BeamLine(double originXSs, double originYSs, double slope) {

        public double yAtSs(double xSs) {
            return originYSs + slope * (xSs - originXSs);
        }
    }

    /**
     * The place of the lyric of one element.
     *
     * @param baselineYSs measured from the top of the painted line
     */
    public record LyricAnchor(Ss centerXSs, Ss baselineYSs) {}

    /**
     * The heights that the content of a line takes.
     *
     * @param contentAboveStaffSs    the true extent of the line's content above the staff top; not
     *                               the staff top's Y position within the line
     * @param contentBelowStaffSs    must never be negative; 0 means nothing below the staff
     * @param markDepthBelowLyricsSs how far the lowest mark reaches below the lyric band
     */
    public record LineHeights(
        double contentAboveStaffSs, double contentBelowStaffSs, double markDepthBelowLyricsSs) {}

    /** Collects the parts of one {@link LayoutResult}. */
    public static final class Builder {

        private final HorizontalPlacement placement;
        private final Map<Beam, BeamLayout> beamLayouts;
        private final Map<NoteElement, StemLayout> stemLayouts;
        private final List<TieLayout> tieLayouts;
        private final DecorationLayouts.Builder decorationLayouts;
        private final Map<NoteElement, SlideLayout> slideLayouts;
        private final LyricMeasurement lyricMeasurement;

        Builder(LyricMeasurement lyricMeasurement, HorizontalPlacement placement) {
            this.lyricMeasurement = lyricMeasurement;
            this.placement = placement;
            beamLayouts = new HashMap<>();
            stemLayouts = new HashMap<>();
            tieLayouts = new ArrayList<>();
            decorationLayouts = new DecorationLayouts.Builder();
            slideLayouts = new HashMap<>();
        }

        public LineColumns lineColumns() {
            return placement.lineColumns();
        }

        public StaffHeader staffHeader() {
            return placement.staffHeader();
        }

        HorizontalPlacement placement() {
            return placement;
        }

        /** @return {@code null} when the line draws no cautionary key signature */
        public CautionaryKeySignature.@Nullable Placement cautionaryPlacement() {
            return placement.cautionaryPlacement();
        }

        LyricMeasurement lyricMeasurement() {
            return lyricMeasurement;
        }

        public LyricRowGeometry lyricRowGeometry() {
            return lyricMeasurement.metrics().rowGeometry();
        }

        /** The stems of {@code beamLayout} are recorded with it. */
        public Builder putBeamLayout(Beam beam, BeamLayout beamLayout) {
            beamLayouts.put(beam, beamLayout);
            stemLayouts.putAll(beamLayout.stems());
            return this;
        }

        public Builder putStemLayout(NoteElement note, StemLayout stemLayout) {
            stemLayouts.put(note, stemLayout);
            return this;
        }

        /**
         * @param tieLayout a line adds at most one per tie it draws
         */
        public Builder addTieLayout(TieLayout tieLayout) {
            tieLayouts.add(tieLayout);
            return this;
        }

        public Builder putSlideLayout(NoteElement note, SlideLayout slideLayout) {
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
         * @return null for an element that has no stem, and for a note whose stem is not yet computed
         */
        public @Nullable StemLayout getStemLayout(StaffElement element) {
            return stemLayouts.get(element);
        }

        /**
         * @param note a stemmed note of the line, after the stems are computed
         */
        public StemLayout requireStemLayout(NoteElement note) {
            return LayoutResult.requireStemLayout(getStemLayout(note), note);
        }

        public LayoutResult build(LyricLayoutBuilder.Result lyricLayout, LineHeights heights) {
            return new LayoutResult(this, lyricLayout, heights);
        }
    }
}
