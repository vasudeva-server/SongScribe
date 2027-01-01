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
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.jspecify.annotations.Nullable;

import songscribe.dom.PaperSize;
import songscribe.midi.MidiProgram;
import songscribe.midi.PlaybackNoteDuration;
import songscribe.midi.PlaybackTempo;
import songscribe.ui.Appearance;
import songscribe.ui.dialog.DialogGeometry;
import songscribe.ui.playback.PlaybackVolume;
import songscribe.util.LengthUnit;

/**
 * A global preference: the type of its value, its default, and its name in the user's
 * {@code prefs.json}. The constants are all the preferences there are.
 *
 * @param <T> the type of the value
 */
public final class PrefsKey<T> {

    private static final int DEFAULT_MESSAGES_PANEL_WIDTH = 320;

    // Stays above the constants, each of which adds itself to it.
    private static final List<PrefsKey<?>> ALL = new ArrayList<>();

    /** Concerns only a song of one page: each page of a longer song has its number. */
    public static final PrefsKey<Boolean> ALWAYS_SHOW_PAGE_NUMBERS = yesNo("alwaysShowPageNumbers", false);
    public static final PrefsKey<Appearance> APPEARANCE = choice("appearance", Appearance.SYSTEM);
    /** A stored entry without both coordinates is left out, and one without both sizes has no size. */
    public static final PrefsKey<Map<String, DialogGeometry>> DIALOG_GEOMETRY =
        register("dialogGeometry", new MapKind<>(new DialogGeometryKind()), Map.of());
    /** A stored entry whose value is not text is left out. */
    public static final PrefsKey<Map<String, String>> FILE_DIALOG_STATE =
        register("fileDialogState", new MapKind<>(new TextKind()), Map.of());
    public static final PrefsKey<MidiProgram> INSTRUMENT =
        register("instrument", new MidiProgramKind(), new MidiProgram(0));
    public static final PrefsKey<Boolean> LOOP_PLAYBACK = yesNo("loopPlayback", false);
    /** In pixels of the window, not of the score: zoom does not change it. */
    public static final PrefsKey<Integer> MESSAGES_PANEL_WIDTH =
        register("messagesPanelWidth", new WholeNumberKind(), DEFAULT_MESSAGES_PANEL_WIDTH);
    /**
     * The paper of a new song, and of a file that states no page setup. An open song has a paper of its
     * own, which this does not change.
     */
    public static final PrefsKey<PaperSize> PAGE_SIZE = choice("pageSize", PaperSize.LETTER);
    public static final PrefsKey<Boolean> PLAY_INSERTED_NOTE = yesNo("playInsertedNote", true);
    public static final PrefsKey<Boolean> PLAY_SELECTED_NOTE = yesNo("playSelectedNote", true);
    public static final PrefsKey<Boolean> PLAY_WITH_REPEATS = yesNo("playWithRepeats", false);
    public static final PrefsKey<PlaybackNoteDuration> PLAYBACK_NOTE_DURATION =
        choice("playbackNoteDuration", PlaybackNoteDuration.PERCENT_83);
    public static final PrefsKey<PlaybackTempo> PLAYBACK_TEMPO =
        choice("tempoChangePercent", PlaybackTempo.PERCENT_100);
    public static final PrefsKey<PlaybackVolume> PLAYBACK_VOLUME =
        choice("playbackVolume", PlaybackVolume.PERCENT_100);
    /**
     * A stored text that is not an absolute path is left out. A list with an item that is not text,
     * a number or a yes/no value reads as the default.
     */
    static final PrefsKey<RecentDocuments> RECENT_FILES =
        register("recentFiles", new RecentDocumentsKind(), RecentDocuments.NONE);
    /**
     * On the screen only: a print has the copyright line on every page, because the user can print any
     * one of them alone.
     */
    public static final PrefsKey<Boolean> SHOW_COPYRIGHT = yesNo("showCopyright", false);
    /** The outlines of the printable area and of the page margins. On the screen only: no print has them. */
    public static final PrefsKey<Boolean> SHOW_MARGINS = yesNo("showMargins", false);
    public static final PrefsKey<StartupAction> STARTUP_ACTION = choice("startupAction", StartupAction.DO_NOTHING);
    public static final PrefsKey<LengthUnit> UNITS = choice("units", LengthUnit.INCHES);

