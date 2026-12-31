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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

/**
 * One line as an edit will leave it: its elements, their lyrics and the key it starts in. The line
 * itself does not change.
 *
 * <p>Read before the edit commits.
 *
 * <p>An element is the live one, so its own lyrics are those from before the edit: ask
 * {@link #lyricAt}. Only a note whose slide the edit changes is a copy. A write to this run changes
 * the projection, and never an element of the line.
 *
 * <p>The edit leaves the song's terminal, when the line holds it, as the last element.
 */
public final class ProjectedLine implements LyricRun<ProjectedLine>, EditableRun {

    /**
     * @param lineIndex the index on the line whose place the element keeps, also when it replaces the
     *                  element there; null for an element that the edit inserts
     * @param lyrics    the lyrics that the edit leaves on the element
     */
    private record Slot(StaffElement element, @Nullable Integer lineIndex, Map<Script, Lyric> lyrics) {

        static Slot of(StaffElement element, @Nullable Integer lineIndex) {
            return new Slot(element, lineIndex, element.getLyrics());
        }

        boolean keepsPlaceIn(ElementRange lineRange) {
            return lineIndex != null && lineRange.contains(lineIndex);
        }

        Slot withElement(StaffElement newElement) {
            return new Slot(newElement, lineIndex, lyrics);
        }

        Slot after(Script script, LyricWrite lyricWrite) {
            var written = new EnumMap<Script, Lyric>(Script.class);
            written.putAll(lyrics);

            switch (lyricWrite) {
                case LyricWrite.Erase() -> written.remove(script);
                case LyricWrite.Store(var lyric) -> written.put(script, lyric);
            }

            return new Slot(element, lineIndex, written);
        }
    }

    private final ProjectedSong projectedSong;
    private final Line line;
    private final List<Slot> slots;

    /** Beams of the line that the edit removes, whatever it does to their elements. */
    private final Set<Beam> beamsLeftOut = new HashSet<>();

    /** Null when the line inherits the key it starts in. */
    private @Nullable Key ownKey;

    /**
     * The line as it stands.
     *
     * @param line one of its song's lines
     */
    ProjectedLine(ProjectedSong projectedSong, Line line) {
        this(projectedSong, line, new ArrayList<>(line.elementCount()), line.getKey());

        for (var i = 0; i < line.elementCount(); i++) {
            slots.add(Slot.of(line.getElement(i), i));
        }
    }

    private ProjectedLine(ProjectedSong projectedSong, Line line, List<Slot> slots, @Nullable Key ownKey) {
        this.projectedSong = projectedSong;
        this.line = line;
        this.slots = slots;
        this.ownKey = ownKey;
    }

    ProjectedLine copyIn(ProjectedSong copiedSong) {
        var copy = new ProjectedLine(copiedSong, line, new ArrayList<>(slots), ownKey);
        copy.beamsLeftOut.addAll(beamsLeftOut);

        return copy;
    }

    /**
     * @param beams beams of the line, which {@link #beamJoining} then never answers
     */
    void leaveOut(List<Beam> beams) {
        beamsLeftOut.addAll(beams);
    }

    void rekeyTo(Key key) {
        ownKey = key;
    }

    /**
     * As {@link Line#insertRun}.
     *
     * @param index in {@code 0..elementCount()}
     */
    void insertRun(int index, List<? extends StaffElement> run) {
        insertWithRepairs(
            index, run, () -> slots.addAll(index, run.stream().map(element -> Slot.of(element, null)).toList()));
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

            slots.subList(range.begin(), range.end() + 1).clear();
        });
    }

    /**
     * @param ranges indices of this projection, ascending and pairwise disjoint
     */
    void deleteRanges(List<EffectiveRange> ranges) {
        ranges.reversed().forEach(this::deleteRange);
    }

    /**
     * As {@link Line#setElement}. A tie into the replaced element is judged against what then
     * follows its anchor.
     */
    @Override
    public void setElement(int index, StaffElement element) {
        var newElements = new TreeMap<Integer, StaffElement>();
        newElements.put(index, element);

        replace(newElements);
    }

    /**
     * As {@link Line#replace}.
     */
    void replace(SortedMap<Integer, ? extends StaffElement> newElements) {
        replaceWithRepairs(newElements, () -> newElements.forEach((index, element) ->
            slots.set(index, Slot.of(element, slots.get(index).lineIndex()))));
    }

    @Override
    public <E extends StaffElement> void write(E element, ElementWrite<? super E> write) {
        var index = indexOf(element);
        var written = ElementWrite.appliedAll(element, write);

        slots.set(index, slots.get(index).withElement(written));
    }

    @Override
    public void writeLyric(StaffElement element, Script script, LyricWrite lyricWrite) {
        var index = indexOf(element);

        slots.set(index, slots.get(index).after(script, lyricWrite));
    }

    @Override
    public @Nullable Lyric lyricAt(int index, Script script) {
        return slots.get(index).lyrics().get(script);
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
     * @return null when the element joins no beam of the line after the edit. A beam that the edit
     *         itself adds is not known here.
     */
    public @Nullable Beam beamJoining(int index) {
        if (!Beam.joinsWithinSpan(getElement(index))) {
            return null;
        }

        for (var beam : line.spanRegistry().findSpans(Beam.class)) {
            if (!beamsLeftOut.contains(beam)) {
                var left = rangeLeftOf(beam);

                if (left != null && left.contains(index)) {
                    return beam;
                }
            }
        }

        return null;
    }

    /**
     * @return the indices of this projection that {@code beam} covers after the edit; null when the
     *         edit leaves no beam
     */
    private @Nullable ElementRange rangeLeftOf(Beam beam) {
        var lineRange = beam.range();
        var standing = IntStream.range(0, slots.size())
            .filter(index -> slots.get(index).keepsPlaceIn(lineRange))
            .toArray();

        if (standing.length == 0) {
            return null;
        }

        // An element that the edit inserts between two of these is in the range too.
        return Beam.rangeLeft(
            new ProjectedElements(elementCount(), this::getElement),
            new ElementRange(standing[0], standing[standing.length - 1]));
    }

    @Override
    public StaffElement getElement(int index) {
        return slots.get(index).element();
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
