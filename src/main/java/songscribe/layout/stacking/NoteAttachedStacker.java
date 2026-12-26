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

import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.Direction;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.NoteElement;
import songscribe.dom.Trill;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.layout.DecorationLayouts;
import songscribe.layout.ElementColumn;
import songscribe.layout.LayoutResult;
import songscribe.layout.LineColumns;
import songscribe.layout.ShapeProfile;
import songscribe.layout.StaffExtents;
import songscribe.layout.SupportPadding;
import songscribe.layout.TrillGeometry;
import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;

/**
 * Places the staccatos, accents, fermatas and trills of a line against its notes and ties.
 * <p>
 * The layout of an articulation is as wide as the ink of its type
 * ({@code ArticulationInk.widthSs()}), and its X is the left edge of that ink, which
 * {@code ArticulationRenderer} relies on. {@code GlyphAttachmentRenderer} likewise draws the glyph
 * of a fermata from the X of its layout. A change of either width or X must change the renderer.
 * <p>
 * Each clearance of a mark from a tie holds to within twice
 * {@value songscribe.layout.ShapeProfile#FLATNESS_SS} plus twice {@value #TIE_FLATNESS_SS} staff
 * space, because the outlines of the mark and of the tie are measured as straight pieces.
 */
public class NoteAttachedStacker {

    static final double STACCATO_PADDING_SS = 0.20;  // LilyPond script.scm staccato

    static final double ACCENT_PADDING_SS = 0.20;  // LilyPond script.scm accent

    static final double FERMATA_PADDING_SS = 0.466;  // LilyPond script.scm fermata

    // Horizontal collision margin for scripts (staccato, accent, fermata, trill). Scripts sit within
    // a note's own horizontal neighborhood, so they take a far tighter horizon than structural
    // elements: widening a script's footprint by the structural margin would make it collide with a
    // tie arc, an accidental, or a neighboring note that it does not physically overlap.
    public static final double SCRIPT_HORIZON_PADDING_SS = 0.1; // LilyPond define-grobs.scm Script horizon-padding

    // The fermata looks no further than its own bbox when it clears what lies beneath it. A tie
    // arcs upward toward its center, so under the fermata's footprint the tie is highest at the
    // fermata's inner bbox corner (the edge toward the arc's center). Sampling with no horizon
    // padding makes the placement take the tie's Y at exactly that corner — the ray traced straight
    // down from the inner bottom corner of the fermata's box — and seat the fermata FERMATA_PADDING_SS
    // above it. A non-zero horizon would sample SCRIPT_HORIZON_PADDING_SS further up the rising arc
    // and over-clear it.
    private static final double FERMATA_HORIZON_PADDING_SS = 0.0;

    static final double TRILL_SCRIPT_PADDING_SS = 0.40;  // LilyPond script.scm trill is 0.20

    // LilyPond define-grobs.scm TrillSpanner padding is 0.50
    private static final double TRILL_SPANNER_PADDING_SS = 0.70;

    // LilyPond define-grobs.scm Script staff-padding
    private static final double SCRIPT_STAFF_PADDING_SS = 0.25;

    // The fermata sits above the staff and keeps its full padding from the staff line as well as
    // from a tie or notehead.
    private static final AlignedSide FERMATA_SIDE =
        scriptSide(Direction.UP, FERMATA_PADDING_SS, FERMATA_HORIZON_PADDING_SS);

    private static final AlignedSide TRILL_SCRIPT_SIDE =
        scriptSide(Direction.UP, TRILL_SCRIPT_PADDING_SS, SCRIPT_HORIZON_PADDING_SS);

    // The accent's inner edge, derived once from the wedge that ArticulationRenderer actually draws.
    // Unlike every other script, the accent's staff-facing boundary is a sloping arm, not the edge
    // of its box: at its tip the outline has receded a full half-height from the box. Stacking the
    // box against a tie arc pushes the accent roughly twice as far out as LilyPond does, because a
    // box collides where the glyph has long since sloped away (LilyPond builds a Script's skyline
    // from the stencil outline — define-grobs.scm always-vertical-skylines-from-stencil).
    //
    // The wedge is symmetric about its horizontal axis, so the two profiles are mirror images;
    // deriving each from the outline rather than flipping one keeps that an observation, not a
    // premise.
    private static final BySide<StaffExtents.InnerProfile> ACCENT_PROFILE = BySide.of(side ->
        ShapeProfile.innerEdge(ArticulationType.ACCENT.ink().outlineSs(side), side));

