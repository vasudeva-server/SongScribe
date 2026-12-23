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
import java.util.List;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.font.DocumentFonts;
import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.DocumentMutation;
import songscribe.message.mutation.FontChange;
import songscribe.message.mutation.FootnotesChange;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LyricsChange;
import songscribe.message.mutation.LyricsField;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.RowHeightAdjustmentChange;
import songscribe.message.mutation.SongMetadataChange;
import songscribe.message.mutation.TempoChange;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.util.StringUtils;
import songscribe.util.StringUtils.ShortA;

/**
 * The document of SongScribe: the header values and the lines of one song.
 *
 * <p>A song is in a load or open for editing. {@code new Song(LineWidth)} gives a song open for editing,
 * with one line. {@link #newInLoad} gives a song with no line, which is in a load until
 * {@link #openForEditing}. In a load, and under {@link #withoutMutationTracking}, a change records
 * nothing for undo and posts nothing, and the song repairs nothing that an edit would repair.
 *
 * <p>Outside a load and a suspension of mutation tracking, the song has at least one line. A setter
 * that is given the value that the song holds records nothing.
 */
public final class Song {

    private static final String COMPOUND_HYPHEN = "-";

    // Never null: whether the header mark is drawn is decided by the mark's computed content
    // width, never by nullness.
    private Tempo tempo = Tempo.DEFAULT;

    private SongMetadata metadata = new SongMetadata(
        SongNumber.NoNumber.INSTANCE,
        new SongTitle(Strings.get(Strings.DOCUMENT_UNTITLED)),
        new SongSubtitle(""),
        Attribution.DEFAULT
    );

    private String underLyrics = "";

    private String banglaLyrics = "";

    private String translatedLyrics = "";

    private String footnotes = "";

    private DocumentFonts fonts = DocumentFonts.defaultFonts();

    private Ss rowHeightAdjustmentSs = new Ss(0);

    private final StoredLayout storedLayout;

    private final IndexedList<Line> lineList = new IndexedList<>();

    private final List<Line> lines = lineList.view();

    private final KeyInheritance keyInheritance = new KeyInheritance(this);

    // Held rather than inlined so the depth counters and the accumulated batch cannot be
    // reached except through the API that keeps them balanced. Not final: openForEditing
    // replaces the load's session with an edit session.
    private ModificationSession modifications;

    private final TerminalMaintainer terminal = new TerminalMaintainer(this);

    private int revision = 0;

    private @Nullable ProvisionalInsertion provisionalInsertion = null;

    private @Nullable EditRecorder recorder = null;

    public Song(LineWidth lineWidth) {
        storedLayout = StoredLayout.ofNewSong(lineWidth);
        modifications = new EditSession(this);

        // Tracking is suspended so that setup changes post no SongDidChangeNotification to global
        // subscribers before this Song is installed in any ScoreView.
        withoutMutationTracking(() -> {
            var initialLine = new Line(this);
            initialLine.setKey(Key.DEFAULT);
            initialLine.addElement(TerminalType.FINAL_DOUBLE_BARLINE.newElement());
            lineList.insert(0, initialLine);
        });
    }

    /**
     * A song with no lines, in a load until {@link #openForEditing}: a change records nothing
     * for undo and posts nothing, and a reported change goes into the load's report.
     */
    static LoadSession newInLoad(StoredLayout storedLayout) {
        return new LoadSession(load -> new Song(load, storedLayout));
    }

    private Song(LoadSession load, StoredLayout storedLayout) {
        this.storedLayout = storedLayout;
        modifications = load;
    }

    /**
     * Must be called on a song from {@link #newInLoad} that is still in its load. Afterwards the
     * song is open for editing.
     */
    void openForEditing() {
        modifications = new EditSession(this);
    }

    public Tempo getTempo() {
        return tempo;
    }

    public SongMetadata getMetadata() {
        return metadata;
    }

