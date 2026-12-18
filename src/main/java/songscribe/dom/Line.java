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
import java.util.Set;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

import songscribe.error.RuntimeError;
import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;

/**
 * One system of the score: an {@link LyricRun element run} that belongs to a {@link Song} and
 * posts every change to its elements as a mutation through that song's modification bracket.
 *
 * <p>While its song tracks mutations, every method that changes the line must be called inside a
 * modification bracket ({@link Song#withModification}).
 *
 * <p><b>Elements.</b> An edit places or takes away an element through {@link #insertRun},
 * {@link #deleteElements}, {@link #deleteRange}, {@link #deleteRanges} and {@link #replace}, which
 * repair what the change breaks around it. Three other routes repair nothing, each for a caller
 * that must not repair: a {@link LineDraft} builds a line that is in no song yet, a
 * {@link ProvisionalInsertion} owes its repairs to its commit, and the {@link MutationReplayer}
 * applies a batch that already holds its repairs. An edit that took one of them would skip the repairs. Every placement or removal first
 * asks the song whether it may touch the terminal position, because the last element of the last
 * line is the song's to maintain: see {@link TerminalMaintainer}.
 *
 * <p><b>Ties.</b> A tie is a note's own state; the line is where it is recorded
 * ({@link #addTie}, {@link #removeTie}).
 *
 * <p><b>Key invariant.</b> A line's own {@link #getKey() key} is non-null only where a key change
 * actually takes effect at the start of the line; null means the line inherits the key in effect
 * at the end of the previous line. Line 0 of a song is always non-null, and {@link Song}
 * maintains that, both when a mutation promotes a different line to index 0 and when a document
 * is loaded. A line that belongs to no song is subject to the same rule. What a line
 * <em>inherits</em> is held by {@link KeyInheritance} ({@link KeyInheritance#inheritedKeyOf}), so a line cannot carry
 * a stale inherited key out of the song it was removed from.
 */
public final class Line implements LyricRun<Line> {

    private final LineSpans spans = new LineSpans(this);

    private final Song song;

    /**
     * Null when this line inherits its key.
     */
    private @Nullable Key key = null;

    private final IndexedList<StaffElement> elementList = new IndexedList<>();

    private final List<StaffElement> elements = elementList.view();

    Line(Song song) {
        this.song = song;
    }

    public Song getSong() {
        return song;
    }

    /**
     * The same instance for the line's whole life.
     */
    public LineSpans spanRegistry() {
        return spans;
    }

    public int index() {
        var result = song.indexOfLine(this);

        if (result == null) {
            throw new IllegalStateException("Line is not one of its song's lines");
        }

        return result;
    }

    public boolean isFirst() {
        return index() == 0;
    }

    public boolean isLast() {
        return index() == song.lineCount() - 1;
    }

    void applyChange(Mutation mutation, Runnable mutator) {
        song.applyChange(mutation, mutator);
    }

    /**
     * @return null when this line establishes no key of its own and inherits the key in effect
     *         at the end of the previous line
     */
    public @Nullable Key getKey() {
        return key;
    }

    /**
     * Establishes {@code key} at the start of this line, or clears the line's own key so that it
     * inherits again.
     *
     * <p><b>A no-op change normalizes to null.</b> When {@code key} equals the key this line would
     * inherit, the line's own key is set to null instead, because a line holds a key only where
     * one actually changes. Keying a line to the value it already inherits looks identical — every
     * header draws its key either way — but it stops inheritance there, so a later change upstream
     * would silently fail to reach this line or anything past it.
     *
     * <p>Records a {@link LineKeyChange} carrying the normalized value, and posts nothing when the
     * normalized value is the one the line already holds. The running key of the lines that
     * follow is brought up to date with it.
     *
     * @param key the key to establish here, or null to inherit
     * @effects this line's own key is the normalized value; what is recorded, and what is thrown
     *     outside a bracket, is {@link Song#applyChange}'s promise
     */
    public void setKey(@Nullable Key key) {
        var normalized = normalizedOwnKey(key);

        if (this.key == normalized) {
            return;
        }

        writeKey(normalized);
    }

    /**
     * A replay restores a recorded key with this and not with {@link #setKey}, because the key this
     * line inherits part-way through a replay is not the one the recorded key was compared with.
     *
     * @param newKey the own key this line holds afterwards, or null to inherit
     */
    void writeKey(@Nullable Key newKey) {
        var old = key;
        applyChange(
            new LineKeyChange(this, old, newKey),
            () -> key = newKey
        );
    }