    // The tr glyph's real inner (staff-facing) edge — its descending flourish, not the flat bottom of
    // its box. Trills only ever sit above the staff, so only the above-staff edge is derived. Like the
    // accent, the tr clears its neighbours by this outline (LilyPond builds a Script's skyline from its
    // stencil — define-grobs.scm always-vertical-skylines-from-stencil); a notehead-wide box would let
    // the flourish overlap a tie arc the box's flat bottom never reaches.
    private static final StaffExtents.InnerProfile TRILL_PROFILE_ABOVE =
        ShapeProfile.innerEdge(BravuraFont.glyphOutline(SMuFLGlyph.ORNAMENT_TRILL), Direction.UP);

    /**
     * Flattening tolerance for the staccato dot's reserved outline. The chords lie inside the
     * circle, so the error is one-sided: the accent seats a hair closer than the true outline
     * allows, never further.
     */
    private static final double STACCATO_OUTLINE_FLATNESS_SS = 0.02;

    // The staccato dot's outer edge — the boundary an accent stacking outside it must clear. The dot
    // is a circle (Bravura draws it round to within 0.0006 ss of a true one), so reserving the top of
    // its box would make the accent clear a rectangle the dot touches at a single point. LilyPond
    // builds the dot's skyline from its outline for exactly this reason, and pads that skyline — not
    // the accent — by the accent's horizon-padding (skyline.cc internal_distance pads `dim`). The
    // binding x therefore lands a horizon-padding left of the dot, where a round dot has already
    // dropped away.
    //
    // Worth 0.168 * (1 + m - sqrt(1 + m*m)) = 0.038 ss to the accent for a true circle, where 0.168 ss
    // is the dot's radius and m = 0.2594 the accent arm's slope; the chorded reservation gives 0.044.
    private static final BySide<StaffExtents.OuterProfile> STACCATO_RESERVE_PROFILE = BySide.of(side ->
        ShapeProfile.outerEdge(ArticulationType.STACCATO.ink().outlineSs(side), side,
            STACCATO_OUTLINE_FLATNESS_SS));

    // Distance from the note center to the staccato dot when the note sits on an interior
    // staff line (a line other than the top or bottom one) — clears the line itself.
    private static final double STACCATO_ON_LINE_DISTANCE_SS = 1.5;

    // Distance from the note center to the staccato dot when the note sits in a space
    // between staff lines (including the top and bottom spaces).
    private static final double STACCATO_BETWEEN_LINES_DISTANCE_SS = 1.0;

    // LilyPond quantize-position zone: the staff plus one staff-position beyond each outer line
    // (LilyPond side-position-interface.cc aligned_side: staff_span.widen(1)). A staccato whose
    // center falls within this band is snapped to a space; beyond it, the dot keeps its raw padded
    // position. In staff-space units, |center| <= this value.
    private static final double STACCATO_QUANTIZE_ZONE_SS =
        Staff.STAFF_HALF_SS + Staff.HALF_SPACE_SS;

    // Not ShapeProfile.FLATNESS_SS: the edge may depart from the outline by twice the flatness, and
    // twice that value is nearly as much as the half width of the tie's outline, which the reservation
    // must hold.
    static final double TIE_FLATNESS_SS = 0.001;

    // A trill's layout records no margin: each note's padding is already folded into the inner
    // edge it seats at.
    private static final double TRILL_LAYOUT_MARGIN_SS = 0.0;

    private final LayoutResult.Builder builder;
    private final KeySignExtents keySignExtents;
    private final StackingLayer noteAttachedLayer;

