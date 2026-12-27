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
 * The preferences of one {@link PrefsLocation}: the stored values, the file that keeps them, and
 * the observable views of them.
 *
 * <p>A {@code put} of one key notifies the views of that key and no other. The observers of one
 * key run in the order in which they registered. A view needs no release.
 *
 * <p>Not synchronized.
 *
 * <p>The file keeps what is put: a later store over the same location reads it. The flat properties
 * file of older versions supplies only the preferences for which this file holds no entry. A file
 * that cannot be written is logged and not thrown, and the value is lost with the store. A file
 * that cannot be read is replaced at the next write.
 *
 * <p>Once written, the file holds a value for every preference: one that was never put is written
 * with its default, which then stays when a later version changes the default.
 *
 * <p>A stored value that its key cannot read, such as text for a number, reads as the default and
 * stays in the file until the key is written. A choice whose stored text is a number is also read
 * from that number, as the files of older versions hold it. An entry of the file that no key names
 * and that no older version used stays as it was read, so that an older version does not lose the
 * preferences of a newer one. The preferences that an older version used and that were removed are
 * dropped.
 */
final class PrefsStore {

    private static final Logger LOG = LoggerFactory.getLogger(PrefsStore.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path prefsFile;
    private final @Nullable Path directoryNotCreated;
    private final Map<String, JsonElement> defaults = new HashMap<>();
    private final Map<String, JsonElement> store;

    private final Map<PrefsKey<?>, ViewProperty<?>> properties = new HashMap<>();

    /**
     * A preferences file that is empty, is not JSON, or holds JSON that is not an object is not an
     * error: it gives no stored values, as with no file, so a key reads as its default unless
     * {@link PrefsLocation#oldPropsFile} supplies its value.
     */
    PrefsStore(PrefsLocation location) {
        prefsFile = location.prefsFile();

        var directory = location.directory();
        directoryNotCreated = createDirectory(directory) ? null : directory;

        for (var key : PrefsKey.all()) {
            defaults.put(key.storedName(), key.encodedDefault());
        }

        store = loadStore();

        if (new PrefsUpgrade(store).apply(location.oldPropsFile())) {
            writeToFile();
        }
    }

    /** @return whether the directory exists afterwards */
    private static boolean createDirectory(Path directory) {
        try {
            Files.createDirectories(directory);
            return true;
        } catch (IOException e) {
            LOG.warn("Failed to create preferences directory: {}", directory, e);
            return false;
        }
    }

    /**
     * @return the folder of the preferences file when it could not be created, so that no
     *         preference is kept after the app quits; {@code null} when the folder exists
     */
    @Nullable Path directoryNotCreated() {
        return directoryNotCreated;
    }

    <T> T get(PrefsKey<T> key) {
        var value = key.decode(store.get(key.storedName()));
        return value != null ? value : key.defaultValue();
    }

    <T> void put(PrefsKey<T> key, T value) {
        store.put(key.storedName(), key.encode(value));
        save(key);
    }

    /**
     * The results for one key must share one {@link ViewProperty}: a put notifies that one alone,
     * so a result of another would not report it.
     */
    // The map holds under each key the view that newView made for that key.
    @SuppressWarnings("unchecked")
    <T> StoredProperty<T> property(PrefsKey<T> key) {
        return ((ViewProperty<T>) properties.computeIfAbsent(key, _ -> newView(key))).stored();
    }

    /**
     * The mode is {@link WriteNotification#FROM_SOURCE} because a write through the view is a put,
     * which notifies. Any other mode notifies twice for one write.
     */
    private <T> ViewProperty<T> newView(PrefsKey<T> key) {
        return new ViewProperty<>(() -> get(key), value -> put(key, value), WriteNotification.FROM_SOURCE);
    }

    private Map<String, JsonElement> loadStore() {
        if (!Files.exists(prefsFile)) {
            return new HashMap<>();
        }

        try (var reader = Files.newBufferedReader(prefsFile, StandardCharsets.UTF_8)) {
            var result = new HashMap<>(JsonParser.parseReader(reader).getAsJsonObject().asMap());
            LOG.info("Preferences loaded from: {}", prefsFile);
            return result;
        } catch (IOException | JsonParseException | IllegalStateException e) {
            // Gson throws IllegalStateException for an empty file and for JSON that is not an object.
            LOG.warn("Failed to load preferences from {}", prefsFile, e);
            return new HashMap<>();
        }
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
