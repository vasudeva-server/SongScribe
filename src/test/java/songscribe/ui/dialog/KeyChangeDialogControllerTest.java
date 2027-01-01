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

package songscribe.ui.dialog;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.KeyChangeSite;
import songscribe.dom.KeyEdit;
import songscribe.dom.Line;
import songscribe.dom.OpName;
import songscribe.dom.Song;
import songscribe.layout.KeyEditFitCalculator;
import songscribe.layout.KeyEditFitCalculator.Verdict;
import songscribe.ui.LocalizedMessage;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.keyChangeAt;
import static songscribe.dom.SongFactory.songWithKeyedSecondLine;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.fillerNotes;
import static songscribe.layout.LineLayouts.narrowestSongToFit;

/**
 * {@link KeyChangeDialogController}: what each commit writes, that it is one undo step, and what a
 * refusal says.
 */
class KeyChangeDialogControllerTest extends UnitTest {

    private static final Key DOCUMENT_KEY = Key.NO_ACCIDENTALS;

    private static final Key OTHER_KEY = Key.ONE_SHARP;

    private static final Key THIRD_KEY = Key.TWO_SHARPS;

    /** Its key signature is the widest there is, and it alters every note. */
    private static final Key WIDEST_KEY = Key.SEVEN_SHARPS;

    private static final int FIRST_LINE = 0;

    private static final int SECOND_LINE = 1;

    /** The index of the key change in {@link #KEY_CHANGE_TO_OTHER_KEY}. */
    private static final int KEY_CHANGE_INDEX = 2;

    /** The index between the two notes of {@link #TWO_NOTES}. */
    private static final int BETWEEN_TWO_NOTES = 1;

    /** The index behind the barline of {@link #TWO_NOTES_AND_A_BARLINE}. */
    private static final int BEHIND_THE_BARLINE = 2;

    private static final String KEY_CHANGE_TO_OTHER_KEY = "N | K:" + OTHER_KEY.name() + " N";

    private static final String TWO_NOTES = "N N";

    private static final String TWO_NOTES_AND_A_BARLINE = "N | N";

    private static final int FULL_LINE_NOTE_COUNT = 24;

    /** Needs more room than any first line of {@link #refusalCases} after its edit. */
    private static final String MANY_NOTES = "N ".repeat(FULL_LINE_NOTE_COUNT);

    /**
     * What a line holds: its own key, and each element as its type, or as its key for a key change.
     */
    private record LineContents(@Nullable Key ownKey, List<Object> elements) {

        static LineContents from(Line line) {
            var elements = line.getElements().stream()
                               .map(element -> element instanceof KeyChangeElement keyChange
                                   ? (Object) keyChange.getKey()
                                   : element.getType())
                               .toList();

            return new LineContents(line.getKey(), elements);
        }
    }

    /**
     * @param song         builds the song, whose first line starts in {@link #DOCUMENT_KEY}
     * @param site         picks the place of the edit in that song
     * @param key          the key the commit writes, which differs from the key already in effect there
     * @param expectedName the name the Edit menu shows after "Undo"
     */
    private record UndoLabelCase(
        String description, Supplier<Song> song, Function<Song, KeyChangeSite> site, Key key, OpName expectedName) {

        @Override
        public String toString() {
            return description;
        }
    }

