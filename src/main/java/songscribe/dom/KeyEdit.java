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
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.ElementField;

/**
 * A key written at a {@link KeyChangeSite}, before it happens: the elements it inserts, the key
 * changes it deletes, and every line it reaches as it will leave that line.
 *
 * <p>The song must not change between {@link #of} and {@link #apply}.
 */
public final class KeyEdit {

    private final KeyChangeSite site;
    private final Key key;
    private final List<StaffElement> inserted;
    private final KeyChangeStranding stranding;

    /** A key change given the key in front of it would draw nothing, so the edit deletes it instead. */
    private final boolean deletesBoundKeyChange;

    private final List<ProjectedLine> lines;

    private KeyEdit(
        KeyChangeSite site, Key key, List<? extends StaffElement> inserted, KeyChangeStranding stranding) {

        this.site = site;
        this.key = key;
        this.inserted = List.copyOf(inserted);
        this.stranding = stranding;
        deletesBoundKeyChange = deletesBoundKeyChange(site, key);
        lines = projectLines();
    }

    /**
     * @param site a {@link KeyChangeSite.Binding#NEW_POSITION} site is at a position that
     *             {@link Line#canInsertKeyChangeAt} accepts
     */
    public static KeyEdit of(KeyChangeSite site, Key key) {
        return switch (site.binding()) {
            case LINE_KEY -> new KeyEdit(
                site, key, List.of(), KeyChangeStranding.ofLineKeyChange(site.line(), key));
            case EXISTING_KEY_CHANGE -> changing(site, key);
            case NEW_POSITION -> inserting(site, key);
        };
    }

    private static KeyEdit changing(KeyChangeSite site, Key key) {
        var line = site.line();
        var index = site.elementIndex();
        var strandedOnLine = new ArrayList<EffectiveRange>();

        if (deletesBoundKeyChange(site, key)) {
            strandedOnLine.add(line.effectiveRange(ElementRange.single(index)));
        }

        // Scanning from past this key change: what stands before it is untouched by this edit.
        var successorIndex = index + 1;
        strandedOnLine.addAll(line.redundantKeyChangeRanges(successorIndex, key));

        return new KeyEdit(
            site, key, List.of(),
            KeyChangeStranding.ofMidLineEdit(line, strandedOnLine, line.keyAtEndUnder(successorIndex, key)));
    }

    private static KeyEdit inserting(KeyChangeSite site, Key key) {
        var line = site.line();
        var index = site.elementIndex();
        var inserted = new ArrayList<StaffElement>();

        if (line.needsBarlineBeforeKeyChangeAt(index)) {
            inserted.add(ElementType.SINGLE_BARLINE.newInstance());
        }

        inserted.add(new KeyChangeElement(key));

        return new KeyEdit(
            site, key, inserted,
            KeyChangeStranding.ofMidLineEdit(
                line, line.redundantKeyChangeRanges(index, key), line.keyAtEndUnder(index, key)));
    }

    private static boolean deletesBoundKeyChange(KeyChangeSite site, Key key) {
        return site.binding() == KeyChangeSite.Binding.EXISTING_KEY_CHANGE
            && key == site.line().keyBefore(site.elementIndex());
    }

    private List<ProjectedLine> projectLines() {
        var editedLine = site.line();
        var projected = new ArrayList<ProjectedLine>();
        var previousLine = editedLine.previousLine();

        if (previousLine != null) {
            projected.add(ProjectedLine.asItStands(previousLine));
        }

        for (var stranded : stranding.lines()) {
            var line = stranded.line();
            projected.add(line == editedLine
                ? projectEditedLine(stranded)
                : afterSweep(stranded).startingIn(projected.getLast().keyAtEndOfLine()));
        }

        return List.copyOf(projected);
    }

    private ProjectedLine projectEditedLine(KeyChangeStranding.Stranded stranded) {
        var swept = afterSweep(stranded);
        var index = site.elementIndex();

        return switch (site.binding()) {
            case LINE_KEY -> swept.startingIn(key);
            case EXISTING_KEY_CHANGE -> deletesBoundKeyChange
                ? swept
                : swept.withStandIn(index, new KeyChangeElement(key));
            case NEW_POSITION -> swept.inserting(index, inserted);
        };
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
        var binding = site.binding();
        var line = site.line();
        var lineIndex = line.index();
        var index = site.elementIndex();

        var chainEdit = switch (binding) {
            case LINE_KEY -> ChainEdit.lineRekeyed(lineIndex);
            case EXISTING_KEY_CHANGE -> {
                var firstChangedIndex = deletesBoundKeyChange
                    ? line.effectiveRange(ElementRange.single(index)).range().begin()
                    : index;
                yield ChainEdit.rekeyingFrom(new Cursor(lineIndex, firstChangedIndex));
            }
            case NEW_POSITION -> ChainEdit.inserted(new Cursor(lineIndex, index), inserted);
        };
        var rekeyedLine = binding == KeyChangeSite.Binding.LINE_KEY ? line : null;

        return AccidentalChain.walk(new ProjectedSong(lines, rekeyedLine), chainEdit);
    }

    /**
     * The song has an open modification bracket or suspended mutation tracking.
     */
    public void apply() {
        var line = site.line();
        var index = site.elementIndex();

        // Swept first, because the ranges name indices from before the insertion.
        stranding.sweep();

        switch (site.binding()) {
            case LINE_KEY -> line.setKey(key);
            case EXISTING_KEY_CHANGE -> {
                if (!deletesBoundKeyChange) {
                    var keyChange = site.boundKeyChange();
                    line.modifyElement(index, ElementField.KEY, () -> keyChange.setKey(key));
                }
            }
            case NEW_POSITION -> line.insertRun(index, inserted);
        }
    }
}
