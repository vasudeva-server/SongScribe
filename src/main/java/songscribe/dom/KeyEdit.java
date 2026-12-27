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
import java.util.List;

import songscribe.dom.StaffElementRun.EffectiveRange;

/**
 * A key written at a {@link KeyChangeSite}, before it happens: the elements it inserts, the key
 * changes it deletes, and every line it changes as it will leave that line.
 *
 * <p>An existing key change that is given the key in front of it is deleted, because it would draw
 * nothing.
 *
 * <p>The song must not change between {@link #of} and {@link #apply}.
 */
public final class KeyEdit {

    /**
     * What an edit does to the key written at its site. The key changes that it strands do not count.
     */
    public enum Effect {
        ADDS_KEY_CHANGE,
        REMOVES_KEY_CHANGE,

        /**
         * Every edit of the key at the start of a line is one of these, also when the line gets a key
         * of its own or goes back to the key it inherits.
         */
        REWRITES_KEY
    }

    private final Write write;
    private final KeyChangeStranding stranding;
    private final ProjectedSong projectedSong;
    private final List<ProjectedLine> lines;

    private KeyEdit(Write write) {
        this.write = write;
        stranding = write.stranding();
        projectedSong = ProjectedSong.asItStands(write.line().getSong());

        // In the order of apply(), because the ranges name indices from before the insertion.
        for (var stranded : stranding.lines()) {
            projectedSong.projectedLine(stranded.line()).deleteRanges(stranded.ranges());
        }

        var editedLine = projectedSong.projectedLine(write.line());
        write.project(editedLine);
        lines = linesInMovedKeysAround(editedLine);
    }

    /**
     * @param key not the key in effect at {@code site} (see {@link KeyChangeSite#wouldChangeAnything}),
     *            because a new key change that restates the key before it draws nothing, and a song
     *            may not hold one
     */
    public static KeyEdit of(KeyChangeSite site, Key key) {
        return new KeyEdit(switch (site) {
            case KeyChangeSite.LineKey(var line) -> new LineKey(line, key);
            case KeyChangeSite.ExistingKeyChange(var keyChange) -> writeOver(keyChange, key);
            case KeyChangeSite.NewPosition(var line, var index) -> insertionAt(line, index, key);
        });
    }

    private static Write writeOver(KeyChangeElement keyChange, Key key) {
        var line = keyChange.requireParentLine();
        var index = line.getElementIndex(keyChange);

        return key == line.keyBefore(index)
            ? new Removal(line, line.restatingKeyChangeRange(index))
            : new Rewrite(keyChange, key);
    }

    private static Write insertionAt(Line line, int index, Key key) {
        var inserted = new ArrayList<StaffElement>();

        if (line.needsBarlineBeforeKeyChangeAt(index)) {
            inserted.add(ElementType.SINGLE_BARLINE.newInstance());
        }

        inserted.add(new KeyChangeElement(key));

        return new Insertion(line, index, key, List.copyOf(inserted));
    }

    private static List<ProjectedLine> linesInMovedKeysAround(ProjectedLine editedLine) {
        var changed = new ArrayList<ProjectedLine>();
        var previousLine = editedLine.previousRun();

        if (previousLine != null && editedLine.startsInMovedKey()) {
            changed.add(previousLine);
        }

        changed.add(editedLine);

        // A line that starts in the key it started in also ends in the key it ended in, so no line
        // after it changes.
        for (var followingLine = editedLine.nextRun();
                followingLine != null && followingLine.startsInMovedKey();
                followingLine = followingLine.nextRun()) {
            changed.add(followingLine);
        }

        return List.copyOf(changed);
    }

    /**
     * The line that the key is written on, which is always one of {@link #lines()}.
     */
    public Line editedLine() {
        return write.line();
    }

    public Effect effect() {
        return write.effect();
    }

    /**
     * In song order and consecutive: the line before the edited one, when the edit moves the key
     * that the edited line starts in, because its cautionary key signature shows that key; the
     * edited line; then each following line whose starting key the edit moves. No other line is laid
     * out differently, except one where a note gains or loses an accidental or the mark of a missing
     * lyric.
     */
    public List<ProjectedLine> lines() {
        return lines;
    }

    public ProjectedSong projectedSong() {
        return projectedSong;
    }