    /**
     * @return the own key {@link #setKey} leaves this line with when it is handed {@code key}
     */
    @Nullable Key normalizedOwnKey(@Nullable Key key) {
        return RedundantKeyRule.keptOwnKey(key, song.keyInheritance().inheritedKeyOf(this));
    }

    /**
     * Afterwards this line holds no key of its own equal to the key it inherits, under the same
     * recording rule as {@link #setKey}.
     */
    void normalizeKey() {
        setKey(key);
    }

    /**
     * Total, deliberately: a line that establishes no key and has nothing to inherit from — line 0
     * before it is keyed, a line removed from its song, or any line while a file is loading — is
     * in {@link Key#DEFAULT}.
     */
    public Key getRunningKey() {
        var ownKey = key;

        if (ownKey != null) {
            return ownKey;
        }

        var inheritedKey = song.keyInheritance().inheritedKeyOf(this);
        return (inheritedKey != null) ? inheritedKey : Key.DEFAULT;
    }

    /**
     * As {@link #keyBefore(int, Key)}, with this line starting in its running key.
     *
     * @param index an insertion index, {@code 0..}{@link #elementCount()}
     */
    public Key keyBefore(int index) {
        return keyBefore(index, getRunningKey());
    }

    public Key keyAtEndOfLine() {
        return keyAtEndUnder(getRunningKey());
    }

    /**
     * Returns the key this line will leave off in once {@code range} is removed from it: the last
     * key change surviving after the range, and otherwise the key in effect immediately before
     * it.
     *
     * <p>This is what a deletion needs and {@link #keyAtEndUnder(int, Key)} cannot give.
     * Removing a mid-line key change moves the key every following line inherits, so the
     * deletion owes the same cross-line stranding sweep an inserted key change owes
     * — {@code KeyChangeStranding.ofMidLineEdit} takes this key as its starting point. A deletion
     * computes that reach whether or not it removes a key change, because one that removes none
     * leaves the end key where it was and the reach is one line, on the same path.
     *
     * @param effectiveRange the elements the deletion removes
     * @return the key in effect after this line's last element once the range is gone; never null
     */
    public Key keyAtEndOfLineAfterRemoving(EffectiveRange effectiveRange) {
        var range = effectiveRange.range();
        var survivingKey = lastKeyChangeKeyFrom(range.end() + 1);

        if (survivingKey != null) {
            return survivingKey;
        }

        return keyBefore(range.begin());
    }

    /**
     * Null is the "there is nothing to warn about" answer: no cautionary is drawn or reserved for.
     *
     * @return null when this line is the song's last line or is not one of the song's lines at
     *         all — a detached line, or one being measured before it is added
     */
    public @Nullable Key nextLineRunningKey() {
        var next = nextLine();

        return next == null ? null : next.getRunningKey();
    }

    /**
     * @return {@code null} when this line is its song's last line or is not
     *     one of its song's lines
     */
    @Nullable Line nextLine() {
        var lineIndex = song.indexOfLine(this);

        if (lineIndex == null || lineIndex == song.lineCount() - 1) {
            return null;
        }

        return song.getLine(lineIndex + 1);
    }

    /**
     * @return {@code null} when this line is its song's first line or is
     *     not one of its song's lines
     */
    @Nullable Line previousLine() {
        var lineIndex = song.indexOfLine(this);

        if (lineIndex == null || lineIndex == 0) {
            return null;
        }

        return song.getLine(lineIndex - 1);
    }

    /**
     * With {@link #detach}, the only writers of {@code parentLine} for the staff elements in
     * {@code elements}. Every mutation of {@code elements} calls one of them from inside its
     * {@code applyChange} mutator, so parentage moves with the recorded change. An element's
     * parent line is this line exactly when {@code elements} contains it, and null when the
     * element is in no line.
     *
     * <p>A span has no line pointer: its line is derived from where its endpoints sit. What hangs
     * on a staff element, such as an attachment or an articulation, has none either: its line is
     * its host's.
     */
    private void attach(StaffElement element) {
        element.setParentLine(this);
    }

    private void detach(StaffElement element) {
        element.setParentLine(null);
    }

