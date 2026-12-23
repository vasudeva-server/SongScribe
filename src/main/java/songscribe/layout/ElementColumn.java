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

import org.jspecify.annotations.Nullable;

import songscribe.dom.Beam;
import songscribe.dom.Direction;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Span;
import songscribe.dom.StaffElement;

/**
 * The fundamental horizontal spacing unit in the engraving system.
 * <p>
 * Construction is two-phase: {@link ElementColumnBuilder} creates the column and sets the syllable
 * gaps and {@link #noteheadWidthSs}, then {@link HorizontalSpacingCalculator} sets {@link #xSs}
 * once positions are computed. Every other field is immutable.
 */
public final class ElementColumn {

    private final StaffElement element;
    private final Extents extents;
    private final LyricSlot lyricSlot;
    // The beam this column belongs to, or null when not beamed. Kept so the spacing calculator
    // can keep adjacent beam groups separate rather than merging them.
    private final @Nullable Beam beam;
    // Minimum required gap between this column's right edge and the next column's syllable
    // left edge. Always set by ElementColumnBuilder: lyric space width for non-hyphenated or
    // lyric-less columns, hyphen cell width for hyphenated ones.
    private double minGapToNextSyllableSs;
    // Hard collision floor for the gap to the next syllable — the closest two syllables may ever
    // come, honoured by the spring strut so lyrics never touch. Always set by ElementColumnBuilder:
    // one lyric space width for non-hyphenated or lyric-less columns (including melisma carriers),
    // the bare hyphen glyph width for hyphenated ones. Distinct from minGapToNextSyllableSs, which
    // is the wider comfortable/preferred gap the rest aims for.
    private double minCollisionGapToNextSyllableSs;
    private double xSs = 0;
    // Notehead-only width (grace-reduced or standard head) in staff spaces, excluding stem, flag,
    // and augmentation dots. Used for lyric centering so neither a flag nor a dot shifts the syllable
    // off the notehead. Defaults to the augmentation-excluded right extent — correct for non-notes,
    // and for synthetic test columns that carry no flag — but ElementColumnBuilder overrides it with
    // the true notehead width for note columns (whose right extent may be flag-inflated).
    private double noteheadWidthSs;

    /**
     * Use {@link ElementColumnBuilder} rather than calling this constructor directly.
     *
     * @param beam null when the element is unbeamed
     */
    public ElementColumn(
        StaffElement element,
        Extents extents,
        LyricSlot lyricSlot,
        @Nullable Beam beam) {
        this.element = element;
        this.extents = extents;
        noteheadWidthSs = extents.rightExcludingAugmentationSs();
        this.lyricSlot = lyricSlot;
        this.beam = beam;
    }

    /**
     * The geometry extents of a column's element, all relative to the element head's left edge
     * (the glyph origin) horizontally and to the element's staff position vertically.
     *
     * @param stemTopSs    tip of the stem when it points up, or the element head top otherwise; for a
     *                     beamed note, not the drawn tip (see
     *                     {@link ElementColumnBuilder#calculateStemTopSs})
     * @param stemBottomSs tip of the stem when it points down, or the element head bottom otherwise;
     *                     for a beamed note, not the drawn tip
     */
    public record Extents(
        double leftSs,
        double rightSs,
        double rightExcludingAugmentationSs,
        double stemTopSs,
        double stemBottomSs) {}

    /**
     * What stands under a column in the lyric row, in the one script the column was built for.
     */
    public sealed interface LyricSlot {}

    /**
     * @param widthSs              the width of the syllable
     * @param firstGraphemeWidthSs the width of its first grapheme cluster, which a grace note
     *                             centers on its notehead
     */
    public record MeasuredSyllable(Lyric.Syllable lyric, double widthSs, double firstGraphemeWidthSs)
        implements LyricSlot {}

    /** A lyric with no text, so it takes no width. */
    public record CarriedLyric(Lyric.Carrier lyric) implements LyricSlot {}

