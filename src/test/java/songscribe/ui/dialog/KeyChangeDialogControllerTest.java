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

import java.util.List;
import java.util.function.Function;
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
import songscribe.dom.Line;
import songscribe.dom.Song;
import songscribe.ui.LocalizedMessage;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.keyChangeAt;
import static songscribe.dom.SongFactory.songWithKeyedSecondLine;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.narrowestSongToFit;

/**
 * {@link KeyChangeDialogController}: what each commit route writes, and that each is one undo step.
 *
 * <p>A key change that does not fit is refused at every kind of site. The refusal says "this line"
 * only when the line that holds the key change is full. It names the key change when the new key
 * signature fills a line, and the accidentals when only the accidentals that the edit adds to another
 * line do not fit.
 */
class KeyChangeDialogControllerTest extends UnitTest {

    private static final Key DOCUMENT_KEY = Key.NO_ACCIDENTALS;

    private static final Key OTHER_KEY = Key.ONE_SHARP;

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

    private static final String TWO_NOTES_THEN_A_KEY_CHANGE_TO_OTHER_KEY =
        "N N | K:" + OTHER_KEY.name() + " N";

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
     * @param song        builds the song, whose first line starts in {@link #DOCUMENT_KEY}
     * @param site        picks the place of the edit in that song
     * @param key         the key the commit writes, which differs from the key already in effect there
     * @param expectedKey the {@link Strings} key of the name the Undo menu shows
     */
    private record UndoLabelCase(
        String description, Supplier<Song> song, Function<Song, KeyChangeSite> site, Key key, String expectedKey) {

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
    private record StrandingCase(
        String description, String notation, Function<Line, KeyChangeSite> site, Key key, LineContents expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<StrandingCase> strandingCases() {
        var onlyNotes = List.<Object>of(ElementType.CROTCHET, ElementType.CROTCHET);

        return Stream.of(
            new StrandingCase("a line key change strands the key change behind it",
                KEY_CHANGE_TO_OTHER_KEY, KeyChangeSite.LineKey::new, OTHER_KEY,
                new LineContents(OTHER_KEY, onlyNotes)),
            new StrandingCase("a key change set to the key before it",
                KEY_CHANGE_TO_OTHER_KEY,
                line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, KEY_CHANGE_INDEX)), DOCUMENT_KEY,
                new LineContents(DOCUMENT_KEY, onlyNotes)),
            new StrandingCase("an inserted key change strands a later one",
                TWO_NOTES_THEN_A_KEY_CHANGE_TO_OTHER_KEY,
                line -> new KeyChangeSite.NewPosition(line, BETWEEN_TWO_NOTES), OTHER_KEY,
                new LineContents(DOCUMENT_KEY, List.of(
                    ElementType.CROTCHET, ElementType.SINGLE_BARLINE, OTHER_KEY,
                    ElementType.CROTCHET, ElementType.CROTCHET))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("strandingCases")
    void testACommitThatStrandsAKeyChangeRemovesItWithItsBarlineInOneUndoStep(StrandingCase testCase) {
        var song = compactSong(DOCUMENT_KEY, testCase.notation());
        var line = song.getLine(FIRST_LINE);
        var before = LineContents.from(line);

        try (var undo = new SongUndo(song)) {
            commit(testCase.site().apply(line), testCase.key());

            assertThat(LineContents.from(line)).as("the line after the commit").isEqualTo(testCase.expected());
            assertThat(undo.history().canUndo()).as("an undo step after the commit").isTrue();

            undo.history().undo();

            assertThat(LineContents.from(line)).as("the line after one undo").isEqualTo(before);
            assertThat(undo.history().canUndo()).as("an undo step after one undo").isFalse();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("undoLabelCases")
    void testAKeyEditIsNamedAddWhenItAddsAKeyAndChangeWhenItChangesOne(UndoLabelCase testCase) {
        var song = testCase.song().get();

        try (var undo = new SongUndo(song)) {
            commit(testCase.site().apply(song), testCase.key());

            assertThat(undo.history().canUndo()).as("an undo step after the commit").isTrue();
            assertThat(undo.history().undoLabel())
                .isEqualTo(Strings.get(Strings.ACTION_EDIT_UNDO_LABELED, Strings.get(testCase.expectedKey())));
        }
    }

    static Stream<UndoLabelCase> undoLabelCases() {
        return Stream.of(
            new UndoLabelCase("a line that inherits its key is named Add",
                () -> compactSong(DOCUMENT_KEY, TWO_NOTES, TWO_NOTES),
                song -> new KeyChangeSite.LineKey(song.getLine(SECOND_LINE)), OTHER_KEY,
                Strings.ACTION_EDIT_OP_ADD_KEY),
            new UndoLabelCase("a line with a key of its own is named Change",
                () -> compactSong(DOCUMENT_KEY, TWO_NOTES, TWO_NOTES),
                song -> new KeyChangeSite.LineKey(song.getLine(FIRST_LINE)), OTHER_KEY,
                Strings.ACTION_EDIT_OP_CHANGE_KEY),
            new UndoLabelCase("an inserted key change is named Add",
                () -> compactSong(DOCUMENT_KEY, TWO_NOTES),
                song -> new KeyChangeSite.NewPosition(song.getLine(FIRST_LINE), BETWEEN_TWO_NOTES), OTHER_KEY,
                Strings.ACTION_EDIT_OP_ADD_KEY),
            new UndoLabelCase("an edited key change is named Change",
                () -> compactSong(DOCUMENT_KEY, KEY_CHANGE_TO_OTHER_KEY),
                song -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(song.getLine(FIRST_LINE), KEY_CHANGE_INDEX)),
                Key.TWO_SHARPS, Strings.ACTION_EDIT_OP_CHANGE_KEY)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("insertionCases")
    void testAnInsertionStandsBehindABarlineAndOneUndoTakesItBack(InsertionCase testCase) {
        var song = compactSong(DOCUMENT_KEY, testCase.notation());
        var line = song.getLine(FIRST_LINE);
        var before = LineContents.from(line);

        try (var undo = new SongUndo(song)) {
            commit(new KeyChangeSite.NewPosition(line, testCase.insertionIndex()), OTHER_KEY);

            assertThat(LineContents.from(line)).as("the line after the insertion").isEqualTo(new LineContents(
                DOCUMENT_KEY,
                List.of(ElementType.CROTCHET, ElementType.SINGLE_BARLINE, OTHER_KEY, ElementType.CROTCHET)));
            assertThat(undo.history().canUndo()).as("an undo step after the insertion").isTrue();

            undo.history().undo();

            assertThat(LineContents.from(line)).as("the line after one undo").isEqualTo(before);
            assertThat(undo.history().canUndo()).as("an undo step after one undo").isFalse();
        }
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
     * @param song          builds the song
     * @param site          builds the site on the first line
     * @param fullLineIndex the line that has no room to spare before the edit
     */
    private record RefusalCase(
        String description, Supplier<Song> song, Function<Line, KeyChangeSite> site, int fullLineIndex,
        LocalizedMessage expected) {

        KeyChangeSite siteIn(Song builtSong) {
            return site.apply(builtSong.getLine(FIRST_LINE));
        }

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<RefusalCase> refusalCases() {
        Function<Line, KeyChangeSite> existingKeyChange =
            line -> new KeyChangeSite.ExistingKeyChange(keyChangeAt(line, KEY_CHANGE_INDEX));
        Function<Line, KeyChangeSite> newPosition = line -> new KeyChangeSite.NewPosition(line, BETWEEN_TWO_NOTES);

        var keyChangeOverflows = new LocalizedMessage(Strings.ERROR_LINE_FULL_KEY_CHANGE);
        var noRoomOnThisLine = LocalizedMessage.of(
            Strings.ERROR_LINE_FULL_ELEMENT, new LocalizedMessage(Strings.LABEL_ELEMENT_CATEGORY_KEY_CHANGE));
        var noRoomForAccidentals = new LocalizedMessage(Strings.ERROR_LINE_FULL_OTHER_LINE);

        return Stream.of(
            new RefusalCase("a line key change on a full line",
                () -> compactSong(DOCUMENT_KEY, TWO_NOTES), KeyChangeSite.LineKey::new, FIRST_LINE,
                keyChangeOverflows),
            new RefusalCase("a swapped key change on a full line",
                () -> compactSong(DOCUMENT_KEY, KEY_CHANGE_TO_OTHER_KEY), existingKeyChange, FIRST_LINE,
                noRoomOnThisLine),
            new RefusalCase("an inserted key change on a full line",
                () -> compactSong(DOCUMENT_KEY, TWO_NOTES), newPosition, FIRST_LINE, noRoomOnThisLine),
            new RefusalCase("a swapped key change before a full line that inherits the key",
                () -> compactSong(DOCUMENT_KEY, KEY_CHANGE_TO_OTHER_KEY, MANY_NOTES), existingKeyChange, SECOND_LINE,
                keyChangeOverflows),
            new RefusalCase("a swapped key change before a full line that only gains an accidental",
                () -> songWhoseSecondLineOnlyGainsAnAccidental(KEY_CHANGE_TO_OTHER_KEY), existingKeyChange,
                SECOND_LINE, noRoomForAccidentals),
            new RefusalCase("an inserted key change before a full line that only gains an accidental",
                () -> songWhoseSecondLineOnlyGainsAnAccidental(TWO_NOTES), newPosition, SECOND_LINE,
                noRoomForAccidentals),
            new RefusalCase("a line key change before a full line that only gains an accidental",
                () -> songWhoseSecondLineOnlyGainsAnAccidental(TWO_NOTES), KeyChangeSite.LineKey::new, SECOND_LINE,
                noRoomForAccidentals));
    }

    /**
     * The second line starts in {@link #WIDEST_KEY} before and after the edit. After the edit it
     * inherits that key, so the natural that the first line then shows stays in force across the line
     * break, and the first note of the second line has to cancel it.
     */
    private static Song songWhoseSecondLineOnlyGainsAnAccidental(String firstLine) {
        return songWithKeyedSecondLine(WIDEST_KEY, firstLine, MANY_NOTES);
    }

    @Test
    void testRefusalCasesCoverEveryKindOfSite() {
        assertThat(refusalCases().<Class<?>>map(testCase -> testCase.siteIn(testCase.song().get()).getClass()))
            .containsAll(List.of(KeyChangeSite.class.getPermittedSubclasses()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusalCases")
    void testAKeyChangeThatDoesNotFitIsRefusedNamingWhatHasNoRoom(RefusalCase testCase) {
        var song = narrowestSongToFit(testCase.song(), testCase.fullLineIndex());

        assertThat(opsAt(testCase.siteIn(song)).validate().apply(WIDEST_KEY))
            .isEqualTo(ValidationResult.invalid(
                new ValidationFailure(Strings.ALERT_TITLE_LINE_TOO_FULL, testCase.expected())));
    }

    private static void commit(KeyChangeSite site, Key key) {
        opsAt(site).commit().apply(key);
    }

    private static DialogOps<Key, Key> opsAt(KeyChangeSite site) {
        return new KeyChangeDialogController(site, LYRIC_MEASUREMENT).ops();
    }
}
