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
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;

/**
 * The fundamental horizontal spacing unit in the engraving system: what the ink and the lyric of
 * one element take up.
 * <p>
 * A column is immutable except for its X, the X of the element's origin. The X is 0 until the line
 * is spaced, and every edge and center derived from it means nothing until then. Horizontal
 * extents are offsets from the origin. Vertical positions are screen-down, so a smaller value is
 * higher on the staff.
 * <p>
 * The vertical span of a column is that of its element head and stem. For a beamed note the stem
 * is one of standard length, not the drawn one.
 */
public final class ElementColumn {

    private final StaffElement element;
    private final Extents extents;
    private final LyricSlot lyricSlot;
    private final @Nullable Beam beam;
    private final double minGapToNextSyllableSs;
    private double xSs = 0;

    /**
     * @param beam null when the element is unbeamed
     */
    ElementColumn(
        StaffElement element,
        Extents extents,
        LyricSlot lyricSlot,
        @Nullable Beam beam,
        LyricWidths widths) {
        this.element = element;
        this.extents = extents;
        this.lyricSlot = lyricSlot;
        this.beam = beam;

        // A column with no syllable also keeps a gap, so a syllable after it stays clear.
        minGapToNextSyllableSs = lyricSlot instanceof MeasuredSyllable measured
            ? widths.gapAfterSyllableSs(measured.syllable().end())
            : widths.wordGapSs();
    }

    /**
     * The geometry extents of a column's element, all relative to the element's origin horizontally
     * and to its staff position vertically.
     */
    record Extents(double leftSs, RightExtents right, VerticalBand headAndStem) {}

    /** The right extent with and without augmentation: dots and a fall. */
    record RightExtents(double fullSs, double excludingAugmentationSs) {

        RightExtents {
            if (excludingAugmentationSs > fullSs) {
                throw new IllegalArgumentException(
                    "extent without augmentation " + excludingAugmentationSs + " exceeds the full " + fullSs);
            }
        }
    }

    /**
     * What stands under a column in the lyric row, in the one script the column was built for.
     */
    public sealed interface LyricSlot {}

    /**
     * @param firstGraphemeWidthSs the width of the syllable's first grapheme cluster
     */
    public record MeasuredSyllable(Lyric.Syllable syllable, double widthSs, double firstGraphemeWidthSs)
        implements LyricSlot {}

    /** A lyric with no text, so it takes no width. */
    public record CarriedLyric(Lyric.Carrier carrier) implements LyricSlot {}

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

    /**
     * @return the offset of the column's left edge, an accidental included: negative when ink stands
     *     left of the origin
     */
    public double getLeftExtentSs() {
        return extents.leftSs();
    }

    public double getRightExtentSs() {
        return extents.right().fullSs();
    }

    public double getRightExtentExcludingAugmentationSs() {
        return extents.right().excludingAugmentationSs();
    }

    /**
     * Callers judging whether a gap needs widening <em>for lyrics</em> must subtract this from the
     * comfortable rest first, or a stem flip would silently change the lyric lift the line gets.
     */
    public double getFlagExtentSs() {
        return getRightExtentExcludingAugmentationSs() - getNoteheadWidthSs();
    }

    /**
     * How far this column's ink reaches right of its origin as met by a neighbor:
     * {@link #getRightExtentSs()}, except that a flag which does not overlap the neighbor's span
     * is not charged, one that only touches it included. When dots or a fall widen the column, the
     * full extent stands.
     *
     * @param neighbor the neighbor's vertical span, on the axis of {@link #absoluteBand}
     */
    public double getRightExtentFacingSs(VerticalBand neighbor) {
        var rightExtentSs = getRightExtentSs();

        if (rightExtentSs > getRightExtentExcludingAugmentationSs()
            || !(element instanceof NoteElement note)) {
            return rightExtentSs;
        }

        var flagBoundsSs = StemGeometry.flagBBoxLocalSs(note, beaming());

        if (flagBoundsSs == null) {
            return rightExtentSs;
        }

        var positionSs = getPositionSs();
        var flagTopYSs = positionSs + flagBoundsSs.topSs();
        var flagBottomYSs = positionSs + flagBoundsSs.bottomSs();

        if (flagBottomYSs <= neighbor.topSs() || flagTopYSs >= neighbor.bottomSs()) {
            return getNoteheadWidthSs();
        }

        return rightExtentSs;
    }

