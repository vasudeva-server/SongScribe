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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Beam;
import songscribe.dom.Direction;
import songscribe.dom.ElementType;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.ProjectedLine;
import songscribe.dom.Script;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * Builds {@link ElementColumn} instances from a Line's elements.
 */
public class ElementColumnBuilder {

    /**
     * Grace notehead width: the regular black notehead at {@link ElementType#GRACE_NOTE_SCALE}.
     * Deliberately <em>not</em> SMuFL's {@code noteheadBlackSmall}, a cue-staff glyph wider than
     * the head actually drawn. The layout does not read this; it is the independent cross-check
     * the tests assert against.
     */
    public static final double GRACE_NOTE_HEAD_WIDTH_SS =
        SMuFLMetadata.bboxSs(SMuFLGlyph.NOTEHEAD_BLACK).widthSs() * ElementType.GRACE_NOTE_SCALE;

    // Non-hyphenated syllables reserve more than the bare space glyph, so consecutive words
    // read as clearly separated rather than crowded.
    static final double NON_HYPHENATED_GAP_SPACE_WIDTH_MULTIPLIER = 1.5;

    private final LyricRenderMetrics lyricRenderMetrics;
    private final Script script;

    public ElementColumnBuilder(LyricMeasurement lyricMeasurement) {
        lyricRenderMetrics = lyricMeasurement.metrics();
        script = lyricMeasurement.script();
    }

    public List<ElementColumn> buildColumns(Line line) {
        var elementCount = line.elementCount();

        if (elementCount == 0) {
            return Collections.emptyList();
        }

        var columns = new ArrayList<ElementColumn>(elementCount);

        for (var i = 0; i < elementCount; i++) {
            // The beam is needed to calculate the right extent. A grace note sitting inside a beam
            // span is not a member: the beam passes over it and it keeps its own short stem and flag.
            columns.add(buildColumn(
                line.getElement(i), lyricSlotAt(line, i), line.spanRegistry().findBeamJoining(i)));
        }

        return columns;
    }

    /**
     * A key change is measured against the key in effect before it in the projection, so its column
     * holds a stand-in, not the element.
     */
    public List<ElementColumn> buildColumns(ProjectedLine projectedLine) {
        var elementCount = projectedLine.elementCount();
        var columns = new ArrayList<ElementColumn>(elementCount);

        for (var i = 0; i < elementCount; i++) {
            var element = projectedLine.getElement(i);
            var measured = element instanceof KeyChangeElement keyChange
                ? KeyChangeElement.forMeasurement(keyChange.getKey(), projectedLine.keyBefore(i))
                : element;
            columns.add(buildColumn(measured, lyricSlotAt(projectedLine, i), projectedLine.beamJoining(i)));
        }

        return columns;
    }

    private ElementColumn.LyricSlot lyricSlotAt(StaffElementRun run, int index) {
        var lyric = run.lyricAt(index, script);

        if (lyric != null) {
            return new ElementColumn.MeasuredLyric(lyric, lyricRenderMetrics.lyricBoxWidthSs(textOf(lyric)));
        }

        return run.isSyllableMissingAt(index, script)
            ? new ElementColumn.MissingLyric(lyricRenderMetrics.placeholderWidthSs())
            : new ElementColumn.NoLyric();
    }

    /** Empty for a carrier, which has no text. */
    private static String textOf(Lyric lyric) {
        return lyric instanceof Lyric.Syllable syllable ? syllable.text().value() : "";
    }