    private final String name;
    private final ValueKind<T> kind;
    private final T defaultValue;

    private PrefsKey(String name, ValueKind<T> kind, T defaultValue) {
        this.name = name;
        this.kind = kind;
        this.defaultValue = defaultValue;
    }

    String storedName() {
        return name;
    }

    static List<PrefsKey<?>> all() {
        return List.copyOf(ALL);
    }

    T defaultValue() {
        return defaultValue;
    }

    /** @return null if {@code element} is null or holds no value of this preference */
    @Nullable T decode(@Nullable JsonElement element) {
        return element == null ? null : kind.decode(element);
    }

    JsonElement encode(T value) {
        return kind.encode(value);
    }

    JsonElement encodedDefault() {
        return encode(defaultValue);
    }

    /**
     * @param text a value as the flat properties file of older versions holds it
     * @return the value as it is stored, or null if {@code text} holds no value of this preference
     */
    @Nullable JsonElement encodeText(String text) {
        var value = kind.parse(text);
        return value == null ? null : encode(value);
    }

    private static <T> PrefsKey<T> register(String name, ValueKind<T> kind, T defaultValue) {
        var key = new PrefsKey<>(name, kind, defaultValue);
        ALL.add(key);

        return key;
    }

    private static PrefsKey<Boolean> yesNo(String name, boolean defaultValue) {
        return register(name, new YesNoKind(), defaultValue);
    }

    private static <E extends Enum<E> & PrefsValue> PrefsKey<E> choice(String name, E defaultValue) {
        return register(name, new ChoiceKind<>(defaultValue.getDeclaringClass()), defaultValue);
    }

    /** How the values of one type are stored. */
    private interface ValueKind<T> {

        /** @return null if {@code element} holds no value of this kind */
        @Nullable T decode(JsonElement element);

        JsonElement encode(T value);

        /** @return null if {@code text} holds no value of this kind */
        default @Nullable T parse(String text) {
            return decode(new JsonPrimitive(text));
        }
    }

    private record YesNoKind() implements ValueKind<Boolean> {

        @Override
        public @Nullable Boolean decode(JsonElement element) {
            return element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()
                ? element.getAsBoolean()
                : null;
        }

        @Override
        public JsonElement encode(Boolean value) {
            return new JsonPrimitive(value);
        }

        @Override
        public @Nullable Boolean parse(String text) {
            var value = Boolean.parseBoolean(text);
            return value || text.equalsIgnoreCase(Boolean.FALSE.toString()) ? value : null;
        }
    }

    private record WholeNumberKind() implements ValueKind<Integer> {

        @Override
        public @Nullable Integer decode(JsonElement element) {
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
                return null;
            }

            try {
                return element.getAsBigDecimal().intValueExact();
            } catch (ArithmeticException | NumberFormatException e) {
                // Gson throws NumberFormatException for a number with an extreme exponent.
                return null;
            }
        }

        @Override
        public JsonElement encode(Integer value) {
            return new JsonPrimitive(value);
        }