    /**
     * The words of the lyrics in {@code script}, in song order.
     *
     * @return empty when the song has no syllable in {@code script}
     * @invariant each syllable is in exactly one word, and a word is all its syllables, whatever
     *     notes, carriers and line breaks lie between them
     * @invariant a melisma adds nothing to its word and ends it
     * @invariant a word holds a hyphen only where the parts of a compound join, as in
     *     "self-giving", or where the text of a syllable has one
     */
    public List<String> lyricWords(Script script) {
        var words = new ArrayList<String>();
        var previousEnd = SyllableEnd.WORD_END;

        for (var line : lines) {
            for (var i = 0; i < line.effectiveElementCount(); i++) {
                if (!(line.getElement(i).getLyricForScript(script) instanceof Lyric.Syllable(var text, var end))) {
                    continue;
                }

                words.add(switch (previousEnd) {
                    case WORD_END, MELISMA -> text.value();
                    case CONTINUES -> words.removeLast() + text.value();
                    case CONTINUES_COMPOUND -> words.removeLast() + COMPOUND_HYPHEN + text.value();
                });

                previousEnd = end;
            }
        }

        return words;
    }

    public String getUnderLyrics() {
        return underLyrics;
    }

    public String getBanglaLyrics() {
        return banglaLyrics;
    }

    public String getTranslatedLyrics() {
        return translatedLyrics;
    }

    public boolean hasTranslation() {
        return !translatedLyrics.isEmpty();
    }

    public Attribution.Lines attributionLines() {
        return metadata.attribution().lines(hasTranslation());
    }

    public String getFootnotes() {
        return footnotes;
    }

    /**
     * Do not retain: the reference is swapped on each font change.
     */
    public DocumentFonts getFonts() {
        return fonts;
    }

    /** Positive downward, from the position that layout gives the attribution block. */
    public Ss getAttributionUserYOffsetSs() {
        return storedLayout.attributionUserYOffsetSs();
    }

    public Key getStartingKey() {
        return lines.getFirst().getRunningKey();
    }

    /**
     * The count of the edits that this song delivered, an undo and a redo included. It differs from
     * an earlier answer when an edit was delivered since. A refused edit and a change under a
     * suspension of mutation tracking do not count.
     */
    public int getRevision() {
        return revision;
    }

    void advanceRevision() {
        revision++;
    }

    /**
     * @return {@code null} when no note waits on a line for its undo step
     */
    @Nullable ProvisionalInsertion provisionalInsertion() {
        return provisionalInsertion;
    }

    void setProvisionalInsertion(@Nullable ProvisionalInsertion provisionalInsertion) {
        this.provisionalInsertion = provisionalInsertion;
    }

    boolean isProvisional(StaffElement element) {
        return provisionalInsertion != null && provisionalInsertion.note() == element;
    }

    public KeyInheritance keyInheritance() {
        return keyInheritance;
    }

    public Line getLine(int index) {
        return lines.get(index);
    }

    /**
     * Read-only, because every change to which lines exist goes through this class's line
     * operations: a change made around them records no undo step and leaves the inherited keys
     * and the terminal element wrong.
     *
     * @return a live view, which follows later additions and removals
     */
    public List<Line> getLines() {
        return lines;
    }

    public int lineCount() {
        return lines.size();
    }

    /**
     * @return {@code null} when {@code line} is not one of this song's lines
     */
    @Nullable Integer indexOfLine(Line line) {
        return lineList.positionOf(line);
    }

    public boolean contains(Line line) {
        return indexOfLine(line) != null;
    }

    /**
     * @param location a location in this song
     */
    public StaffElement elementAt(ElementLocation location) {
        return lines.get(location.lineIndex()).getElement(location.elementIndex());
    }

    public boolean isEmpty() {
        return lines.stream().allMatch(Line::isEmpty);
    }

    public Ss getRowHeightAdjustmentSs() {
        return rowHeightAdjustmentSs;
    }

    public LineRest getLineRest() {
        return storedLayout.lineRest();
    }

    public Ss getLineWidthSs() {
        return storedLayout.lineWidth().width();
    }

    public void setTempo(Tempo tempo) {
        change(new TempoChange(this.tempo, tempo), () -> this.tempo = tempo);
    }

