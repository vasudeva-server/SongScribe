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
import songscribe.message.mutation.ElementField;

/**
 * A key written at a {@link KeyChangeSite}, before it happens: the elements it inserts, the key
 * changes it deletes, and every line it reaches as it will leave that line.
 *
 * <p>An existing key change that is given the key in front of it is deleted, because it would draw
 * nothing.
 *
 * <p>The song must not change between {@link #of} and {@link #apply}.
 */
public final class KeyEdit {

    private final Write write;
    private final KeyChangeStranding stranding;
    private final List<ProjectedLine> lines;

    private KeyEdit(Write write) {
        this.write = write;
        stranding = write.stranding();
        lines = projectLines();
    }

    /**
     * @param site a {@link KeyChangeSite.NewPosition} is at a position that
     *             {@link Line#canInsertKeyChangeAt} accepts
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

    private List<ProjectedLine> projectLines() {
        var editedLine = write.line();
        var projected = new ArrayList<ProjectedLine>();
        var previousLine = editedLine.previousLine();

        if (previousLine != null) {
            projected.add(ProjectedLine.asItStands(previousLine));
        }

        for (var stranded : stranding.lines()) {
            var swept = afterSweep(stranded);
            projected.add(stranded.line() == editedLine
                ? write.project(swept)
                : swept.inheriting(projected.getLast().keyAtEndOfLine()));
        }

        return List.copyOf(projected);
    }

    private static ProjectedLine afterSweep(KeyChangeStranding.Stranded stranded) {
        return ProjectedLine.asItStands(stranded.line())
            .withoutRanges(stranded.ranges().stream().map(EffectiveRange::range).toList());
    }

    /**
     * In song order and consecutive: the line before the edited one, when there is one, because
     * its cautionary key signature shows the key that the edited line starts in; the edited line;
     * then each line that inherits its key from it. A line after these changes only when its own key
     * restates the key it will inherit: it loses that key, and {@link #walk} can name its notes.
     */
    public List<ProjectedLine> lines() {
        return lines;
    }

    /**
     * Touches no note.
     */
    public List<AccidentalChain.Restamp> walk() {
        return AccidentalChain.walk(new ProjectedSong(lines), write.chainEdit());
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

        KeyChangeStranding stranding();

        /**
         * @param swept the line without the ranges that {@link #stranding} names on it
         */
        ProjectedLine project(ProjectedLine swept);

        ChainEdit chainEdit();

        /**
         * The stranding is swept already.
         */
        void commit();
    }

    private record LineKey(Line line, Key key) implements Write {

        @Override
        public KeyChangeStranding stranding() {
            return KeyChangeStranding.ofLineKeyChange(line, key);
        }

        @Override
        public ProjectedLine project(ProjectedLine swept) {
            return swept.rekeyedTo(key);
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
        public KeyChangeStranding stranding() {
            var line = line();

            // What stands before this key change is untouched by this edit.
            var successorIndex = index() + 1;

            return KeyChangeStranding.ofMidLineEdit(
                line, line.redundantKeyChangeRanges(successorIndex, key), line.keyAtEndUnder(successorIndex, key));
        }

        @Override
        public ProjectedLine project(ProjectedLine swept) {
            return swept.withStandIn(index(), new KeyChangeElement(key));
        }

        @Override
        public ChainEdit chainEdit() {
            return ChainEdit.rekeyingFrom(new Cursor(line().index(), index()));
        }

        @Override
        public void commit() {
            line().modifyElement(index(), ElementField.KEY, () -> keyChange.setKey(key));
        }
    }

    private record Removal(Line line, EffectiveRange restating) implements Write {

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
        public ProjectedLine project(ProjectedLine swept) {
            return swept;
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
        public KeyChangeStranding stranding() {
            return KeyChangeStranding.ofMidLineEdit(
                line, line.redundantKeyChangeRanges(index, key), line.keyAtEndUnder(index, key));
        }

        @Override
        public ProjectedLine project(ProjectedLine swept) {
            return swept.inserting(index, inserted);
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
