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

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

import songscribe.dom.BeatChange;
import songscribe.dom.BeatUnit;
import songscribe.dom.DocumentScale;
import songscribe.dom.NoteValue;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;
import songscribe.font.ReferenceInk;
import songscribe.font.TextMeasurement;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * The positioned, measured content of a metronome marking, the single source of truth for every
 * depiction of one. Renderers draw its items without recomputing an advance or position, so the
 * measured box and the drawn ink cannot diverge. {@link #widthSs} is never 0.
 *
 * @param items   the drawable items, left to right, positioned relative to the content's
 *                top-left corner
 * @param regions one collision region for each note and each piece of text, for vertical
 *                stacking. The regions run left to right and do not overlap. Every item starts
 *                inside a region, and no region passes {@code widthSs}. A note and its dot share
 *                one region, which is exactly as tall as the note's ink. A text region is the
 *                font's line box on the baseline of the mark's number and description, even when
 *                the equals sign stands elsewhere, so that the position of the sign does not
 *                change how closely the mark stacks. In a beat change, which has neither, the
 *                equals sign itself stands on that baseline. The highest region starts at the
 *                content's top edge.
 */
public record MetronomeContent(
    List<TypesetItem> items, double widthSs, List<CollisionRegion> regions)
    implements DecorationContent {

    private static final String EQUALS_STR = " = ";

    /**
     * A letter whose ink reaches from the baseline to the x-height and no further.
     */
    private static final String X_HEIGHT_LETTER = "x";

    /**
     * The size of a metronome mark's note glyphs relative to the music font.
     */
    public static final float NOTE_SCALE = 0.8f;

    public MetronomeContent {
        items = List.copyOf(items);
        regions = List.copyOf(regions);
    }

    private static SMuFLGlyph metronomeGlyphFor(BeatUnit unit) {
        return switch (unit) {
            case SEMI_BREVE -> SMuFLGlyph.MET_NOTE_WHOLE;
            case MINIM, MINIM_DOTTED -> SMuFLGlyph.MET_NOTE_HALF_UP;
            case CROTCHET, CROTCHET_DOTTED -> SMuFLGlyph.MET_NOTE_QUARTER_UP;
            case QUAVER, QUAVER_DOTTED -> SMuFLGlyph.MET_NOTE_8TH_UP;
        };
    }

    private static double dotAdvanceWidthSs() {
        return SMuFLMetadata.advanceWidthSs(SMuFLGlyph.MET_AUGMENTATION_DOT)
            * NOTE_SCALE;
    }

    /**
     * @param font the resolved annotation font, unscaled, in pixel units
     */
    public static MetronomeContent forBeatChange(BeatChange beatChange, Font font) {
        var builder = new Builder(font);
        var equalsSign = EqualsSign.asDesigned(font);
        builder.appendNote(beatChange.duration(), equalsSign);
        builder.appendEquals(equalsSign);
        builder.appendNote(beatChange.beat(), equalsSign);

        return builder.build();
    }

    /**
     * @param font the resolved annotation font, unscaled, in pixel units
     */
    public static MetronomeContent forTempo(Tempo tempo, Font font) {
        var builder = new Builder(font);

        switch (tempo.marking()) {
            case TempoMarking.Metronome metronome -> {
                var description = metronome.description();
                var equalsSign = description.isEmpty()
                    ? EqualsSign.asDesigned(font)
                    : EqualsSign.centeredOnXHeight(font);
                builder.appendNote(tempo.beat(), equalsSign);
                // The "=" and the BPM/description are separate items because they are drawn as
                // two separate strings at two positions.
                builder.appendEquals(equalsSign);
                builder.appendText(
                    bpmWithDescription(tempo.beatsPerMinute().value(), description));
            }
            case TempoMarking.TextOnly textOnly -> builder.appendText(textOnly.description());
        }

        return builder.build();
    }

    /**
     * The separator is omitted when there is no description, so no trailing space widens the hit
     * box and stacking reservation.
     */
    private static String bpmWithDescription(int visibleTempo, String description) {
        if (description.isEmpty()) {
            return String.valueOf(visibleTempo);
        }

        return visibleTempo + " " + description;
    }

    /**
     * The vertical placement of the equals sign. Both values are measured downward from the text
     * baseline.
     *
     * @param centerYSs   the middle of the sign's ink
     * @param baselineYSs the baseline on which the sign is drawn
     */
    private record EqualsSign(double centerYSs, double baselineYSs) {

        /**
         * The font's own placement of the sign suits the digits and the notes.
         *
         * @param font the resolved annotation font, unscaled, in pixel units
         * @return the sign where the font puts it, on the text baseline
         */
        private static EqualsSign asDesigned(Font font) {
            return new EqualsSign(ReferenceInk.from(EQUALS_STR, font).centerYSs(), 0);
        }

        /**
         * The middle of the lowercase letters suits a description.
         *
         * @param font the resolved annotation font, unscaled, in pixel units
         * @return the sign centered halfway up the lowercase letters
         */
        private static EqualsSign centeredOnXHeight(Font font) {
            var centerYSs = ReferenceInk.from(X_HEIGHT_LETTER, font).centerYSs();

            return new EqualsSign(
                centerYSs, centerYSs - ReferenceInk.from(EQUALS_STR, font).centerYSs());
        }
    }

    /**
     * Gap advances count toward the total width but belong to no region.
     */
    private static final class Builder {

        private final Font font;
        private final Font scaledFont;
        private final double textAscentSs;
        private final double textDescentSs;
        private final List<TypesetItem> items = new ArrayList<>();
        private final List<CollisionRegion> regions = new ArrayList<>();
        private double cursorSs = 0;

        /**
         * A gap advance owed to whatever is appended next. A debt still outstanding when the
         * content is built is dropped, so the total width never ends on empty space.
         */
        private double pendingGapSs = 0;

        private Builder(Font font) {
            this.font = font;
            scaledFont = DocumentScale.fontSizedInSs(font);
            // Ascent and descent come from the font, not from the characters, so they are
            // resolved once for every text item in this content.
            textAscentSs = TextMeasurement.fontAscentSs(font).value();
            textDescentSs = TextMeasurement.fontDescentSs(font).value();
        }

        private void appendNote(BeatUnit unit, EqualsSign equalsSign) {
            payPendingGap();

            var glyph = metronomeGlyphFor(unit);
            var bbox = SMuFLMetadata.bboxSs(glyph);
            var offsetFromBaselineSs = noteOriginYSs(unit.noteValue(), bbox, equalsSign);
            var noteStartSs = cursorSs;
            var noteAdvanceSs =
                SMuFLMetadata.advanceWidthSs(glyph) * NOTE_SCALE;
            items.add(new GlyphItem(glyph, cursorSs, offsetFromBaselineSs));
            cursorSs += noteAdvanceSs;

            var dotAdvanceSs = dotAdvanceWidthSs();

            if (unit.dotted()) {
                cursorSs += dotAdvanceSs;
                // The dot sits on the note's own drawing origin.
                items.add(
                    new GlyphItem(SMuFLGlyph.MET_AUGMENTATION_DOT, cursorSs, offsetFromBaselineSs));
                cursorSs += dotAdvanceSs;
            } else {
                pendingGapSs = dotAdvanceSs;
            }

            regions.add(new CollisionRegion(
                noteStartSs,
                offsetFromBaselineSs + bbox.topSs() * NOTE_SCALE,
                cursorSs - noteStartSs,
                bbox.heightSs() * NOTE_SCALE));
        }

        private double noteOriginYSs(NoteValue value, BBox bbox, EqualsSign equalsSign) {
            if (value.note().isNoteWithStem()) {
                return -bbox.bottomSs() * NOTE_SCALE;
            }

            var bboxCenterYSs = (bbox.topSs() + bbox.bottomSs()) / 2;

            return equalsSign.centerYSs() - bboxCenterYSs * NOTE_SCALE;
        }

        private void appendEquals(EqualsSign equalsSign) {
            appendText(EQUALS_STR, equalsSign.baselineYSs());
        }

        private void appendText(String text) {
            appendText(text, 0);
        }

        /**
         * @param text must not be empty
         */
        private void appendText(String text, double baselineYSs) {
            payPendingGap();

            var advanceSs = TextMeasurement.textWidthSs(font, text).value();
            items.add(new TextItem(text, scaledFont, cursorSs, baselineYSs));
            regions.add(new CollisionRegion(
                cursorSs,
                -textAscentSs,
                advanceSs,
                textAscentSs + textDescentSs));
            cursorSs += advanceSs;
        }

        private void payPendingGap() {
            cursorSs += pendingGapSs;
            pendingGapSs = 0;
        }

        private MetronomeContent build() {
            var topYSs = regions.stream()
                .mapToDouble(CollisionRegion::yOffsetSs)
                .min()
                .orElseThrow();

            return new MetronomeContent(
                items.stream().map(item -> item.translateYSs(-topYSs)).toList(),
                cursorSs,
                regions.stream().map(region -> region.translateYSs(-topYSs)).toList());
        }
    }
}