    /**
     * Appends {@code element}, or inserts it before the auto-maintained terminal when this
     * line carries one, so the terminal remains last.
     * <p>
     * An append is an insertion at the end, and it goes through the insertion primitive,
     * {@link #addElement(int, StaffElement)}, so everything that primitive promises applies to
     * it: the span sweep, the mutation it posts, and the terminal check.
     *
     * @param element the element to append
     * @throws IllegalStateException if the insertion breaks the song's terminal policy — see
     *     {@link TerminalMaintainer#checkTerminalPolicyForInsertion}
     */
    void addElement(StaffElement element) {
        addElement(effectiveElementCount(), element);
    }

    /**
     * Inserts {@code element} at {@code index} and posts a single {@link ElementInsertion}
     * mutation, after the companion span changes the insertion forces.
     * <p>
     * The primitive: it places the element and repairs nothing around it. An edit inserts
     * through {@link #insertRun} instead, which runs the repairs on either side.
     * <p>
     * The insertion and its companion span changes post through {@link #applyChange}, under
     * {@link Song#applyChange}'s bracket rule.
     *
     * @param index   the position {@code element} will occupy, {@code 0..}{@link #elementCount()}
     * @param element the element to insert
     * @throws IllegalStateException if the insertion breaks the song's terminal policy — see
     *     {@link TerminalMaintainer#checkTerminalPolicyForInsertion}
     * @throws IndexOutOfBoundsException if {@code index} is outside
     *     {@code 0..}{@link #elementCount()}
     */
    void addElement(int index, StaffElement element) {
        song.terminal().checkTerminalPolicyForInsertion(element.getType());

        // Companion span changes precede the primary insertion so reverse-order undo restores
        // the primary element before re-adding dependent spans.
        spans.sweep(new ElementChange.Insertion(this, index, element));

        applyChange(
            new ElementInsertion(this, index, element),
            () -> {
                attach(element);
                elementList.insert(index, element);
            }
        );
    }

    /**
     * A replacement that keeps the replaced element's lyrics and its place in a lyric chain
     * changes no chain. After any other replacement, a new element that interrupts lyric chains
     * ({@link ElementType#interruptsLyricChain()}) ends every word and melisma on both sides of
     * it, and any other new element closes them up across it as a deletion of the replaced
     * element would. So a repeat that takes the place of a barline ends a word that ran over the
     * barline.
     * <p>
     * A glissando into a replaced element stays only when the new element is a pitched note.
     * <p>
     * A span is judged against the line with every pair applied, never against a line with only
     * some of them applied, so no span answers for an intermediate state the edit never shows.
     * Every span whose anchor or end was a replaced element is re-pointed at its replacement.
     *
     * @param replacement the pairs to apply, built against this line in its current state; a new
     *     element holds lyrics only when its type can bear a syllable
     *     ({@link ElementType#bearsSyllableText()}), as {@link StaffElement#convertedFrom} builds it
     */
    public void replace(ElementChange.Replacement replacement) {
        var newElements = replacement.newElements();
        var scriptsWithWordEndByIndex = new TreeMap<Integer, Set<Script>>();

        newElements.forEach((index, element) -> {
            if (changesLyricChains(elements.get(index), element)) {
                scriptsWithWordEndByIndex.put(index, scriptsWithWordEndIn(ElementRange.single(index)));
            }
        });

        replaceStructurally(replacement);
        scriptsWithWordEndByIndex.forEach(this::repairChainsAfterReplacement);
        newElements.keySet().forEach(index -> settleGlissandoOutOf(index - 1));
    }

    private static boolean changesLyricChains(StaffElement replaced, StaffElement replacing) {
        var replacedType = replaced.getType();
        var replacingType = replacing.getType();

        return !replaced.getLyrics().equals(replacing.getLyrics())
            || replacedType.bearsSyllableText() != replacingType.bearsSyllableText()
            || replacedType.interruptsLyricChain() != replacingType.interruptsLyricChain();
    }

