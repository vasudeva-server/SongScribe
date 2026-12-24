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
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.binding.StoredProperty;
import songscribe.binding.Transform;
import songscribe.binding.ViewProperty;
import songscribe.binding.ViewProperty.WriteNotification;
import songscribe.message.MessageCenter;
import songscribe.message.notification.PrefsDidChangeNotification;
import songscribe.util.FileUtils;

/**
 * The user's preferences: the store, the file behind it, and the observable views of it.
 *
 * <p>The {@code PrefsDidChangeNotification} is posted before the views are notified, so an
 * observer of a view finds the application already changed. A {@code put} or {@code reset} of
 * one key notifies the views of that key and no other. A view needs no release.
 *
 * <p>Reading and writing are EDT-only: every {@code put}, {@code reset} and {@code resetAll}
 * notifies the views, {@code songscribe.binding} is unsynchronized, and so is the store.
 *
 * <p>A scalar getter throws when there is neither a stored value nor a default; a collection
 * getter answers an empty collection. No getter answers {@code null}.
 *
 * <p>A handler of {@code PrefsDidChangeNotification} that reacts to one key also tests for
 * {@code PrefsKey.ALL}, which a reset of everything carries instead of the individual key.
 */
public final class Prefs {

    private static final Logger LOG = LoggerFactory.getLogger(Prefs.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String USER_DEFAULTS_RESOURCE = "/conf/user-defaults.json";
    private static final String SYSTEM_DEFAULTS_RESOURCE = "/conf/system-defaults.json";

    // Initialized last to ensure all static fields above are ready before the constructor runs.
    private static final Prefs INSTANCE = new Prefs();

    private final Path prefsFile;
    private final Map<String, Object> defaults;
    private final Map<String, Object> store;
    private final Set<String> systemDefaultKeys;

    // The observable view of a key, created on first request and kept for the life of
    // the store it views. A key with no view has never been bound; one with a view may
    // currently have no observers, which costs a map entry and nothing else.
    private final Map<PrefsKey, ViewProperty<Object>> properties = new EnumMap<>(PrefsKey.class);

    private Prefs() {
        var location = PrefsLocation.resolve();
        prefsFile = location.prefsFile();

        try {
            Files.createDirectories(prefsFile.getParent());
        } catch (IOException e) {
            LOG.warn("Failed to create preferences directory: {}", prefsFile.getParent(), e);
        }

        var userDefaults = loadDefaultsResource(USER_DEFAULTS_RESOURCE);
        var defaultOverrides = location.defaultOverrides();

        if (defaultOverrides != null) {
            userDefaults.putAll(loadDefaultOverrides(defaultOverrides));
        }

        var systemDefaults = loadDefaultsResource(SYSTEM_DEFAULTS_RESOURCE);

        if (!Collections.disjoint(userDefaults.keySet(), systemDefaults.keySet())) {
            var overlap = new HashSet<>(userDefaults.keySet());
            overlap.retainAll(systemDefaults.keySet());
            LOG.error("Keys appear in both user-defaults and system-defaults (system wins): {}", overlap);
        }

        defaults = new HashMap<>();
        defaults.putAll(userDefaults);
        defaults.putAll(systemDefaults);
        systemDefaultKeys = Set.copyOf(systemDefaults.keySet());
        store = loadStore();

        // Everything a stored file needs on the way in, and the only place the order of
        // those steps matters. Saved once here rather than by each step, so a startup
        // that changes several things writes the file once.
        if (new PrefsUpgrade(store, defaults, systemDefaultKeys).apply(location.oldPropsFile())) {
            writeToFile();
        }
    }

    private static Object getOrDefault(PrefsKey key) {
        var value = INSTANCE.store.get(key.key());
        return value != null ? value : INSTANCE.getDefault(key);
    }

    public static String getString(PrefsKey key) {
        return getOrDefault(key).toString();
    }

    public static int getInt(PrefsKey key) {
        return ((Number) getOrDefault(key)).intValue();
    }

    public static boolean getBoolean(PrefsKey key) {
        return (Boolean) getOrDefault(key);
    }

    public static StoredProperty<Integer> intProperty(PrefsKey key) {
        return storedView(key).converted(new Transform<>(stored -> ((Number) stored).intValue(), Integer::longValue));
    }

    public static StoredProperty<Boolean> booleanProperty(PrefsKey key) {
        return storedView(key).converted(new Transform<>(stored -> (Boolean) stored, value -> value));
    }

    /**
     * @return a view whose {@code get} follows {@link #getChoice}
     * @throws IllegalStateException from {@code get}, if the default for {@code key}
     *     names no constant either
     */
    public static <E extends Enum<E> & PrefsValue> StoredProperty<E> choiceProperty(PrefsKey key, Class<E> type) {
        return storedView(key).converted(new Transform<>(
            stored -> constantFor(key, type, stored.toString()),
            PrefsValue::storedValue
        ));
    }

    /**
     * A stored value is matched without regard to case. A stored value that names no
     * constant reads as the default, because a file from an older version can hold one.
     *
     * @throws IllegalStateException if the default names no constant either
     */
    public static <E extends Enum<E> & PrefsValue> E getChoice(PrefsKey key, Class<E> type) {
        return constantFor(key, type, getString(key));
    }

    private static <E extends Enum<E> & PrefsValue> E constantFor(PrefsKey key, Class<E> type, String stored) {
        var found = findConstant(type, stored);

        if (found != null) {
            return found;
        }

        var fallback = findConstant(type, INSTANCE.getDefault(key).toString());

        if (fallback == null) {
            throw new IllegalStateException(
                "The default for " + key.key() + " names no " + type.getSimpleName() + " constant");
        }

        return fallback;
    }

    /** @return the matching constant, or null if no constant is stored as that */
    private static <E extends Enum<E> & PrefsValue> @Nullable E findConstant(Class<E> type, String stored) {
        for (var constant : type.getEnumConstants()) {
            if (constant.storedValue().equalsIgnoreCase(stored)) {
                return constant;
            }
        }

        return null;
    }

    /**
     * Every result for a key comes from one {@link ViewProperty}, or only the results of the
     * one this class notified would report a change. It is untyped, because the type a caller
     * wants is not a property of the preference. A write through a result reaches
     * {@link #save}, which notifies them all, hence {@link WriteNotification#FROM_SOURCE}.
     */
    private static StoredProperty<Object> storedView(PrefsKey key) {
        return INSTANCE.properties.computeIfAbsent(
            key,
            _ -> new ViewProperty<>(() -> getOrDefault(key), value -> putValue(key, value), WriteNotification.FROM_SOURCE)
        ).stored();
    }

    public static String getDefaultString(SystemPrefsKey key) {
        return INSTANCE.getDefault(key).toString();
    }

    public static int getDefaultInt(PrefsKey key) {
        return ((Number) INSTANCE.getDefault(key)).intValue();
    }

    public static int getDefaultInt(SystemPrefsKey key) {
        return ((Number) INSTANCE.getDefault(key)).intValue();
    }

    public static List<String> getStringList(PrefsKey key) {
        var value = INSTANCE.store.get(key.key());

        if (value instanceof List<?> list) {
            return list.stream().map(Object::toString).toList();
        }

        var defaultValue = INSTANCE.defaults.get(key.key());

        if (defaultValue instanceof List<?> list) {
            return list.stream().map(Object::toString).toList();
        }

        return Collections.emptyList();
    }

    /** Replaces the stored list wholesale, unlike {@link #putMap}, which merges. */
    public static void putStringList(PrefsKey key, List<String> value) {
        INSTANCE.store.put(key.key(), new ArrayList<>(value));
        INSTANCE.save(key);
    }

    /** Numeric values in nested objects are {@code Double}; cast through {@link Number}. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> getMap(PrefsKey key) {
        var value = INSTANCE.store.get(key.key());

        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }

        var defaultValue = INSTANCE.defaults.get(key.key());

        if (defaultValue instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }

        return Collections.emptyMap();
    }

    /**
     * Merges {@code entries} into the stored map, keeping every existing key the call does not
     * name. To remove a key, write back a map read without it, or reset the key.
     */
    public static void putMap(PrefsKey key, Map<String, ?> entries) {
        var current = new HashMap<>(getMap(key));
        current.putAll(entries);
        INSTANCE.store.put(key.key(), current);
        INSTANCE.save(key);
    }

    public static void put(PrefsKey key, String value) {
        putValue(key, value);
    }

    public static void put(PrefsKey key, int value) {
        // Store as Long for consistency with JSON round-tripping
        putValue(key, (long) value);
    }

    public static void put(PrefsKey key, boolean value) {
        putValue(key, value);
    }

    /** @param value the value to store, already in its stored encoding */
    private static void putValue(PrefsKey key, Object value) {
        INSTANCE.store.put(key.key(), value);
        INSTANCE.save(key);
    }

    public static void reset(PrefsKey key) {
        INSTANCE.store.remove(key.key());
        INSTANCE.save(key);
    }

    public static void resetAll() {
        INSTANCE.store.clear();
        INSTANCE.save(PrefsKey.ALL);
    }

    private Map<String, Object> loadDefaultsResource(String resource) {
        var stream = Prefs.class.getResourceAsStream(resource);

        if (stream == null) {
            LOG.error("Missing defaults resource: {}", resource);
            return new HashMap<>();
        }

        return parseDefaults(new InputStreamReader(stream, StandardCharsets.UTF_8), resource);
    }

    private Map<String, Object> loadDefaultOverrides(Path file) {
        if (!Files.exists(file)) {
            return new HashMap<>();
        }

        try {
            return parseDefaults(Files.newBufferedReader(file, StandardCharsets.UTF_8), file);
        } catch (IOException e) {
            LOG.error("Failed to open default overrides: {}", file, e);
            return new HashMap<>();
        }
    }

    /** @param reader closed by this method */
    private Map<String, Object> parseDefaults(Reader reader, Object source) {
        try (reader) {
            var result = parseJsonObject(JsonParser.parseReader(reader).getAsJsonObject());
            LOG.info("Default preferences loaded from: {}", source);
            return result;
        } catch (IOException e) {
            LOG.error("Failed to load defaults from: {}", source, e);
            return new HashMap<>();
        }
    }

    private Map<String, Object> loadStore() {
        if (!Files.exists(prefsFile)) {
            return new HashMap<>();
        }

        try (var reader = Files.newBufferedReader(prefsFile, StandardCharsets.UTF_8)) {
            var result = parseJsonObject(JsonParser.parseReader(reader).getAsJsonObject());
            LOG.info("Preferences loaded from: {}", prefsFile);
            return result;
        } catch (IOException | JsonParseException | IllegalStateException e) {
            // Gson throws IllegalStateException for an empty file and for JSON that is not an object.
            LOG.warn("Failed to load preferences from {}", prefsFile, e);
            return new HashMap<>();
        }
    }

    private Map<String, Object> parseJsonObject(JsonObject json) {
        var result = new HashMap<String, Object>();

        for (var entry : json.entrySet()) {
            var key = entry.getKey();
            var value = JsonValues.toJavaValue(entry.getValue());

            if (value != null) {
                result.put(key, value);
            } else {
                LOG.warn("Ignored the preference '{}', because its value cannot be used", key);
            }
        }

        return result;
    }

    private void save(PrefsKey changedKey) {
        writeToFile();
        MessageCenter.post(new PrefsDidChangeNotification(changedKey));
        notifyProperties(changedKey);
    }

    private void notifyProperties(PrefsKey changedKey) {
        if (changedKey == PrefsKey.ALL) {
            for (var property : List.copyOf(properties.values())) {
                property.notifyObservers();
            }

            return;
        }

        var property = properties.get(changedKey);

        if (property != null) {
            property.notifyObservers();
        }
    }

    private void writeToFile() {
        try {
            var merged = new HashMap<>(defaults);
            merged.putAll(store);
            merged.keySet().removeAll(systemDefaultKeys);
            FileUtils.replaceContent(prefsFile, GSON.toJson(merged).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            LOG.warn("Failed to save preferences to {}", prefsFile, e);
        }
    }

    private Object getDefault(PrefsKey key) {
        return lookupDefault(key.key());
    }

    private Object getDefault(SystemPrefsKey key) {
        return lookupDefault(key.key());
    }

    private Object lookupDefault(String jsonKey) {
        var value = defaults.get(jsonKey);

        if (value == null) {
            throw new IllegalArgumentException("Unknown preference key: " + jsonKey);
        }

        return value;
    }

}
