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

import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

import songscribe.dom.Beam;
import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.engraving.BeamMetrics;
import songscribe.engraving.TupletMetrics;
import songscribe.hit.HitRegistry;
import songscribe.hit.HitTarget;

/**
 * Turns a finished {@link LayoutResult} into the line's {@link HitRegistry}. How a region resolves
 * against the ones it overlaps is declared on {@link HitTarget}; nothing here chooses it.
 *
 * <p><b>Registration happens at layout, never at render</b>, so a hit test before the first paint
 * still answers.
 *
 * <p>Coordinates are in the layout space of {@link songscribe.hit.HitRegistry}. The lyric boxes are
 * converted into it once, here.
 */
public final class HitRegionBuilder {

    private static final double STAFF_HIT_RADIUS_SS = 2.0;

    /** Deliberately wider than the drawn line so a thin diagonal stays easy to click. */
    private static final DocPx SLIDE_HIT_THICKNESS = new DocPx(8.0);

    /** How far a rectangular hit region's right and bottom edges reach past the extent they name. */
    static final DocPx INCLUSIVE_EDGE_MARGIN = new DocPx(1.0);

    private HitRegionBuilder() {
    }

    /**
     * @param layoutResult that line's finished layout — every map this reads must already
     *                     be populated
     */
    public static HitRegistry build(Line line, LayoutResult layoutResult) {
        var builder = HitRegistry.builder();

        addElements(line, layoutResult, builder);
        addLyrics(line, layoutResult, builder);
        addHairpins(layoutResult, builder);
        addEndings(layoutResult, builder);
        addSlides(line, layoutResult, builder);
        addArticulations(line, layoutResult, builder);
        addAttachments(line, layoutResult, builder);
        addTrills(layoutResult, builder);
        addTuplets(layoutResult, builder);
        addTies(layoutResult, builder);
        addBeams(line, layoutResult, builder);
        addAttribution(layoutResult, builder);
        addSongTempoMark(layoutResult, builder);
        addStaffLine(layoutResult, builder);

        return builder.build();
    }

    /** Includes the song's auto-maintained terminal element, so an annotation can be attached to it. */
    private static void addElements(
        Line line,
        LayoutResult layoutResult,
        HitRegistry.Builder builder) {

        for (var element : line.getElements()) {
            addRegion(builder, layoutResult.elementHitRectSs(element), new HitTarget.Element(element));
        }
    }

    private static void addLyrics(Line line, LayoutResult layoutResult, HitRegistry.Builder builder) {
        for (var element : line.getElements()) {
            for (var box : layoutResult.getLyricBoxes(element)) {
                var rectSs = layoutResult.lyricBoxRectSs(box);
                addRegion(builder, rectSs, new HitTarget.Lyric(element, layoutResult.script()));
            }

            var placeholder = layoutResult.getLyricPlaceholder(element);

            if (placeholder != null) {
                addRegion(builder, layoutResult.lyricBoxRectSs(placeholder), new HitTarget.MissingLyric(element));
            }
        }
    }

    private static void addHairpins(LayoutResult layoutResult, HitRegistry.Builder builder) {
        for (var entry : layoutResult.decorationLayouts().<Hairpin>getDecorationLayoutsByType(Hairpin.class)) {
            addRegion(builder, decorationHitRectSs(entry.getValue()), new HitTarget.Hairpin(entry.getKey()));
        }
    }

    private static void addEndings(LayoutResult layoutResult, HitRegistry.Builder builder) {
        for (var entry : layoutResult.decorationLayouts().endings().entrySet()) {
            addRegion(builder, decorationHitRectSs(entry.getValue()), new HitTarget.Ending(entry.getKey()));
        }
    }

    private static void addSlides(
        Line line,
        LayoutResult layoutResult,
        HitRegistry.Builder builder) {

        // The auto-maintained terminal barline can own no slide, so the effective count is enough.
        for (var elementIndex = 0; elementIndex < line.effectiveElementCount(); elementIndex++) {
            if (!(line.getElement(elementIndex) instanceof NoteElement note)) {
                continue;
            }

            var slideLayout = layoutResult.getSlideLayout(note);

            if (slideLayout == null) {
                continue;
            }

            var target = HitTarget.ofSlide(note);

            switch (slideLayout) {
                case SlideLayout.Fall fall -> addRegion(builder, fall.inkRectSs(), target);
                // A strip and not the bounding box, which for a slanted line also covers space far
                // from the line.
                case SlideLayout.Glissando glissando -> addRegion(
                    builder,
                    glissando.stripSs(DocumentScale.toSs(SLIDE_HIT_THICKNESS).value() / 2),
                    target);
            }
        }
    }

