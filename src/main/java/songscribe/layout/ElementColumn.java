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
import songscribe.dom.LinePlace;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.dom.StaffElement;

/**
 * The fundamental horizontal spacing unit in the engraving system: what the ink and the lyric of
 * one element take up.
 * <p>
 * A column is immutable except for its X, the X of the element's origin: the X that spacing solved,
 * moved by the notator's nudge. The X is 0 until the line is spaced, and every edge and center
 * derived from it means nothing until then. Horizontal
 * extents are offsets from the origin. Vertical positions are screen-down, so a smaller value is
 * higher on the staff. An absolute vertical position is in staff spaces from the middle staff line.
 * <p>
 * The vertical span of a column is that of its element head and stem. For a beamed note the stem
 * is one of standard length, not the drawn one.
 */
public final class ElementColumn {

    private final StaffElement element;
    private final LinePlace linePlace;
    private final double glyphWidthSs;
    private final Extents extents;
    private final LyricSlot lyricSlot;
    private final @Nullable Beam beam;
    private final LyricWidths lyricWidths;
    private double spacedXSs = 0;
    private double nudgeSs = 0;

    /**
     * @param linePlace as {@link songscribe.dom.StaffElementRun#linePlaceAt} answers it, which can differ
     *                  from what the element itself holds
     * @param beam      null when the element is unbeamed
     */
    ElementColumn(
        MeasuredElement measuredElement,
        LinePlace linePlace,
        LyricSlot lyricSlot,
        @Nullable Beam beam,
        LyricWidths lyricWidths) {
        element = measuredElement.element();
        this.linePlace = linePlace;
        glyphWidthSs = measuredElement.glyphWidthSs();
        this.lyricSlot = lyricSlot;
        this.beam = beam;
        this.lyricWidths = lyricWidths;
        extents = Extents.of(measuredElement, Beaming.of(beam));
    }

    private ElementColumn(ElementColumn source, double shiftSs) {
        element = source.element;
        linePlace = source.linePlace;
        glyphWidthSs = source.glyphWidthSs;
        extents = source.extents;
        lyricSlot = source.lyricSlot;
        beam = source.beam;
        lyricWidths = source.lyricWidths;
        spacedXSs = source.spacedXSs + shiftSs;
        nudgeSs = source.nudgeSs;
    }

    /**
     * The shift is in the X that spacing solved and not in the nudge, because
     * {@link HairpinEndpoints#footprint} takes the difference of the two for a move by hand.
     *
     * @return a new column
     */
    ElementColumn displacedBy(double shiftSs) {
        return new ElementColumn(this, shiftSs);
    }

    /**
     * An element as the line under measurement holds it.
     *
     * @param glyphWidthSs for a key change, it follows the key before the change in that line, as
     *                     {@link songscribe.dom.StaffElementRun#glyphWidthSs} answers it. That key can
     *                     differ from the one before the element on its own line.
     */
    record MeasuredElement(StaffElement element, double glyphWidthSs) {}

    /**
     * The geometry extents of a column's element, all relative to the element's origin horizontally
     * and to its staff position vertically.
     */
    record Extents(double leftSs, RightExtents right, VerticalBand headAndStem) {

        static Extents of(MeasuredElement measuredElement, Beaming beaming) {
            var element = measuredElement.element();

            return new Extents(leftSsOf(element), rightOf(measuredElement, beaming), headAndStemOf(element, beaming));
        }

        private static double leftSsOf(StaffElement element) {
            return element instanceof NoteElement note ? NoteGeometry.inkLeftSs(note) : 0.0;
        }

        private static RightExtents rightOf(MeasuredElement measuredElement, Beaming beaming) {
            var element = measuredElement.element();
            var glyphWidthSs = measuredElement.glyphWidthSs();

            if (!(element instanceof NoteElement note)) {
                var fullSs = element instanceof RestElement rest
                    ? DotGeometry.dotsRightExtentSs(rest)
                    : glyphWidthSs;

                return new RightExtents(fullSs, glyphWidthSs);
            }

            var flagBoundsSs = StemGeometry.flagBBoxLocalSs(note, beaming);
            var flagRightSs = flagBoundsSs == null ? 0.0 : flagBoundsSs.rightSs();
            var headAndDotsRightSs = DotGeometry.dotsRightExtentSs(note, beaming);
            var fullSs = Math.max(headAndDotsRightSs, flagRightSs);

            // A fall leads to no second note, so no gap between two notes can hold its room, and the
            // column of its own note does. Like the dots, the room counts only toward the minimum extent,
            // so the next element moves only when the minimum gap needs it.
            if (note.hasFall()) {
                // The fall starts after the notehead and the dots, not after the flag, so its room is not
                // added to the width of the flag.
                fullSs = Math.max(fullSs, headAndDotsRightSs + SlideLayout.Fall.reservedWidthSs());
            }

            return new RightExtents(fullSs, Math.max(glyphWidthSs, flagRightSs));
        }

        private static VerticalBand headAndStemOf(StaffElement element, Beaming beaming) {
            var elementType = element.getType();
            var headTopSs = elementType.getNoteheadTopOffsetSs();
            var headBottomSs = elementType.getNoteheadBottomOffsetSs();

            if (!(element instanceof NoteElement note) || !elementType.isNoteWithStem()) {
                return new VerticalBand(headTopSs, headBottomSs);
            }

            var stemTipYSs = calculateStemTipYSs(note, beaming);

            return note.direction().isUp()
                ? new VerticalBand(stemTipYSs, headBottomSs)
                : new VerticalBand(headTopSs, stemTipYSs);
        }