    /**
     * The structural replacement beneath {@link #replace}: it repairs no lyric chain and no
     * glissando.
     * <p>
     * A span is judged against the line with every pair applied, never against a line with only
     * some of them applied, so no span answers for an intermediate state the edit never shows.
     * Every span whose anchor or end was a replaced element is re-pointed at its replacement.
     *
     * @param replacement the pairs to apply, built against this line in its current state
     */
    void replaceStructurally(ElementChange.Replacement replacement) {
        if (replacement.line() != this) {
            throw new IllegalArgumentException("replacement is for another line");
        }

        var newElements = replacement.newElements();

        newElements.forEach((index, element) ->
            song.terminal().checkTerminalPolicyForReplacement(this, index, element.getType()));

        // Decided before any mutator so every span judges the pre-replacement line.
        // Companion span changes precede the primary replacements so reverse-order undo
        // restores the primary elements before re-adding dependent spans. The anchor
        // re-pointing in each mutator below runs on replay too — it is self-inverting and
        // required for span references to stay valid.
        spans.sweep(replacement);

        newElements.forEach((index, element) -> {
            var oldElement = elements.get(index);

            applyChange(
                new ElementReplacement(this, index, oldElement, element),
                () -> {
                    // Detach first: a self-replace (element == oldElement) must end with the
                    // element attached, so detaching after attach would leave it detached.
                    detach(oldElement);
                    elementList.replace(index, element);
                    attach(element);
                    spans.repoint(oldElement, element);
                }
            );
        });
    }

    /**
     * Replaces the element at {@code index} with {@code element}: a {@link #replace} of one
     * pair, under all of its rules.
     *
     * @param index   the position of the element to replace
     * @param element the element taking its place
     * @throws IndexOutOfBoundsException if no element stands at {@code index}
     * @throws IllegalStateException if the replacement breaks the song's terminal policy — see
     *     {@link TerminalMaintainer#checkTerminalPolicyForReplacement}
     */
    public void setElement(int index, StaffElement element) {
        replace(ElementChange.Replacement.single(this, index, element));
    }

    /**
     * {@link #setElement} without the lyric and glissando repairs of {@link #replace}.
     */
    void setElementStructurally(int index, StaffElement element) {
        replaceStructurally(ElementChange.Replacement.single(this, index, element));
    }

    /**
     * The one way to write an element that is on this line. A write made any other way is
     * invisible to undo and to the chain walk: undo then misses it, and the accidentals after it
     * are not decided.
     *
     * <p>Requires that {@code writes} is not empty, and that an edit is open unless the song is
     * loading or recording is suspended; then the writes land and nothing is recorded.
     *
     * @effects afterwards {@code element} holds {@code writes}, applied in order, and the song's
     *     edit holds exactly one {@link ElementModification} of it, so undo restores the element in
     *     place and keeps its identity
     * @effects the spans, the key invariant and the accidental states are judged by the fields that
     *     {@code writes} name, as for every recorded change
     * @throws IllegalArgumentException if {@code element} is not on this line
     * @throws IllegalStateException if an edit must be open and none is; nothing is written
     */
    @SafeVarargs
    @Override
    public final <E extends StaffElement> void write(E element, ElementWrite<? super E>... writes) {
        var writeList = List.of(writes);
        var index = getElementIndex(element);

        // Before the clones: a sweep that removes a tie rewrites the anchor note, and both
        // clones must hold the state the sweep left, or replaying the modification would put
        // back what the sweep removed.
        spans.sweep(new ElementChange.Modification(this, index, ElementWrite.fieldsOf(writeList)));

        var modification = ElementModification.from(this, index, element, writeList);
        applyChange(modification, () -> writeList.forEach(write -> write.applyTo(element)));
    }

    @Override
    public @Nullable Line previousRun() {
        return previousLine();
    }

    @Override
    public @Nullable Line nextRun() {
        return nextLine();
    }

    @Override
    public int indexOf(StaffElement element) {
        return getElementIndex(element);
    }

    @Override
    public LyricChain<Line> lyricChain(Script script) {
        return new LyricChain<>(this, script);
    }

    @Override
    public StaffElement getElement(int index) {
        return elements.get(index);
    }

    /**
     * A live view, not a copy: iterating it across a structural change to the line throws
     * {@link java.util.ConcurrentModificationException}, so an edit that walks the elements and
     * changes them copies the list first. The terminal is included.
     */
    public List<StaffElement> getElements() {
        return elements;
    }

    /**
     * A live view over this line's own list, meaningful only until the line's elements next
     * change; holding it across a structural change throws
     * {@link java.util.ConcurrentModificationException}.
     */
    public List<StaffElement> getElements(ElementRange range) {
        return elements.subList(range.begin(), range.end() + 1);
    }

