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
import songscribe.font.InkBounds;
import songscribe.font.InstalledFonts;
import songscribe.font.ReferenceInk;
import songscribe.font.TextMeasurement;
import songscribe.smufl.BBox;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;
import songscribe.util.LetterCase;

/**
 * The typeset content of a tempo mark or of a beat change.
 *
 * <p>A tempo mark shows its description, then a space as wide as {@link #DESCRIPTION_SEPARATOR} in
 * the upright font, then the metronome: the note, the equals sign and the number. With no
 * description it shows only the metronome, and a {@link TempoMarking.TextOnly} mark shows only the
 * description.
 *
 * <p>Every font given to a factory is sized in document pixels.
 */
public final class MetronomeContent implements DecorationContent {

    private static final String EQUALS_STR = "=";

    /**
     * The space on each side of the equals sign, from its ink to the ink beside it, relative to the
     * font size.
     */
    private static final double EQUALS_GAP_RATIO = 0.315;

    /** The space between a description and the note after it is as wide as this text. */
    public static final String DESCRIPTION_SEPARATOR = "  ";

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
     * @invariant the region of a piece of text is as tall as the line box of the font that draws
     *     it, on the one text baseline that the description, the equals sign and the number share
     * @invariant from the start of the first region to the end of the last, no horizontal gap lies
     *     between regions, so no other mark nests inside the mark
     */
    @Override
    public MarkRegions regions() {
        return regions;
    }

    private static double dotAdvanceWidthSs() {
        return SMuFLMetadata.advanceWidthSs(SMuFLGlyph.MET_AUGMENTATION_DOT)
            * NOTE_SCALE;
    }

    public static MetronomeContent forBeatChange(BeatChange beatChange, Font font) {
        var builder = new Builder(TextFont.of(font));
        builder.appendNote(beatChange.duration());
        builder.appendEquals();
        builder.appendNote(beatChange.beat());

        return builder.build();
    }

    /** The description is drawn upright, in {@link LetterCase#CAPITALIZED_START}. */
    public static MetronomeContent forSongTempo(Tempo tempo, Font font) {
        return forTempo(tempo, DescriptionStyle.SONG_TEMPO, font);
    }

    /**
     * The description is drawn in italics, in {@link LetterCase#LOWER}. The metronome is upright.
     */
    public static MetronomeContent forTempoChange(Tempo tempo, Font font) {
        return forTempo(tempo, DescriptionStyle.TEMPO_CHANGE, font);
    }

    /** How one kind of tempo mark draws its description. */
    private enum DescriptionStyle {

        SONG_TEMPO(LetterCase.CAPITALIZED_START) {
            @Override
            TextFont descriptionFont(TextFont metronomeFont) {
                return metronomeFont;
            }
        },

        TEMPO_CHANGE(LetterCase.LOWER) {
            @Override
            TextFont descriptionFont(TextFont metronomeFont) {
                return TextFont.of(InstalledFonts.italicOf(metronomeFont.font()));
            }
        };

        private final LetterCase letterCase;

        DescriptionStyle(LetterCase letterCase) {
            this.letterCase = letterCase;
        }

        abstract TextFont descriptionFont(TextFont metronomeFont);
    }

    private static MetronomeContent forTempo(Tempo tempo, DescriptionStyle style, Font font) {
        var metronomeFont = TextFont.of(font);
        var builder = new Builder(metronomeFont);
        var marking = tempo.marking();
        var description = style.letterCase.apply(marking.description());

        switch (marking) {
            case TempoMarking.Metronome _ -> {
                if (!description.isEmpty()) {
                    builder.appendDescription(
                        description,
                        style.descriptionFont(metronomeFont),
                        metronomeFont.textWidthSs(DESCRIPTION_SEPARATOR));
                }

                builder.appendNote(tempo.beat());
                builder.appendEquals();
                builder.appendTextAfterEquals(String.valueOf(tempo.beatsPerMinute().value()));
            }
            case TempoMarking.TextOnly _ -> builder.appendDescription(
                description, style.descriptionFont(metronomeFont), 0);
        }

        return builder.build();
    }

    /** A font with the measurements that do not depend on the characters drawn in it. */
    private record TextFont(Font font, SsFont scaledFont, double ascentSs, double descentSs) {

        private static TextFont of(Font font) {
            return new TextFont(
                font,
                DocumentScale.fontSizedInSs(font),
                TextMeasurement.fontAscentSs(font).value(),
                TextMeasurement.fontDescentSs(font).value());
        }