        @Override
        public @Nullable Integer parse(String text) {
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    private record MidiProgramKind() implements ValueKind<MidiProgram> {

        private static final WholeNumberKind NUMBER = new WholeNumberKind();

        @Override
        public @Nullable MidiProgram decode(JsonElement element) {
            return toProgram(NUMBER.decode(element));
        }

        @Override
        public JsonElement encode(MidiProgram value) {
            return NUMBER.encode(value.number());
        }

        @Override
        public @Nullable MidiProgram parse(String text) {
            return toProgram(NUMBER.parse(text));
        }

        private static @Nullable MidiProgram toProgram(@Nullable Integer number) {
            return number != null && MidiProgram.isValid(number) ? new MidiProgram(number) : null;
        }
    }

    /** A constant is stored as its {@link PrefsValue#storedValue}, matched without regard to case. */
    private record ChoiceKind<E extends Enum<E> & PrefsValue>(Class<E> type) implements ValueKind<E> {

        @Override
        public @Nullable E decode(JsonElement element) {
            if (!element.isJsonPrimitive()) {
                return null;
            }

            var stored = element.getAsString();

            for (var constant : type.getEnumConstants()) {
                if (constant.storedValue().equalsIgnoreCase(stored)) {
                    return constant;
                }
            }

            return null;
        }

        @Override
        public JsonElement encode(E value) {
            return new JsonPrimitive(value.storedValue());
        }
    }

    private record RecentDocumentsKind() implements ValueKind<RecentDocuments> {

        @Override
        public @Nullable RecentDocuments decode(JsonElement element) {
            if (!element.isJsonArray()) {
                return null;
            }

            var paths = new ArrayList<Path>();

            for (var item : element.getAsJsonArray()) {
                if (!item.isJsonPrimitive()) {
                    return null;
                }

                try {
                    var path = Path.of(item.getAsString());

                    if (path.isAbsolute()) {
                        paths.add(path);
                    }
                } catch (InvalidPathException e) {
                    // The other documents of the list are still of use.
                }
            }

            return new RecentDocuments(paths);
        }

        @Override
        public JsonElement encode(RecentDocuments value) {
            var array = new JsonArray();
            value.paths().forEach(path -> array.add(path.toString()));

            return array;
        }
    }

    /** An entry that {@code values} cannot decode is left out. */
    private record MapKind<V>(ValueKind<V> values) implements ValueKind<Map<String, V>> {

        @Override
        public @Nullable Map<String, V> decode(JsonElement element) {
            if (!element.isJsonObject()) {
                return null;
            }

            var map = new HashMap<String, V>();

            for (var entry : element.getAsJsonObject().entrySet()) {
                var value = values.decode(entry.getValue());

                if (value != null) {
                    map.put(entry.getKey(), value);
                }
            }

            return Map.copyOf(map);
        }

        @Override
        public JsonElement encode(Map<String, V> value) {
            var object = new JsonObject();
            value.forEach((key, item) -> object.add(key, values.encode(item)));

            return object;
        }
    }

    private record TextKind() implements ValueKind<String> {

        @Override
        public @Nullable String decode(JsonElement element) {
            return element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()
                ? element.getAsString()
                : null;
        }

        @Override
        public JsonElement encode(String value) {
            return new JsonPrimitive(value);
        }
    }

    private record DialogGeometryKind() implements ValueKind<DialogGeometry> {

        private static final String X = "x";
        private static final String Y = "y";
        private static final String WIDTH = "width";
        private static final String HEIGHT = "height";

        private static final WholeNumberKind NUMBER = new WholeNumberKind();

        @Override
        public @Nullable DialogGeometry decode(JsonElement element) {
            if (!element.isJsonObject()) {
                return null;
            }

            var object = element.getAsJsonObject();
            var x = number(object, X);
            var y = number(object, Y);

            if (x == null || y == null) {
                return null;
            }

            var width = number(object, WIDTH);
            var height = number(object, HEIGHT);
            var size = width != null && height != null ? new Dimension(width, height) : null;

            return new DialogGeometry(new Point(x, y), size);
        }

        @Override
        public JsonElement encode(DialogGeometry geometry) {
            var object = new JsonObject();
            object.addProperty(X, geometry.location().x);
            object.addProperty(Y, geometry.location().y);

            var size = geometry.size();

            if (size != null) {
                object.addProperty(WIDTH, size.width);
                object.addProperty(HEIGHT, size.height);
            }

            return object;
        }

        private static @Nullable Integer number(JsonObject object, String name) {
            var member = object.get(name);
            return member == null ? null : NUMBER.decode(member);
        }
    }
}
