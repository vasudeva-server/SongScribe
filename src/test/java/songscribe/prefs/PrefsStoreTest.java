/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.prefs;

import java.awt.Dimension;
import java.awt.Point;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Stream;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.binding.Bindings;
import songscribe.binding.Property;
import songscribe.layout.PageModel;
import songscribe.midi.MidiProgram;
import songscribe.ui.Appearance;
import songscribe.ui.dialog.DialogGeometry;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests of {@link PrefsStore}, the file that keeps it and its observable views of a key.
 */
class PrefsStoreTest extends UnitTest {

    private static final MidiProgram SECOND_INSTRUMENT = new MidiProgram(90);
    private static final int FIRST_WIDTH = 240;
    private static final int SECOND_WIDTH = 480;
    private static final int PROGRAM_PAST_THE_LAST = 128;

    /** A stored value naming no constant, as a hand-edited or older file may hold. */
    private static final String UNREADABLE = "quarto";

    /** The name of an entry that no key of this version has. */
    private static final String UNKNOWN_NAME = "aLaterPreference";

    // JUnit sets it before each test.
    @SuppressWarnings("NullAway.Init")
    @TempDir
    private Path directory;

    /** The values written through one kind of view: the number view, the yes/no view or the choice view. */
    private record RoundTripCase(
        String description,
        Function<PrefsStore, Property<Object>> view,
        Object firstValue,
        Object secondValue,
        Function<PrefsStore, Object> stored
    ) {}

    /** A value of one kind, kept by one store and read by a later one. */
    private record KeptCase<T>(String description, PrefsKey<T> key, T value) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** A stored value that the key it is stored under cannot read. */
    private record UnreadableCase(String description, PrefsKey<?> key, String json) {

        @Override
        public String toString() {
            return description;
        }
    }

    private Path prefsFile() {
        return directory.resolve("prefs.json");
    }

    private Path oldPropsFile() {
        return directory.resolve("props");
    }

    private PrefsStore store() {
        return new PrefsStore(new PrefsLocation(prefsFile(), oldPropsFile()));
    }

    private PrefsStore storeHolding(PrefsKey<?> key, JsonElement value) throws IOException {
        var json = new JsonObject();
        json.add(key.key(), value);
        Files.writeString(prefsFile(), json.toString(), StandardCharsets.UTF_8);

        return store();
    }

