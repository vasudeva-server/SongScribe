/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.dom;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

/**
 * One line as an edit will leave it: its elements, their lyrics and the key it starts in. The line
 * itself does not change.
 *
 * <p>Read before the edit commits.
 *
 * <p>An element is the live one, so its own lyrics and its own {@link LinePlace} are those from
 * before the edit: ask {@link #lyricAt} and {@link #linePlaceAt}. Only a note whose slide the edit
 * changes is a copy. A write to this run changes the projection, and never an element of the line.
 *
 * <p>The spans over the line are projected too: each step of the edit does to them what the same step
 * does on the line ({@link SpanSweep}).
 *
 * <p>The edit leaves the song's terminal, when the line holds it, as the last element.
 */
public final class ProjectedLine implements LyricRun<ProjectedLine>, EditableRun {

    /**
     * @param lineIndex the index on the line whose place the element keeps, also when it replaces the
     *                  element there; null for an element that the edit inserts
     * @param lyrics    the lyrics that the edit leaves on the element
     * @param linePlace the place that the edit leaves the element in
     */
    private record Slot(
        StaffElement element,
        @Nullable Integer lineIndex,
        Map<Script, Lyric> lyrics,
        LinePlace linePlace
    ) {

        static Slot of(StaffElement element, @Nullable Integer lineIndex) {
            return new Slot(element, lineIndex, element.getLyrics(), LinePlace.of(element));
        }

        Slot withElement(StaffElement newElement) {
            return new Slot(newElement, lineIndex, lyrics, linePlace);
        }

        Slot withLinePlace(LinePlace newLinePlace) {
            return new Slot(element, lineIndex, lyrics, newLinePlace);
        }

        Slot withLyric(Script script, Lyric lyric) {
            var written = copyOfLyrics();
            written.put(script, lyric);

            return new Slot(element, lineIndex, written, linePlace);
        }

        Slot withoutLyric(Script script) {
            var written = copyOfLyrics();
            written.remove(script);

            return new Slot(element, lineIndex, written, linePlace);
        }

        private Map<Script, Lyric> copyOfLyrics() {
            var copy = new EnumMap<Script, Lyric>(Script.class);
            copy.putAll(lyrics);

            return copy;
        }
    }

    private final ProjectedSong projectedSong;
    private final Line line;
    private final List<Slot> slots;

    /** Null when the line inherits the key it starts in. */
    private @Nullable Key ownKey;

    /**
     * Each stands on elements of this projection. One that the edit leaves as it was is the span of the
     * line, so none of them may be changed.
     */
    private List<Span<?>> spans;

    /**
     * The line as it stands.
     *
     * @param line one of its song's lines
     */
    ProjectedLine(ProjectedSong projectedSong, Line line) {
        this(projectedSong, line, new ArrayList<>(line.elementCount()), line.spanRegistry().getSpans());
        ownKey = line.getKey();

        for (var i = 0; i < line.elementCount(); i++) {
            slots.add(Slot.of(line.getElement(i), i));
        }
    }

    private ProjectedLine(ProjectedSong projectedSong, Line line, List<Slot> slots, List<Span<?>> spans) {
        this.projectedSong = projectedSong;
        this.line = line;
        this.slots = slots;
        this.spans = List.copyOf(spans);
    }

    ProjectedLine copyIn(ProjectedSong copiedSong) {
        var copy = new ProjectedLine(copiedSong, line, new ArrayList<>(slots), spans);
        copy.ownKey = ownKey;

        return copy;
    }

    void removeSpans(List<Span<?>> removed) {
        spans = spans.stream().filter(span -> !removed.contains(span)).toList();
    }

    /**
     * A hairpin that the finished edit joins to a neighbor stays apart here.
     *
     * @param added on elements of this projection, and on no line yet
     */
    void addSpans(List<Span<?>> added) {
        spans = Stream.concat(spans.stream(), added.stream()).toList();
    }

    private void sweepSpans(ElementChange change) {
        spans = SpanSweep.of(change, spans).appliedTo(spans);
    }

    void rekeyTo(Key key) {
        ownKey = key;
    }