    private static void addArticulations(Line line, LayoutResult layoutResult, HitRegistry.Builder builder) {
        var decorationLayouts = layoutResult.decorationLayouts();

        for (var element : line.getElements()) {
            if (!(element instanceof NoteElement note)) {
                continue;
            }

            for (var articulation : note.getArticulations()) {
                var layout = decorationLayouts.getDecorationLayout(articulation);

                if (layout != null) {
                    addRegion(
                        builder,
                        decorationHitRectSs(layout),
                        new HitTarget.Articulation(note, articulation.getType()));
                }
            }
        }
    }

    /**
     * Attachments take the bare box, with no margin: widening the largest targets in the score
     * would steal clicks from the notes under them. See {@link #decorationHitRectSs}.
     */
    private static void addAttachments(Line line, LayoutResult layoutResult, HitRegistry.Builder builder) {
        var decorationLayouts = layoutResult.decorationLayouts();

        for (var element : line.getElements()) {
            for (var attachment : element.getAttachments()) {
                var layout = decorationLayouts.requireDecorationLayout(attachment);
                addRegion(builder, layout.inkRectSs(), HitTarget.Attachment.of(element, attachment));
            }
        }
    }

    private static void addTrills(LayoutResult layoutResult, HitRegistry.Builder builder) {
        for (var entry : layoutResult.decorationLayouts().<Trill>getDecorationLayoutsByType(Trill.class)) {
            addRegion(builder, decorationHitRectSs(entry.getValue()), new HitTarget.Trill(entry.getKey()));
        }
    }

    private static void addTuplets(
        LayoutResult layoutResult,
        HitRegistry.Builder builder) {

        for (var entry : layoutResult.decorationLayouts().tuplets().entrySet()) {
            var tuplet = entry.getKey();
            addRegion(builder, tupletHitShapeSs(tuplet, layoutResult, entry.getValue()),
                new HitTarget.Tuplet(tuplet));
        }
    }

    private static void addTies(LayoutResult layoutResult, HitRegistry.Builder builder) {
        for (var tieLayout : layoutResult.tieLayouts()) {
            addRegion(
                builder,
                tieLayout.outerCurve().controlHullSs(),
                new HitTarget.Tie(tieLayout.placement().tie()));
        }
    }

    /** One region per beam group: the bounding box of every beam line in the group. */
    private static void addBeams(Line line, LayoutResult layoutResult, HitRegistry.Builder builder) {
        for (var beam : line.spanRegistry().findSpans(Beam.class)) {
            var beamLayout = layoutResult.getBeamLayout(beam);

            if (beamLayout == null) {
                continue;
            }

            addRegion(builder, beamGroupRectSs(beam, beamLayout, layoutResult), new HitTarget.Beam(beam));
        }
    }

    /**
     * The rect is the drawn box with nothing added: the blank air above the staff would take
     * clicks aimed at the music.
     */
    private static void addAttribution(LayoutResult layoutResult, HitRegistry.Builder builder) {
        var attribution = layoutResult.decorationLayouts().attribution();

        if (attribution != null) {
            addRegion(builder, attribution.inkRectSs(), new HitTarget.Attribution());
        }
    }

    private static void addSongTempoMark(LayoutResult layoutResult, HitRegistry.Builder builder) {
        var songTempoMark = layoutResult.decorationLayouts().songTempoMark();

        if (songTempoMark != null) {
            addRegion(builder, songTempoMark.inkRectSs(), new HitTarget.SongTempo());
        }
    }

    /**
     * Deliberately reachable only from the header at the left, never by clicking a staff line
     * under the music: a click among the notes belongs to the notes.
     */
    private static void addStaffLine(LayoutResult layoutResult, HitRegistry.Builder builder) {
        var rectSs = new Rectangle2D.Double(
            0,
            -STAFF_HIT_RADIUS_SS,
            layoutResult.staffHeader().rightEdgeXSs(),
            2 * STAFF_HIT_RADIUS_SS);
        addRegion(builder, rectSs, new HitTarget.StaffLine());
    }

    /**
     * The margin is part of the clickable area for thin markings only. Attachments take the bare
     * box; see {@link #addAttachments}.
     */
    private static Rectangle2D.Double decorationHitRectSs(LayoutResult.DecorationLayout layout) {
        var rectSs = layout.inkRectSs();
        rectSs.height += layout.marginSs();

        return rectSs;
    }