    NoteAttachedStacker(
        LayoutResult.Builder builder, StaffExtents noteAttachedExtents, KeySignExtents keySignExtents) {

        this.builder = builder;
        this.keySignExtents = keySignExtents;
        noteAttachedLayer = new StackingLayer(noteAttachedExtents, keySignExtents, builder.decorationLayouts());
    }

    /**
     * Call it once the builder holds the stem layouts and the tie layouts of the line, because no
     * mark clears one that is added later.
     */
    void seedNotesAndTies() {
        seedNoteBounds();
        seedTieBounds();
    }

    /**
     * Call it after {@link #seedNotesAndTies} and before the tuplet brackets are stacked, whose
     * clearance includes these scripts.
     *
     * @invariant the ink of an accent clears the tie of its note by at least
     *     {@value #ACCENT_PADDING_SS} staff spaces
     * @invariant the ink of a staccato stands at least {@value #STACCATO_PADDING_SS} staff spaces
     *     from the ink of the tie of its note, in any direction
     */
    void stackArticulations() {
        var columns = builder.lineColumns().columns();

        // A script column outside the tie/notehead skyline, built from the innermost kind outward,
        // which is the order of the types. Each clears only what its own footprint overlaps, so an
        // edge-attached tie — whose arc begins beyond the notehead — leaves the articulations
        // exactly where they'd sit untied, while a center-attached one, which starts on top of the
        // notehead, pushes them outward.
        for (var type : ArticulationType.values()) {
            for (var column : columns) {
                if (!(column.getElement() instanceof NoteElement note)) {
                    continue;
                }

                var articulation = note.findArticulation(type);

                if (articulation != null) {
                    stackArticulation(
                        articulation, new ElementAtColumn<>(note, column.getXSs()), noteAttachedLayer);
                }
            }
        }
    }

    /**
     * Call it after the tuplet brackets have reserved their room in {@code outerExtents}, because a
     * fermata and a trill stand outside a bracket.
     *
     * @param outerExtents holds what the fermatas and the trills clear: the notes, the ties, the
     *                     articulations and the tuplet brackets
     * @invariant a fermata clears the tie of its note by at least {@value #FERMATA_PADDING_SS} staff
     *     spaces, and stands exactly that far from it when nothing else holds it out
     * @invariant a trill stands above the staff, level, and clear of every note and tie of its range
     * @invariant the ink of the "tr" sign of a trill clears the tie of its note by at least
     *     {@value #TRILL_SCRIPT_PADDING_SS} staff spaces
     */
    void stackOuterScripts(StaffExtents outerExtents) {
        var outerLayer = new StackingLayer(outerExtents, keySignExtents, builder.decorationLayouts());

        for (var column : builder.lineColumns().columns()) {
            stackFermata(column, outerLayer);
        }

        stackTrills(outerLayer);
    }

    /**
     * The origin of the note is at X 0. The result holds only the staccato and the accent of the note.
     *
     * @invariant each articulation stands where the layout of a line puts it for the same note with no
     *     tie, with its X measured from the origin of the note
     */
    public static DecorationLayouts computePreviewDecorationLayouts(NoteElement note) {
        var extents = new StaffExtents();

        var stemLayout = note.getType().isNoteWithStem() ? LayoutResult.StemLayout.unbeamed(note) : null;
        var host = new ElementAtColumn<>(note, 0);
        host.reserveInto(extents, stemLayout);

        var decorationLayouts = new DecorationLayouts.Builder();
        var layer = new StackingLayer(extents, new KeySignExtents(), decorationLayouts);

        // In the order of the types, so that each reserves its room before the one outside it.
        for (var articulation : note.getArticulations()) {
            stackArticulation(articulation, host, layer);
        }

        return decorationLayouts.build();
    }

    private void seedNoteBounds() {
        var extents = noteAttachedLayer.extents();

        for (var column : builder.lineColumns().columns()) {
            var element = column.getElement();

            // Its signs are no content of the line: they must not count in the height of the line.
            if (element instanceof KeyChangeElement) {
                continue;
            }

            new ElementAtColumn<>(element, column.getXSs())
                .reserveInto(extents, builder.getStemLayout(element));
        }
    }