    private ElementColumn buildColumn(
        StaffElement element, ElementColumn.LyricSlot lyricSlot, @Nullable Beam beam) {

        var beaming = Beaming.of(beam);
        var extents = new ElementColumn.Extents(
            calculateLeftExtentSs(element),
            calculateRightExtentSs(element, beaming),
            calculateRightExtentExcludingAugmentationSs(element, beaming),
            calculateStemTopSs(element, beaming),
            calculateStemBottomSs(element, beaming));

        var column = new ElementColumn(element, extents, lyricSlot, beam);
        var lyric = column.getLyric();

        if (lyric != null) {
            column.setLyricTextFirstGraphemeWidthSs(lyricRenderMetrics.firstGraphemeWidthSs(textOf(lyric)));
        }

        // Lyric centering must use the notehead alone, not the (possibly flag-inflated) right extent,
        // so a flag never shifts the syllable off the notehead. Non-note columns keep the default
        // (their augmentation-excluded right extent).
        if (element.getType().isNote()) {
            column.setNoteheadWidthSs(element.getType().getElementWidthSs());
        }

        var isHyphenated = lyric instanceof Lyric.Syllable hyphenSyllable
            && hyphenSyllable.end().continuesWord();
        // Every column reserves a gap to the next syllable, so a syllable that follows a
        // lyric-less element still clears it by NON_HYPHENATED_GAP_SPACE_WIDTH_MULTIPLIER times
        // the lyric space width. A hyphenated syllable
        // reserves the bare hyphen glyph advance — glyph plus its side bearings and nothing more,
        // so a lone hyphen sits in the tightest gap that still keeps the syllables apart. The
        // wider LyricRenderMetrics#preferredHyphenCellWidthSs is a distribution cell, not a
        // spacing requirement: LyricConnectorRenderer only steps up to it once a gap has room for
        // more than one hyphen.
        var gapToNextSyllableSs = isHyphenated
            ? lyricRenderMetrics.hyphenWidthSs()
            : lyricRenderMetrics.spaceWidthSs() * NON_HYPHENATED_GAP_SPACE_WIDTH_MULTIPLIER;
        // Ideal gap and hard collision floor coincide: this is already the tightest the syllables
        // may sit, so a lyric gap is never widened past what it needs, nor compressed below it.
        column.setMinGapToNextSyllableSs(gapToNextSyllableSs);
        column.setMinCollisionGapToNextSyllableSs(gapToNextSyllableSs);

        return column;
    }

    /**
     * @return the column; its X is unset
     */
    static ElementColumn buildLightweightColumn(StaffElement element) {
        var extents = new ElementColumn.Extents(
            calculateLeftExtentSs(element),
            calculateRightExtentSs(element, Beaming.UNBEAMED),
            calculateRightExtentExcludingAugmentationSs(element, Beaming.UNBEAMED),
            0,
            0);

        return new ElementColumn(element, extents, new ElementColumn.NoLyric(), null);
    }

    public static double calculateLeftExtentSs(StaffElement element) {
        // Element head left edge is at xSs (the glyph origin), so the extent starts at 0
        var extentSs = 0.0;

        if (element instanceof NoteElement note && note.accidentalState().drawn() != null) {
            var accidentalWidthSs = AccidentalGeometry.getAccidentalWidthSs(note);
            extentSs -= (accidentalWidthSs + AccidentalGeometry.ACCIDENTAL_PADDING_SS);
        }

        return extentSs;
    }

    /** Includes dots and fall, for minimum spacing. */
    public static double calculateRightExtentSs(StaffElement element, Beaming beaming) {
        return calculateRightExtentInternal(element, beaming, Augmentation.INCLUDED);
    }

    /** Excludes dots and fall, for comfortable (default) spacing. */
    public static double calculateRightExtentExcludingAugmentationSs(
        StaffElement element, Beaming beaming) {

        return calculateRightExtentInternal(element, beaming, Augmentation.EXCLUDED);
    }

    private enum Augmentation {
        INCLUDED,
        EXCLUDED
    }