        private static double calculateStemTipYSs(NoteElement note, Beaming beaming) {
            // Spacing reads this edge before the beam is laid out, so a beamed note has no drawn tip
            // yet. Do not replace the standard-length tip with the notehead edge.
            return beaming == Beaming.BEAMED
                ? StemGeometry.standardStemTipYSs(note)
                : StemGeometry.unbeamedStemTipYSs(note);
        }
    }

    /** The right extent with and without augmentation: dots and a fall. */
    record RightExtents(double fullSs, double excludingAugmentationSs) {}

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

    LyricSlot lyricSlot() {
        return lyricSlot;
    }

    LinePlace linePlace() {
        return linePlace;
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
        return element instanceof NoteElement note ? note.stemDirection() : null;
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

        var flagBand = new VerticalBand(flagBoundsSs.topSs(), flagBoundsSs.bottomSs()).shiftedBy(getPositionSs());

        if (flagBand.overlapSs(neighbor) <= 0.0) {
            return getNoteheadWidthSs();
        }

        return rightExtentSs;
    }

    /**
     * @param right a column that stands to the right of this one, not necessarily next to it
     * @return from origin to origin, the distance at which the facing ink of the two columns touches
     */
    double touchingDistanceToSs(ElementColumn right) {
        return rightExtentTowardSs(right) - right.getLeftExtentSs();
    }

    /**
     * Includes the dots and the room for a fall. For a grace note, it leaves out a flag that stands
     * clear of the ink of {@code right}.
     */
    double rightExtentTowardSs(ElementColumn right) {
        if (!isGraceNote()) {
            return getRightExtentSs();
        }

        return getRightExtentFacingSs(right.leftFacingBand());
    }

    /**
     * Pitches are not compared: a drag that holds one of the two notes on the pitch of the other must not
     * move the notes.
     *
     * @param next the column directly after this one
     * @return whether a glissando leads from this column into {@code next}
     */
    boolean slidesInto(ElementColumn next) {
        // A projected line still holds a glissando that its edit removes by leaving no pitched note
        // directly after the first note.
        return hasGlissando() && next.getElement().getType().isPitchedNote();
    }

    /**
     * @param next a column that this one {@link #slidesInto}
     * @return from origin to origin, the least distance that gives the glissando its room
     */
    double minGlissandoDistanceToSs(ElementColumn next) {
        var source = slideNoteWithInkTo(rightExtentTowardSs(next));
        var target = next.slideNoteWithInkTo(next.getRightExtentSs());

        return source.inkExtent().rightXSs() - target.inkExtent().xSs() + source.minInkSpaceToSs(target);
    }

    /**
     * The element of this column must be a note.
     *
     * @return the note with its origin at X 0, and with the ink that spacing counts, which can include
     *     the flag
     */
    private SlideLayout.SlideNote slideNoteWithInkTo(double inkRightSs) {
        return SlideLayout.SlideNote.withInk(
            (NoteElement) element, 0, Footprint.spanning(getLeftExtentSs(), inkRightSs));
    }

    public double getLeftEdgeXSs() {
        return getXSs() + getLeftExtentSs();
    }

    public double getRightEdgeXSs() {
        return getXSs() + getRightExtentSs();
    }

    /**
     * @return the width of the element's head alone, without accidental, flag, dots or fall; for an
     *     element that is not a note, the width of its glyph
     */
    public double getNoteheadWidthSs() {
        return glyphWidthSs;
    }

    /** From the origin of the column, so it can be read before the line is spaced. */
    double getNoteheadCenterOffsetSs() {
        return NoteGeometry.noteheadCenterOffsetSs(glyphWidthSs);
    }

    public double getNoteheadCenterXSs() {
        return getXSs() + getNoteheadCenterOffsetSs();
    }

    /**
     * Excludes any flag and dot, so that neither shifts where a melisma extender ends.
     */
    public double getNoteheadRightEdgeXSs() {
        return getXSs() + getNoteheadWidthSs();
    }

    /**
     * Excludes the accidental, so that it never shifts where a hyphen that enters a line starts.
     */
    public double getNoteheadLeftEdgeXSs() {
        return getXSs();
    }

    public double getPositionSs() {
        return element.seatSp().toSs();
    }

    public VerticalBand absoluteBand() {
        return extents.headAndStem().shiftedBy(getPositionSs());
    }

    /**
     * The vertical span that a neighbor on the left can meet. It starts at the top of the notehead, and
     * includes the stem only when the stem points down.
     */
    public VerticalBand leftFacingBand() {
        // A stem that points up stands at the right edge of the notehead, and one that points down at the
        // left edge.
        return new VerticalBand(
            getPositionSs() + element.getType().getNoteheadTopOffsetSs(), absoluteBand().bottomSs());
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

    /**
     * The closest the next syllable may ever come: to the lyric text of this column, to the ink of a
     * rest, and to the origin of any other column with no text.
     */
    public double getMinGapToNextSyllableSs() {
        return lyricSlot instanceof MeasuredSyllable measured
            ? lyricWidths.gapAfterSyllableSs(measured.syllable().end())
            : lyricWidths.wordGapSs();
    }

    /** In the font that the lyric of this column was measured in. */
    LyricWidths lyricWidths() {
        return lyricWidths;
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

    /** Where the column is drawn. */
    public double getXSs() {
        return spacedXSs + nudgeSs;
    }

    /** The X that spacing solved, before the notator's nudge. */
    double getSpacedXSs() {
        return spacedXSs;
    }

    void setSpacedXSs(double spacedXSs) {
        this.spacedXSs = spacedXSs;
    }

    /** @param nudgeSs how far right of the X that spacing solved the column is drawn, negative for left */
    void setNudgeSs(double nudgeSs) {
        this.nudgeSs = nudgeSs;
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

        sb.append(", x=").append(getXSs());
        sb.append('}');

        return sb.toString();
    }
}
