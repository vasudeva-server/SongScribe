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

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.font.DocumentFonts;
import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.FontChange;
import songscribe.message.mutation.LayoutChange;
import songscribe.message.mutation.LayoutField;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LyricsChange;
import songscribe.message.mutation.LyricsField;
import songscribe.message.mutation.MetadataChange;
import songscribe.message.mutation.MetadataField;
import songscribe.message.mutation.Mutation;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.util.StringUtils;
import songscribe.util.StringUtils.ShortA;

/**
 * The model for data that is read from and written to SongScribe files.
 */
public final class Song {

    public static final double DEFAULT_REST_LENGTH_SS = 2.0;
    private static final double MIN_DEFAULT_REST_LENGTH_SS = 1.0;

    /**
     * The width a MusicXML document gets when it states none that is positive, so a Song is never
     * born with a zero-width staff.
     */
    public static final double FALLBACK_LINE_WIDTH_SS = 90.0;

    // Never null: whether the header mark is drawn is decided by the mark's computed content
    // width, never by nullness.
    private Tempo tempo = Tempo.DEFAULT;

    private SongMetadata metadata = new SongMetadata(
        Strings.get(Strings.SONG_DEFAULT_NUMBER), // number
        Strings.get(Strings.DOCUMENT_UNTITLED),   // title
        "",                                       // subtitle
        new Attribution(
            "",                              // place
            PartialDate.EmptyDate.INSTANCE,  // date
            Attribution.SRI_CHINMOY,     // composer
            Attribution.SRI_CHINMOY,     // lyricist
            LyricsSource.LYRICIST,           // lyricsSource
            false,                           // arrangement
            PartialDate.EmptyDate.INSTANCE   // wordsDate
        ),
        false                                     // unofficialTranslation
    );

    private String underLyrics = "";

    private String banglaLyrics = "";

    private String translatedLyrics = "";

    private String footnotes = "";

    private DocumentFonts fonts = DocumentFonts.defaultFonts();

    private double attributionUserYOffsetSs = 0;

    private double rowHeightAdjustmentSs = 0;

    // Clamped to at least MIN_DEFAULT_REST_LENGTH_SS on every set.
    private double defaultRestLengthSs = DEFAULT_REST_LENGTH_SS;

    private double lineWidthSs;

    private final IndexedList<Line> lineList = new IndexedList<>();

    private final List<Line> lines = lineList.view();

    private final KeyInheritance keyInheritance = new KeyInheritance(this);

    // Held rather than inlined so the depth counters and the accumulated batch cannot be
    // reached except through the API that keeps them balanced. Not final: openForEditing
    // replaces the load's session with an edit session.
    private ModificationSession modifications;

    private final TerminalMaintainer terminal = new TerminalMaintainer(this);

    private int revision = 0;

    public Song(Ss lineWidth) {
        lineWidthSs = lineWidth.value();
        modifications = new EditSession(this);

        // Tracking is suspended so that setup changes post no SongDidChangeNotification to global
        // subscribers before this Song is installed in any ScoreView.
        withoutMutationTracking(() -> {
            var initialLine = new Line(this);
            initialLine.setKey(Key.DEFAULT);
            initialLine.addElement(newTerminalElement(TerminalType.FINAL_DOUBLE_BARLINE));
            lineList.insert(0, initialLine);
        });
    }

    /**
     * A song with no lines, in a load until {@link #openForEditing}: a change records nothing
     * for undo and posts nothing, and a reported change goes into the load's report.
     */
    static LoadSession newInLoad(Ss lineWidth) {
        return new LoadSession(load -> new Song(load, lineWidth));
    }

    private Song(LoadSession load, Ss lineWidth) {
        lineWidthSs = lineWidth.value();
        modifications = load;
    }