    /**
     * A syllable is missing ({@link songscribe.dom.StaffElementRun#isSyllableMissingAt}), and a "?"
     * stands in its place.
     *
     * @param widthSs the width of the "?"
     */
    public record MissingLyric(double widthSs) implements LyricSlot {}

    /** The element has no lyric and needs none. */
    public record NoLyric() implements LyricSlot {}

    public StaffElement getElement() {
        return element;
    }

    public boolean isRest() {
        return element.getType().isRest();
    }

    public boolean isBarline() {
        return element.getType().isBarLine();
    }

    public boolean isGraceNote() {
        return element.getType().isGraceNote();
    }

    public boolean isKeyChange() {
        return element.getType().isKeyChange();
    }

    /**
     * The <em>drawn</em> stem direction, so a grace note reports {@code UP}, the only direction
     * it ever renders.
     *
     * @return {@code null} when this column's element renders no stem
     */
    public @Nullable Direction stemDirection() {
        return element.getType().isNoteWithStem() && element instanceof NoteElement note
            ? note.direction()
            : null;
    }

    public double getLeftExtentSs() {
        return extents.leftSs();
    }

    public double getRightExtentSs() {
        return extents.rightSs();
    }

    public double getRightExtentExcludingAugmentationSs() {
        return extents.rightExcludingAugmentationSs();
    }

    /**
     * Callers judging whether a gap needs widening <em>for lyrics</em> must subtract this from the
     * comfortable rest first, or a stem flip would silently change the lyric lift the line gets.
     */
    public double getFlagExtentSs() {
        return getRightExtentExcludingAugmentationSs() - noteheadWidthSs;
    }

    /**
     * How far this column's ink reaches right of its origin as met by a neighbour whose
     * left-facing band is {@code [neighbourTopYSs, neighbourBottomYSs]}: {@link #getRightExtentSs()}
     * except that a flag hanging entirely clear of that band is not charged. Once augmentation is
     * present the flag no longer sets the right edge, so the full extent stands.
     *
     * @param neighbourTopYSs    top (higher, numerically smaller) of the neighbour's vertical span
     * @param neighbourBottomYSs bottom (lower, numerically larger) of the neighbour's vertical span
     */
    public double getRightExtentFacingSs(double neighbourTopYSs, double neighbourBottomYSs) {
        var rightExtentSs = getRightExtentSs();

        if (getFlagExtentSs() <= 0
            || rightExtentSs > getRightExtentExcludingAugmentationSs()
            || !(element instanceof NoteElement note)) {
            return rightExtentSs;
        }

        var flagBoundsSs = StemGeometry.flagBBoxLocalSs(note, beaming());

        if (flagBoundsSs == null) {
            return rightExtentSs;
        }

        // The bbox is note-local; getPositionSs() lifts it onto the same absolute axis as the span.
        var positionSs = getPositionSs();
        var flagTopYSs = positionSs + flagBoundsSs.topSs();
        var flagBottomYSs = positionSs + flagBoundsSs.bottomSs();

        if (flagBottomYSs <= neighbourTopYSs || flagTopYSs >= neighbourBottomYSs) {
            return noteheadWidthSs;
        }

        return rightExtentSs;
    }

    public double getWidthSs() {
        return Math.abs(getLeftExtentSs()) + getRightExtentSs();
    }

    /**
     * @return meaningful only after the spacing calculator has assigned this column its X
     */
    public double getLeftEdgeXSs() {
        return xSs + getLeftExtentSs();
    }

    /**
     * @return meaningful only after the spacing calculator has assigned this column its X
     */
    public double getRightEdgeXSs() {
        return xSs + getRightExtentSs();
    }

    /** Lyric centering uses this, so neither a flag nor a dot shifts the syllable off the notehead. */
    public double getNoteheadWidthSs() {
        return noteheadWidthSs;
    }