    /**
     * The direction that decides a note's right extent is the drawn one
     * ({@link StemGeometry#effectiveDirection}).
     */
    private static double calculateRightExtentInternal(
        StaffElement element,
        Beaming beaming,
        Augmentation augmentation) {

        var includeAugmentation = augmentation == Augmentation.INCLUDED;

        if (!(element instanceof NoteElement note)) {
            return element.getGlyphWidthSs();
        }

        var direction = StemGeometry.effectiveDirection(note);

        // Element head right edge — per type, so a whole note is measured as a whole note and a
        // grace note as the grace-scaled head.
        var noteheadRightExtentSs = note.getType().getElementWidthSs();

        // Augmentation dots extend the right edge. Derived from the same positions the renderer
        // draws (see NoteGeometry.dotsRightExtentSs), so spacing reserves exactly what is painted —
        // the dots already clear the flag when an unbeamed up-stem one is present.
        var baseRightExtentSs = includeAugmentation
            ? DotGeometry.dotsRightExtentSs(note, beaming, direction, noteheadRightExtentSs)
            : noteheadRightExtentSs;

        var flagBBox = StemGeometry.flagBBoxLocalSs(note, direction, beaming);
        var flagRightExtentSs = (flagBBox == null) ? 0.0 : flagBBox.getMaxX();

        var rightExtentSs = Math.max(baseRightExtentSs, flagRightExtentSs);

        // A fall's glyph hangs off the note's right edge, one gap past the column edge. Reserve that
        // gap plus the glyph's advance width so the next element (or a barline / end-of-line) does
        // not overlap it. Unlike a connecting glissando — whose room is reserved between two notes by
        // HorizontalSpacingCalculator's glissando reservation — a fall has no following note, so its
        // own column must carry the reservation.
        // Gated on the augmentation (like dots) so the fall only expands the minimum-spacing
        // extent, not the comfortable-spacing extent — the next element shifts only when the minimum
        // gap would otherwise be violated.
        if (includeAugmentation && note.hasFall()) {
            var fallAdvanceWidthSs = SMuFLMetadata.advanceWidthSs(SMuFLGlyph.BRASS_FALL_LIP_SHORT);
            // The fall anchors after the notehead/dots right edge, not the flag, so compute its
            // extent independently and take the max to avoid stacking it on top of the flag width.
            var fallRightExtentSs = baseRightExtentSs + SlideGeometry.FALL_GAP_SS + fallAdvanceWidthSs;
            rightExtentSs = Math.max(rightExtentSs, fallRightExtentSs);
        }

        return rightExtentSs;
    }

    /**
     * For a note whose {@linkplain StemGeometry#effectiveDirection drawn} stem points up: when
     * {@code beaming} is {@link Beaming#UNBEAMED}, the drawn tip of the stem
     * ({@link StemGeometry#unbeamedStemLengthSs}); when it is {@link Beaming#BEAMED}, the tip of a
     * stem at the {@linkplain StemGeometry#stemLengthSs standard length}, because spacing reads the
     * column before the beam pass sets the stem. A beamed stem's drawn ends are its
     * {@link LayoutResult.StemLayout}'s, not the column's. For any other element, the top of its
     * head.
     */
    double calculateStemTopSs(StaffElement element, Beaming beaming) {
        var elementType = element.getType();

        if (element instanceof NoteElement note && elementType.isNoteWithStem()) {
            var direction = StemGeometry.effectiveDirection(note);

            if (direction.isUp()) {
                return -columnStemLengthSs(note, direction, beaming);
            }
        }

        return elementType.getNoteheadTopOffsetSs();
    }

    /**
     * The mirror of {@link #calculateStemTopSs} for a stem that points down: its tip by the same
     * rule per {@code beaming}, or else the bottom of the element's head.
     */
    double calculateStemBottomSs(StaffElement element, Beaming beaming) {
        var elementType = element.getType();

        if (element instanceof NoteElement note && elementType.isNoteWithStem()) {
            var direction = StemGeometry.effectiveDirection(note);

            if (direction.isDown()) {
                return columnStemLengthSs(note, direction, beaming);
            }
        }

        return elementType.getNoteheadBottomOffsetSs();
    }

    private static double columnStemLengthSs(NoteElement note, Direction direction, Beaming beaming) {
        return beaming == Beaming.BEAMED
            ? StemGeometry.stemLengthSs(note.getType())
            : StemGeometry.unbeamedStemLengthSs(note, direction);
    }
}