    /**
     * Must be called once, on a song from {@link #newInLoad}. Afterwards the song is open for
     * editing.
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

    public String getLyricsText(Script script) {
        var sb = new StringBuilder(1000);

        for (var i = 0; i < lines.size(); i++) {
            var line = lines.get(i);

            for (var j = 0; j < line.effectiveElementCount(); j++) {
                var lyric = line.getElement(j).getLyricForScript(script);

                // A word carrier writes no text: the hyphen after the word's syllable already joins it.
                if (lyric == null || (lyric instanceof Lyric.Carrier carrier && carrier.kind().joinsWord())) {
                    continue;
                }

                if (!(lyric instanceof Lyric.Syllable syllable)) {
                    sb.append('_');
                    continue;
                }

                var end = syllable.end();
                sb.append(syllable.text().value());

                if (end.startsMelisma()) {
                    sb.append('_');
                } else if (end.isCompound()) {
                    sb.append("--");
                } else {
                    sb.append(end.continuesWord() ? '-' : ' ');
                }
            }

            if (i < lines.size() - 1 && !sb.isEmpty()) {
                sb.append('\n');
            }
        }

        return sb.toString();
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

    public String getFootnotes() {
        return footnotes;
    }

    /**
     * Do not retain: the reference is swapped on each font change.
     */
    public DocumentFonts getFonts() {
        return fonts;
    }

    public boolean showTranslation() {
        return SongMetadata.creditsTranslation(metadata.unofficialTranslation(), !translatedLyrics.isEmpty());
    }

    /** Positive downward, from the position that layout gives the attribution block. */
    public double getAttributionUserYOffsetSs() {
        return attributionUserYOffsetSs;
    }

    /**
     * Records no mutation: written only by document load.
     */
    public void setAttributionUserYOffsetSs(double userYOffsetSs) {
        attributionUserYOffsetSs = userYOffsetSs;
    }

