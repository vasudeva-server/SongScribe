# Design Pass 28a — Step 3: Unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`, `guides/` or `plans/`.

**Yield.** Guards retired: 11, of which 2 are `@Nullable` (C1: 4; C2: 3; C3: 3; C7: 1). Types introduced to
carry an invariant: 2, the typed `PrefsKey<T>` and the value kind that converts it (C1).

## Decisions

### D1. Where a key whose value type is outside `prefs` is declared

**Decision:** Structure A. Every key is a constant of `PrefsKey<T>`, declared in `prefs/PrefsKey.java`, which
imports each value type from the package that owns it. No value type moves. The constructor of `PrefsKey` is
private and the value kinds are not constructible outside `prefs`, so no key exists outside the one list.

The keys of C1 need the value class. `Appearance` is in `ui`, `PageModel.Size` in `layout`, `PlaybackTempo` and
`PlaybackNoteDuration` in `midi`, `PlaybackVolume` in `ui/playback`, and `MidiProgram` (C7) in `midi`.
`LengthUnit` is in `util` and `StartupAction` in `prefs`, so neither is at stake.

**Structure A — every key is a constant of `PrefsKey`, which imports the value types where they are.**

Pros: one list of keys, so the store can write the default of each key and `PrefsUpgrade` can name any key.
No type moves.

Cons:

1. `prefs` imports `ui`, `layout`, `midi` and `ui/playback`, and each of them imports `prefs`
   (`ui/Appearance.java:22`, `layout/PageModel.java:28-30`, `midi/PlaybackTempo.java:23`,
   `ui/playback/PlaybackVolume.java:26`). `prefs` can then not be compiled or read apart from those four
   packages.

**Structure B — every key is a constant of `PrefsKey`, and the value enums move into `prefs`.**

`Appearance`, `PageModel.Size` (as `prefs/PageSize`), `PlaybackTempo`, `PlaybackNoteDuration` and
`PlaybackVolume` move.

Pros: one list of keys, and no package cycle.

Cons:

1. `INSTRUMENT` cannot be typed `MidiProgram` without the MIDI record moving too, whose
   `selectionMessages` sends on `PlaybackChannel` (`midi/MidiProgram.java`). C7 is then refused.
2. Paper geometry and playback percentages leave the packages that compute with them:
   `PageModel.MAX_LINE_WIDTH_INCHES` is derived from the sizes (`layout/PageModel.java:43-45`).

**Structure C — each owner declares its key, as a `PrefsKey<T>` constant beside its type.**

Pros: `prefs` imports no package that reads it. No type moves.

Cons:

1. `PrefsUpgrade` must name `tempoChangePercent` and `playbackNoteDuration` for the import of the old file
   (`prefs/PrefsUpgrade.java:61-70`), so each name is written twice.
2. Two constants with one JSON name and different types compile. Each gets its own view, so a write through
   one does not notify the other.
3. The store has no list of keys, so it can no longer write every default into `prefs.json`
   (`prefs/PrefsStore.java:326-327`). A default that a later version changes then reaches a user who never
   set it, unlike today.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. A `PrefsKey<T>` carries its value type and converts its value

**Decision:** As below, with two additions. There is one more kind, *MIDI program* (C7): a whole number decoded
to a `MidiProgram`, which answers that it cannot decode when `MidiProgram.isValid` is false; `isValid` stays
public for that kind. The constructor of `PrefsKey` is private, and only `PrefsKey` builds a kind, so no second
constant with the same JSON name can exist.

`PrefsKey` becomes a final generic class with one constant for each key. Each constant holds its JSON name
and one value kind, which decodes a stored value to `T` or answers that it cannot, and encodes a `T`. The
kinds are: yes/no, whole number, choice (an enum that is a `PrefsValue`, matched without regard to case, from
JSON text or a JSON number), list of paths, and dialog geometries (C5).

- `Prefs` and `PrefsStore` offer `get(key)`, `put(key, value)`, `property(key)`, `getDefault(key)` and `reset`.
  They replace `getInt`, `getBoolean`, `getString`, `intProperty`, `booleanProperty`, `stringListProperty`,
  `choiceProperty`, `getChoice`, `getDefaultInt`, `getMap`, `putMap` and the two `put` overloads.
- There is still one `ViewProperty` for each key (`prefs/PrefsStore.java:232-237`), now typed.
- `PreferenceToggleAction` takes a `PrefsKey<Boolean>`.
- `RecentDocumentsManager` reads `property(PrefsKey.RECENT_FILES)` as a `List<Path>`. Its `toPaths`, with the
  skip of a string that is no path (`prefs/RecentDocumentsManager.java`), becomes the decoding of that kind.
- The merge of `putMap` moves to its one caller, `DialogGeometryStore.save`
  (`ui/dialog/DialogGeometryStore.java:79`).
