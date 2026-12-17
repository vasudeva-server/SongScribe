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

import org.jspecify.annotations.Nullable;

import songscribe.error.RuntimeError;

/**
 * Owns the song's terminal invariant: the last element of the last line is always a valid
 * terminal (one of {@link TerminalType}).
 *
 * <p>The terminal policy: a {@code FINAL_DOUBLE_BARLINE} exists only in the terminal position,
 * and the terminal may not be removed, only replaced by another terminal type. The policy is not
 * enforced while this class is maintaining the invariant, nor in a load, a suspension or a replay,
 * because those pass through states that violate the invariant on the way to one that holds.
 */
final class TerminalMaintainer {

    private final Song song;

    private final NestingCounter maintenance = new NestingCounter();

    TerminalMaintainer(Song song) {
        this.song = song;
    }

    /**
     * Must be called inside an open modification bracket, or during a load.
     *
     * @param previousLastLine null when no earlier last line holds a terminal to move
     */
    void maintainOnLastLineChange(@Nullable Line previousLastLine, Line newLastLine) {
        maintenance.during(() -> moveTerminal(previousLastLine, newLastLine));
    }

    private void moveTerminal(@Nullable Line previousLastLine, Line newLastLine) {
        var outgoingTerminalType = outgoingTerminalType(previousLastLine, newLastLine);
        var typeToInstall = terminalTypeToInstall(outgoingTerminalType, newLastLine);

        var addedTerminal = typeToInstall.newElement();

        //noinspection ConstantValue
        if (outgoingTerminalType != null && previousLastLine != null) {
            var outgoingIdx = previousLastLine.elementCount() - 1;
            addedTerminal = typeToInstall.elementReplacing(previousLastLine.getElement(outgoingIdx));
            previousLastLine.removeElement(outgoingIdx);
        }

        var lastIdx = newLastLine.elementCount() - 1;

        if (lastIdx < 0) {
            newLastLine.addElement(addedTerminal);
            return;
        }

        var lastType = newLastLine.getElement(lastIdx).getType();

        // A FINAL_DOUBLE_BARLINE here is already the terminal. A REPEAT_RIGHT here is an interior
        // right repeat being promoted, so it falls through to the replacement, which records an
        // ElementReplacement for undo.
        if (lastType == ElementType.FINAL_DOUBLE_BARLINE
            && typeToInstall == TerminalType.FINAL_DOUBLE_BARLINE) {
            return;
        }

        if (lastType.isReplaceableByTerminal()) {
            newLastLine.setElement(lastIdx, typeToInstall.elementReplacing(newLastLine.getElement(lastIdx)));
        } else {
            newLastLine.addElement(addedTerminal);
        }
    }

    /**
     * Must be called during a load. A last line that already ends with a valid terminal keeps that
     * element, so a span that ends on it stays whole.
     */
    void installAfterParsing() {
        var lastLine = song.getLines().getLast();

        if (terminalTypeAtEndOf(lastLine) != null) {
            return;
        }

        maintainOnLastLineChange(null, lastLine);
    }

    boolean isTerminal(StaffElement element, Line line) {
        var lines = song.getLines();
        var lastIdx = line.elementCount() - 1;
        return lastIdx >= 0
            && element.getType().terminalType() != null
            && !lines.isEmpty()
            && lines.getLast() == line
            && line.getElement(lastIdx) == element;
    }

    void checkTerminalPolicyForInsertion(ElementType incoming) {
        if (isPolicyBypassed() || incoming != ElementType.FINAL_DOUBLE_BARLINE) {
            return;
        }

        throw new IllegalStateException(
            "A FINAL_DOUBLE_BARLINE cannot be inserted: only the song places its terminal");
    }

    void checkTerminalPolicyForReplacement(Line line, int index, ElementType incoming) {
        if (isPolicyBypassed()) {
            return;
        }

        if (incoming == ElementType.FINAL_DOUBLE_BARLINE
            && (!line.isLast() || index != line.elementCount() - 1)) {
            throw new IllegalStateException(
                "FINAL_DOUBLE_BARLINE may only replace the last element on the last line");
        }

        if (isTerminal(line.getElement(index), line) && incoming.terminalType() == null) {
            throw new IllegalStateException(
                "The auto-maintained terminal may only be replaced by a valid terminal");
        }
    }

    void checkTerminalPolicyForRemoval(Line line, StaffElementRun.ElementRange range) {
        if (isPolicyBypassed()) {
            return;
        }

        for (var index = range.begin(); index <= range.end(); index++) {
            if (isTerminal(line.getElement(index), line)) {
                throw new IllegalStateException("The auto-maintained terminal may not be removed");
            }
        }
    }

    private boolean isPolicyBypassed() {
        return !song.repairsItself() || maintenance.isOn();
    }

    TerminalType currentTerminalType() {
        var terminalType = terminalTypeAtEndOf(song.getLines().getLast());

        if (terminalType == null) {
            throw RuntimeError.exit("Terminal invariant violated: last line does not end with a terminal");
        }

        return terminalType;
    }

    boolean canReplaceTerminal(TerminalType incomingType) {
        return incomingType != currentTerminalType();
    }

    void replaceTerminal(TerminalType incomingType) {
        if (!canReplaceTerminal(incomingType)) {
            return;
        }

        var lastLine = song.getLines().getLast();
        var lastIdx = lastLine.elementCount() - 1;

        var replacement = incomingType.elementReplacing(lastLine.getElement(lastIdx));

        song.withModification(() -> lastLine.setElement(lastIdx, replacement));
    }

    @Nullable
    private static TerminalType outgoingTerminalType(
        @Nullable Line previousLastLine, Line newLastLine
    ) {
        if (previousLastLine == null || previousLastLine == newLastLine) {
            return null;
        }

        return terminalTypeAtEndOf(previousLastLine);
    }

    /**
     * @return {@code null} when {@code line} is empty or its last element is no terminal
     */
    @Nullable
    private static TerminalType terminalTypeAtEndOf(Line line) {
        var lastIdx = line.elementCount() - 1;
        return lastIdx >= 0 ? line.getElement(lastIdx).getType().terminalType() : null;
    }

    private static TerminalType terminalTypeToInstall(
        @Nullable TerminalType outgoingTerminalType, Line newLastLine
    ) {
        if (outgoingTerminalType != null) {
            return outgoingTerminalType;
        }

        var lastIdx = newLastLine.elementCount() - 1;
        var endsInClosingRepeat = lastIdx >= 0 && newLastLine.getElement(lastIdx).getType().closesRepeat();

        return endsInClosingRepeat ? TerminalType.REPEAT_RIGHT : TerminalType.FINAL_DOUBLE_BARLINE;
    }
}
