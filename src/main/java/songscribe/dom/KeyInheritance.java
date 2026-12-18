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
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.DocumentMutation;
import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;

/**
 * The key each line of a song inherits from the line before it.
 *
 * <h2>Key invariant</h2>
 * A song has no key of its own — its key is line 0's. Across the line list, line 0 establishes a
 * key of its own ({@link Line#getKey()} is non-null), and every other line's inherited key
 * equals the key in effect at the end of the line before it. {@link Line#getRunningKey()} is
 * total.
 */
public final class KeyInheritance {

    private final Song song;

    /**
     * State, not a cache: every change that can move a key drives {@link #maintainInvariant} or
     * {@link #maintainAfterModification} rather than an invalidate-and-recompute path.
     */
    private final Map<Line, Key> inheritedKeys = new IdentityHashMap<>();

    KeyInheritance(Song song) {
        this.song = song;
    }

    /**
     * Unlike {@link Line#getRunningKey()}, ignores the line's own key.
     *
     * @return null when nothing precedes it — line 0 or a line not in this song — and for any line
     *         while line 0 has no key of its own: in a load that is still in progress, and inside
     *         an edit that puts in a new first line, until the key of that line is set
     */
    @Nullable
    Key inheritedKeyOf(Line line) {
        return inheritedKeys.get(line);
    }

    void maintainInvariant(Mutation mutation) {
        if (mutation instanceof LineDeletion deletion) {
            // A line out of the song inherits from nothing, so it must not go on answering
            // with what it inherited while it was in one. Dropping the entry also bounds the
            // line's lifetime: LineDeletion holds the line for undo, and without this the map
            // would keep it reachable for the song's whole life after that record is gone.
            inheritedKeys.remove(deletion.deletedLine());

            // The line that is now the first inherits from nothing either.
            inheritedKeys.remove(song.getLines().getFirst());
        }

        propagateInheritedKeys(keyMoveOf(mutation));
    }

    /**
     * For a change to one element of {@code line} in place, which need not have been recorded.
     *
     * @param fields every field the change rewrote
     */
    void maintainAfterModification(Line line, EnumSet<ElementField> fields) {
        propagateInheritedKeys(modificationKeyMove(line, fields));
    }

    /**
     * @param originIndex   the line {@link #inheritanceFrom} is asked about
     * @param reachFromIndex the first line {@link #keyMoveReach} names, at or before
     *                       {@code originIndex}: a line whose start changes also changes the
     *                       cautionary on the line before it
     */
    private record KeyMove(int originIndex, int reachFromIndex) {
    }

    /**
     * The one enumeration of the mutations that can move a key.
     *
     * @return {@code null} when {@code mutation} moves no key, including one naming a line no
     *     longer in this song or leaving no line to re-derive from
     */
    private @Nullable KeyMove keyMoveOf(Mutation mutation) {
        return switch (mutation) {
            case LineInsertion insertion -> lineStartKeyMove(insertion.line());
            case LineDeletion deletion -> departingLineKeyMove(deletion.lineIndex());
            case LineKeyChange change -> lineStartKeyMove(change.line());
            case ElementInsertion insertion -> midLineKeyMove(
                insertion.line(),
                changesKey(insertion.element()));
            case ElementDeletion deletion -> midLineKeyMove(
                deletion.line(),
                deletion.deletedElements().stream().anyMatch(KeyInheritance::changesKey));
            case ElementReplacement replacement -> midLineKeyMove(
                replacement.line(),
                changesKey(replacement.oldElement()) || changesKey(replacement.newElement()));
            case ElementModification modification ->
                modificationKeyMove(modification.line(), modification.fields());
            case SpanAddition _, SpanRemoval _, TieAddition _, TieRemoval _,
                 AccidentalRestamp _, DocumentMutation _ -> null;
        };
    }

    private @Nullable KeyMove modificationKeyMove(Line line, EnumSet<ElementField> fields) {
        return midLineKeyMove(line, fields.contains(ElementField.KEY));
    }