    /** A tilted bracket takes in no empty corners, and the whole tuplet is one target. */
    private static Shape tupletHitShapeSs(
        Tuplet tuplet,
        LayoutResult layoutResult,
        LayoutResult.DecorationLayout.Sloped layout) {

        var frame = TupletGeometry.BracketFrame.from(tuplet, layout, layoutResult);
        var numberRectSs = tupletNumberRectSs(tuplet, frame);

        if (TupletGeometry.Style.from(tuplet) == TupletGeometry.Style.NUMBER_ONLY) {
            return numberRectSs;
        }

        var leftArmXSs = frame.leftArmXSs();
        var rightArmXSs = frame.rightArmXSs();
        var halfStrokeSs = TupletMetrics.BRACKET_STROKE_SS / 2;
        var inkFootprint = frame.inkFootprint();
        var leftInkXSs = inkFootprint.xSs();
        var rightInkXSs = inkFootprint.rightXSs();

        // Wound left to right along the top and back along the bottom — the same direction the
        // appended number rect is wound in. The two subpaths overlap where the number hangs below
        // the bracket line, and opposite windings would cancel each other out there under the
        // non-zero rule, punching a hole through the middle of the tuplet.
        var shapeSs = new Path2D.Double();
        shapeSs.moveTo(leftInkXSs, frame.bracketLineYAtSs(leftArmXSs) - halfStrokeSs);
        shapeSs.lineTo(rightInkXSs, frame.bracketLineYAtSs(rightArmXSs) - halfStrokeSs);
        shapeSs.lineTo(rightInkXSs, frame.armInkBottomYAtSs(rightArmXSs));
        shapeSs.lineTo(leftInkXSs, frame.armInkBottomYAtSs(leftArmXSs));
        shapeSs.closePath();
        shapeSs.append(numberRectSs, false);

        return shapeSs;
    }

    private static Rectangle2D.Double tupletNumberRectSs(Tuplet tuplet, TupletGeometry.BracketFrame frame) {
        var centerXSs = frame.numberCenterXSs(TupletGeometry.Style.from(tuplet));
        var inkWidthSs = TupletGeometry.numberInkWidthSs(tuplet.getGrade());

        return new Rectangle2D.Double(
            centerXSs - inkWidthSs / 2,
            frame.boxTopYAtSs(centerXSs),
            inkWidthSs,
            TupletGeometry.TUPLET_NUMBER_INK_HEIGHT_SS);
    }

    /**
     * {@code Rectangle2D.contains} is half-open, so a rect covers one column and one row short of
     * the glyph it was measured from; the far edges are extended by {@link #INCLUSIVE_EDGE_MARGIN}.
     * Every registration goes through here. Non-rectangular shapes pass through untouched.
     */
    private static void addRegion(HitRegistry.Builder builder, Shape shapeSs, HitTarget target) {
        builder.add(inclusiveOf(shapeSs), target);
    }

    private static Shape inclusiveOf(Shape shapeSs) {
        if (!(shapeSs instanceof Rectangle2D rectSs)) {
            return shapeSs;
        }

        var marginSs = DocumentScale.toSs(INCLUSIVE_EDGE_MARGIN).value();

        return new Rectangle2D.Double(
            rectSs.getX(),
            rectSs.getY(),
            rectSs.getWidth() + marginSs,
            rectSs.getHeight() + marginSs);
    }

    /**
     * @param coordsSs the points as alternating x, y values in staff spaces; at least one point,
     *                 so an even count of at least two values
     */
    private static Rectangle2D.Double boundingBoxSs(double... coordsSs) {
        var boundsSs = new Rectangle2D.Double(coordsSs[0], coordsSs[1], 0, 0);

        for (var i = 2; i < coordsSs.length; i += 2) {
            boundsSs.add(coordsSs[i], coordsSs[i + 1]);
        }

        return boundsSs;
    }

    /** The beams stack from the beam's line toward the note heads. */
    private static Rectangle2D.Double beamGroupRectSs(
        Beam beam,
        LayoutResult.BeamLayout beamLayout,
        LayoutResult layoutResult) {

        var direction = beamLayout.direction();
        var members = beam.members();
        var ends = new BeamEnds(members.getFirst().note(), members.getLast().note());
        var footprint = ends.inkFootprint(direction, layoutResult);
        var leftXSs = footprint.xSs();
        var rightXSs = footprint.rightXSs();

        var line = beamLayout.line();
        var outerLeftYSs = line.yAtSs(leftXSs);
        var outerRightYSs = line.yAtSs(rightXSs);

        var totalDepthSs =
            BeamMetrics.beamStackHeightSs(beam.beamStackCount(), beamLayout.thickeningSs());
        var innerOffsetSs = direction.isUp() ? totalDepthSs : -totalDepthSs;

        return boundingBoxSs(
            leftXSs, outerLeftYSs,
            rightXSs, outerRightYSs,
            leftXSs, outerLeftYSs + innerOffsetSs,
            rightXSs, outerRightYSs + innerOffsetSs);
    }
}
