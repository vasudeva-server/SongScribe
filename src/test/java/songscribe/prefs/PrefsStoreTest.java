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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests of {@link PrefsStore} and its observable views of a key.
 */
class PrefsStoreTest extends UnitTest {

    private static final MidiProgram SECOND_INSTRUMENT = new MidiProgram(90);
    private static final int FIRST_WIDTH = 240;
    private static final int SECOND_WIDTH = 480;

    /** A stored value naming no constant, as a hand-edited or older file may hold. */
    private static final String UNREADABLE = "quarto";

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

    private Path prefsFile() {
        return directory.resolve("prefs.json");
    }

    private PrefsStore store() {
        return new PrefsStore(new PrefsLocation(prefsFile(), directory.resolve("props"), null));
    }

    private PrefsStore storeHolding(PrefsKey<?> key, JsonElement value) throws IOException {
        var json = new JsonObject();
        json.add(key.key(), value);
        Files.writeString(prefsFile(), json.toString(), StandardCharsets.UTF_8);

        return store();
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

    @ParameterizedTest
    @EnumSource(PageModel.Size.class)
    void testStoredKeyReadsBackAsItsConstantWhateverItsCase(PageModel.Size size) throws IOException {
        // A prefs.json file can hold the name() form of a constant, so a stored value in
        // the wrong case is an expected input.
        var store = storeHolding(PrefsKey.PAGE_SIZE, new JsonPrimitive(size.storedValue().toUpperCase(Locale.ROOT)));

        assertThat(store.get(PrefsKey.PAGE_SIZE)).isEqualTo(size);
    }

    @Test
    void testStoredValueNamingNoConstantReadsAsTheDefault() throws IOException {
        var defaultSize = store().get(PrefsKey.PAGE_SIZE);

        // A preference is a file a user can edit, so this is an expected input rather
        // than a fault, handled by one rule in one place.
        var store = storeHolding(PrefsKey.PAGE_SIZE, new JsonPrimitive(UNREADABLE));

        assertThat(store.get(PrefsKey.PAGE_SIZE)).isEqualTo(defaultSize);
    }

    @Test
    void testTextWhereANumberBelongsReadsAsTheDefault() throws IOException {
        var defaultWidth = store().get(PrefsKey.MESSAGES_PANEL_WIDTH);

        var store = storeHolding(PrefsKey.MESSAGES_PANEL_WIDTH, new JsonPrimitive(UNREADABLE));

        assertThat(store.get(PrefsKey.MESSAGES_PANEL_WIDTH)).isEqualTo(defaultWidth);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "[\"first\", null]",
        "[\"first\", {\"name\": \"second\"}]",
        "[\"first\", [\"second\"]]"
    })
    void testAListWithAnItemThatIsNotASingleValueReadsAsTheDefault(String json) throws IOException {
        var store = storeHolding(PrefsKey.RECENT_FILES, JsonParser.parseString(json));

        assertThat(store.get(PrefsKey.RECENT_FILES)).isEmpty();
    }

    @Test
    void testAListOfTextReadsAsItsPathsInOrder() throws IOException {
        var store = storeHolding(PrefsKey.RECENT_FILES, JsonParser.parseString("[\"first\", \"second\"]"));

        assertThat(store.get(PrefsKey.RECENT_FILES)).containsExactly(Path.of("first"), Path.of("second"));
    }

    @Test
    void testEveryViewOfAKeyIsNotifiedWhenItChanges() {
        // Views are handed out per call rather than cached, so a key can be viewed by two
        // callers at once — two dialogs, or a dialog and something else. Both read through
        // the one thing the store notifies, and forwarding that to only the first would
        // leave the second showing a value the store no longer holds, with nothing
        // reporting it.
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

    @Test
    void testWritingAConstantStoresItsStoredValueRatherThanItsName() throws IOException {
        store().property(PrefsKey.APPEARANCE).set(Appearance.DARK);

        // storedValue(), not name() — the two differ here, and storing the name would
        // write a file the running version reads back only because the match is
        // case-insensitive, so reading it back would not catch the mistake.
        var json = JsonParser.parseString(Files.readString(prefsFile(), StandardCharsets.UTF_8)).getAsJsonObject();

        assertThat(json.get(PrefsKey.APPEARANCE.key()).getAsString()).isEqualTo(Appearance.DARK.storedValue());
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