    /**
     * @return {@code null} when every line is empty
     */
    public @Nullable Integer firstNonEmptyLineIndex() {
        for (var lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            if (!lines.get(lineIndex).isEmpty()) {
                return lineIndex;
            }
        }

        return null;
    }

    public void setMetadata(SongMetadata newMetadata) {
        change(new SongMetadataChange(metadata, newMetadata), () -> metadata = newMetadata);
    }

    public void setUnderLyrics(String text) {
        var newLyrics = normalizeUnderLyrics(text);
        changeLyrics(LyricsField.UNDER, underLyrics, newLyrics, () -> underLyrics = newLyrics);
    }

    public void setBanglaLyrics(String text) {
        var newLyrics = normalizeBanglaLyrics(text);
        changeLyrics(LyricsField.BANGLA, banglaLyrics, newLyrics, () -> banglaLyrics = newLyrics);
    }

    public void setTranslatedLyrics(String text) {
        var newLyrics = normalizeTranslatedLyrics(text);
        changeLyrics(
            LyricsField.TRANSLATED, translatedLyrics, newLyrics,
            () -> translatedLyrics = newLyrics);
    }

    public void setFootnotes(String text) {
        var newFootnotes = normalizeFootnotes(text);
        change(new FootnotesChange(footnotes, newFootnotes), () -> footnotes = newFootnotes);
    }

    public void setFonts(DocumentFonts newFonts) {
        change(new FontChange(fonts, newFonts), () -> fonts = newFonts);
    }

    public void setRowHeightAdjustmentSs(Ss rowHeightAdjustment) {
        change(
            new RowHeightAdjustmentChange(rowHeightAdjustmentSs, rowHeightAdjustment),
            () -> rowHeightAdjustmentSs = rowHeightAdjustment
        );
    }

    private void changeLyrics(LyricsField field, String current, String newValue, Runnable apply) {
        withModification(
            OpName.of(Strings.ACTION_EDIT_OP_CHANGE_LYRICS),
            () -> change(new LyricsChange(field, current, newValue), apply));
    }

    /**
     * An equal value records nothing.
     */
    private void change(DocumentMutation mutation, Runnable apply) {
        if (!mutation.changesNothing()) {
            withModification(() -> applyChange(mutation, apply));
        }
    }

    /**
     * @param index {@code 0..}{@link #lineCount()}
     * @effects each word that {@link SplitWords#ofLineInsertion} answers is deleted
     * @effects a melisma that crosses the place of the new line stops on the last note before it, and
     *     the notes after the new line hold no lyric of it
     * @effects the line after a new first line keeps the key that it ran in, and the new line runs in
     *     that key
     * @effects a new last line takes the terminal, with its annotation and its horizontal offset
     */
    public Line insertEmptyLine(int index) {
        var line = new Line(this);

        withModification(() -> {
            SplitWords.ofLineInsertion(this, index).delete();

            if (index > 0) {
                var previousLine = lines.get(index - 1);
                previousLine.stopMelismasAt(previousLine.elementCount());
            }

            insertLineStructurally(index, line);

            if (index == 0) {
                line.setKey(lines.get(1).getRunningKey());
            }

            if (line.isLast()) {
                terminal.moveTerminalToLastLine();
            }
        });

        return line;
    }

    /**
     * Repairs nothing, neither the key of the first line, the terminal nor a word, a melisma or a
     * tie that crosses the place of the line. An edit owes each of these.
     *
     * @param line built for this song, and not one of its lines
     */
    void insertLineStructurally(int index, Line line) {
        applyChange(new LineInsertion(index, line), () -> lineList.insert(index, line));
    }

    /**
     * Repairs nothing, as {@link #insertLineStructurally} does. The line must not be the sole one.
     * It keeps its elements, and they keep pointing at it, so {@link #insertLineStructurally} puts
     * it back unchanged.
     */
    void removeLineStructurally(int index) {
        applyChange(new LineDeletion(index, lines.get(index)), () -> lineList.remove(index));
    }

