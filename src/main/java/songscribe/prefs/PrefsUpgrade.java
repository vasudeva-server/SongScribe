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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.util.LengthUnit;

/**
 * Brings a freshly loaded preferences store up to date with the current release.
 *
 * <p>It operates only on the store handed to it — no singleton, no preferences file, no message
 * bus — so {@link PrefsStore} can apply it during construction.
 *
 * <p>It never writes the preferences file: {@link #apply} reports whether the store changed
 * and the owner persists. It does delete the old flat properties file once read.
 */
final class PrefsUpgrade {

    private static final Logger LOG = LoggerFactory.getLogger(PrefsUpgrade.class);

    // The boolean that PrefsKey.UNITS replaced: true meant centimetres.
    private static final String OBSOLETE_METRIC_KEY = "metric";

    private static final List<String> OBSOLETE_KEYS = List.of(
        "annotationFont", "annotationFontSize", "attributionFont", "attributionFontSize", "autoSaveAfterStripShortA",
        "banglaFont", "banglaFontSize", "colorizeNote", "control", "defaultProfile", "exportDpi", "footnoteFont",
        "footnoteFontSize", "imageExportFilter", "lastSeenWhatsNewVersion", "lyricsFont", "lyricsFontSize",
        "messagesPanelHeight", "messagesPanelVisible", OBSOLETE_METRIC_KEY, "playInsertingNote", "showTips",
        "stripShortA", "subAttributionFont", "subAttributionFontSize", "subtitleFont", "subtitleFontSize",
        "tipIndex", "titleFont", "titleFontSize"
    );

    // Maps old flat-properties key names to PrefsKey values, for the one-time
    // migration from ~/.songscribe/props.
    private static final Map<String, PrefsKey<?>> MIGRATION_MAP = Map.ofEntries(
        Map.entry("playinsertingnote", PrefsKey.PLAY_INSERTED_NOTE),
        Map.entry("withrepeat", PrefsKey.PLAY_WITH_REPEATS),
        Map.entry("tempochange", PrefsKey.PLAYBACK_TEMPO),
        Map.entry("playcontinuously", PrefsKey.LOOP_PLAYBACK),
        Map.entry("durationshortitude", PrefsKey.PLAYBACK_NOTE_DURATION),
        Map.entry("instrument", PrefsKey.INSTRUMENT),
        Map.entry("firstrun", PrefsKey.FIRST_RUN)
    );

    private final Map<String, JsonElement> store;

    /** @param store the loaded store, which this upgrade mutates in place */
    PrefsUpgrade(Map<String, JsonElement> store) {
        this.store = store;
    }

    /**
     * @param oldPropsFile the flat properties file of older versions, which need not exist
     * @return whether the store must be written: this changed it, or read {@code oldPropsFile}
     * @effects a stored {@code metric} of true becomes a stored {@link PrefsKey#UNITS} of
     *          centimeters, unless the store holds a unit
     * @effects the store holds no entry of an older version that is no longer a preference
     * @effects each value of {@code oldPropsFile} that its preference can read is stored, unless the
     *          store holds an entry for that preference, which stays even where the preference cannot
     *          read it; each other value is left out
     * @effects {@code oldPropsFile} is deleted once read; a file that cannot be read stays, and
     *          gives no value
     */
    boolean apply(Path oldPropsFile) {
        // Before removeKeys drops it: metric is itself an obsolete key.
        var carried = carryMetricOverToUnits();
        var obsoleteDropped = removeKeys(OBSOLETE_KEYS);
        var imported = importOldProps(oldPropsFile);

        return carried || obsoleteDropped || imported;
    }

    /** A stored {@code units} always wins, so this cannot overwrite a choice made with the new key. */
    private boolean carryMetricOverToUnits() {
        var units = PrefsKey.UNITS;

        if (store.containsKey(units.key()) || !new JsonPrimitive(true).equals(store.get(OBSOLETE_METRIC_KEY))) {
            return false;
        }

        store.put(units.key(), units.encode(LengthUnit.CENTIMETERS));

        return true;
    }

    private boolean removeKeys(Iterable<String> keys) {
        var removed = false;

        for (var key : keys) {
            if (store.remove(key) != null) {
                removed = true;
            }
        }

        return removed;
    }

    private boolean importOldProps(Path oldPropsFile) {
        if (!Files.exists(oldPropsFile)) {
            return false;
        }

        var oldProps = new Properties();

        try (var reader = Files.newBufferedReader(oldPropsFile)) {
            oldProps.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            // Properties.load throws IllegalArgumentException for a damaged Unicode escape.
            LOG.warn("Failed to load old props file for migration", e);

            return false;
        }

        for (var entry : MIGRATION_MAP.entrySet()) {
            var value = oldProps.getProperty(entry.getKey());

            if (value != null) {
                importValue(entry.getValue(), value);
            }
        }

        try {
            Files.delete(oldPropsFile);
        } catch (IOException e) {
            LOG.warn("Failed to delete old props file: {}", oldPropsFile, e);
        }

        return true;
    }

    private void importValue(PrefsKey<?> key, String text) {
        var value = key.encodeText(text);

        if (value != null) {
            store.putIfAbsent(key.key(), value);
        } else {
            LOG.warn("Invalid value for key {}: {}", key.key(), text);
        }
    }
}