    /**
     * The reservation of a tie is the outer edge of its painted ink, outline included, over the whole X
     * range of that ink, within twice {@value #TIE_FLATNESS_SS} staff space.
     */
    private void seedTieBounds() {
        var extents = noteAttachedLayer.extents();

        for (var tieLayout : builder.tieLayouts()) {
            var side = tieLayout.side();
            var ink = tieLayout.inkSs();
            var boundsSs = ink.getBounds2D();

            extents.reserveProfile(
                side,
                boundsSs.getMinX(),
                ShapeProfile.outerEdge(ink, side, TIE_FLATNESS_SS),
                side.isUp() ? boundsSs.getMinY() : boundsSs.getMaxY());
        }
    }

    private static void stackArticulation(
        Articulation articulation, ElementAtColumn<NoteElement> host, StackingLayer layer) {

        var note = host.element();
        var type = articulation.getType();
        var direction = note.articulationDirection();
        var footprint = host.centeredOverNotehead(type.ink().widthSs());

        switch (type) {
            case STACCATO -> {
                var outline = new Outline(footprint,
                    StaffExtents.InnerProfile.flat(footprint.widthSs()), STACCATO_RESERVE_PROFILE.on(direction));

                layer.stackAtInnerEdge(
                    articulation, outline, staccatoInnerEdge(articulation, note, outline, layer));
            }
            case ACCENT -> {
                // The accent reserves its flat box, not its wedge: letting a dynamic or hairpin
                // nestle under its arm is a separate change.
                var outline = new Outline(footprint,
                    ACCENT_PROFILE.on(direction), StaffExtents.OuterProfile.flat(footprint.widthSs()));

                layer.stackClamped(articulation, outline,
                    scriptSide(direction, ACCENT_PADDING_SS, SCRIPT_HORIZON_PADDING_SS));
            }
        }
    }

    private static InnerEdge staccatoInnerEdge(
        Articulation staccato, NoteElement note, Outline outline, StackingLayer layer) {

        var direction = note.articulationDirection();
        var staffPosition = note.getStaffPosition();
        var side = scriptSide(direction, STACCATO_PADDING_SS, SCRIPT_HORIZON_PADDING_SS);

        if (direction.isAtOrBeyondStaffEdge(staffPosition)) {
            return new InnerEdge(direction, layer.clampedInnerEdgeYSs(outline, side), side.paddingSs());
        }

        var halfHeightOutwardSs = direction.ySign() * staccato.intrinsicHeightSs() / 2.0;

        // The dot's edge nearest the staff: its bottom above the staff, its top below. It starts at
        // the ideal, uncollided note-relative position and is pushed outward by whatever lies under
        // it.
        //
        // The dot's supports are read the way LilyPond reads them: the horizon padding dilates each
        // *reservation*, never the dot's own footprint (skyline.cc internal_distance pads `dim`).
        // Against a flat support the two are identical; against the tie arc's chords — the only
        // sloped thing that can lie beneath the innermost script — a widened query would instead read
        // the chord's interior up to the horizon padding beyond the dot, where a dilated support
        // holds the chord's endpoint height flat.
        var innerEdgeYSs = layer.innerEdgeYSs(direction, outline.placedInner(),
            side.supportPadding(), staccatoCenterYSs(staffPosition, direction) - halfHeightOutwardSs);

        // LilyPond quantize-position: snap the dot center outward to the next off-line space. The
        // uncollided anchor already sits in a space, so this only moves a dot that a tie (or other
        // support) has pushed off its anchor, keeping it off the staff line it would otherwise
        // land on.
        var centerYSs = quantizeStaccatoCenterSs(innerEdgeYSs + halfHeightOutwardSs, direction);

        return new InnerEdge(direction, centerYSs - halfHeightOutwardSs, side.paddingSs());
    }

    /**
     * @param staffPosition inside the outer staff line on {@code side}
     * @return the Y of the center of the dot, not of its edge
     */
    private static double staccatoCenterYSs(StaffPosition staffPosition, Direction side) {
        var distanceSs = staffPosition.isOnLine()
            ? STACCATO_ON_LINE_DISTANCE_SS
            : STACCATO_BETWEEN_LINES_DISTANCE_SS;

        return staffPosition.toSs() + side.ySign() * distanceSs;
    }