    public void setNoteheadWidthSs(double noteheadWidthSs) {
        this.noteheadWidthSs = noteheadWidthSs;
    }

    /**
     * Only valid after X position has been set by the spacing calculator. Agrees with
     * {@link NoteGeometry#getNoteheadCenterXSs} for every type.
     */
    public double getNoteheadCenterXSs() {
        return xSs + noteheadWidthSs / 2.0;
    }

    /**
     * Anchors melisma extenders, so a terminating flag or dot never shifts where the extender
     * ends. Only valid after X position has been set by the spacing calculator.
     */
    public double getNoteheadRightEdgeXSs() {
        return xSs + noteheadWidthSs;
    }

    /**
     * Anchors a hyphen that enters a line, so an accidental never shifts where it starts. Only
     * valid after X position has been set by the spacing calculator.
     */
    public double getNoteheadLeftEdgeXSs() {
        return xSs;
    }

    public double getStemTopSs() {
        return extents.stemTopSs();
    }

    public double getStemBottomSs() {
        return extents.stemBottomSs();
    }

    /** Screen-down: a more negative value is higher on the staff. The absolute vertical anchor. */
    public double getPositionSs() {
        return element.seatSp().toSs();
    }

    public double getAbsoluteTopYSs() {
        return getPositionSs() + getStemTopSs();
    }

    /**
     * The top of this column's <em>left-facing</em> vertical span: the ink a neighbour approaching
     * from the left can meet, not the whole span. An up-stem hangs off the notehead's right edge,
     * so the span starts at the notehead top in every case; a down-stem is covered by
     * {@link #getLeftFacingBottomYSs()}.
     */
    public double getLeftFacingTopYSs() {
        return getPositionSs() + element.getType().getNoteheadTopOffsetSs();
    }

    /** A down-stem sits on the notehead's left edge, so the span runs to the stem tip. */
    public double getLeftFacingBottomYSs() {
        return getAbsoluteBottomYSs();
    }

    public double getAbsoluteBottomYSs() {
        return getPositionSs() + getStemBottomSs();
    }

    /**
     * @return null if no syllable
     */
    public @Nullable String getSyllable() {
        return getLyric() instanceof Lyric.Syllable syllable ? syllable.text().value() : null;
    }

    public boolean hasSyllable() {
        var syllable = getSyllable();
        return syllable != null && !syllable.isEmpty();
    }

    /** Whether a "?" stands under this column in place of a syllable. */
    public boolean isLyricMissing() {
        return lyricSlot instanceof MissingLyric;
    }

    /** Whether a syllable, or the "?" of a missing one, stands under this column. */
    public boolean hasLyricText() {
        return hasSyllable() || isLyricMissing();
    }

    /**
     * @return the width of the syllable, or of the "?" of a missing one; 0 when neither stands
     *     under this column
     */
    public double getLyricTextWidthSs() {
        return switch (lyricSlot) {
            case MeasuredSyllable measured -> measured.widthSs();
            case MissingLyric missing -> missing.widthSs();
            case CarriedLyric _, NoLyric _ -> 0;
        };
    }

    /**
     * What a grace note centers on its notehead: the first grapheme cluster of the syllable, or the
     * whole "?" of a missing one.
     */
    public double getLyricTextFirstGraphemeWidthSs() {
        return switch (lyricSlot) {
            case MeasuredSyllable measured -> measured.firstGraphemeWidthSs();
            case MissingLyric missing -> missing.widthSs();
            case CarriedLyric _, NoLyric _ -> 0;
        };
    }

    /**
     * Null if the element carries none in the script this column was built for. Read the lyric
     * from here rather than from the element, so it stays on the script the width was measured
     * for.
     */
    public @Nullable Lyric getLyric() {
        return switch (lyricSlot) {
            case MeasuredSyllable measured -> measured.lyric();
            case CarriedLyric carried -> carried.lyric();
            case MissingLyric _, NoLyric _ -> null;
        };
    }