    /**
     * Touches no note.
     *
     * @return the accidental state of each note whose state the edit changes, as it will be once
     * the edit lands; the notes can be on lines that this edit does not hold
     */
    public List<AccidentalChain.Restamp> walk() {
        return AccidentalChain.walk(projectedSong, write.chainEdit());
    }

    /**
     * The song has an open modification bracket or suspended mutation tracking.
     */
    public void apply() {
        // Swept first, because the ranges name indices from before the insertion.
        stranding.sweep();
        write.commit();
    }

    /**
     * What the edit does on the line it is made on.
     */
    private sealed interface Write {

        Line line();

        Effect effect();

        KeyChangeStranding stranding();

        /**
         * @param swept the line without the ranges that {@link #stranding} names on it
         */
        void project(ProjectedLine swept);

        ChainEdit chainEdit();

        /**
         * The stranding is swept already.
         */
        void commit();
    }

    private record LineKey(Line line, Key key) implements Write {

        @Override
        public Effect effect() {
            return Effect.REWRITES_KEY;
        }

        @Override
        public KeyChangeStranding stranding() {
            return KeyChangeStranding.ofLineKeyChange(line, key);
        }

        @Override
        public void project(ProjectedLine swept) {
            swept.rekeyTo(key);
        }

        @Override
        public ChainEdit chainEdit() {
            return ChainEdit.lineRekeyed(line.index());
        }

        @Override
        public void commit() {
            line.setKey(key);
        }
    }

    private record Rewrite(KeyChangeElement keyChange, Key key) implements Write {

        @Override
        public Line line() {
            return keyChange.requireParentLine();
        }

        private int index() {
            return line().getElementIndex(keyChange);
        }

        @Override
        public Effect effect() {
            return Effect.REWRITES_KEY;
        }

        @Override
        public KeyChangeStranding stranding() {
            var line = line();

            // What stands before this key change is untouched by this edit.
            var successorIndex = index() + 1;

            return KeyChangeStranding.ofMidLineEdit(
                line, line.redundantKeyChangeRanges(successorIndex, key), line.keyAtEndUnder(successorIndex, key));
        }

        @Override
        public void project(ProjectedLine swept) {
            swept.setElement(index(), new KeyChangeElement(key));
        }

        @Override
        public ChainEdit chainEdit() {
            return ChainEdit.rekeyingFrom(new Cursor(line().index(), index()));
        }

        @Override
        public void commit() {
            line().write(keyChange, new ElementWrite.SetKey(key));
        }
    }

    private record Removal(Line line, EffectiveRange restating) implements Write {

        @Override
        public Effect effect() {
            return Effect.REMOVES_KEY_CHANGE;
        }

        @Override
        public KeyChangeStranding stranding() {
            var removedRange = restating.range();
            var successorIndex = removedRange.end() + 1;
            var key = line.keyBefore(removedRange.end());

            var strandedOnLine = new ArrayList<EffectiveRange>();
            strandedOnLine.add(restating);
            strandedOnLine.addAll(line.redundantKeyChangeRanges(successorIndex, key));

            return KeyChangeStranding.ofMidLineEdit(line, strandedOnLine, line.keyAtEndUnder(successorIndex, key));
        }

        @Override
        public void project(ProjectedLine swept) {
            // The key change is in its own stranding, so the sweep removed it.
        }

        @Override
        public ChainEdit chainEdit() {
            return ChainEdit.rekeyingFrom(new Cursor(line.index(), restating.range().begin()));
        }

        @Override
        public void commit() {
            // The key change is in its own stranding, so the sweep removed it.
        }
    }

    private record Insertion(Line line, int index, Key key, List<StaffElement> inserted) implements Write {

        @Override
        public Effect effect() {
            return Effect.ADDS_KEY_CHANGE;
        }

        @Override
        public KeyChangeStranding stranding() {
            return KeyChangeStranding.ofMidLineEdit(
                line, line.redundantKeyChangeRanges(index, key), line.keyAtEndUnder(index, key));
        }

        @Override
        public void project(ProjectedLine swept) {
            swept.insertRun(index, inserted);
        }

        @Override
        public ChainEdit chainEdit() {
            return ChainEdit.inserted(new Cursor(line.index(), index), inserted);
        }

        @Override
        public void commit() {
            line.insertRun(index, inserted);
        }
    }
}