- `PrefsUpgrade.carryMetricOverToUnits` encodes through the key, not `LengthUnit.CENTIMETERS.name()`
  (`prefs/PrefsUpgrade.java:97`). `writeTyped` parses the text of the old file by the kind of the key, so its
  `@Nullable` default goes. Its catch of `NumberFormatException` stays, in the number kind.
- A value of the wrong kind, such as text for a number, reads as the default. Today the read throws
  `ClassCastException`, which can stop the start (`prefs/PrefsStore.java:104-110`).

Retired: the two `instanceof` fallbacks of `stringList` and the two of `getMap`
(`prefs/PrefsStore.java:143-158`, `:186-196`).

Ruled out: *one enum of keys for each kind*, because an enum takes no type parameter, so no enum holds the
choice keys of several value types.

### C2. The store holds each value as its `JsonElement`, and `JsonValues` is deleted

`JsonValues.toJavaValue` converts by the JSON kind alone (`prefs/JsonValues.java:46-80`), and each reader then
casts to the kind it wants. The store holds `Map<String, JsonElement>`, and the kind of the key (C1) decodes on
each read, falling back to the default.

- A stored value that the key cannot decode stays in the file until the key is written. This keeps what a
  choice does today with a name that it does not know (`prefs/PrefsStore.java:198-213`).
- The rule that a list with an item that is not text, a number or a yes/no value is damaged moves to the list
  kind. `JsonValuesTest` is deleted, and its damaged-list case is a test of that kind.
- **The wrong-kind value is not left out by the load**, though the record's *Findings claimed* says that
  `loadStore` must. It reads as the default, which is what that entry is for.

Retired: the `value != null` check of `parseJsonObject` with its warning (`prefs/PrefsStore.java:304-308`) and
the `@Nullable` result of `toJavaValue`, and the
`@Nullable` default by whose kind `writeTyped` chooses a conversion (`prefs/PrefsUpgrade.java:149-160`).

Ruled out: *decode once, at the load*, because a choice name that this version does not know would then be
dropped and overwritten with the default at the next write.

### C3. A key holds its default, and `user-defaults.json` is deleted

Nothing in the build checks that a key has its entry (`guides/conventions/prefs.md:9`), so a missing one
throws at the first read (`prefs/PrefsStore.java:334-342`). Each constant of C1 takes its default as a `T`.
`default-overrides.json` still replaces a default, decoded by the key. The store writes the encoded default of
each key into `prefs.json`, as today.
`guides/conventions/prefs.md` loses the file, and the line in `CLAUDE.md:66` that names it is left for the
user's approval, as step 2 did.

Retired: `Unknown preference key` (`prefs/PrefsStore.java:337-339`), `names no … constant` (`:207-210`) and
`Missing defaults resource` (`:248-251`).

Ruled out: *the file stays*, by the three guards.

### C4. The operations on a file name's extension move to `SongFormat`

**Decision:** As below. The extension of a file and the name of a file without it are static operations of
`SongFormat`. Giving a file the saved extension keeps the current behavior: a file that already has it, in any
case, is unchanged, and any other file gets it appended (`foo.xml` becomes `foo.xml.musicxml`).

`util/FileUtils` is a static bag. `hasExtension` and `ensureExtension` take untyped varargs with the
unchecked preconditions *at least one, lower case, no period* (`util/FileUtils.java:56-155`).
`ensureExtension` has one caller, `PlatformFileDialog.showSaveDialog` (`ui/dialog/PlatformFileDialog.java:85`),
whose one caller saves a song (`ui/component/MainFrame.java:1013`).

- `SongFormat` matches its own extensions in `of`, gives a file the saved extension, answers the extension of a
  file (for `io/SongFileLoader.java:78`) and the name of a file without it (for
  `MainFrame.getDisplayName`, `:856`).
- `showSaveDialog` loses its `extensions` varargs and adds `SongFormat`'s saved extension.
- `FileUtils` keeps `replaceContent` alone, for `PrefsStore` and `SongFileWriter`.

Retired: the three preconditions above.

Ruled out: *a type for a set of extensions*, because after this only `SongFormat` holds one. *A type for
`replaceContent`*, because it would hold a `Path` and no invariant.

### C5. `DialogGeometry` is the value of `DIALOG_GEOMETRY`, and stays in `ui/dialog`

**Decision:** `DialogGeometry` stays in `ui/dialog` and becomes public. `DIALOG_GEOMETRY` is a
`PrefsKey<Map<String, DialogGeometry>>` in `PrefsKey`, which imports `songscribe.ui.dialog.DialogGeometry`, as
D1 has each value type stay with its owner. The dialog-geometries kind in `prefs` converts with the JSON names
`x`, `y`, `width` and `height`, which leave `DialogGeometryStore`.

