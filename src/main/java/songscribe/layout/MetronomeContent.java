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
import songscribe.dom.DocumentScale.SsFont;
import songscribe.dom.NoteValue;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;
import songscribe.font.ReferenceInk;
import songscribe.font.TextMeasurement;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/** The typeset content of a tempo mark or of a beat change. */
public final class MetronomeContent implements DecorationContent {

    private static final String EQUALS_STR = "=";

    /**
     * The space on each side of the equals sign, from its ink to the ink beside it, relative to the
     * font size.
     */
    private static final double EQUALS_GAP_RATIO = 0.315;

    /**
     * A letter whose ink reaches from the baseline to the x-height and no further.
     */
    private static final String X_HEIGHT_LETTER = "x";

    /**
     * The size of a metronome mark's note glyphs relative to the music font.
     */
    private static final double NOTE_SCALE = 0.8;

    private final List<TypesetItem> items;
    private final MarkRegions regions;

    /** Private, because nothing here can check that the items stand in the regions. */
    private MetronomeContent(List<TypesetItem> items, MarkRegions regions) {
        this.items = List.copyOf(items);
        this.regions = regions;
    }

    @Override
    public List<TypesetItem> items() {
        return items;
    }

    /**
     * @return one region for each note and for each piece of text, the equals sign included, so
     *     that other marks can nest against the mark part by part
     * @invariant every item starts inside a region, so nothing is drawn where no room is reserved
     * @invariant a note and its dot share one region, exactly as tall as the note's ink
     * @invariant the region of a piece of text is the font's line box on the baseline of the number
     *     and description, even where the equals sign stands elsewhere, so that the position of the
     *     sign does not change how closely the mark stacks. A beat change has neither number nor
     *     description, and its equals sign stands on that baseline.
     */
    @Override
    public MarkRegions regions() {
        return regions;
    }

    private static double dotAdvanceWidthSs() {
        return SMuFLMetadata.advanceWidthSs(SMuFLGlyph.MET_AUGMENTATION_DOT)
            * NOTE_SCALE;
    }

    /**
     * @param font sized in document pixels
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
     * @param font sized in document pixels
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
                builder.appendTextAfterEquals(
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

        /** The font's own placement of the sign suits the digits and the notes. */
        private static EqualsSign asDesigned(Font font) {
            return new EqualsSign(ReferenceInk.from(EQUALS_STR, font).centerYSs(), 0);
        }

        /** The middle of the lowercase letters suits a description. */
        private static EqualsSign centeredOnXHeight(Font font) {
            var centerYSs = ReferenceInk.from(X_HEIGHT_LETTER, font).centerYSs();

            return new EqualsSign(
                centerYSs, centerYSs - ReferenceInk.from(EQUALS_STR, font).centerYSs());
        }
    }

    /** Assembles one mark. */
    private static final class Builder {

        private final Font font;
        private final SsFont scaledFont;
        private final double textAscentSs;
        private final double textDescentSs;
        private final List<TypesetItem> items = new ArrayList<>();
        private final List<CollisionRegion> regions = new ArrayList<>();
        private double cursorSs = 0;

        private Builder(Font font) {
            this.font = font;
            scaledFont = DocumentScale.fontSizedInSs(font);
            // Ascent and descent come from the font, not from the characters, so they are
            // resolved once for every text item in this content.
            textAscentSs = TextMeasurement.fontAscentSs(font).value();
            textDescentSs = TextMeasurement.fontDescentSs(font).value();
        }

        private void appendNote(BeatUnit unit, EqualsSign equalsSign) {
            var glyph = unit.metronomeGlyph();
            var bbox = SMuFLMetadata.bboxSs(glyph).scale(NOTE_SCALE);
            var offsetFromBaselineSs = noteOriginYSs(unit.noteValue(), bbox, equalsSign);
            var noteStartSs = cursorSs;
            var noteAdvanceSs =
                SMuFLMetadata.advanceWidthSs(glyph) * NOTE_SCALE;
            items.add(new GlyphItem(glyph, NOTE_SCALE, cursorSs, offsetFromBaselineSs));
            cursorSs += noteAdvanceSs;

            if (unit.dotted()) {
                var dotAdvanceSs = dotAdvanceWidthSs();
                cursorSs += dotAdvanceSs;
                // The dot sits on the note's own drawing origin.
                items.add(new GlyphItem(
                    SMuFLGlyph.MET_AUGMENTATION_DOT, NOTE_SCALE, cursorSs, offsetFromBaselineSs));
                cursorSs += dotAdvanceSs;
            }

            regions.add(new CollisionRegion(
                noteStartSs,
                offsetFromBaselineSs + bbox.topSs(),
                cursorSs - noteStartSs,
                bbox.heightSs()));
        }

        private double noteOriginYSs(NoteValue value, BBox bbox, EqualsSign equalsSign) {
            if (value.note().isNoteWithStem()) {
                return -bbox.bottomSs();
            }

            var bboxCenterYSs = (bbox.topSs() + bbox.bottomSs()) / 2;

            return equalsSign.centerYSs() - bboxCenterYSs;
        }

        private void appendEquals(EqualsSign equalsSign) {
            var gapSs = EQUALS_GAP_RATIO * scaledFont.awtFont().getSize2D();
            var inkWidthSs = DocumentScale.pxToSs(
                TextMeasurement.requireVisualBounds(EQUALS_STR, font).getWidth());
            items.add(new TextItem(
                EQUALS_STR,
                scaledFont,
                cursorSs + gapSs - leftBearingSs(EQUALS_STR),
                equalsSign.baselineYSs()));
            appendTextRegion(gapSs + inkWidthSs + gapSs);
        }

        /**
         * A digit has space in front of its ink and a note glyph has none, so the ink of the text,
         * not its drawing origin, starts where a note would start.
         */
        private void appendTextAfterEquals(String text) {
            cursorSs -= leftBearingSs(text);
            appendText(text);
        }

        private double leftBearingSs(String text) {
            return DocumentScale.pxToSs(TextMeasurement.requireVisualBounds(text, font).getX());
        }

        private void appendText(String text) {
            items.add(new TextItem(text, scaledFont, cursorSs, 0));
            appendTextRegion(TextMeasurement.textWidthSs(font, text).value());
        }

        private void appendTextRegion(double widthSs) {
            regions.add(new CollisionRegion(
                cursorSs, -textAscentSs, widthSs, textAscentSs + textDescentSs));
            cursorSs += widthSs;
        }

        private MetronomeContent build() {
            var aligned = MarkRegions.topAligned(regions);
            var topYSs = aligned.topYSs();

            return new MetronomeContent(
                items.stream().map(item -> item.translateYSs(-topYSs)).toList(),
                aligned.regions());
        }
    }
}