    /**
     * Removes all elements in the contiguous {@code range} and posts a single
     * {@link ElementDeletion} mutation.
     * <p>
     * The primitive beneath {@link #deleteRange}, and what replay calls: it drops the elements
     * and repairs nothing around them. An edit deletes through {@code deleteRange}, which runs
     * the repairs.
     * <p>
     * A note before {@code range} whose walk reaches an element of {@code range} is untied,
     * whatever that element is, and the change report has no entry for that untie.
     *
     * @param range the elements to remove
     * @throws IllegalStateException if the range covers the song's auto-maintained terminal —
     *     see {@link TerminalMaintainer#checkTerminalPolicyForRemoval}
     * @throws IndexOutOfBoundsException if {@code range} reaches past {@link #elementCount()}
     */
    void removeRange(ElementRange range) {
        song.terminal().checkTerminalPolicyForRemoval(this, range);

        var deletedElements = List.copyOf(getElements(range));

        // Companion tie and span changes precede the primary deletion so reverse-order undo
        // re-inserts the elements before re-tying the anchor and re-adding the spans anchored
        // to them.
        untieEndingIn(range);
        spans.sweep(new ElementChange.Deletion(this, range));

        applyChange(
            new ElementDeletion(this, range.begin(), deletedElements),
            () -> {
                deletedElements.forEach(this::detach);
                elementList.remove(range);
            }
        );
    }

    void removeElement(int index) {
        removeRange(ElementRange.single(index));
    }

    /**
     * Removes the glissando of the note at {@code index} when no pitched note follows it, after an
     * insertion or a replacement puts the element in front of {@code index + 1}. Must be called
     * inside a modification bracket.
     */
    private void settleGlissandoOutOf(int index) {
        if (hasGlissandoWithoutSecondNote(index)) {
            removeSlide(index);
        }
    }

    /**
     * Removes the glissando into {@code index}, whatever follows the first note afterwards: a
     * deletion takes the second note away although another note can move into its place. Must be
     * called inside a modification bracket and before the deletion, because an element must stand
     * at {@code index} when the glissando pairs a grace note ({@link #removeSlide}).
     */
    private void removeGlissandoInto(int index) {
        if (hasGlissandoInto(index)) {
            removeSlide(index - 1);
        }
    }

    /**
     * Grace mode inserts its grace note with mutation tracking suspended, where a repair would be
     * applied but never recorded; {@link ProvisionalInsertion} defers the repairs to the bracket
     * that makes the grace-host pairing undoable and calls this from there.
     *
     * <p>The inserted note is on the run at {@code insertedIndex}. Must be called inside a
     * modification bracket. The repairs are recorded after the insertion they belong to,
     * because undo runs in reverse order.
     */
    void repairNeighborsAfterUntrackedInsertion(int insertedIndex) {
        repairChainsAfterUntrackedInsertion(insertedIndex);
        settleGlissandoOutOf(insertedIndex - 1);
    }

    /**
     * An insertion assembled from {@link #addElement(int, StaffElement)} calls instead leaves its
     * neighbors unrepaired: a glissando that points at a barline, or a word hyphenated into an
     * empty note.
     *
     * @param index the index the first element lands at, {@code 0..}{@link #elementCount()}, at
     *     which {@link #canInsertElementAt} is true
     * @param run the elements to insert, in the order they land; must not be empty
     * @effects this run holds the elements of {@code run} from {@code index}, with the neighbor
     *     repairs applied
     */
    public void insertRun(int index, List<? extends StaffElement> run) {
        settleLyricChainsBeforeInsertion(index, run);

        for (var i = 0; i < run.size(); i++) {
            addElement(index + i, run.get(i));
        }

        settleGlissandoOutOf(index - 1);
    }

    /**
     * The note is on the line at once, but no undo step records it and nothing around it is
     * repaired until the returned insertion is committed. The caller ends it in exactly one of
     * {@link ProvisionalInsertion#commit} and {@link ProvisionalInsertion#abort}.
     *
     * @param index the position {@code note} will occupy, {@code 0..}{@link #elementCount()}
     */
    public ProvisionalInsertion insertProvisionally(int index, NoteElement note) {
        return new ProvisionalInsertion(this, index, note);
    }