        private double textWidthSs(String text) {
            return TextMeasurement.textWidthSs(font, text).value();
        }

        private InkBounds inkBoundsPx(String text) {
            return TextMeasurement.inkBounds(text, font);
        }
    }

    /** Assembles one mark. */
    private static final class Builder {

        private final TextFont metronomeFont;
        private final List<TypesetItem> items = new ArrayList<>();
        private final List<CollisionRegion> regions = new ArrayList<>();
        private double cursorSs = 0;

        private Builder(TextFont metronomeFont) {
            this.metronomeFont = metronomeFont;
        }

        private void appendNote(BeatUnit unit) {
            var glyph = unit.metronomeGlyph();
            var bbox = SMuFLMetadata.bboxSs(glyph).scale(NOTE_SCALE);
            var offsetFromBaselineSs = noteOriginYSs(unit.noteValue(), bbox);
            var widthSs = SMuFLMetadata.advanceWidthSs(glyph) * NOTE_SCALE;
            items.add(new GlyphItem(glyph, NOTE_SCALE, cursorSs, offsetFromBaselineSs));

            if (unit.dotted()) {
                var dotAdvanceSs = dotAdvanceWidthSs();
                var dotXSs = cursorSs + widthSs + dotAdvanceSs;
                // The dot sits on the note's own drawing origin.
                items.add(new GlyphItem(
                    SMuFLGlyph.MET_AUGMENTATION_DOT, NOTE_SCALE, dotXSs, offsetFromBaselineSs));
                widthSs += 2 * dotAdvanceSs;
            }

            var inkBand = new VerticalBand(bbox.topSs(), bbox.bottomSs());
            appendRegion(inkBand.shiftedBy(offsetFromBaselineSs), widthSs);
        }

        private double noteOriginYSs(NoteValue value, BBox bbox) {
            if (value.note().isNoteWithStem()) {
                return -bbox.bottomSs();
            }

            var bboxCenterYSs = (bbox.topSs() + bbox.bottomSs()) / 2;

            return ReferenceInk.from(EQUALS_STR, metronomeFont.font()).centerYSs() - bboxCenterYSs;
        }

        private void appendEquals() {
            var gapSs = EQUALS_GAP_RATIO * metronomeFont.scaledFont().awtFont().getSize2D();
            var inkPx = metronomeFont.inkBoundsPx(EQUALS_STR);
            addTextItemWithInkAt(EQUALS_STR, inkPx, cursorSs + gapSs);
            appendTextRegion(metronomeFont, gapSs + DocumentScale.pxToSs(inkPx.width()) + gapSs);
        }

        /**
         * A digit has space in front of its ink and a note glyph has none, so the ink of the text,
         * not its drawing origin, starts where a note would start. The region starts at the ink
         * also, because ink that starts before the origin would otherwise leave a gap between
         * regions.
         */
        private void appendTextAfterEquals(String text) {
            var originSs = addTextItemWithInkAt(text, metronomeFont.inkBoundsPx(text), cursorSs);
            appendTextRegion(metronomeFont, originSs + metronomeFont.textWidthSs(text) - cursorSs);
        }

        /** The space after the text is in its region, so that no other mark nests there. */
        private void appendDescription(String text, TextFont textFont, double spaceAfterSs) {
            addTextItem(text, textFont, cursorSs);
            appendTextRegion(textFont, textFont.textWidthSs(text) + spaceAfterSs);
        }

        /**
         * @param inkPx the ink of {@code text} in the metronome font
         * @return the x of the drawing origin of the text
         */
        private double addTextItemWithInkAt(String text, InkBounds inkPx, double inkStartSs) {
            var originSs = inkStartSs - DocumentScale.pxToSs(inkPx.leftBearing());
            addTextItem(text, metronomeFont, originSs);

            return originSs;
        }

        private void addTextItem(String text, TextFont textFont, double xSs) {
            items.add(new TextItem(text, textFont.scaledFont(), xSs, 0));
        }

        private void appendTextRegion(TextFont textFont, double widthSs) {
            appendRegion(new VerticalBand(-textFont.ascentSs(), textFont.descentSs()), widthSs);
        }

        private void appendRegion(VerticalBand band, double widthSs) {
            var topSs = band.topSs();
            regions.add(new CollisionRegion(cursorSs, topSs, widthSs, band.bottomSs() - topSs));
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
