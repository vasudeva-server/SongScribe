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
import java.util.stream.Stream;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.midi.MidiProgram;
import songscribe.midi.PlaybackNoteDuration;
import songscribe.midi.PlaybackTempo;
import songscribe.util.LengthUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** What {@link PrefsUpgrade} does to the store of an older version and to its properties file. */
class PrefsUpgradeTest extends UnitTest {

    private static final String METRIC = "metric";
    private static final MidiProgram STORED_INSTRUMENT = new MidiProgram(5);
    private static final int PROGRAM_PAST_THE_LAST = MidiProgram.MAX_NUMBER + 1;

    // JUnit sets it before each test.
    @SuppressWarnings("NullAway.Init")
    @TempDir
    private Path directory;

    private record StoreCase(
        String description,
        Map<String, JsonElement> before,
        Map<String, JsonElement> after,
        boolean changed
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private Path oldPropsFile() {
        return directory.resolve("props");
    }

    static Stream<StoreCase> storeCases() {
        var metric = new JsonPrimitive(true);
        var units = PrefsKey.UNITS.storedName();
        var centimeters = PrefsKey.UNITS.encode(LengthUnit.CENTIMETERS);
        var inches = PrefsKey.UNITS.encode(LengthUnit.INCHES);
        var firstRun = PrefsKey.FIRST_RUN.storedName();
        var no = new JsonPrimitive(false);

        return Stream.of(
            new StoreCase("metric becomes centimeters", Map.of(METRIC, metric), Map.of(units, centimeters), true),
            new StoreCase(
                "a stored unit wins over metric",
                Map.of(METRIC, metric, units, inches), Map.of(units, inches), true),
            new StoreCase("metric that is false gives no unit", Map.of(METRIC, no), Map.of(), true),
            new StoreCase(
                "a removed preference is dropped",
                Map.of("titleFont", metric, firstRun, no), Map.of(firstRun, no), true),
            new StoreCase(
                "a renamed preference is dropped under its old name",
                Map.of("playInsertingNote", no, firstRun, no), Map.of(firstRun, no), true),
            new StoreCase("a current store stays as it is", Map.of(firstRun, no), Map.of(firstRun, no), false)
        );
    }

    @ParameterizedTest
    @MethodSource("storeCases")
    void testTheStoreOfAnOlderVersionIsBroughtUpToDate(StoreCase testCase) {
        var store = new HashMap<>(testCase.before());

        var changed = new PrefsUpgrade(store).apply(oldPropsFile());

        assertThat(store).isEqualTo(testCase.after());
        assertThat(changed).isEqualTo(testCase.changed());
    }

    /** A line of the old properties file, and what the store holds before and after it is imported. */
    private record ImportCase(
        String description,
        Map<String, JsonElement> before,
        String line,
        Map<String, JsonElement> after
    ) {

        ImportCase(String description, String line, Map<String, JsonElement> after) {
            this(description, Map.of(), line, after);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    private static <T> Map<String, JsonElement> entry(PrefsKey<T> key, T value) {
        return Map.of(key.storedName(), key.encode(value));
    }

    static Stream<ImportCase> importCases() {
        var tempo = PlaybackTempo.PERCENT_50;
        var noteDuration = PlaybackNoteDuration.PERCENT_32;
        Map<String, JsonElement> unreadableInstrument =
            Map.of(PrefsKey.INSTRUMENT.storedName(), new JsonPrimitive("quick"));

        return Stream.of(
            new ImportCase("first run", "firstrun=false", entry(PrefsKey.FIRST_RUN, false)),
            new ImportCase(
                "play an inserted note", "playinsertingnote=false", entry(PrefsKey.PLAY_INSERTED_NOTE, false)),
            new ImportCase("play with repeats", "withrepeat=true", entry(PrefsKey.PLAY_WITH_REPEATS, true)),
            new ImportCase("loop playback", "playcontinuously=true", entry(PrefsKey.LOOP_PLAYBACK, true)),
            new ImportCase(
                "instrument",
                "instrument=" + STORED_INSTRUMENT.number(), entry(PrefsKey.INSTRUMENT, STORED_INSTRUMENT)),
            new ImportCase(
                "playback speed", "tempochange=" + tempo.storedValue(), entry(PrefsKey.PLAYBACK_TEMPO, tempo)),
            new ImportCase(
                "note duration",
                "durationshortitude=" + noteDuration.storedValue(),
                entry(PrefsKey.PLAYBACK_NOTE_DURATION, noteDuration)),
            new ImportCase("a number of no instrument", "instrument=" + PROGRAM_PAST_THE_LAST, Map.of()),
            new ImportCase("text for a number", "instrument=quick", Map.of()),
            new ImportCase("text for a yes/no value", "firstrun=quick", Map.of()),
            new ImportCase("a name of no constant", "durationshortitude=quick", Map.of()),
            new ImportCase(
                "a stored value wins",
                entry(PrefsKey.FIRST_RUN, true), "firstrun=false", entry(PrefsKey.FIRST_RUN, true)),
            new ImportCase(
                "a stored value that its preference cannot read wins",
                unreadableInstrument, "instrument=" + STORED_INSTRUMENT.number(), unreadableInstrument)
        );
    }

    @ParameterizedTest
    @MethodSource("importCases")
    void testTheOldPropertiesFileSuppliesOnlyReadableValuesThatTheStoreLacksAndIsDeleted(ImportCase testCase)
        throws IOException {
        Files.writeString(oldPropsFile(), testCase.line(), StandardCharsets.UTF_8);
        var store = new HashMap<>(testCase.before());

        var changed = new PrefsUpgrade(store).apply(oldPropsFile());

        assertThat(store).isEqualTo(testCase.after());
        assertThat(changed).isTrue();
        assertThat(oldPropsFile()).doesNotExist();
    }

    @Test
    void testAnOldPropertiesFileWithADamagedEscapeStaysAndGivesNoValue() throws IOException {
        Files.writeString(oldPropsFile(), "firstrun=\\uZZZZ\n", StandardCharsets.UTF_8);
        var store = new HashMap<String, JsonElement>();

        var changed = new PrefsUpgrade(store).apply(oldPropsFile());

        assertThat(store).isEmpty();
        assertThat(changed).isFalse();
        assertThat(oldPropsFile()).exists();
    }
}