    public double getMinGapToNextSyllableSs() {
        return minGapToNextSyllableSs;
    }

    void setMinGapToNextSyllableSs(double minGapToNextSyllableSs) {
        this.minGapToNextSyllableSs = minGapToNextSyllableSs;
    }

    /**
     * The hard collision floor for the gap to the next syllable. Kept distinct from
     * {@link #getMinGapToNextSyllableSs()} though currently equal: this one floors the spring
     * strut so lyrics never touch, that one feeds the rest the lyric lift aims at.
     */
    public double getMinCollisionGapToNextSyllableSs() {
        return minCollisionGapToNextSyllableSs;
    }

    void setMinCollisionGapToNextSyllableSs(double minCollisionGapToNextSyllableSs) {
        this.minCollisionGapToNextSyllableSs = minCollisionGapToNextSyllableSs;
    }

    public Beaming beaming() {
        return Beaming.of(beam);
    }

    /** Two unbeamed columns do not count as sharing a group. */
    public boolean sharesBeamGroupWith(ElementColumn other) {
        return beam != null && beam == other.beam;
    }

    public boolean hasGlissando() {
        return element instanceof NoteElement note && note.hasGlissando();
    }

    public double getXSs() {
        return xSs;
    }

    void setXSs(double xSs) {
        this.xSs = xSs;
    }

    @Override
    public String toString() {
        var sb = new StringBuilder(200);
        sb.append("ElementColumn{");
        sb.append("element=").append(element.getType());

        sb.append(", extent=[").append(getLeftExtentSs()).append(", ").append(getRightExtentSs()).append(']');

        if (hasSyllable()) {
            sb.append(", syllable='").append(getSyllable()).append('\'');
            sb.append(", syllableWidth=").append(getLyricTextWidthSs());
        }

        if (isLyricMissing()) {
            sb.append(", lyric missing");
        }

        if (beaming() == Beaming.BEAMED) {
            sb.append(", beamed");
        }

        sb.append(", x=").append(xSs);
        sb.append('}');

        return sb.toString();
    }

    /**
     * @param span             a span of the line being laid out
     * @param columnsByElement the columns of that line
     */
    public static SpanColumns resolveSpan(
        Span<?> span, ColumnsByElement columnsByElement) {
        return resolveEndpoints(span.getAnchorElement(), span.getEndElement(), columnsByElement);
    }

    private static SpanColumns resolveEndpoints(
        StaffElement anchor, StaffElement end, ColumnsByElement columnsByElement) {
        return new SpanColumns(
            anchor, end, columnsByElement.require(anchor), columnsByElement.require(end));
    }

    public record SpanColumns(
        StaffElement anchor, StaffElement end, ElementColumn anchorColumn, ElementColumn endColumn) {}

    /**
     * A tie is laid out once in each line that holds one of its notes, and each line draws the
     * part next to the note it holds.
     *
     * @param placement        a tie placement of the line being laid out
     * @param columnsByElement the columns of that line
     * @return the whole tie when {@code placement} has no open edge, the half next to the one
     *     note the line holds otherwise
     */
    public static TieColumns resolveTie(
        Line.TiePlacement placement, ColumnsByElement columnsByElement) {
        var tie = placement.tie();
        var openEdge = placement.openEdge();

        if (openEdge == null) {
            return new TieColumns.Whole(resolveEndpoints(tie.anchor(), tie.end(), columnsByElement));
        }

        var attached = switch (openEdge) {
            case START -> tie.end();
            case END -> tie.anchor();
        };

        return new TieColumns.Half(attached, columnsByElement.require(attached), openEdge);
    }

    public sealed interface TieColumns {

        record Whole(SpanColumns columns) implements TieColumns {}

        /** There is deliberately no column for the far note: it belongs to another line's layout. */
        record Half(StaffElement attached, ElementColumn attachedColumn, Line.Edge openEdge)
            implements TieColumns {}
    }
}
