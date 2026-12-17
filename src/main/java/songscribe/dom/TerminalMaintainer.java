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
     * Must be called inside an open modification bracket. The last line of the song must be empty,
     * and the line before it must end in the terminal.
     */
    void moveTerminalToLastLine() {
        var lines = song.getLines();
        var lastLineIdx = lines.size() - 1;
        var lastLine = lines.get(lastLineIdx);
        var previousLine = lines.get(lastLineIdx - 1);

        maintenance.during(() -> {
            var lastIdx = previousLine.elementCount() - 1;
            var terminal = requireTerminalTypeAtEndOf(previousLine)
                .elementReplacing(previousLine.getElement(lastIdx));

            previousLine.removeElement(lastIdx);
            lastLine.addElement(terminal);
        });
    }

    /**
     * Must be called inside an open modification bracket, or during a load. A terminal that already
     * ends {@code lastLine} stays the same element, so a span that ends on it stays whole.
     */
    void ensureTerminalAtEndOf(Line lastLine) {
        if (terminalTypeAtEndOf(lastLine) == null) {
            maintenance.during(() -> endInTerminal(lastLine));
        }
    }

    private static void endInTerminal(Line lastLine) {
        var lastIdx = lastLine.elementCount() - 1;

        if (lastIdx < 0) {
            lastLine.addElement(TerminalType.FINAL_DOUBLE_BARLINE.newElement());
            return;
        }

        var lastElement = lastLine.getElement(lastIdx);
        var lastType = lastElement.getType();
        var terminalType = lastType.closesRepeat() ? TerminalType.REPEAT_RIGHT : TerminalType.FINAL_DOUBLE_BARLINE;

        if (lastType.isReplaceableByTerminal()) {
            lastLine.setElement(lastIdx, terminalType.elementReplacing(lastElement));
        } else {
            lastLine.addElement(terminalType.newElement());
        }
    }

    /**
     * {@code line} can be a line that is not in its song yet.
     *
     * @param index an index of {@code line}
     */
    boolean isTerminalAt(Line line, int index) {
        var lines = song.getLines();

        return index == line.elementCount() - 1
            && line.getElement(index).getType().terminalType() != null
            && !lines.isEmpty()
            && lines.getLast() == line;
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

        if (isTerminalAt(line, index) && incoming.terminalType() == null) {
            throw new IllegalStateException(
                "The auto-maintained terminal may only be replaced by a valid terminal");
        }
    }

    void checkTerminalPolicyForRemoval(Line line, StaffElementRun.ElementRange range) {
        if (isPolicyBypassed()) {
            return;
        }

        for (var index = range.begin(); index <= range.end(); index++) {
            if (isTerminalAt(line, index)) {
                throw new IllegalStateException("The auto-maintained terminal may not be removed");
            }
        }
    }

    private boolean isPolicyBypassed() {
        return !song.repairsItself() || maintenance.isOn();
    }

    boolean canReplaceTerminal(TerminalType incomingType) {
        return incomingType != requireTerminalTypeAtEndOf(song.getLines().getLast());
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

    private static TerminalType requireTerminalTypeAtEndOf(Line lastLine) {
        var terminalType = terminalTypeAtEndOf(lastLine);

        if (terminalType == null) {
            throw RuntimeError.exit("Terminal invariant violated: last line does not end with a terminal");
        }

        return terminalType;
    }

    /**
     * @return {@code null} when {@code line} is empty or its last element is no terminal
     */
    @Nullable
    private static TerminalType terminalTypeAtEndOf(Line line) {
        var lastIdx = line.elementCount() - 1;
        return lastIdx >= 0 ? line.getElement(lastIdx).getType().terminalType() : null;
    }
}