    /**
     * @return {@link Key#DEFAULT} while the song holds no lines, which only a reader part-way
     *         through a load ever sees
     */
    public Key getStartingKey() {
        return lines.isEmpty() ? Key.DEFAULT : lines.getFirst().getRunningKey();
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

    /**
     * @param element an element in one of this song's lines
     * @throws IllegalArgumentException when {@code element} is in no line of this song
     */
    public ElementLocation locationOf(StaffElement element) {
        var line = element.requireParentLine();
        var lineIndex = indexOfLine(line);

        if (lineIndex == null) {
            throw new IllegalArgumentException("element is in no line of this song: " + element);
        }

        return new ElementLocation(lineIndex, line.getElementIndex(element));
    }

    public boolean isEmpty() {
        return lines.isEmpty() || lines.stream().allMatch(Line::isEmpty);
    }

    public double getRowHeightAdjustmentSs() {
        return rowHeightAdjustmentSs;
    }

    public double getDefaultRestLengthSs() {
        return defaultRestLengthSs;
    }

    public Ss getLineWidthSs() {
        return new Ss(lineWidthSs);
    }

    public void setTempo(Tempo tempo) {
        mutateMetadata(MetadataField.TEMPO, this.tempo, tempo, () -> this.tempo = tempo);
    }

    /**
     * @return {@code null} when the song has no lines or every line is empty
     */
    public @Nullable Integer firstNonEmptyLineIndex() {
        for (var lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            if (!lines.get(lineIndex).isEmpty()) {
                return lineIndex;
            }
        }

        return null;
    }

    /**
     * @return {@code null} when every line is empty or the song has no lines
     */
    public @Nullable StaffElement firstElement() {
        var lineIndex = firstNonEmptyLineIndex();

        return lineIndex == null ? null : lines.get(lineIndex).getElement(0);
    }

    /**
     * The record must already be normalized; this method does not re-normalize.
     */
    public void setMetadata(SongMetadata newMetadata) {
        if (metadata.equals(newMetadata)) {
            return;
        }

        var oldMetadata = metadata;
        withModification(() -> applyChange(
            new MetadataChange(MetadataField.ATTRIBUTION, oldMetadata, newMetadata),
            () -> metadata = newMetadata
        ));
    }

    public void setUnderLyrics(String text) {
        var newLyrics = normalizeUnderLyrics(text);
        mutateLyrics(LyricsField.UNDER, underLyrics, newLyrics, () -> underLyrics = newLyrics);
    }

    public void setBanglaLyrics(String text) {
        var newLyrics = normalizeBanglaLyrics(text);
        mutateLyrics(LyricsField.BANGLA, banglaLyrics, newLyrics, () -> banglaLyrics = newLyrics);
    }

    public void setTranslatedLyrics(String text) {
        var newLyrics = normalizeTranslatedLyrics(text);
        mutateLyrics(
            LyricsField.TRANSLATED, translatedLyrics, newLyrics,
            () -> translatedLyrics = newLyrics);
    }

    public void setFootnotes(String text) {
        var newFootnotes = normalizeFootnotes(text);
        mutateMetadata(MetadataField.FOOTNOTES, footnotes, newFootnotes, () -> footnotes = newFootnotes);
    }

    public void setFonts(DocumentFonts newFonts) {
        if (fonts.equals(newFonts)) {
            return;
        }

        var oldFonts = fonts;
        withModification(() -> applyChange(new FontChange(oldFonts, newFonts), () -> fonts = newFonts));
    }

    public void setRowHeightAdjustmentSs(double rowHeightAdjustment) {
        mutateLayout(
            LayoutField.ROW_HEIGHT_ADJUSTMENT_SS, rowHeightAdjustmentSs, rowHeightAdjustment,
            () -> rowHeightAdjustmentSs = rowHeightAdjustment
        );
    }

    /**
     * Records no mutation: written only by document load.
     */
    public void setDefaultRestLengthSs(double defaultRestLength) {
        defaultRestLengthSs = Math.max(MIN_DEFAULT_REST_LENGTH_SS, defaultRestLength);
    }

    /**
     * Records no mutation: written only by document load.
     */
    public void setLineWidthSs(Ss lineWidth) {
        lineWidthSs = lineWidth.value();
    }

    /**
     * {@code current} and {@code newValue} compare by value, so that setting an unchanged value
     * records nothing.
     */
    private void mutateMetadata(
        MetadataField field, @Nullable Object current, @Nullable Object newValue, Runnable apply
    ) {
        if (Objects.equals(current, newValue)) {
            return;
        }

        withModification(() -> applyChange(new MetadataChange(field, current, newValue), apply));
    }

    private void mutateLayout(LayoutField field, double current, double newValue, Runnable apply) {
        if (current == newValue) {
            return;
        }

        withModification(() -> applyChange(new LayoutChange(field, current, newValue), apply));
    }

    private void mutateLyrics(LyricsField field, String current, String newValue, Runnable apply) {
        if (current.equals(newValue)) {
            return;
        }

        withModification(Strings.get(Strings.ACTION_EDIT_OP_CHANGE_LYRICS),
            () -> applyChange(new LyricsChange(field, current, newValue), apply));
    }

    /**
     * An empty line breaks no lyric chain: a word or a melisma crosses a line that holds no
     * element as it crosses a line break.
     *
     * @param index {@code 0..}{@link #lineCount()}
     */
    public Line insertEmptyLine(int index) {
        var line = new Line(this);
        addLine(index, line);
        return line;
    }

    /**
     * The song is not open for editing ({@link #enforcesEditInvariants()} is false): during a load
     * or a suspension of mutation tracking. The placement repairs nothing at the line break in
     * front of the line, so in an edit it would leave a word or a melisma that crosses that break
     * unrepaired.
     *
     * @param draft built for this song, and not placed before
     */
    public void addLine(LineDraft draft) {
        if (enforcesEditInvariants()) {
            throw new IllegalStateException("A drafted line is placed only during a load or a suspension");
        }

        addLine(lines.size(), draft.place());
    }

    /**
     * When the insertion makes {@code line} the new last line, the terminal invariant transfers to
     * it, so the last element of the last line is always a valid terminal. The transfer is skipped
     * during a load or while mutation tracking is suspended, so test setup can install lines with
     * arbitrary terminals, and while replaying, because the replayed batch already holds it.
     *
     * <p>A tie on the last note of a line ends at the start of the next line, so the insertion can
     * move the end of a tie crossing out of the line before {@code line} or out of {@code line};
     * the tie rule ({@link TieRule}) judges both lines.
     */
    void addLine(int index, Line line) {
        if (line.getSong() != this) {
            throw new IllegalArgumentException("Line must be constructed with this Song");
        }

        var willBecomeNewLast = index == lines.size();
        var previousLastLine = lines.isEmpty() ? null : lines.getLast();

        withModification(() -> {
            insertLine(index, line);

            if (willBecomeNewLast && repairsItself()) {
                terminal.maintainOnLastLineChange(previousLastLine, line);
            }
        });
    }

    private void insertLine(int index, Line line) {
        applyChange(new LineInsertion(index, line), () -> lineList.insert(index, line));
    }

    /**
     * A normally-tracked removal always leaves the song with at least one line: removing the sole
     * line first inserts a fresh one after it, which takes the sole line's own key, and removing
     * the last line installs the terminal on the new last line. A fresh line always ends in a
     * final double barline. Both are skipped during a load, when mutation tracking is suspended,
     * or while replaying. A load and a suspension may leave the song with no line; a replay
     * applies the changes its batch already holds.
     *
     * <p>The removed line keeps its elements, and they keep pointing at it, so undo can put it
     * back unchanged. The last note of the line before is untied, and the change report has no
     * entry for that untie.
     *
     * <p>Repairs no lyric chain, so undo and redo can replay it. {@link #deleteLine} is the
     * deletion an edit performs.
     */
    void removeLine(int index) {
        var deletedLine = lines.get(index);
        var wasLast = index == lines.size() - 1;

        withModification(() -> {
            // Recorded before the deletion, so reverse-order undo puts the line back before it
            // re-ties the anchor.
            deletedLine.untieEntering();

            if (lines.size() == 1 && repairsItself()) {
                // Inserted before the removal, so the song is never empty and the key invariant
                // always has a line to read the key from. The key is set by name, because the
                // fresh line inherits the key the sole line ends in.
                var freshLine = new Line(this);
                insertLine(index + 1, freshLine);
                freshLine.setKey(deletedLine.getKey());
            }

            applyChange(
                new LineDeletion(index, deletedLine),
                () -> lineList.remove(index)
            );

            if (wasLast && repairsItself()) {
                terminal.maintainOnLastLineChange(null, lines.getLast());
            }
        });
    }

    /**
     * Deletes the line at {@code lineIndex} with {@link #removeLine} and repairs the words and
     * melismas that ran across it, on the lines that now stand on either side of the gap.
     *
     * <p>Sweeps no stranded key change and asks nothing. A line deletion that moves a key owes a
     * stranding sweep over every line that key reaches, so the caller runs it before calling this.
     *
     * <p>Must be called inside a modification bracket.
     */
    public void deleteLine(int lineIndex) {
        var deletedLine = lines.get(lineIndex);
        var deletedCount = deletedLine.elementCount();
        var scriptsWithWordEnd = deletedCount == 0
            ? EnumSet.noneOf(Script.class)
            : deletedLine.scriptsWithWordEndIn(new StaffElementRun.ElementRange(0, deletedCount - 1));

        removeLine(lineIndex);

        if (lineIndex > 0) {
            var lineBefore = lines.get(lineIndex - 1);
            lineBefore.repairChainsAfterDeletion(lineBefore.elementCount(), scriptsWithWordEnd);
        } else if (lineIndex < lines.size()) {
            lines.get(lineIndex).repairChainsAfterDeletion(0, scriptsWithWordEnd);
        }
    }

    /**
     * Must be called during a load. A no-op
     * when the last line already ends with a valid terminal, so a span ending on that barline
     * keeps its exact element reference.
     */
    void installTerminalAfterParsing() {
        terminal.installAfterParsing();
    }

    static StaffElement newTerminalElement(TerminalType type) {
        return TerminalMaintainer.newTerminalElement(type);
    }

    public boolean isTerminal(StaffElement element, Line line) {
        return terminal.isTerminal(element, line);
    }

    /**
     * Returns {@code false} for an element that belongs to no line. That is right for an
     * applicability predicate but wrong for an invariant check, which must not treat "cannot
     * tell" as "safe": a check inside the DOM must use {@link #isTerminal(StaffElement, Line)}.
     */
    public static boolean isTerminalOfItsSong(StaffElement element) {
        var line = element.getParentLine();
        return line != null && line.getSong().isTerminal(element, line);
    }

    TerminalMaintainer terminal() {
        return terminal;
    }

    public boolean canReplaceTerminal(TerminalType incomingType) {
        return terminal.canReplaceTerminal(incomingType);
    }

    public void replaceTerminal(TerminalType incomingType) {
        terminal.replaceTerminal(incomingType);
    }

    public boolean isModifying() {
        return modifications.isModifying();
    }

    public boolean isMutationTrackingSuspended() {
        return modifications.isMutationTrackingSuspended();
    }

    /**
     * @see ModificationSession#enforcesEditInvariants
     */
    public boolean enforcesEditInvariants() {
        return modifications.enforcesEditInvariants();
    }

    boolean repairsItself() {
        return modifications.repairsItself();
    }

    public boolean isReplaying() {
        return modifications.isReplaying();
    }

    /**
     * The caller is asserting that this run owes no undo entry of its own: it is not a user
     * edit, or the entry for it is recorded elsewhere, or it must leave none. An edit that owes
     * its own entry goes through {@link #withModification(Runnable)}.
     */
    public void withoutMutationTracking(Runnable body) {
        modifications.withoutMutationTracking(body);
    }

    /**
     * During an edit, executes {@code body} inside a modification bracket, then posts a single
     * {@link SongDidChangeNotification} with all accumulated mutations. The bracket is
     * closed even if {@code body} throws, without running the modification rules over the
     * half-applied edit. Brackets nest; the notification fires only when the outermost one
     * closes. During a load, {@code body} runs with no bracket, and nothing is recorded or
     * posted.
     *
     * <p>Every state change {@code body} makes must be recorded as a {@link Mutation} in this
     * bracket's batch, through {@link #applyChange} or a {@code Line} helper wrapping it. Undo
     * replays the recorded batch mechanically, so a change made outside that route — a raw
     * {@code spans.removeIf}, a field written directly — is invisible to it and makes the round
     * trip lossy. The failure is silent: the batch still replays cleanly, with the unrecorded
     * change simply missing. A helper that drops dependent state therefore routes each removal
     * through the typed tracked helper {@code Line.removeInvalidatedSpan} dispatches to, so the
     * proper removal mutation lands in the batch.
     *
     * <p>The song refuses an edit that leaves the speed outside the range of
     * {@link QuarterNotesPerMinute} at any element. It judges only when the outermost bracket
     * closes, so nothing here tells the caller of a refusal: a caller that acts on it opens the
     * outermost bracket with {@link #edit} or {@link #editForResult}. A change that {@code body}
     * makes to state outside the song goes through {@link #whenAccepted}.
     *
     * @invariant during an edit, every state change made inside the bracket is recorded as a
     *     mutation in its batch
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
    public void withModification(String label, Runnable body) {
        modifications.withModification(label, body);
    }

    /**
     * Makes one whole edit, for a caller that acts on whether the song kept it. No modification
     * bracket is open, because only the outermost bracket can refuse.
     *
     * <p>{@code body} carries the obligation stated on {@link #withModification(Runnable)}: it
     * records every change to the song. A refusal has the effects stated there: the song is as it
     * was before the edit, with the same element objects, so a selected mark is still found by its
     * element.
     *
     * @param label the name of the undo step, or {@code null} when the caller gives none
     * @return whether the song kept the edit; during a load, always {@link EditOutcome#ACCEPTED}
     * @throws IllegalStateException if a modification bracket is open; {@code body} does not run
     */
    public EditOutcome edit(@Nullable String label, Runnable body) {
        return modifications.edit(label, body);
    }

    /**
     * Makes one whole edit, as {@link #edit} does and under the same obligations, for a caller
     * that also needs a value from {@code body}. No modification bracket is open.
     *
     * @param label the name of the undo step, or {@code null} when the caller gives none
     * @return the value of {@code body}, or that the song refused the edit; during a load, always
     *     the value
     * @throws IllegalStateException if a modification bracket is open; {@code body} does not run
     */
    public <T> EditAnswer<T> editForResult(@Nullable String label, Supplier<T> body) {
        return modifications.editForResult(label, body);
    }

    /**
     * Makes a change to state outside the song that belongs to the edit in progress, such as the
     * selection or the clipboard. A refused edit restores the song and nothing else, so such a
     * change made directly inside a modification bracket stays after the refusal.
     *
     * @effects {@code followUp} runs after the outermost bracket closes and before its
     *     {@link SongDidChangeNotification}, in the order of the calls; it never runs when the
     *     edit is refused. With no bracket open it runs at once
     * @effects {@code followUp} also runs when the body of the edit throws after this call, because
     *     the changes made before the throw stay in the song
     */
    public void whenAccepted(Runnable followUp) {
        modifications.whenAccepted(followUp);
    }

    /**
     * Applies a single mutation within an open modification bracket: runs {@code mutator},
     * then records {@code mutation} in the accumulated batch. During a load or under a
     * suspension the mutator runs and nothing is recorded.
     *
     * <p>Every mutation that can move a key — a line's own key, a mid-line key change, or a
     * line insertion or deletion that shifts what a line inherits — brings the
     * {@link KeyInheritance key invariant} back up to date here, after the mutator has run. This
     * is the only place that does it, and that is deliberate: the ten mutators that can carry a key each route through this one
     * method, undo and redo replay through it too, and an omission at any individual mutator
     * would be wrong pitches on every line downstream with no error and nothing visible to
     * notice. An ordinary note edit costs one type test and no walk.
     *
     * <p>Every recorded change is then followed by the chain walk ({@link AccidentalChain#walk}
     * over {@link ChainEdit#of the edit the mutation made}), so no edit decides accidental
     * states and none can skip it: each restamp the walk returns is recorded here as an
     * {@link ElementField#ACCIDENTAL} modification of its note, inside the same bracket. The
     * walk runs after the key invariant because it reads the keys the invariant maintains. It
     * does not run on a replay of undo or redo, which applies the restamps the batch already
     * recorded, nor during a load or under a suspension, where nothing is recorded, which leaves
     * a file reader's notes for the load stages and makes grace mode's untracked insertion walk
     * itself.
     *
     * @throws IllegalStateException if mutation tracking is on and no modification bracket is
     *     open; during a load or under a suspension no bracket is required
     * @see ModificationSession#applyChange
     */
    void applyChange(Mutation mutation, Runnable mutator) {
        modifications.applyChange(mutation, mutator);

        keyInheritance.maintainInvariant(mutation);

        if (!repairsItself()) {
            return;
        }

        var edit = ChainEdit.of(mutation);

        if (edit == null) {
            return;
        }

        for (var restamp : AccidentalChain.walk(this, edit)) {
            var line = restamp.line();
            line.modifyElement(line.getElementIndex(restamp.note()), ElementField.ACCIDENTAL, restamp::stamp);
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
     * @param change names lines of this song that the same edit or load does not remove
     * @see ModificationSession#report
     */
    public void report(RecordedChange change) {
        modifications.report(change);
    }

    private static String normalizeUnderLyrics(String text) {
        return StringUtils.processText(text, ShortA.STRIP);
    }

    private static String normalizeBanglaLyrics(String text) {
        return text.trim();
    }

    private static String normalizeTranslatedLyrics(String text) {
        return StringUtils.processText(text, ShortA.KEEP);
    }

    private static String normalizeFootnotes(String text) {
        return StringUtils.processText(text, ShortA.KEEP);
    }

}
