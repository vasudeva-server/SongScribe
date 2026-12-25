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

import songscribe.dom.AnnotationAttachment;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.Ending;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Hairpin;
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.NoteElement;
import songscribe.dom.OffsetMark;
import songscribe.dom.StaffElement;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.dom.UserOffset;
import songscribe.layout.ColumnDisplacement;
import songscribe.layout.DecorationLayouts;
import songscribe.layout.EndingBracketGeometry;
import songscribe.layout.Footprint;
import songscribe.layout.HairpinEndpoints;
import songscribe.layout.LayoutResult;
import songscribe.layout.LayoutResult.DecorationLayout.Plain;
import songscribe.layout.LineColumns;
import songscribe.layout.TrillGeometry;
import songscribe.layout.TupletGeometry;

/**
 * Places the stacked decorations of a line again after a {@link ColumnDisplacement}. Each one keeps the
 * vertical place that {@link VerticalStackingCalculator} gave it.
 */
public final class DisplacedDecorations {

    private final DecorationLayouts committed;
    private final DecorationLayouts.Builder displaced;
    private final ColumnDisplacement displacement;
    private final LineColumns lineColumns;

    private DisplacedDecorations(
        LayoutResult committed, ColumnDisplacement displacement, LayoutResult.Builder builder) {

        this.committed = committed.decorationLayouts();
        this.displacement = displacement;
        displaced = builder.decorationLayouts();
        lineColumns = builder.lineColumns();
    }

    /**
     * @param displacement what the columns of {@code builder} are displaced by from those of
     *                     {@code committed}
     * @param builder      holds no decoration layout
     */
    public static void place(
        LayoutResult committed, ColumnDisplacement displacement, LayoutResult.Builder builder) {

        var decorations = new DisplacedDecorations(committed, displacement, builder);

        decorations.placeSpans();
        decorations.placeMarksOfElements();
        decorations.keepSongMarks();
    }

    private void placeSpans() {
        for (var entry : committed.<Trill>getDecorationLayoutsByType(Trill.class)) {
            var trill = entry.getKey();
            placePlain(trill, TrillGeometry.footprint(trill, lineColumns.spanColumns(trill)));
        }

        for (var entry : committed.<Hairpin>getDecorationLayoutsByType(Hairpin.class)) {
            var hairpin = entry.getKey();
            placePlain(hairpin, HairpinEndpoints.footprint(hairpin, lineColumns));
        }

        for (var entry : committed.tuplets().entrySet()) {
            placeTuplet(entry.getKey(), entry.getValue());
        }

        for (var entry : committed.endings().entrySet()) {
            placeEnding(entry.getKey(), entry.getValue());
        }
    }

    private void placePlain(OffsetMark mark, Footprint footprint) {
        displaced.putPlain(mark, committed.requirePlain(mark).movedTo(offsetByUser(mark, footprint)));
    }

    private void placeTuplet(Tuplet tuplet, LayoutResult.DecorationLayout.Sloped layout) {
        var run = TupletGeometry.BracketExtent.of(lineColumns.spanColumns(tuplet)).run();
        displaced.putTuplet(tuplet, layout.movedTo(offsetByUser(tuplet, run)));
    }

    private void placeEnding(Ending ending, LayoutResult.DecorationLayout.Volta layout) {
        var brackets = EndingBracketGeometry.computeBracketRanges(ending, lineColumns.line(), lineColumns::require);
        displaced.putEnding(ending, layout.movedTo(brackets.shiftedBy(userXOffsetSs(ending))));
    }

    private static Footprint offsetByUser(OffsetMark mark, Footprint footprint) {
        return new Footprint(footprint.xSs() + userXOffsetSs(mark), footprint.widthSs());
    }

    private static double userXOffsetSs(OffsetMark mark) {
        return mark.getUserOffset().xSs().value();
    }

    private void placeMarksOfElements() {
        var elements = lineColumns.line().getElements();

        for (var i = 0; i < elements.size(); i++) {
            var element = elements.get(i);
            var shiftSs = displacement.shiftSsAt(i);

            shiftArticulations(element, shiftSs);
            shiftAttachments(element, shiftSs);
        }
    }

    private void shiftArticulations(StaffElement element, double shiftSs) {
        if (!(element instanceof NoteElement note)) {
            return;
        }

        for (var articulation : note.getArticulations()) {
            var layout = committed.getPlain(articulation);

            if (layout != null) {
                displaced.putPlain(articulation, shifted(layout, shiftSs));
            }
        }
    }

    private void shiftAttachments(StaffElement element, double shiftSs) {
        for (var attachment : element.getAttachments()) {
            switch (attachment) {
                case FermataAttachment fermata ->
                    displaced.putPlain(fermata, shifted(committed.requirePlain(fermata), shiftSs));
                case DynamicAttachment dynamic ->
                    displaced.putPlain(dynamic, shifted(committed.requirePlain(dynamic), shiftSs));
                case AnnotationAttachment annotation -> {
                    var layout = committed.requireAnnotation(annotation);
                    displaced.putAnnotation(annotation, layout.movedTo(layout.xSs() + shiftSs));
                }
                case MetronomeAttachment metronome -> {
                    var layout = committed.requireMetronome(metronome);
                    displaced.putMetronome(metronome, layout.movedTo(layout.xSs() + shiftSs));
                }
            }
        }
    }

    private static Plain shifted(Plain layout, double shiftSs) {
        return layout.movedTo(new Footprint(layout.xSs() + shiftSs, layout.widthSs()));
    }

    private void keepSongMarks() {
        var songTempoMark = committed.songTempoMark();

        if (songTempoMark != null) {
            displaced.putSongTempoMark(songTempoMark);
        }

        var attribution = committed.attribution();

        if (attribution != null) {
            // The committed place already holds the user's offset.
            displaced.putAttribution(attribution, UserOffset.NONE.ySs());
        }
    }
}