    /**
     * As {@link Line#insertRun}.
     *
     * @param index in {@code 0..elementCount()}
     */
    @Override
    public void insertRun(int index, List<? extends StaffElement> run) {
        insertWithRepairs(index, run, () -> {
            for (var i = 0; i < run.size(); i++) {
                var element = run.get(i);
                sweepSpans(new ElementChange.Insertion(this, index + i, element));
                slots.add(index + i, Slot.of(element, null));
            }
        });
    }

    @Override
    public void deleteRange(EffectiveRange effectiveRange) {
        deleteRange(effectiveRange.range());
    }

    /**
     * As {@link Line#deleteRange}, so a tie that ends on a deleted element is gone.
     */
    void deleteRange(ElementRange range) {
        removeWithRepairs(range, () -> {
            var anchor = endsTieWalk(range) ? tieAnchorBefore(range.begin()) : null;

            if (anchor != null) {
                projectedSong.untie(anchor);
            }

            sweepSpans(new ElementChange.Deletion(this, range));
            slots.subList(range.begin(), range.end() + 1).clear();
        });
    }

    /**
     * @param ranges indices of this projection, ascending and pairwise disjoint
     */
    void deleteRanges(List<EffectiveRange> ranges) {
        ranges.reversed().forEach(this::deleteRange);
    }

    @Override
    public void setElement(int index, StaffElement element) {
        var newElements = new TreeMap<Integer, StaffElement>();
        newElements.put(index, element);

        replace(newElements);
    }

    /**
     * As {@link Line#replace}. A tie into a replaced element is judged against what then follows its
     * anchor.
     */
    void replace(SortedMap<Integer, ? extends StaffElement> newElements) {
        replaceWithRepairs(newElements, () -> {
            sweepSpans(new ElementChange.Replacement(this, new TreeMap<>(newElements)));

            newElements.forEach((index, element) -> {
                var replaced = slots.get(index);
                slots.set(index, Slot.of(element, replaced.lineIndex()));
                moveOnto(replaced.element(), element);
            });
        });
    }

    /**
     * What stood on or was known by {@code replaced} now goes by {@code element}, which has its place.
     */
    private void moveOnto(StaffElement replaced, StaffElement element) {
        projectedSong.replaced(replaced, element);
        spans = spans.stream().<Span<?>>map(span -> repointed(span, replaced, element)).toList();
    }

    private static Span<?> repointed(Span<?> span, StaffElement replaced, StaffElement element) {
        var anchor = span.getAnchorElement();
        var end = span.getEndElement();

        if (anchor != replaced && end != replaced) {
            return span;
        }

        return span.copyTo(anchor == replaced ? element : anchor, end == replaced ? element : end);
    }

    @Override
    public <E extends StaffElement> void write(E element, ElementWrite<? super E> write) {
        var index = indexOf(element);
        var slot = slots.get(index);
        sweepSpans(new ElementChange.Modification(this, index, Set.of(write.field())));

        // Without the type argument, because a switch over the writes of one kind of element accepts no
        // write of another kind.
        ElementWrite<?> made = write;

        switch (made) {
            case ElementWrite.SetLinePlace setLinePlace ->
                slots.set(index, slot.withLinePlace(setLinePlace.place()));
            case ElementWrite.PutLyric putLyric ->
                slots.set(index, slot.withLyric(putLyric.script(), putLyric.lyric()));
            case ElementWrite.RemoveLyric removeLyric ->
                slots.set(index, slot.withoutLyric(removeLyric.script()));
            default -> {
                var written = ElementWrite.appliedAll(element, write);
                slots.set(index, slot.withElement(written));
                moveOnto(element, written);
            }
        }
    }

    @Override
    public @Nullable Lyric lyricAt(int index, Script script) {
        return slots.get(index).lyrics().get(script);
    }

    @Override
    public LinePlace linePlaceAt(int index) {
        return slots.get(index).linePlace();
    }

    /**
     * Whether this is a line that {@link ProjectedSong#linesWithChangedLyrics} answers.
     */
    boolean changesLyrics(Script script) {
        var elementCount = elementCount();

        if (elementCount != line.elementCount()) {
            return true;
        }

        for (var i = 0; i < elementCount; i++) {
            if (getElement(i) != line.getElement(i)
                    || !Objects.equals(lyricAt(i, script), line.lyricAt(i, script))
                    || isSyllableMissingAt(i, script) != line.isSyllableMissingAt(i, script)) {
                return true;
            }
        }

        return false;
    }