    private @Nullable KeyMove lineStartKeyMove(Line line) {
        if (!song.contains(line)) {
            return null;
        }

        var lineIndex = line.index();
        return new KeyMove(lineIndex, Math.max(lineIndex - 1, 0));
    }

    /**
     * @return null when no line stands where the chain is re-derived from, because a later mutation
     *     in the same batch has since shortened the song
     */
    private @Nullable KeyMove departingLineKeyMove(int lineIndex) {
        var originIndex = Math.max(lineIndex - 1, 0);

        if (originIndex >= song.lineCount()) {
            return null;
        }

        return new KeyMove(originIndex, originIndex);
    }

    private @Nullable KeyMove midLineKeyMove(Line line, boolean movesKey) {
        if (!movesKey) {
            return null;
        }

        if (!song.contains(line)) {
            return null;
        }

        var lineIndex = line.index();
        return new KeyMove(lineIndex, lineIndex);
    }

    private static boolean changesKey(StaffElement element) {
        return element.getType().isKeyChange();
    }

    /**
     * Returns the lines whose key signature or cautionary key signature {@code mutation}'s key
     * move can change: the line the move is felt from, the line before it when the move changes
     * the key that line's cautionary key signature warns of, and every following line that runs
     * in the key it inherits, through the end of the inheritance chain. A line of that chain whose
     * key did not move is in the result too.
     *
     * <p>Asked only after {@code mutation} has landed: the lines are those of the song as it then
     * stands.
     *
     * @return the lines, in song order, or empty when {@code mutation} moves no key
     */
    public List<Line> keyMoveReach(Mutation mutation) {
        var keyMove = keyMoveOf(mutation);

        if (keyMove == null) {
            return List.of();
        }

        var lines = song.getLines();
        var origin = lines.get(keyMove.originIndex());
        var reach = new ArrayList<>(lines.subList(keyMove.reachFromIndex(), keyMove.originIndex() + 1));

        for (var inheritance : inheritanceFrom(origin, origin.keyAtEndOfLine()).inheriting()) {
            reach.add(inheritance.line());
        }

        return List.copyOf(reach);
    }

    /**
     * @param keyMove null when no key moved
     */
    private void propagateInheritedKeys(@Nullable KeyMove keyMove) {
        if (keyMove == null) {
            return;
        }

        var lines = song.getLines();

        // Line 0 can have no key in two states, and in both there is no key for a later line to
        // inherit, so returning is correct. In a load, line 0 may not have its key yet, and the
        // load settles every line in one pass at the end. In an edit that puts in a new first
        // line (Song.insertEmptyLine(0), and its undo and redo), line 0 has no key between the
        // change of the lines and the change of the key, and the change of the key passes the key
        // on. Do not turn this return into an error: both states are part of normal operation.
        if (lines.getFirst().getKey() == null) {
            return;
        }

        var originIndex = keyMove.originIndex();
        var origin = lines.get(originIndex);

        // Line 0 inherits nothing. Any other origin is refreshed whether or not it has a new
        // predecessor: the entry is derived, so refreshing one that did not move stores what was
        // already there.
        if (originIndex > 0) {
            inheritedKeys.put(origin, lines.get(originIndex - 1).keyAtEndOfLine());
        }

        var chain = inheritanceFrom(origin, origin.keyAtEndOfLine());

        for (var inheritance : chain.inheriting()) {
            inheritedKeys.put(inheritance.line(), inheritance.inheritedKey());
        }

        var stop = chain.stop();

        if (stop != null) {
            inheritedKeys.put(stop.line(), stop.inheritedKey());
        }
    }

    /**
     * @param line establishes no key of its own
     */
    public record Inheritance(Line line, Key inheritedKey) {

        public Key keyAtEnd() {
            return line.keyAtEndUnder(inheritedKey);
        }
    }

    /**
     * @param inheriting consecutive and in song order; empty when the line after the origin has a
     *                   key of its own or the origin is the last line
     * @param stop       null when the inheriting lines run to the end of the song
     */
    public record InheritanceChain(List<Inheritance> inheriting, @Nullable Stop stop) {

        public InheritanceChain {
            inheriting = List.copyOf(inheriting);
        }