    private static double quantizeStaccatoCenterSs(double centerYSs, Direction direction) {
        if (Math.abs(centerYSs) > STACCATO_QUANTIZE_ZONE_SS) {
            return centerYSs;
        }

        var position = centerYSs / Staff.HALF_SPACE_SS;
        var rounded = direction.isUp() ? Math.floor(position) : Math.ceil(position);

        // A dot that a tie pushed outward must not rest on a staff line, which every even position is.
        if (((int) rounded) % 2 == 0) {
            rounded += direction.ySign();
        }

        return rounded * Staff.HALF_SPACE_SS;
    }

    private static AlignedSide scriptSide(Direction direction, double paddingSs, double horizonPaddingSs) {
        return new AlignedSide(
            direction, paddingSs, Math.max(paddingSs, SCRIPT_STAFF_PADDING_SS), horizonPaddingSs);
    }

    private void stackFermata(ElementColumn column, StackingLayer outerLayer) {
        var note = column.getElement();
        var fermata = note.findAttachment(AttachmentKind.FERMATA);

        if (fermata == null) {
            return;
        }

        var host = new ElementAtColumn<>(note, column.getXSs());
        var footprint = host.centeredOverNotehead(fermata.boxSs().widthSs());

        outerLayer.stackClamped(fermata, Outline.flat(footprint), FERMATA_SIDE);
    }

    private void stackTrills(StackingLayer outerLayer) {
        var lineColumns = builder.lineColumns();
        var trills = lineColumns.line().spanRegistry().findSpans(Trill.class);

        for (var trill : trills) {
            stackSingleTrill(trill, outerLayer, lineColumns);
        }
    }

    private void stackSingleTrill(
        Trill trill,
        StackingLayer outerLayer,
        LineColumns lineColumns) {

        var spanColumns = lineColumns.spanColumns(trill);
        var line = lineColumns.line();
        var anchorIndex = trill.requireAnchorElementIndex();
        var endIndex = trill.requireEndElementIndex();

        // Start from the staff clamp. With no support the trill is a lone script at its anchor, so
        // it keeps its own script padding from the staff line — never seating closer to the staff
        // than to a tie or notehead (scriptSide). Each note then pulls the inner edge further out —
        // above, more outward is a smaller Y — by its own padding past the real reservations under
        // its footprint.
        var innerEdgeYSs = TRILL_SCRIPT_SIDE.staffClampYSs();

        for (var index = anchorIndex; index <= endIndex; index++) {
            var note = line.getElement(index);
            var column = lineColumns.require(note);

            double footprintXSs;
            StaffExtents.InnerProfile profile;
            SupportPadding padding;

            if (index == anchorIndex) {
                // The first note seats the tr glyph as a script: it clears the tie/notehead by the
                // glyph's real inner edge, centered on the notehead exactly as TrillRenderer draws it.
                footprintXSs = TrillGeometry.glyphLeftXSs(column);
                profile = TRILL_PROFILE_ABOVE;
                padding = TRILL_SCRIPT_SIDE.supportPadding();
            } else {
                // Later notes sit under the flat wavy line, which clears them by a notehead-wide box.
                footprintXSs = column.getXSs();
                profile = StaffExtents.InnerProfile.flat(column.getNoteheadWidthSs());
                padding = new SupportPadding(TRILL_SPANNER_PADDING_SS, SCRIPT_HORIZON_PADDING_SS);
            }

            innerEdgeYSs = outerLayer.innerEdgeYSs(Direction.UP,
                new StaffExtents.PlacedProfile(footprintXSs, profile), padding, innerEdgeYSs);
        }

        // Reserve the full span at the computed inner edge; the per-note padding is already folded
        // in, so the placement adds no further margin.
        var footprint = TrillGeometry.footprint(trill, spanColumns);

        outerLayer.stackAtInnerEdge(trill, Outline.flat(footprint),
            new InnerEdge(Direction.UP, innerEdgeYSs, TRILL_LAYOUT_MARGIN_SS));
    }
}