    /**
     * The deletion an edit makes.
     *
     * @param effectiveRange as in {@link #deleteRange}
     * @effects as {@link #deleteRange}
     * @effects each key change that the deletion leaves restating the key before it is removed, on
     *     this line and on every line that the moved key reaches
     */
    public void deleteElements(EffectiveRange effectiveRange) {
        var stranding = KeyChangeStranding.ofRangeDeletion(this, effectiveRange);

        // The stranded ranges name pre-removal indices, so they go before the range does.
        stranding.sweep();
        deleteRange(effectiveRange);
    }

    /**
     * Sweeps no stranded key change: {@link #deleteElements} is the deletion that an edit makes. A
     * deletion that moves a key owes a stranding sweep over every line that key reaches, and this
     * line's share of it names the indices it was computed at, so the caller runs it before calling
     * this, or shifts that share by what its edit moved.
     *
     * @param effectiveRange the range to delete, in the indices this line holds now: a range
     *     computed before another deletion on this line does not qualify
     * @effects removes the elements {@code effectiveRange} covers, and the glissando into them
     *     from the note in front of the range
     */
    public void deleteRange(EffectiveRange effectiveRange) {
        var range = effectiveRange.range();
        var scriptsWithWordEnd = scriptsWithWordEndIn(range);

        // Recorded like every other change here — stripping it raw would leave undo restoring the
        // deleted elements but not the glissando.
        removeGlissandoInto(range.begin());

        removeRange(range);
        repairChainsAfterDeletion(range.begin(), scriptsWithWordEnd);
    }

    /**
     * Deletes every range in {@code ranges} as {@link #deleteRange} deletes one; no removal
     * invalidates the indices of a range still to come.
     *
     * @param ranges the ranges to delete, ascending and pairwise disjoint
     * @effects removes every range in {@code ranges}, with the repairs {@link #deleteRange}
     *     states for each
     */
    public void deleteRanges(List<EffectiveRange> ranges) {
        for (var i = ranges.size() - 1; i >= 0; i--) {
            deleteRange(ranges.get(i));
        }
    }

    /**
     * @return whether it removed a barline or repeat
     */
    boolean removeLeadingBars() {
        var leadingBars = leadingBars();

        if (leadingBars == null) {
            return false;
        }

        // Adopted before the removal, so the elements behind the bars never run in any key but the
        // one they ran in under the key change.
        adoptKeyOfDroppedLeadingBars(leadingBars);

        deleteRanges(leadingBars.ranges());

        return true;
    }

    /**
     * Must be called before the rest of the run lands, or before the barlines are removed from this
     * line, so the stranded key changes are measured against the key this line then starts in.
     *
     * @param dropped the barlines dropped from the start of a run that is to land at the start of
     *     the song, or the {@link #leadingBars} of this line, which the caller then removes
     */
    public void adoptKeyOfDroppedLeadingBars(LeadingBars dropped) {
        var movedKey = dropped.movedKey();

        if (movedKey != null) {
            setKey(movedKey);
        }

        song.report(RecordedChange.leadingBarsRemoved(this, dropped));
    }

    /**
     * The tie need not hold: this does not judge it.
     *
     * @param anchor a note of this line that can carry a tie ({@link NoteElement#canCarryTie});
     *     while the song is replaying, the note the replayed record names, whichever line holds
     *     it at that point of the replay
     */
    public void addTie(NoteElement anchor) {
        if (!anchor.canCarryTie()) {
            throw new IllegalArgumentException("only a note that can carry a tie can anchor one: " + anchor);
        }

        if (anchor.isTiedToNext()) {
            return;
        }

        applyChange(new TieAddition(this, anchor), anchor::tieToNext);
    }

    /**
     * Does nothing when {@code anchor} is not tied.
     *
     * @param anchor while the song is replaying, the note the replayed
     *     record names, whichever line holds it at that point of the replay
     */
    public void removeTie(NoteElement anchor) {
        if (!anchor.isTiedToNext()) {
            return;
        }

        applyChange(new TieRemoval(this, anchor), anchor::untie);
    }