    /**
     * @param before a position in {@code 0..elementCount()}; the element there is not examined
     * @return the element that a tie into {@code before} starts on, here or on the line before;
     *     null when neither holds one
     */
    private @Nullable StaffElement tieAnchorBefore(int before) {
        return Tie.anchorBefore(this, before);
    }

    public Line line() {
        return line;
    }

    public Key startKey() {
        var key = ownKey;

        if (key != null) {
            return key;
        }

        var previous = previousRun();

        return previous == null ? line.getRunningKey() : previous.keyAtEndOfLine();
    }

    /**
     * @return null when the line is its song's last line
     */
    public @Nullable Key nextLineStartKey() {
        var next = nextRun();

        return next == null ? null : next.startKey();
    }

    boolean startsInMovedKey() {
        return startKey() != line.getRunningKey();
    }

    /**
     * @return null when the line inherits the key it starts in
     */
    @Nullable Key ownKey() {
        return ownKey;
    }

    /**
     * @param index an insertion index, {@code 0..elementCount()}
     */
    public Key keyBefore(int index) {
        return keyBefore(index, startKey());
    }

    public Key keyAtEndOfLine() {
        return keyBefore(elementCount());
    }

    /**
     * Only for its identity and its presence: the beam can stand on elements that are on no line yet,
     * and it then answers nothing about them.
     *
     * @return null when the element joins no beam
     */
    public @Nullable Beam beamJoining(int index) {
        if (!Beam.joinsWithinSpan(getElement(index))) {
            return null;
        }

        for (var span : spans) {
            if (span instanceof Beam beam
                    && indexOf(beam.getAnchorElement()) <= index
                    && index <= indexOf(beam.getEndElement())) {
                return beam;
            }
        }

        return null;
    }

    @Override
    public StaffElement getElement(int index) {
        return slots.get(index).element();
    }

    /**
     * The element of the line that has its place here, also when this projection holds a copy of it or
     * the element that the edit puts in its place.
     *
     * @return null for an element that the edit inserts
     */
    public @Nullable StaffElement lineElementAt(int index) {
        var lineIndex = slots.get(index).lineIndex();

        return lineIndex == null ? null : line.getElement(lineIndex);
    }

    @Override
    public int elementCount() {
        return slots.size();
    }

    @Override
    public int effectiveElementCount() {
        return slots.size() - (line.elementCount() - line.effectiveElementCount());
    }

    /**
     * The edit must not empty or fill a line before this one, because the answer is that of the
     * line as it stands.
     */
    @Override
    public boolean isSongStartAt(int index) {
        return line.isSongStartAt(index);
    }

    @Override
    public boolean breaksSpanWithBarlineAt(int index) {
        return hasGlissandoInto(index) || SpanSweep.isBrokenByBarlineAt(this, index, spans);
    }

    /**
     * Whether a tie reaches the element once the edit lands. Asked with the accidental states that
     * the edit gives the notes in place, because a tie stays only between two notes that sound one
     * alteration.
     */
    @Override
    public boolean isReachedByTie(int index) {
        var anchor = tieAnchorBefore(index);

        return anchor != null && !projectedSong.isUntied(anchor) && Tie.holdsFrom(anchor, getElement(index));
    }

    @Override
    public @Nullable ProjectedLine previousRun() {
        var lineIndex = line.index();

        return lineIndex == 0 ? null : projectedSong.run(lineIndex - 1);
    }

    @Override
    public @Nullable ProjectedLine nextRun() {
        var nextIndex = line.index() + 1;

        return nextIndex == projectedSong.lineCount() ? null : projectedSong.run(nextIndex);
    }

    @Override
    public int indexOf(StaffElement element) {
        var index = positionOf(element);

        if (index == null) {
            throw new IllegalArgumentException("element is not in this projection");
        }

        return index;
    }

    @Override
    public boolean contains(StaffElement element) {
        return positionOf(element) != null;
    }

    /**
     * @return null when {@code element} is not in this projection
     */
    private @Nullable Integer positionOf(StaffElement element) {
        for (var i = 0; i < slots.size(); i++) {
            if (slots.get(i).element() == element) {
                return i;
            }
        }

        return null;
    }

    @Override
    public LyricChain<ProjectedLine> lyricChain(Script script) {
        return new LyricChain<>(this, script);
    }
}
