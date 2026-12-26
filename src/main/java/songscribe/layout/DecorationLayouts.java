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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import org.jspecify.annotations.Nullable;

import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Ending;
import songscribe.dom.IntrinsicHeight;
import songscribe.dom.MetronomeAttachment;
import songscribe.dom.OffsetMark;
import songscribe.dom.Tuplet;
import songscribe.dom.UserOffset;
import songscribe.error.RuntimeError;
import songscribe.layout.DecorationLayout.Plain;
import songscribe.layout.DecorationLayout.Typeset;
import songscribe.layout.DecorationLayout.Volta;
import songscribe.layout.TupletGeometry.BracketFrame;

/**
 * The decoration layouts of one line, as the stacking pass placed them. A tuplet's is always a
 * {@link BracketFrame}, an ending's a {@link Volta}, a typeset decoration's a {@link Typeset}, and every
 * other's a {@link Plain}.
 * <p>
 * The table is query-only; {@link Builder} is the only way to fill one, and nothing downstream
 * of a built result can write into it.
 */
public final class DecorationLayouts {

    private final Map<OffsetMark, DecorationLayout> layouts;
    private final Map<OffsetMark, Plain> plains;
    private final Map<Tuplet, BracketFrame> tuplets;
    private final Map<Ending, Volta> endings;
    private final Map<AnnotationAttachment, Typeset<TextBlock>> annotations;
    private final Map<MetronomeAttachment, Typeset<MetronomeContent>> metronomes;
    private final @Nullable Typeset<MetronomeContent> songTempoMark;
    private final @Nullable Typeset<TextBlock> attribution;

    private DecorationLayouts(Builder builder) {
        plains = Map.copyOf(builder.plains);
        tuplets = Map.copyOf(builder.tuplets);
        endings = Map.copyOf(builder.endings);
        annotations = Map.copyOf(builder.annotations);
        metronomes = Map.copyOf(builder.metronomes);
        songTempoMark = builder.songTempoMark;
        attribution = builder.attribution;
        layouts = Map.copyOf(builder.allLayouts());
    }

    public DecorationLayout requireDecorationLayout(OffsetMark element) {
        return require(layouts, element);
    }

    public <E extends OffsetMark & IntrinsicHeight> Plain requirePlain(E mark) {
        return require(plains, mark);
    }

    public <E extends OffsetMark & IntrinsicHeight> List<Map.Entry<E, Plain>> plainsOf(Class<E> kind) {
        var result = new ArrayList<Map.Entry<E, Plain>>();

        for (var entry : plains.entrySet()) {
            var mark = entry.getKey();

            if (kind.isInstance(mark)) {
                result.add(Map.entry(kind.cast(mark), entry.getValue()));
            }
        }

        return result;
    }

    Map<AnnotationAttachment, Typeset<TextBlock>> annotations() {
        return annotations;
    }

    public Typeset<TextBlock> requireAnnotation(AnnotationAttachment annotation) {
        return require(annotations, annotation);
    }

    public Typeset<MetronomeContent> requireMetronome(MetronomeAttachment metronome) {
        return require(metronomes, metronome);
    }

    private static <E extends OffsetMark, L extends DecorationLayout> L require(
        Map<E, L> layouts, E element) {

        var layout = layouts.get(element);

        if (layout == null) {
            throw RuntimeError.exit("No decoration layout is recorded for " + element);
        }

        return layout;
    }

    public Map<Tuplet, BracketFrame> tuplets() {
        return tuplets;
    }

    public Map<Ending, Volta> endings() {
        return endings;
    }

    /** {@code null} on every line that draws no song tempo mark. */
    public @Nullable Typeset<MetronomeContent> songTempoMark() {
        return songTempoMark;
    }

    /** {@code null} on every line but the first. */
    public @Nullable Typeset<TextBlock> attribution() {
        return attribution;
    }

    public int size() {
        return layouts.size();
    }

    /**
     * Fills a {@link DecorationLayouts}, which {@link #build} freezes. An element is recorded
     * through one kind of entry only.
     */
    public static final class Builder {

        private final Map<OffsetMark, Plain> plains = new HashMap<>();
        private final Map<AnnotationAttachment, Typeset<TextBlock>> annotations = new HashMap<>();
        private final Map<MetronomeAttachment, Typeset<MetronomeContent>> metronomes = new HashMap<>();
        private final Map<Tuplet, BracketFrame> tuplets = new HashMap<>();
        private final Map<Ending, Volta> endings = new HashMap<>();
        private @Nullable Typeset<MetronomeContent> songTempoMark = null;
        private @Nullable Typeset<TextBlock> attribution = null;

        public <E extends OffsetMark & IntrinsicHeight> void putPlain(E element, Plain layout) {
            plains.put(element, layout);
        }

        public void putAnnotation(AnnotationAttachment annotation, Typeset<TextBlock> layout) {
            annotations.put(annotation, layout);
        }

        public void putMetronome(MetronomeAttachment metronome, Typeset<MetronomeContent> layout) {
            metronomes.put(metronome, layout);
        }

        public void putSongTempoMark(Typeset<MetronomeContent> layout) {
            songTempoMark = layout;
        }

        /**
         * @param layout where the block is drawn, its own offset included
         */
        public void putAttribution(Typeset<TextBlock> layout) {
            attribution = layout;
        }

        public void putTuplet(Tuplet tuplet, BracketFrame layout) {
            tuplets.put(tuplet, layout);
        }

        public void putEnding(Ending ending, Volta layout) {
            endings.put(ending, layout);
        }

        /**
         * @param mark a mark whose layout is already recorded
         */
        public <E extends OffsetMark & IntrinsicHeight> Plain requirePlain(E mark) {
            return require(plains, mark);
        }

        /**
         * Must be called once, after the last layout is recorded. The user owns any overlap that
         * results.
         */
        public void applyUserOffsets() {
            shiftByUserOffsets(plains, Plain::shiftedBy);
            shiftByUserOffsets(annotations, Typeset::shiftedBy);
            shiftByUserOffsets(metronomes, Typeset::shiftedBy);
            shiftByUserOffsets(tuplets, BracketFrame::shiftedBy);
            shiftByUserOffsets(endings, Volta::shiftedBy);
        }

        /** Every layout recorded, the song's tempo mark and the attribution block included. */
        public List<DecorationLayout> placedLayouts() {
            var placed = new ArrayList<>(allLayouts().values());

            if (songTempoMark != null) {
                placed.add(songTempoMark);
            }

            if (attribution != null) {
                placed.add(attribution);
            }

            return placed;
        }

        private static <E extends OffsetMark, L extends DecorationLayout> void shiftByUserOffsets(
            Map<E, L> layouts, BiFunction<L, UserOffset, L> shiftedBy) {

            layouts.replaceAll((element, layout) -> shiftedBy.apply(layout, element.getUserOffset()));
        }

        /** Later writes to this builder do not affect the returned table. */
        public DecorationLayouts build() {
            return new DecorationLayouts(this);
        }

        private Map<OffsetMark, DecorationLayout> allLayouts() {
            var all = new HashMap<OffsetMark, DecorationLayout>(plains);
            all.putAll(annotations);
            all.putAll(metronomes);
            all.putAll(tuplets);
            all.putAll(endings);

            return all;
        }
    }
}