    /**
     * Asked of a line before {@code range} is removed from it. The untie is not reported: the
     * user deleted the element the tie's walk reaches. Without it the anchor would stay tied to
     * whatever its walk reaches once {@code range} is gone. The anchor is untied whatever that
     * element is at this point of the edit, so an edit that changes the end before it deletes it
     * leaves what a deletion of the end alone leaves.
     *
     * <p>Does nothing while the song is replaying: the replayed batch already holds the
     * removal.
     *
     * @effects afterwards, no note before {@code range} whose walk reached an element of
     *     {@code range} is tied
     */
    void untieEndingIn(ElementRange range) {
        var endIndex = firstNonTieSeparatorIndexFrom(range.begin());

        if (endIndex != null && endIndex <= range.end()) {
            untieAnchorBefore(range.begin());
        }
    }

    /**
     * Asked of a line that its song is about to remove. The walk from the last note of the line
     * before ends in this line or ends nowhere, so no tie from that note stands once this line
     * is gone, whatever this line holds at that point of the edit.
     *
     * <p>Does nothing while the song is replaying: the replayed batch already holds the
     * removal.
     *
     * @effects afterwards, the last note of the line before this line is not tied; the change
     *     report has no entry for that untie
     */
    void untieEntering() {
        untieAnchorBefore(0);
    }

    /**
     * @param before a position in {@code 0..elementCount()}
     */
    private void untieAnchorBefore(int before) {
        if (song.isReplaying()) {
            return;
        }

        if (Tie.anchorBefore(this, before) instanceof NoteElement anchor) {
            anchor.requireParentLine().removeTie(anchor);
        }
    }

    /**
     * @param from a position in {@code 0..elementCount()}
     * @return {@code null} when every element from {@code from} on is a legal tie separator
     *     ({@link ElementType#isLegalTieSeparator})
     */
    public @Nullable Integer firstNonTieSeparatorIndexFrom(int from) {
        return StaffElementRun.firstIndexFrom(elements, from, type -> !type.isLegalTieSeparator());
    }

    /**
     * @param before a position in {@code 0..elementCount()}; the element there is not examined
     * @return {@code null} when every element before {@code before} is a legal tie separator
     *     ({@link ElementType#isLegalTieSeparator})
     */
    public @Nullable Integer lastNonTieSeparatorIndexBefore(int before) {
        return StaffElementRun.lastIndexBefore(elements, before, type -> !type.isLegalTieSeparator());
    }

    /**
     * The ties this line draws, each with its place in this line.
     * <p>
     * A line owns the tie that starts on each of its notes: whole when the end is in this line,
     * and as the half running off the right edge when the end is in the next line. It also owns
     * the half entering from its left edge of a tie whose anchor is in the previous line, which
     * ends on this line's first note. So an intra-line tie is listed once, from its anchor, and
     * a tie across a line break is listed once in each of its two lines.
     *
     * @return the ties, in the order of the notes they were found on: the half entering from the
     *     left edge first, when there is one
     */
    public List<TiePlacement> ownedTies() {
        var ties = new ArrayList<TiePlacement>();
        var entering = enteringTie();

        if (entering != null) {
            ties.add(placement(entering));
        }

        for (var element : elements) {
            if (element instanceof NoteElement note) {
                var outgoing = note.tie();

                if (outgoing != null) {
                    ties.add(placement(outgoing));
                }
            }
        }

        return ties;
    }

    /**
     * @return {@code null} when this line holds neither of its notes
     *     and so draws no part of it
     */
    public @Nullable TiePlacement placementOf(Tie tie) {
        return contains(tie.anchor()) || contains(tie.end()) ? placement(tie) : null;
    }

    private @Nullable Tie enteringTie() {
        var firstIndex = firstNonTieSeparatorIndexFrom(0);

        if (firstIndex == null || !(elements.get(firstIndex) instanceof NoteElement first)) {
            return null;
        }

        var incoming = first.incomingTie();

        return incoming != null && !contains(incoming.anchor()) ? incoming : null;
    }

    private TiePlacement placement(Tie tie) {
        var anchor = tie.anchor();
        var end = tie.end();
        var holdsAnchor = contains(anchor);
        var holdsEnd = contains(end);
        var begin = holdsAnchor ? getElementIndex(anchor) : 0;
        var last = holdsEnd ? getElementIndex(end) : elementCount() - 1;
        Edge openEdge = null;

        if (!holdsAnchor) {
            openEdge = Edge.START;
        } else if (!holdsEnd) {
            openEdge = Edge.END;
        }

        return new TiePlacement(tie, new ElementRange(begin, last), openEdge);
    }