        /**
         * @param line         establishes a key of its own
         * @param inheritedKey the key the line before it leaves off in, which the line runs in the
         *                     moment it gives up its own key
         */
        public record Stop(Line line, Key inheritedKey) {
        }
    }

    /**
     * The chain ends at the first line after {@code origin} that establishes a key of its own,
     * because that line's running key cannot move, so nothing past it can either. That line is
     * still reported, as the stop, because what it inherits is kept current too: giving it a key
     * is compared against it, and clearing its key makes it the key the line runs in.
     *
     * <p>Pure: it reads each line's own key and elements and never the inherited keys this song
     * keeps. A caller projecting an edit that has not happened yet therefore gets the chain the
     * edit will leave, provided the edit changes nothing after {@code origin} but the key
     * {@code origin} leaves off in — not a later line's own key, its elements, or which lines
     * exist.
     *
     * @param origin       the line the chain starts after; one of this song's lines
     * @param originEndKey the key {@code origin} is supposed to leave off in
     * @return the chain; with no inheriting lines and no stop when {@code origin} is the last line
     * @invariant the inheriting lines, then the stop, are consecutive, the first being the line
     *     after {@code origin}
     * @invariant the first line reported inherits {@code originEndKey}
     * @invariant each later line reported inherits the {@link Inheritance#keyAtEnd() end key} of
     *     the inheriting line before it
     */
    public InheritanceChain inheritanceFrom(Line origin, Key originEndKey) {
        var lines = song.getLines();
        var inheriting = new ArrayList<Inheritance>();
        var inheritedKey = originEndKey;

        for (var lineIndex = origin.index() + 1; lineIndex < lines.size(); lineIndex++) {
            var line = lines.get(lineIndex);

            if (line.getKey() != null) {
                return new InheritanceChain(inheriting, new InheritanceChain.Stop(line, inheritedKey));
            }

            var inheritance = new Inheritance(line, inheritedKey);
            inheriting.add(inheritance);
            inheritedKey = inheritance.keyAtEnd();
        }

        return new InheritanceChain(inheriting, null);
    }

    /**
     * Must be called during a load.
     *
     * <p>A document whose first line establishes no key of its own falls back to
     * {@link Key#DEFAULT}, because line 0 has nothing to inherit from. A reader must have put the
     * key its file carried on line 0 before calling this: the fallback is for a file that named
     * no key anywhere.
     */
    private void rebuildAfterParsing() {
        inheritedKeys.clear();

        var lines = song.getLines();
        var firstLine = lines.getFirst();

        if (firstLine.getKey() == null) {
            firstLine.setKey(Key.DEFAULT);
        }

        for (var lineIndex = 1; lineIndex < lines.size(); lineIndex++) {
            inheritedKeys.put(lines.get(lineIndex), lines.get(lineIndex - 1).keyAtEndOfLine());
        }
    }

    /**
     * An edit reaches only what its own key move strands, so only a load sees a stranding a
     * document holds.
     */
    private void rejectStrandedKeyChanges() throws StrandedKeyChangeException {
        var lines = song.getLines();

        for (var lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            var line = lines.get(lineIndex);

            if (!line.redundantKeyChangeRanges(line.getRunningKey()).isEmpty()) {
                throw new StrandedKeyChangeException(lineIndex + 1);
            }
        }
    }

    /**
     * Afterwards every inherited key is settled, and no line holds a key of its own equal to the
     * key it inherits. The steps are one call because the collapse and the stranding check read
     * the inherited keys the rebuild settles. Records nothing, because the collapse of a line's
     * key loses no information. A song that holds a stranded key change is refused with
     * {@link StrandedKeyChangeException}. Must be called during a load.
     */
    void settleAfterParsing() throws StrandedKeyChangeException {
        rebuildAfterParsing();
        clearRedundantKeys();
        rejectStrandedKeyChanges();
    }

    /**
     * Afterwards no line holds a key of its own equal to the key it inherits, and every line runs in
     * the key it ran in before.
     */
    void clearRedundantKeys() {
        song.getLines().forEach(Line::normalizeKey);
    }
}