The stored map reaches `ui/dialog` untyped, and `DialogGeometryStore.loadFromPrefs` casts each number
(`ui/dialog/DialogGeometryStore.java:82-113`). `DialogGeometry` uses only `Point` and `Dimension`
(`ui/dialog/DialogGeometry.java`). The kind of the key converts. An entry without both coordinates is left out,
and one without both sizes has a null size, as today. `loadFromPrefs` loses its casts, and the rule about
`Number` in `guides/conventions/prefs.md` goes.

Ruled out: *`Map<String, Object>` as the value type*, because the checks then stay a layer above the file.

### C6. `RecentDocumentsManager.add` and `remove` make the path absolute

Both take a parameter named `absolutePath` and only normalize it, and each caller must call `toAbsolutePath`
first (`ui/component/MainFrame.java:956`, `:1029`). Both do it themselves, and the callers stop.

Ruled out: *a type for an absolute path*, because `Path.toAbsolutePath` is total.

### C7. `INSTRUMENT` is a `PrefsKey<MidiProgram>`

**Decision:** `INSTRUMENT` is a `PrefsKey<MidiProgram>` with the default `new MidiProgram(0)` and the
MIDI-program kind of C1. `MidiController.programFor` takes a `MidiProgram`, reads the default with
`Prefs.getDefault(PrefsKey.INSTRUMENT)`, and loses its `MidiProgram.isValid` branch.
`InstrumentState.Loaded.programFor` takes a `MidiProgram` in place of `int storedNumber`. The `Transform` in
`PreferencesDialog.showLoaded` writes `programs.get(index)` without `.number()`.

`MidiProgram` rejects a number outside its range (`midi/MidiProgram.java`), and `MidiController.programFor`
takes an `int` and checks it again (`ui/playback/MidiController.java:209-216`). The kind of the key decodes to
a `MidiProgram`, and `programFor` takes one. It still answers the default for an instrument that the loaded
soundbank does not have. `PreferencesDialog` (`ui/dialog/PreferencesDialog.java:534-539`) binds the typed
property.

Retired: the `MidiProgram.isValid` branch of `programFor`.

Ruled out: *an `int` key*, by that second check.

### C8. `DocumentFonts.defaultFont` is deleted for `FontKey.builtInFont`

It is a function of the key alone and only forwards (`font/DocumentFonts.java:70-72`). `builtInFont()` is
public, and `ViewIO`, `FontSettingRow`, the three song settings tabs, `DocumentFonts` and the tests call it.

Ruled out: *both stay*, because they are two names for one value.

### C9. `PrefsLocation.oldPropsFile` is a `Path`

It is the one `File` beside two `Path` (`prefs/PrefsLocation.java`). `PrefsUpgrade.apply` takes the `Path`.

### C10. Two removed keys join `PrefsUpgrade.OBSOLETE_KEYS`: `control` and `messagesPanelVisible`

`user-defaults.json` held both once, and neither is a key now nor in the list
(`prefs/PrefsUpgrade.java:51-57`; query: the keys of every revision of `user-defaults.json` in `git log --all`,
less the current keys and the list, leaves these two).

### C11. Stays: a key that no `PrefsKey` names remains in `prefs.json`

`writeToFile` writes the whole store (`prefs/PrefsStore.java:326-327`), so an older version keeps the
preferences of a newer one. With C2 they are kept exactly as read.

Ruled out: *the store drops an unknown key*, by that loss.

### C12. Stays: the other guards and `@Nullable`

- `PrefsLocation.defaultOverrides` is `@Nullable`: a per-user run has no such file. The check for it, the
  blank check on the system property, and the two `Files.exists` checks with their catches in the load stay,
  at a file boundary.
- The `property != null` check of `PrefsStore.save` stays: a key can have no view.
- The `@Nullable` result of the search for a choice constant stays, inside the choice kind: a file can name no
  constant.
- `SliderStep.label` and `labels` are `@Nullable`: a notch can be unmarked.
- `SongFormat.of` is `@Nullable`: a file can have any extension.
- The guards of `PrefsUpgrade` (`metric` present, key removed, old file present, delete failed) and of
  `RecentDocumentsManager.forgetMissingFiles` (write only on a change) stay.
- The guards of `FileUtils.replaceContent` and `replaceTarget` stay: each answers a state of the file system.
- `DocumentFonts.stating` falls back for a role that a file does not state.

### C13. Stays: no new type for these values

**Decision:** No new type for any of these.

- `ReferenceInk` keeps two `double` with the `Ss` suffix, which `guides/conventions/spatial-units.md:35`
  allows. An `Ss` for each would not stop a swap of the two.
- `MESSAGES_PANEL_WIDTH` is a whole number: it is a width of the Swing split pane, not a pixel unit of the
  score (`ui/component/MainFrame.java:623-664`).
- `MAX_SIZE` of the recent documents is applied by `add` alone; a longer list in an edited file is shown until
  the next `add`.
- The face names and file names of `SourceSans3Font`, and `LengthUnit.toInches` and `fromInches`, have no call
  that can transpose two of them.