    /**
     * An edge of a line that a tie half runs off, because the tie's other note is in the
     * neighboring line.
     */
    public enum Edge {

        START,

        END
    }

    /**
     * A tie's place in one line that holds at least one of its notes: the elements it is drawn
     * over, and the edge it runs off when only one of its notes is here. Made only by
     * {@link #ownedTies} and {@link #placementOf}. A value read off the line at the moment it was
     * made; an edit to the line does not update it.
     *
     * @invariant {@code range().begin()} is the anchor's index unless {@code openEdge()} is
     *     {@link Edge#START}, when it is {@code 0}; {@code range().end()} is the end's index
     *     unless {@code openEdge()} is {@link Edge#END}, when it is the line's last index
     */
    public static final class TiePlacement {

        private final Tie tie;
        private final ElementRange range;
        private final @Nullable Edge openEdge;

        private TiePlacement(Tie tie, ElementRange range, @Nullable Edge openEdge) {
            this.tie = tie;
            this.range = range;
            this.openEdge = openEdge;
        }

        public Tie tie() {
            return tie;
        }

        public ElementRange range() {
            return range;
        }

        /**
         * @return {@code null} when both of its notes are in the line
         */
        public @Nullable Edge openEdge() {
            return openEdge;
        }

        public boolean holdsAnchor() {
            return openEdge != Edge.START;
        }

        public boolean holdsEnd() {
            return openEdge != Edge.END;
        }

        @Override
        public String toString() {
            return "TiePlacement{" + tie + ", " + range + ", openEdge=" + openEdge + '}';
        }
    }

    @Override
    public int elementCount() {
        return elements.size();
    }

    /**
     * The element count with a trailing auto-maintained terminal left out, for a computation
     * that treats the song-owned terminal as if it were not there.
     */
    @Override
    public int effectiveElementCount() {
        return isTerminalAt(elementCount() - 1) ? elementCount() - 1 : elementCount();
    }

    /**
     * @param index element index; out of range yields {@code false}
     */
    public boolean isTerminalAt(int index) {
        return hasIndex(index) && song.terminal().isTerminalAt(this, index);
    }

    /**
     * This line is one of its song's lines.
     */
    @Override
    public boolean isSongStartAt(int index) {
        if (index != 0) {
            return false;
        }

        var firstNonEmptyLineIndex = song.firstNonEmptyLineIndex();

        return firstNonEmptyLineIndex == null || firstNonEmptyLineIndex >= index();
    }

    /**
     * Forbidden on the song's first element, where the song's own tempo is in force and its mark
     * opens it, and on an element that holds a beat change, which shares its metronome slot.
     * Forbidden on a tuplet after its first note, unless the note already holds a tempo change,
     * which the command then edits.
     */
    public boolean takesTempoChangeAt(int index) {
        return takesMetronomeMarkAt(index, BeatChangeAttachment.class);
    }

    /**
     * Forbidden on the song's first element, where the song's own tempo states the beat, and on
     * an element that holds a tempo change, which shares its metronome slot. Forbidden on a
     * tuplet after its first note, unless the note already holds a beat change, which the command
     * then edits.
     */
    public boolean takesBeatChangeAt(int index) {
        return takesMetronomeMarkAt(index, TempoChangeAttachment.class);
    }

    private boolean takesMetronomeMarkAt(int index, Class<? extends MetronomeAttachment> otherMark) {
        if (isSongStartAt(index)) {
            return false;
        }

        var mark = getElement(index).findAttachment(AttachmentKind.METRONOME);

        if (mark != null) {
            return !otherMark.isInstance(mark);
        }

        return !spans.forbidsMetronomeMarkAt(index);
    }

    /**
     * Asked when the caller does not know whether the element is on this line;
     * {@link #getElementIndex} assumes it is.
     */
    @Override
    public boolean contains(StaffElement element) {
        return element.getParentLine() == this;
    }

    /**
     * @throws IllegalArgumentException when {@code element.getParentLine() != this}
     * @invariant the result is a valid index into this line: {@code 0 <= result < elementCount()}
     */
    public int getElementIndex(StaffElement element) {
        if (!contains(element)) {
            throw new IllegalArgumentException("element is not in this line");
        }

        var index = elementList.positionOf(element);

        if (index == null) {
            throw RuntimeError.exit("element's parent line is this line but it is not in the element list");
        }

        return index;
    }
}