    private JsonObject written() throws IOException {
        return JsonParser.parseString(Files.readString(prefsFile(), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void testViewIsNotNotifiedWhenAnotherKeyChanges() {
        var store = store();
        var pageSize = store.property(PrefsKey.PAGE_SIZE);
        var notifications = new AtomicInteger();
        var bindings = new Bindings();
        bindings.onNotify(pageSize, notifications::incrementAndGet);

        store.put(PrefsKey.INSTRUMENT, SECOND_INSTRUMENT);

        assertThat(notifications).hasValue(0);
    }

    @Test
    void testObserversOfOneKeyRunInTheOrderInWhichTheyRegistered() {
        var store = store();
        var order = new ArrayList<String>();
        var bindings = new Bindings();
        bindings.onNotify(store.property(PrefsKey.PAGE_SIZE), () -> order.add("first"));
        bindings.onNotify(store.property(PrefsKey.PAGE_SIZE), () -> order.add("second"));

        store.put(PrefsKey.PAGE_SIZE, PageModel.Size.A4);

        assertThat(order).containsExactly("first", "second");
    }

    @Test
    void testEveryViewOfAKeyIsNotifiedWhenItChanges() {
        // A key can be viewed by two callers at once, such as two dialogs. Forwarding a change to
        // only one would leave the other showing a value the store no longer holds.
        var store = store();
        var first = store.property(PrefsKey.PAGE_SIZE);
        var second = store.property(PrefsKey.PAGE_SIZE);

        var firstNotifications = new AtomicInteger();
        var secondNotifications = new AtomicInteger();
        var bindings = new Bindings();
        bindings.onNotify(first, firstNotifications::incrementAndGet);
        bindings.onNotify(second, secondNotifications::incrementAndGet);

        first.set(PageModel.Size.A4);

        assertThat(firstNotifications).hasValue(1);
        assertThat(secondNotifications).hasValue(1);
        assertThat(first.get()).isEqualTo(PageModel.Size.A4);
        assertThat(second.get()).isEqualTo(PageModel.Size.A4);
    }

    @ParameterizedTest
    @EnumSource(PageModel.Size.class)
    void testStoredKeyReadsBackAsItsConstantWhateverItsCase(PageModel.Size size) throws IOException {
        // A prefs.json file can hold the name() form of a constant, so a stored value in
        // the wrong case is an expected input.
        var store = storeHolding(PrefsKey.PAGE_SIZE, new JsonPrimitive(size.storedValue().toUpperCase(Locale.ROOT)));

        assertThat(store.get(PrefsKey.PAGE_SIZE)).isEqualTo(size);
    }

    static Stream<UnreadableCase> unreadableCases() {
        var text = '"' + UNREADABLE + '"';

        return Stream.of(
            new UnreadableCase("text for a yes/no value", PrefsKey.FIRST_RUN, text),
            new UnreadableCase("text for a number", PrefsKey.MESSAGES_PANEL_WIDTH, text),
            new UnreadableCase("a name of no constant", PrefsKey.PAGE_SIZE, text),
            new UnreadableCase("an object for a constant", PrefsKey.PAGE_SIZE, "{}"),
            new UnreadableCase("a number of no instrument", PrefsKey.INSTRUMENT, "" + PROGRAM_PAST_THE_LAST),
            new UnreadableCase("text for a list", PrefsKey.RECENT_FILES, text),
            new UnreadableCase("a list with a null item", PrefsKey.RECENT_FILES, "[\"first\", null]"),
            new UnreadableCase("a list with an object item", PrefsKey.RECENT_FILES, "[\"first\", {}]"),
            new UnreadableCase("a list with a list item", PrefsKey.RECENT_FILES, "[\"first\", [\"second\"]]"),
            new UnreadableCase("a list for the dialog geometries", PrefsKey.DIALOG_GEOMETRY, "[]")
        );
    }

    @ParameterizedTest
    @MethodSource("unreadableCases")
    void testAStoredValueThatItsKeyCannotReadReadsAsTheDefault(UnreadableCase testCase) throws IOException {
        var store = storeHolding(testCase.key(), JsonParser.parseString(testCase.json()));

        requireDefault(store, testCase.key());
    }

    private static <T> void requireDefault(PrefsStore store, PrefsKey<T> key) {
        assertThat(store.get(key)).as(key.key()).isEqualTo(key.defaultValue());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{\"firstRun\": ", "not JSON", "[1]", "3"})
    void testAFileThatHoldsNoJsonObjectLeavesEveryKeyAtItsDefault(String content) throws IOException {
        Files.writeString(prefsFile(), content, StandardCharsets.UTF_8);

        var store = store();

        PrefsKey.all().forEach(key -> requireDefault(store, key));
    }

    @Test
    void testAnUnreadableValueAndAnUnknownEntryStayInTheFileWhenAnotherKeyIsWritten() throws IOException {
        var json = new JsonObject();
        json.addProperty(PrefsKey.PAGE_SIZE.key(), UNREADABLE);
        json.addProperty(UNKNOWN_NAME, UNREADABLE);
        Files.writeString(prefsFile(), json.toString(), StandardCharsets.UTF_8);

        store().put(PrefsKey.MESSAGES_PANEL_WIDTH, FIRST_WIDTH);

        assertThat(written().get(PrefsKey.PAGE_SIZE.key()).getAsString()).isEqualTo(UNREADABLE);
        assertThat(written().get(UNKNOWN_NAME).getAsString()).isEqualTo(UNREADABLE);
    }

    static Stream<KeptCase<?>> keptCases() {
        return Stream.of(
            new KeptCase<>("yes/no value", PrefsKey.LOOP_PLAYBACK, true),
            new KeptCase<>("whole number", PrefsKey.MESSAGES_PANEL_WIDTH, FIRST_WIDTH),
            new KeptCase<>("constant", PrefsKey.APPEARANCE, Appearance.DARK),
            new KeptCase<>("instrument", PrefsKey.INSTRUMENT, SECOND_INSTRUMENT),
            new KeptCase<>("paths", PrefsKey.RECENT_FILES, List.of(Path.of("first"), Path.of("second"))),
            new KeptCase<>("dialog geometries with and without a size", PrefsKey.DIALOG_GEOMETRY, Map.of(
                "Resizable", new DialogGeometry(
                    new Point(FIRST_WIDTH, SECOND_WIDTH), new Dimension(SECOND_WIDTH, FIRST_WIDTH)),
                "Fixed", new DialogGeometry(new Point(SECOND_WIDTH, FIRST_WIDTH), null)))
        );
    }

    @ParameterizedTest
    @MethodSource("keptCases")
    <T> void testALaterStoreReadsWhatWasPut(KeptCase<T> testCase) {
        store().put(testCase.key(), testCase.value());

        assertThat(store().get(testCase.key())).isEqualTo(testCase.value());
    }

    @Test
    void testTheOldPropertiesFileDoesNotReplaceWhatWasPut() throws IOException {
        store().put(PrefsKey.INSTRUMENT, SECOND_INSTRUMENT);
        Files.writeString(
            oldPropsFile(), "instrument=" + PrefsKey.INSTRUMENT.defaultValue().number(), StandardCharsets.UTF_8);

        assertThat(store().get(PrefsKey.INSTRUMENT)).isEqualTo(SECOND_INSTRUMENT);
    }

    @Test
    void testAGeometryWithoutBothSizesHasNoSizeAndOneWithoutBothCoordinatesIsLeftOut() throws IOException {
        var store = storeHolding(PrefsKey.DIALOG_GEOMETRY, JsonParser.parseString(
            "{\"oneSize\": {\"x\": 1, \"y\": 1, \"width\": 1}, \"oneCoordinate\": {\"x\": 1}, \"notAnObject\": 1}"));

        assertThat(store.get(PrefsKey.DIALOG_GEOMETRY))
            .containsExactly(Map.entry("oneSize", new DialogGeometry(new Point(1, 1), null)));
    }

    @Test
    void testAListOfTextReadsAsItsPathsInOrderWithoutTheTextThatIsNoPath() throws IOException {
        var store = storeHolding(
            PrefsKey.RECENT_FILES, JsonParser.parseString("[\"first\", \"\\u0000\", \"second\"]"));

        assertThat(store.get(PrefsKey.RECENT_FILES)).containsExactly(Path.of("first"), Path.of("second"));
    }

    @Test
    void testAValuePutStillReadsBackWhenTheFileCannotBeWritten() throws IOException {
        Files.createDirectory(prefsFile());
        var store = store();

        store.put(PrefsKey.MESSAGES_PANEL_WIDTH, FIRST_WIDTH);

        assertThat(store.get(PrefsKey.MESSAGES_PANEL_WIDTH)).isEqualTo(FIRST_WIDTH);
    }

    @Test
    void testWritingAConstantStoresItsStoredValueRatherThanItsName() throws IOException {
        store().property(PrefsKey.APPEARANCE).set(Appearance.DARK);

        // storedValue(), not name() — the two differ here, and storing the name would
        // write a file the running version reads back only because the match is
        // case-insensitive, so reading it back would not catch the mistake.
        assertThat(written().get(PrefsKey.APPEARANCE.key()).getAsString()).isEqualTo(Appearance.DARK.storedValue());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("roundTripCases")
    void testWriteThroughTheViewReachesTheStoreAndTheView(RoundTripCase testCase) {
        var store = store();
        var view = testCase.view().apply(store);

        view.set(testCase.firstValue());

        assertThat(testCase.stored().apply(store)).isEqualTo(testCase.firstValue());
        assertThat(view.get()).isEqualTo(testCase.firstValue());

        // Twice, from two different starting values, so the assertions cannot pass on
        // the default.
        view.set(testCase.secondValue());

        assertThat(testCase.stored().apply(store)).isEqualTo(testCase.secondValue());
        assertThat(view.get()).isEqualTo(testCase.secondValue());
    }

    static Stream<RoundTripCase> roundTripCases() {
        return Stream.of(
            new RoundTripCase(
                "number view writes through to the store",
                view(store -> store.property(PrefsKey.MESSAGES_PANEL_WIDTH)),
                FIRST_WIDTH,
                SECOND_WIDTH,
                store -> store.get(PrefsKey.MESSAGES_PANEL_WIDTH)
            ),
            new RoundTripCase(
                "boolean view writes through to the store",
                view(store -> store.property(PrefsKey.PLAY_SELECTED_NOTE)),
                true,
                false,
                store -> store.get(PrefsKey.PLAY_SELECTED_NOTE)
            ),
            new RoundTripCase(
                "choice view writes through to the store",
                view(store -> store.property(PrefsKey.PAGE_SIZE)),
                PageModel.Size.LETTER,
                PageModel.Size.A4,
                store -> store.get(PrefsKey.PAGE_SIZE)
            )
        );
    }

    /**
     * Erases a view's value type, so one case table covers factories that differ only in
     * the type they view.
     *
     * @param factory the factory under test
     * @return the same factory, typed for the case table
     */
    @SuppressWarnings("unchecked")
    private static Function<PrefsStore, Property<Object>> view(Function<PrefsStore, ? extends Property<?>> factory) {
        return store -> (Property<Object>) factory.apply(store);
    }
}
