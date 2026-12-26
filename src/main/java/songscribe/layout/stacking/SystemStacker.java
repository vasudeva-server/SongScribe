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

import java.awt.Font;

import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.Direction;
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.Song;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.UserOffset;
import songscribe.engraving.AttributionMetrics;
import songscribe.font.FontKey;
import songscribe.layout.ElementColumn;
import songscribe.layout.LayoutResult;
import songscribe.layout.MetronomeContent;
import songscribe.layout.StaffExtents;
import songscribe.layout.TextBlock;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * Stacks system-tier decorations (tier 4): tempo markings, beat changes,
 * and annotations, and on the song's first line the two first-line decorations — the song's
 * tempo mark and its attribution block.
 * Everything stacks above the staff except an annotation placed below it, which stacks below the
 * line's lyric band.
 */
public class SystemStacker {

    private static final double TEMPO_MARGIN_SS = 1.0;
    private static final double BEAT_CHANGE_MARGIN_SS = 1.0;
    private static final double ANNOTATION_MARGIN_SS = 0.5;

    /**
     * The clearance a below-staff annotation keeps on its side nearest the staff: from the bottom
     * of the lyric band, or from the below-staff annotation it stacks under.
     */
    private static final double BELOW_LYRICS_ANNOTATION_MARGIN_SS = 1.0;

    private final StackingContext context;
    private final StackingLayer systemLayer;
    private final Song song;
    private final KeySignExtents keySignExtents;

    /**
     * @param systemExtents holds the line's lyric band as a reservation below the staff, or a
     *                      below-staff annotation lands on the lyrics
     * @param keySignExtents every key sign that {@code systemExtents} holds, or the attribution block
     *                       clears the ones left out
     */
    SystemStacker(StackingContext context, StaffExtents systemExtents, KeySignExtents keySignExtents) {
        this.context = context;
        this.keySignExtents = keySignExtents;
        systemLayer = new StackingLayer(systemExtents, context.getBuilder().decorationLayouts());
        song = context.getLine().getSong();
    }

    public void stack() {
        var columns = context.getColumns();
        var builder = context.getBuilder();
        var line = context.getLine();
        var isFirstLine = line.isFirst();

        // Before the columns, so that a beat change or an annotation on the first column stacks above
        // it. It reserves no horizontal space, so spacing does not keep them apart.
        if (isFirstLine) {
            stackTempoMark(builder);
        }

        for (var column : columns) {
            stackMetronome(column, builder);
            stackAnnotations(column, builder);
        }

        // After the columns, so that it clears every other mark of this tier.
        if (isFirstLine) {
            stackAttribution(builder);
        }
    }

    private Font annotationFont() {
        return song.getFonts().getFont(FontKey.ANNOTATION);
    }

    private void stackTempoMark(LayoutResult.Builder builder) {
        var content = MetronomeContent.forTempo(song.getTempo(), annotationFont());

        var xSs = builder.staffHeader().rightEdgeXSs()
            + SMuFLMetadata.bboxSs(SMuFLGlyph.NOTEHEAD_BLACK).widthSs();

        builder.decorationLayouts().putSongTempoMark(systemLayer.reserveTypeset(content, xSs, new StaffAnchor(
            Direction.UP, StackingUtils.TOP_STAFF_LINE_POSITION, TEMPO_MARGIN_SS)));
    }

    /** It takes no room from a key sign, only from a mark that stands higher to clear one. */
    private void stackAttribution(LayoutResult.Builder builder) {
        var content = TextBlock.forAttributionLines(
            song.attributionLines(), song.getFonts().attributionFonts());
        var xSs = song.getLineWidthSs().value() - content.widthSs() - AttributionMetrics.RIGHT_MARGIN_SS;

        var creditsLayer = new StackingLayer(
            keySignExtents.layerWithoutSigns(systemLayer.extents()), builder.decorationLayouts());
        var block = creditsLayer.reserveTypeset(content, xSs, new StaffAnchor(
            Direction.UP,
            StackingUtils.TOP_STAFF_LINE_POSITION,
            AttributionMetrics.BOTTOM_MARGIN_SS));

        builder.decorationLayouts().putAttribution(
            block.shiftedBy(UserOffset.vertical(song.getAttributionUserYOffsetSs())));
    }

    private void stackMetronome(
        ElementColumn column,
        LayoutResult.Builder builder) {

        var attachment = column.getElement().findAttachment(AttachmentKind.METRONOME);

        if (attachment == null) {
            return;
        }

        stackMetronomeAttachment(attachment, column, builder);
    }

    private void stackAnnotations(
        ElementColumn column,
        LayoutResult.Builder builder) {

        var note = column.getElement();
        var annotation = note.findAttachment(AttachmentKind.ANNOTATION);

        if (annotation == null) {
            return;
        }

        var columnXSs = column.getXSs();
        var staffPosition = note.seatSp();
        var annotationValue = annotation.getAnnotation();
        var content = TextBlock.forAnnotation(annotationValue, annotationFont());
        var widthSs = content.widthSs();

        var elementType = note.getType();
        var anchorWidthSs = elementType.getElementWidthSs();

        // The block, as wide as its widest line, is anchored to the matching point on the
        // notehead: its left edge to the notehead's left edge, its center to the center, its
        // right edge to the right edge.
        var freeWidthSs = anchorWidthSs - widthSs;

        var xSs = switch (annotationValue.alignment()) {
            case LEFT -> columnXSs;
            case CENTER -> columnXSs + freeWidthSs / 2;
            case RIGHT -> columnXSs + freeWidthSs;
        };

        var placement = annotationValue.placement();
        var marginSs = placement.isUp()
            ? ANNOTATION_MARGIN_SS
            : BELOW_LYRICS_ANNOTATION_MARGIN_SS;

        builder.decorationLayouts().putAnnotation(annotation,
            systemLayer.reserveTypeset(content, xSs, new StaffAnchor(placement, staffPosition, marginSs)));
    }

    private void stackMetronomeAttachment(
        MetronomeAttachment attachment,
        ElementColumn column,
        LayoutResult.Builder builder) {

        var xSs = column.getXSs();
        var staffPosition = column.getElement().seatSp();
        var font = annotationFont();
        var content = switch (attachment) {
            case BeatChangeAttachment beatChangeAttachment ->
                MetronomeContent.forBeatChange(beatChangeAttachment.getBeatChange(), font);
            case TempoChangeAttachment tempoChangeAttachment ->
                MetronomeContent.forTempo(tempoChangeAttachment.getTempo(), font);
        };
        var marginSs = switch (attachment) {
            case BeatChangeAttachment ignored -> BEAT_CHANGE_MARGIN_SS;
            case TempoChangeAttachment ignored -> TEMPO_MARGIN_SS;
        };

        builder.decorationLayouts().putMetronome(attachment,
            systemLayer.reserveTypeset(content, xSs, new StaffAnchor(Direction.UP, staffPosition, marginSs)));
    }
}