    /**
     * @effects a sole line is replaced by a new line that starts in the key that the sole line
     *     started in and ends in a final double barline, whatever bar ended the sole line
     * @effects a line that becomes the first line keeps the key that it ran in
     * @effects when the last line is deleted, the new last line ends in a terminal: a closing repeat
     *     that ends it stays a closing repeat, so {@code :|:} becomes {@code :|}, and any other
     *     ending becomes a final double barline, which takes the place of a single or a double
     *     barline and follows any other element
     * @effects when the last line is deleted and the new last line already ends in a terminal, that
     *     barline stays the same element, so a span that ends on it stays whole
     * @effects the last note of the line before is untied, and the change report has no entry for
     *     that untie
     * @effects each key change that the deletion leaves restating the key before it is removed, on
     *     every line that the moved key reaches
     * @effects each word that {@link SplitWords#ofLineDeletion} answers is deleted, on every line
     * @effects a melisma that loses only notes under it closes on the last note left under it, and
     *     one that loses its syllable is removed
     */
    public void deleteLine(int lineIndex) {
        var deletedLine = lines.get(lineIndex);
        var wasLast = deletedLine.isLast();

        withModification(() -> {
            // Before the removal, because the stranding is read from the line's place in the song.
            KeyChangeStranding.ofLineDeletion(deletedLine).sweep();

            var deletedCount = deletedLine.elementCount();
            var scriptsWithWordEnd = deletedCount == 0
                ? EnumSet.noneOf(Script.class)
                : deletedLine.scriptsWithWordEndIn(new StaffElementRun.ElementRange(0, deletedCount - 1));

            SplitWords.ofLineDeletion(deletedLine).delete();

            // Recorded before the deletion, so reverse-order undo puts the line back before it
            // re-ties the anchor.
            deletedLine.untieEntering();

            // The first line inherits from nothing, so it needs a key of its own before it becomes
            // the first. setKey drops a key equal to the one that the line still inherits.
            if (lines.size() == 1) {
                var freshLine = new Line(this);
                insertLineStructurally(1, freshLine);
                freshLine.writeKey(deletedLine.getRunningKey());
            } else if (lineIndex == 0) {
                var newFirstLine = lines.get(1);

                if (newFirstLine.getKey() == null) {
                    newFirstLine.writeKey(newFirstLine.getRunningKey());
                }
            }

            removeLineStructurally(lineIndex);

            if (wasLast) {
                terminal.ensureTerminalAtEndOf(lines.getLast());
            }

            if (lineIndex > 0) {
                var lineBefore = lines.get(lineIndex - 1);
                lineBefore.repairChainsAfterDeletion(lineBefore.elementCount(), scriptsWithWordEnd);
            } else {
                lines.getFirst().repairChainsAfterDeletion(0, scriptsWithWordEnd);
            }
        });
    }

    TerminalMaintainer terminal() {
        return terminal;
    }

    /**
     * @return {@code false} when the song already ends with a barline of {@code incomingType}
     */
    public boolean canReplaceTerminal(TerminalType incomingType) {
        return terminal.canReplaceTerminal(incomingType);
    }

    /**
     * @effects the song ends with a barline of {@code incomingType}, which carries the annotation
     *     of the barline it replaces, with its horizontal offset
     * @effects nothing changes, and nothing is recorded, when the song already ends with a barline
     *     of {@code incomingType}
     */
    public void replaceTerminal(TerminalType incomingType) {
        terminal.replaceTerminal(incomingType);
    }

    /**
     * {@code false} in an undo and in a redo, which record their changes, because the edit that they
     * replay already holds each repair. Also {@code false} where nothing is recorded: in a load and
     * under a suspension.
     */
    boolean repairsItself() {
        return modifications.repairsItself();
    }

    boolean isReplaying() {
        return modifications.isReplaying();
    }

    /**
     * The caller is asserting that this run owes no undo entry of its own: it is not a user
     * edit, or the entry for it is recorded elsewhere, or it must leave none. An edit that owes
     * its own entry goes through {@link #withModification(Runnable)}.
     *
     * @effects in a song open for editing, a {@link #report} made inside {@code body} is dropped
     */
    void withoutMutationTracking(Runnable body) {
        modifications.withoutMutationTracking(body);
    }