    private record InsertionCase(String description, String notation, int insertionIndex) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * @param notation the one line of a song that starts in {@link #DOCUMENT_KEY}
     * @param site     builds the site the commit writes at
     * @param key      the key the commit writes
     * @param expected the line after the commit
     */
    private record KeyWriteCase(
        String description, String notation, Function<Line, KeyChangeSite> site, Key key, LineContents expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<KeyWriteCase> keyWriteCases() {
        return Stream.of(
            new KeyWriteCase("a key at the start of a line",
                TWO_NOTES, KeyChangeSite.LineKey::new, OTHER_KEY,
                new LineContents(OTHER_KEY, List.of(ElementType.CROTCHET, ElementType.CROTCHET))),
            new KeyWriteCase("an existing key change",
                KEY_CHANGE_TO_OTHER_KEY,
                line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, KEY_CHANGE_INDEX)), THIRD_KEY,
                new LineContents(DOCUMENT_KEY, List.of(
                    ElementType.CROTCHET, ElementType.SINGLE_BARLINE, THIRD_KEY, ElementType.CROTCHET))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyWriteCases")
    void testACommitWritesTheChosenKeyAtItsPlaceAndOneUndoTakesItBack(KeyWriteCase testCase) {
        var song = compactSong(DOCUMENT_KEY, testCase.notation());
        var line = song.getLine(FIRST_LINE);

        assertCommitIsOneUndoStep(line, testCase.site().apply(line), testCase.key(), testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("undoLabelCases")
    void testAKeyEditIsNamedAddOrRemoveOnlyForAKeyChangeInsideALineAndEditKeyOtherwise(UndoLabelCase testCase) {
        var song = testCase.song().get();

        try (var undo = new SongUndo(song, messageCenter)) {
            commit(testCase.site().apply(song), testCase.key());

            assertThat(undo.history().canUndo()).as("an undo step after the commit").isTrue();
            assertThat(undo.history().undoLabel())
                .isEqualTo(Strings.ACTION_EDIT_UNDO_LABELED.format(testCase.expectedName().text()));
        }
    }

    static Stream<UndoLabelCase> undoLabelCases() {
        var addKeyChange = OpName.of(Strings.ACTION_EDIT_OP_ADD_KEY);
        var removeKeyChange = OpName.of(Strings.ACTION_EDIT_OP_REMOVE_KEY_CHANGE, 1);
        var editKey = OpName.of(Strings.ACTION_EDIT_OP_CHANGE_KEY);

        Supplier<Song> songWithKeyChange = () -> compactSong(DOCUMENT_KEY, KEY_CHANGE_TO_OTHER_KEY);
        Function<Song, KeyChangeSite> existingKeyChange =
            song -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(song.getLine(FIRST_LINE), KEY_CHANGE_INDEX));

        return Stream.of(
            new UndoLabelCase("a line that inherits its key and gets its own is named Edit Key",
                () -> compactSong(DOCUMENT_KEY, TWO_NOTES, TWO_NOTES),
                song -> new KeyChangeSite.LineKey(song.getLine(SECOND_LINE)), OTHER_KEY, editKey),
            new UndoLabelCase("a line that changes a key of its own is named Edit Key",
                () -> compactSong(DOCUMENT_KEY, TWO_NOTES, TWO_NOTES),
                song -> new KeyChangeSite.LineKey(song.getLine(FIRST_LINE)), OTHER_KEY, editKey),
            new UndoLabelCase("a line that goes back to the key it inherits is named Edit Key",
                () -> songWithKeyedSecondLine(OTHER_KEY, TWO_NOTES, TWO_NOTES),
                song -> new KeyChangeSite.LineKey(song.getLine(SECOND_LINE)), DOCUMENT_KEY, editKey),
            new UndoLabelCase("an inserted key change is named Add Key Change",
                () -> compactSong(DOCUMENT_KEY, TWO_NOTES),
                song -> new KeyChangeSite.NewPosition(song.getLine(FIRST_LINE), BETWEEN_TWO_NOTES), OTHER_KEY,
                addKeyChange),
            new UndoLabelCase("a key change that gets another key is named Edit Key",
                songWithKeyChange, existingKeyChange, THIRD_KEY, editKey),
            new UndoLabelCase("a key change that gets the key before it is named Remove Key Change",
                songWithKeyChange, existingKeyChange, DOCUMENT_KEY, removeKeyChange)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("insertionCases")
    void testAnInsertionStandsBehindABarlineAndOneUndoTakesItBack(InsertionCase testCase) {
        var song = compactSong(DOCUMENT_KEY, testCase.notation());
        var line = song.getLine(FIRST_LINE);

        assertCommitIsOneUndoStep(line, new KeyChangeSite.NewPosition(line, testCase.insertionIndex()), OTHER_KEY,
            new LineContents(DOCUMENT_KEY,
                List.of(ElementType.CROTCHET, ElementType.SINGLE_BARLINE, OTHER_KEY, ElementType.CROTCHET)));
    }

    static Stream<InsertionCase> insertionCases() {
        return Stream.of(
            new InsertionCase("a position after a note takes a barline first",
                TWO_NOTES, BETWEEN_TWO_NOTES),
            new InsertionCase("a position after a barline takes the key change alone",
                TWO_NOTES_AND_A_BARLINE, BEHIND_THE_BARLINE)
        );
    }

    /**
     * A change to {@link #WIDEST_KEY} on the first line of a song.
     *
     * @param song          builds the song, with a number of fillers at the end of the full line
     * @param site          builds the site on the first line
     * @param fullLineIndex the line that has no room to spare before the edit
     * @param verdict       why the edit does not fit
     */
    private record RefusalCase(
        String description, IntFunction<Song> song, Function<Line, KeyChangeSite> site, int fullLineIndex,
        Verdict verdict, LocalizedMessage expected) {

        KeyChangeSite siteIn(Song builtSong) {
            return site.apply(builtSong.getLine(FIRST_LINE));
        }

        @Override
        public String toString() {
            return description;
        }
    }

    private record SiteVerdict(Class<?> siteType, Verdict verdict) {}

    static Stream<RefusalCase> refusalCases() {
        Function<Line, KeyChangeSite> existingKeyChange =
            line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, KEY_CHANGE_INDEX));
        Function<Line, KeyChangeSite> newPosition = line -> new KeyChangeSite.NewPosition(line, BETWEEN_TWO_NOTES);

        var keyChangeOverflows = LocalizedMessage.of(Strings.ERROR_LINE_FULL_KEY_CHANGE);
        var noRoomOnThisLine = LocalizedMessage.of(
            Strings.ERROR_LINE_FULL_ELEMENT, LocalizedMessage.of(Strings.LABEL_ELEMENT_CATEGORY_KEY_CHANGE));
        var noRoomForAccidentals = LocalizedMessage.of(Strings.ERROR_LINE_FULL_OTHER_LINE);

        return Stream.of(
            new RefusalCase("a line key change on a full line",
                fillerCount -> compactSong(DOCUMENT_KEY, TWO_NOTES + fillerNotes(fillerCount)),
                KeyChangeSite.LineKey::new, FIRST_LINE,
                Verdict.EDITED_LINE_FULL, keyChangeOverflows),
            new RefusalCase("a swapped key change on a full line",
                fillerCount -> compactSong(DOCUMENT_KEY, KEY_CHANGE_TO_OTHER_KEY + fillerNotes(fillerCount)),
                existingKeyChange, FIRST_LINE,
                Verdict.EDITED_LINE_FULL, noRoomOnThisLine),
            new RefusalCase("an inserted key change on a full line",
                fillerCount -> compactSong(DOCUMENT_KEY, TWO_NOTES + fillerNotes(fillerCount)),
                newPosition, FIRST_LINE,
                Verdict.EDITED_LINE_FULL, noRoomOnThisLine),
            new RefusalCase("a line key change before a full line that inherits the key",
                fillerCount -> compactSong(DOCUMENT_KEY, TWO_NOTES, MANY_NOTES + fillerNotes(fillerCount)),
                KeyChangeSite.LineKey::new, SECOND_LINE,
                Verdict.OTHER_LINE_FULL, keyChangeOverflows),
            new RefusalCase("a swapped key change before a full line that inherits the key",
                fillerCount -> compactSong(DOCUMENT_KEY, KEY_CHANGE_TO_OTHER_KEY, MANY_NOTES + fillerNotes(fillerCount)),
                existingKeyChange, SECOND_LINE,
                Verdict.OTHER_LINE_FULL, keyChangeOverflows),
            new RefusalCase("an inserted key change before a full line that inherits the key",
                fillerCount -> compactSong(DOCUMENT_KEY, TWO_NOTES, MANY_NOTES + fillerNotes(fillerCount)),
                newPosition, SECOND_LINE,
                Verdict.OTHER_LINE_FULL, keyChangeOverflows),
            new RefusalCase("a line key change before a full line that only gains an accidental",
                fillerCount -> songWhoseSecondLineOnlyGainsAnAccidental(TWO_NOTES, fillerCount),
                KeyChangeSite.LineKey::new, SECOND_LINE,
                Verdict.LINE_IN_SAME_KEY_FULL, noRoomForAccidentals),
            new RefusalCase("a swapped key change before a full line that only gains an accidental",
                fillerCount -> songWhoseSecondLineOnlyGainsAnAccidental(KEY_CHANGE_TO_OTHER_KEY, fillerCount),
                existingKeyChange,
                SECOND_LINE, Verdict.LINE_IN_SAME_KEY_FULL, noRoomForAccidentals),
            new RefusalCase("an inserted key change before a full line that only gains an accidental",
                fillerCount -> songWhoseSecondLineOnlyGainsAnAccidental(TWO_NOTES, fillerCount),
                newPosition, SECOND_LINE,
                Verdict.LINE_IN_SAME_KEY_FULL, noRoomForAccidentals));
    }

    /**
     * The second line starts in {@link #WIDEST_KEY} before and after the edit. After the edit it
     * inherits that key, so the natural that the first line then shows stays in force across the line
     * break, and the first note of the second line has to cancel it.
     */
    private static Song songWhoseSecondLineOnlyGainsAnAccidental(String firstLine, int fillerCount) {
        return songWithKeyedSecondLine(WIDEST_KEY, firstLine, MANY_NOTES + fillerNotes(fillerCount));
    }

    @Test
    void testRefusalCasesCoverEveryKindOfSiteWithEveryVerdictThatRefuses() {
        var refusingVerdicts = EnumSet.complementOf(EnumSet.of(Verdict.FITS));
        var everyPair = Stream.of(KeyChangeSite.class.getPermittedSubclasses())
                              .flatMap(site -> refusingVerdicts.stream().map(verdict -> new SiteVerdict(site, verdict)))
                              .toList();

        assertThat(refusalCases().map(
            testCase -> new SiteVerdict(testCase.siteIn(testCase.song().apply(0)).getClass(), testCase.verdict())))
            .containsAll(everyPair);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusalCases")
    void testAKeyChangeThatDoesNotFitIsRefusedNamingWhatHasNoRoom(RefusalCase testCase) {
        var site = testCase.siteIn(narrowestSongToFit(testCase.song(), testCase.fullLineIndex()));

        assertThat(KeyEditFitCalculator.judge(KeyEdit.of(site, WIDEST_KEY), LYRIC_MEASUREMENT))
            .as("why the edit does not fit")
            .isEqualTo(testCase.verdict());
        assertThat(opsAt(site).submit().apply(WIDEST_KEY))
            .isEqualTo(new ValidationFailure(Strings.ALERT_TITLE_LINE_TOO_FULL, testCase.expected()));
    }

    /**
     * Commits {@code key} at {@code site}, and asserts that the line then holds {@code expected} and
     * that one undo, the only one there is, restores it.
     */
    private void assertCommitIsOneUndoStep(Line line, KeyChangeSite site, Key key, LineContents expected) {
        var before = LineContents.from(line);

        try (var undo = new SongUndo(line.getSong(), messageCenter)) {
            commit(site, key);

            assertThat(LineContents.from(line)).as("the line after the commit").isEqualTo(expected);
            assertThat(undo.history().canUndo()).as("an undo step after the commit").isTrue();

            undo.history().undo();

            assertThat(LineContents.from(line)).as("the line after one undo").isEqualTo(before);
            assertThat(undo.history().canUndo()).as("an undo step after one undo").isFalse();
        }
    }

    private static void commit(KeyChangeSite site, Key key) {
        assertThat(opsAt(site).submit().apply(key)).as("the outcome of the OK").isEqualTo(AfterCommit.CLOSE);
    }

    private static DialogOps<Key, Key> opsAt(KeyChangeSite site) {
        return new KeyChangeDialogController(site, LYRIC_MEASUREMENT).ops();
    }
}