    public double getLeftEdgeXSs() {
        return xSs + getLeftExtentSs();
    }

    public double getRightEdgeXSs() {
        return xSs + getRightExtentSs();
    }

    /**
     * @return the width of the element's head alone, without accidental, flag, dots or fall; for an
     *     element that is not a note, the width of its glyph
     */
    public double getNoteheadWidthSs() {
        return element.getGlyphWidthSs();
    }

    /**
     * Agrees with {@link NoteGeometry#getNoteheadCenterXSs} for every type.
     */
    public double getNoteheadCenterXSs() {
        return xSs + getNoteheadWidthSs() / 2.0;
    }

    /**
     * Excludes any flag and dot, so that neither shifts where a melisma extender ends.
     */
    public double getNoteheadRightEdgeXSs() {
        return xSs + getNoteheadWidthSs();
    }

    /**
     * Excludes the accidental, so that it never shifts where a hyphen that enters a line starts.
     */
    public double getNoteheadLeftEdgeXSs() {
        return xSs;
    }

    public double getPositionSs() {
        return element.seatSp().toSs();
    }

    public VerticalBand absoluteBand() {
        return extents.headAndStem().shiftedBy(getPositionSs());
    }

    public double getAbsoluteTopYSs() {
        return absoluteBand().topSs();
    }

    /**
     * This column's <em>left-facing</em> vertical span: the ink a neighbor approaching from the
     * left can meet, not the whole span. An up-stem hangs off the notehead's right edge, so the
     * span starts at the notehead top in every case; a down-stem sits on the left edge, so the span
     * runs to the stem tip.
     */
    public VerticalBand leftFacingBand() {
        return new VerticalBand(
            getPositionSs() + element.getType().getNoteheadTopOffsetSs(), getAbsoluteBottomYSs());
    }

    public double getAbsoluteBottomYSs() {
        return absoluteBand().bottomSs();
    }

    public boolean isLyricMissing() {
        return lyricSlot instanceof MissingLyric;
    }

    /**
     * @return {@code true} also for the "?" of a missing syllable, and {@code false} for a carried
     *     lyric
     */
    public boolean hasLyricText() {
        return lyricSlot instanceof MeasuredSyllable || isLyricMissing();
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
     * @return the width of the syllable's first grapheme cluster, or of the whole "?" of a missing
     *     one; 0 when neither stands under this column
     */
    public double getLyricTextFirstGraphemeWidthSs() {
        return switch (lyricSlot) {
            case MeasuredSyllable measured -> measured.firstGraphemeWidthSs();
            case MissingLyric missing -> missing.widthSs();
            case CarriedLyric _, NoLyric _ -> 0;
        };
    }

    /**
     * Read the lyric from here rather than from the element, so it stays on the script the width
     * was measured for.
     *
     * @return {@code null} if the element carries none in that script
     */
    public @Nullable Lyric getLyric() {
        return switch (lyricSlot) {
            case MeasuredSyllable measured -> measured.syllable();
            case CarriedLyric carried -> carried.carrier();
            case MissingLyric _, NoLyric _ -> null;
        };
    }

    /** The closest the next syllable may ever come. */
    public double getMinGapToNextSyllableSs() {
        return minGapToNextSyllableSs;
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

        if (lyricSlot instanceof MeasuredSyllable measured) {
            sb.append(", syllable='").append(measured.syllable().text().value()).append('\'');
            sb.append(", syllableWidth=").append(measured.widthSs());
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
}