    /**
     * Brackets nest: one {@link SongDidChangeNotification} carries all the changes, and it is
     * posted only when the outermost bracket closes. A {@code body} that throws closes the bracket
     * without running the modification rules over the half-applied edit. During a load,
     * {@code body} runs with no bracket, and nothing is recorded or posted.
     *
     * <p>Every state change {@code body} makes must be recorded as a {@link Mutation} in this
     * bracket's batch, through {@link #applyChange} or a {@code Line} helper wrapping it. Undo
     * replays the recorded batch mechanically, so a change made outside those routes, such as a
     * raw {@code spans.removeIf}, is invisible to it and makes the round trip lossy. The failure is silent: the batch still replays cleanly,
     * with the unrecorded change simply missing.
     *
     * <p>The song refuses an edit that leaves the speed outside the range of
     * {@link QuarterNotesPerMinute} at any element. It judges only when the outermost bracket
     * closes, so nothing here tells the caller of a refusal: a caller that acts on it opens the
     * outermost bracket with {@link #edit} or {@link #editForResult}. A change that {@code body}
     * makes to state outside the song goes through {@link #whenAccepted}.
     *
     * @effects a refused edit leaves the song as it was before the outermost bracket opened, posts
     *     no {@link SongDidChangeNotification}, and posts one
     *     {@link songscribe.message.notification.EditWasRefusedNotification}
     * @effects after a refused edit, the song holds the same element objects as before it, not
     *     copies. The selection finds a selected mark by its element, so a copy would lose it
     */
    public void withModification(Runnable body) {
        modifications.withModification(body);
    }

    /**
     * The label is captured only if this is the outermost bracket: a labeled bracket nested
     * inside an open one never replaces the op-name the outermost bracket captured.
     * {@code body} carries the same obligations, and a refusal has the same effects, as on
     * {@link #withModification(Runnable)}.
     */
    public void withModification(OpName label, Runnable body) {
        modifications.withModification(label, body);
    }

    /**
     * For a caller that acts on whether the song kept the edit. No modification bracket may be
     * open, because only the outermost bracket can refuse.
     *
     * <p>{@code body} carries the obligation stated on {@link #withModification(Runnable)}: it
     * records every change to the song. A refusal has the effects stated there: the song is as it
     * was before the edit, with the same element objects, so a selected mark is still found by its
     * element.
     *
     * @param label the name of the undo step; when {@code null}, the step takes the name of the
     *     action that runs, or of its main change
     * @return whether the song kept the edit; during a load, always {@link EditOutcome#ACCEPTED}
     * @throws IllegalStateException if a modification bracket is open; {@code body} does not run
     */
    public EditOutcome edit(@Nullable OpName label, Runnable body) {
        return modifications.edit(label, body);
    }

    /**
     * As {@link #edit}, under the same obligations and with the same refusal, for a caller that
     * also needs a value from {@code body}.
     *
     * @return the value of {@code body}, or that the song refused the edit; during a load, always
     *     the value
     * @throws IllegalStateException if a modification bracket is open; {@code body} does not run
     */
    public <T> EditAnswer<T> editForResult(Supplier<T> body) {
        return modifications.editForResult(body);
    }

    /**
     * For a change to state outside the song that belongs to the edit in progress, such as the
     * selection or the clipboard. A refused edit restores the song and nothing else, so such a
     * change made directly inside a modification bracket stays after the refusal.
     *
     * @effects {@code followUp} runs after the outermost bracket closes and before its
     *     {@link SongDidChangeNotification}, in the order of the calls; it never runs when the
     *     edit is refused. With no bracket open, it runs at once
     * @effects {@code followUp} also runs when the body of the edit throws after this call, because
     *     the changes made before the throw stay in the song
     */
    public void whenAccepted(Runnable followUp) {
        modifications.whenAccepted(followUp);
    }

    /**
     * For the life of the song: a recorder is never removed or replaced.
     *
     * @throws IllegalStateException if the song has a recorder
     */
    public void recordEditsWith(EditRecorder editRecorder) {
        if (recorder != null) {
            throw new IllegalStateException("the song already has an edit recorder");
        }

        recorder = editRecorder;
    }

