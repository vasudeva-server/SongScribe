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
import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.binding.StoredProperty;
import songscribe.binding.ViewProperty;
import songscribe.binding.ViewProperty.WriteNotification;
import songscribe.util.FileUtils;

/**
 * The preferences of one {@link PrefsLocation}: the defaults, the stored values, the file that
 * keeps them, and the observable views of them.
 *
 * <p>A {@code put} or {@code reset} of one key notifies the views of that key and no other. The
 * observers of one key run in the order in which they registered. A view needs no release.
 *
 * <p>Not synchronized.
 *
 * <p>A stored value that its key cannot read, such as text for a number, reads as the default and
 * stays in the file until the key is written.
 */
final class PrefsStore {

    private static final Logger LOG = LoggerFactory.getLogger(PrefsStore.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path prefsFile;
    private final Map<String, JsonElement> defaults = new HashMap<>();
    private final Map<String, JsonElement> store;

    // The observable view of a key, created on first request and kept for the life of
    // the store it views. A key with no view has never been bound; one with a view may
    // currently have no observers, which costs a map entry and nothing else.
    private final Map<PrefsKey<?>, ViewProperty<?>> properties = new HashMap<>();

    PrefsStore(PrefsLocation location) {
        prefsFile = location.prefsFile();

        try {
            Files.createDirectories(prefsFile.getParent());
        } catch (IOException e) {
            LOG.warn("Failed to create preferences directory: {}", prefsFile.getParent(), e);
        }

        for (var key : PrefsKey.all()) {
            defaults.put(key.key(), key.encodedDefault());
        }

        var defaultOverrides = location.defaultOverrides();

        if (defaultOverrides != null) {
            defaults.putAll(loadDefaultOverrides(defaultOverrides));
        }

        store = loadStore();

        // Everything a stored file needs on the way in, and the only place the order of
        // those steps matters. Saved once here rather than by each step, so a startup
        // that changes several things writes the file once.
        if (new PrefsUpgrade(store).apply(location.oldPropsFile())) {
            writeToFile();
        }
    }

    <T> T get(PrefsKey<T> key) {
        var value = key.decode(store.get(key.key()));
        return value != null ? value : getDefault(key);
    }

    <T> T getDefault(PrefsKey<T> key) {
        var value = key.decode(defaults.get(key.key()));
        return value != null ? value : key.defaultValue();
    }

    <T> void put(PrefsKey<T> key, T value) {
        store.put(key.key(), key.encode(value));
        save(key);
    }

    void reset(PrefsKey<?> key) {
        store.remove(key.key());
        save(key);
    }

    /**
     * Every result for a key comes from one {@link ViewProperty}, or only the results of the
     * one this class notified would report a change. A write through a result reaches
     * {@link #save}, which notifies them all, hence {@link WriteNotification#FROM_SOURCE}.
     */
    // The map holds under each key the view that newView made for that key.
    @SuppressWarnings("unchecked")
    <T> StoredProperty<T> property(PrefsKey<T> key) {
        return ((ViewProperty<T>) properties.computeIfAbsent(key, _ -> newView(key))).stored();
    }

    private <T> ViewProperty<T> newView(PrefsKey<T> key) {
        return new ViewProperty<>(() -> get(key), value -> put(key, value), WriteNotification.FROM_SOURCE);
    }

    private Map<String, JsonElement> loadDefaultOverrides(Path file) {
        if (!Files.exists(file)) {
            return new HashMap<>();
        }

        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            var result = entriesOf(JsonParser.parseReader(reader).getAsJsonObject());
            LOG.info("Default preferences loaded from: {}", file);
            return result;
        } catch (IOException e) {
            LOG.error("Failed to load default overrides: {}", file, e);
            return new HashMap<>();
        }
    }

    private Map<String, JsonElement> loadStore() {
        if (!Files.exists(prefsFile)) {
            return new HashMap<>();
        }

        try (var reader = Files.newBufferedReader(prefsFile, StandardCharsets.UTF_8)) {
            var result = entriesOf(JsonParser.parseReader(reader).getAsJsonObject());
            LOG.info("Preferences loaded from: {}", prefsFile);
            return result;
        } catch (IOException | JsonParseException | IllegalStateException e) {
            // Gson throws IllegalStateException for an empty file and for JSON that is not an object.
            LOG.warn("Failed to load preferences from {}", prefsFile, e);
            return new HashMap<>();
        }
    }

    private static Map<String, JsonElement> entriesOf(JsonObject json) {
        return new HashMap<>(json.asMap());
    }

    private void save(PrefsKey<?> changedKey) {
        writeToFile();

        @Nullable ViewProperty<?> property = properties.get(changedKey);

        if (property != null) {
            property.notifyObservers();
        }
    }

    private void writeToFile() {
        try {
            var merged = new HashMap<>(defaults);
            merged.putAll(store);
            FileUtils.replaceContent(prefsFile, GSON.toJson(merged).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            LOG.warn("Failed to save preferences to {}", prefsFile, e);
        }
    }
}