    void record(DeliveredEdit edit, @Nullable OpName label) {
        if (recorder != null) {
            recorder.record(edit, label);
        }
    }

    /**
     * {@code mutation} is what undo replays, never {@code mutator}, so it must describe the song's
     * change in full. This is the route for a change whose record is known before it; an element
     * write goes through {@link #applyWrite}, because its record can only be taken around it.
     *
     * <p>Every change that can move a key goes through one of the two, because only they bring the
     * {@link KeyInheritance key invariant} up to date. A change made
     * elsewhere leaves wrong pitches on every line after it, with no error and nothing visible to
     * notice.
     *
     * <p>After a recorded change, the accidental state of every note that the change affects is
     * decided, and undo of the edit restores the states from before it. An undo, a redo, a load
     * and a suspension decide nothing. Each decided state is recorded as an
     * {@link AccidentalRestamp}, which goes through this method and starts no second walk.
     *
     * @throws IllegalStateException if mutation tracking is on and no modification bracket is
     *     open; during a load or under a suspension no bracket is required
     */
    void applyChange(Mutation mutation, Runnable mutator) {
        modifications.applyChange(mutation, mutator);

        keyInheritance.maintainInvariant(mutation);
        decideAccidentalsAfter(mutation);
    }

    /**
     * Requires that {@code element} is the element at {@code index} on its line. The key invariant
     * and the accidental states follow the writes as they follow a change through
     * {@link #applyChange}.
     *
     * @throws IllegalStateException if mutation tracking is on and no modification bracket is
     *     open; nothing is written
     */
    <E extends StaffElement> void applyWrite(int index, E element, ElementWrite<? super E> first,
                                             ElementWrite<? super E>[] rest) {
        var line = element.requireParentLine();
        var writes = ElementWrite.listOf(first, rest);
        var fields = ElementWrite.fieldsOf(writes);
        var record = modifications.beginWrite(line, index, element, fields);
        writes.forEach(write -> write.applyTo(element));

        // Before the walk: a SetKey write moves the keys the walk reads.
        keyInheritance.maintainAfterWrite(line, fields);
        record.finish(this::decideAccidentalsAfter);
    }

    private void decideAccidentalsAfter(Mutation mutation) {
        if (!repairsItself()) {
            return;
        }

        var edit = ChainEdit.from(mutation);

        if (edit == null) {
            return;
        }

        for (var restamp : AccidentalChain.walk(this, edit)) {
            var line = restamp.line();

            line.applyChange(AccidentalRestamp.stamping(line, restamp.note(), restamp.state()), restamp::stamp);
        }
    }

    /**
     * A song in a load runs no chain walk, so its notes are {@link AccidentalState.Chosen Chosen}
     * where the file writes an accidental and {@link AccidentalState.Adopting Adopting} where it is
     * bare, while every edit afterwards assumes a note on a line holds a
     * {@link ChainedAccidental}.
     *
     * <p>The stamps are recorded nowhere — no mutation, no undo entry — because they establish the
     * state the document is read in rather than editing it.
     */
    void stampAccidentalsAfterParsing() {
        AccidentalChain.walkSong(this).forEach(AccidentalChain.Restamp::stamp);
    }

    /**
     * Must be called inside a modification bracket in a song open for editing; the change is
     * dropped under a suspension, and in a load it joins the load's report.
     *
     * @param change names lines of this song that the same edit or load does not remove:
     *     {@link ChangeReport.Builder#build} throws for a removed line, and the edit then gets no
     *     undo step
     */
    public void report(RecordedChange change) {
        modifications.report(change);
    }

    private static String normalizeUnderLyrics(String text) {
        return StringUtils.processText(text, ShortA.STRIP);
    }

    private static String normalizeBanglaLyrics(String text) {
        return StringUtils.removeUnstorableCharacters(text).strip();
    }

    private static String normalizeTranslatedLyrics(String text) {
        return StringUtils.processText(text, ShortA.KEEP);
    }

    private static String normalizeFootnotes(String text) {
        return StringUtils.processText(text, ShortA.KEEP);
    }

}
