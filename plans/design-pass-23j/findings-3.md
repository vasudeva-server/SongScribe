# Design Pass 23j — Step 3 Findings: Unrepresentable States and Placement

**Guards retired: 0, `@Nullable` among them: 0. Types introduced to carry a runtime check: 0.** C1
retires one precondition that no code checks. C5 makes one rule that only a guide carries hold by
construction, with no new type.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. The filters and the title of the Open window move into `PlatformFileDialog`

**Decision:** as the structure below states. The "all supported" filter is built by the one builder of
C4: the name `Strings.FILTER_ALL_SUPPORTED` and the extensions of C3.

**Structure.** `MainFrame.openFilters` and the argument `Strings.DIALOG_OPEN_TITLE` move into
`PlatformFileDialog`, and `showOpenDialog` has no `title` and no `filters` parameter. It builds the
"all supported" filter in a local, adds it first, adds one filter for each `SongFormat` in
declaration order, and selects the local. The `@param filters` clause and `filters[0]` go.

**Evidence.** Step 2 decided the move (`findings-2.md`, C1). The precondition "at least one" is
stated at `PlatformFileDialog.java:41` and read unchecked at `PlatformFileDialog.java:58`.

### C2. `SongFormat` owns the name of each format in a file window

**Decision:** an instance method of `SongFormat` returns `Strings.get(switch (this) { case MUSICXML ->
Strings.FILTER_MUSICXML; case LEGACY -> Strings.FILTER_SONGSCRIBE; })`, the name without extensions.
The constructor of `SongFormat` does not change, and no constant holds a key. The `switch` of
`MainFrame.openFilters` goes.

**Structure.** `SongFormat` gets a method that returns the localized name of the format
(`Strings.FILTER_MUSICXML` for `MUSICXML`, `Strings.FILTER_SONGSCRIBE` for `LEGACY`), by an
exhaustive `switch`, the form of `MonthStyle.java:35`. A key held by each constant is ruled out: a key
is a `String`, and the constructor is `SongFormat(String... extensions)` (`SongFormat.java:42`), so
`LEGACY("mssw")` would compile with `"mssw"` as the key and no extension.

**Evidence.** The name is a function of the value of `SongFormat` alone, and it is decided in two
places: the `switch` in `MainFrame.openFilters`, and the literal `Strings.FILTER_MUSICXML` at
`PlatformFileDialog.java:76`. Domain types already give their own labels through `Strings`
(`MonthStyle.java:35`, `CreditForm.java:46`).

**The other structure.** A private `switch` over `SongFormat` in `PlatformFileDialog`, used for both
windows. It is exhaustive, so the compiler checks it. It is not taken because the operation then
stands outside the one type that its value comes from.

### C3. `SongFormat` owns the list of every extension that the app opens

**Decision:** a static method of `SongFormat` returns the extensions of all formats in declaration
order. The "all supported" filter of C1, built by the builder of C4, reads it.

**Structure.** A static method of `SongFormat` returns the extensions of all the formats, in
declaration order. The "all supported" filter of C1 reads it.

**Evidence.** `MainFrame.openFilters` derives it from `SongFormat.values()` and
`SongFormat.extensions()`, and from nothing else.

**The other structure, and its con.** The stream moves into `PlatformFileDialog` with the rest. The
list is statable with no caller, so *Extraction* in `design.md` places it on `SongFormat`; and it is
written a second time by hand at `strings.properties:418`, which C4 makes a reader of this method.

### C4. The Save As filter takes its name from the format that a save writes

**Decision:** `SongFormat.saveFormat()` returns `SAVE_FORMAT`. In `strings.properties`,
`filter.all.supported = All supported files`, `filter.musicxml = SongScribe MusicXML files`,
`filter.songscribe = Legacy SongScribe files`, and one new pattern for the description of a filter,
name then extensions: `filter.description = {0} ({1})`. One private method of `PlatformFileDialog`
takes a name and a `List<String>` of extensions, and builds the `FileNameExtensionFilter` whose
description is that pattern over the name and the extensions written `*.ext`, comma-separated. It
builds every filter of both windows: "all supported" (C1, C3), one for each format (the name of C2,
`format.extensions()`), and Save As (the name of `SongFormat.saveFormat()` by C2, and the one
extension `savedExtension()`). The Open labels keep their text. The Save As label becomes
`SongScribe MusicXML files (*.musicxml)`.

**Structure.** `SongFormat` gets `saveFormat()`, which returns `SAVE_FORMAT`. `showSaveDialog` takes
the name of the filter from `saveFormat()` (C2) and its one extension from `savedExtension()`, as
now. The Open and Save As filters are built by one private method of `PlatformFileDialog` that takes a
name and a list of extensions, and that writes the extensions into the label.

**Evidence.** `PlatformFileDialog.java:75-78` pairs the literal `FILTER_MUSICXML` with
`SongFormat.savedExtension()`, and `SongFormat.SAVE_FORMAT` is private. A defect: the name of that
filter is `SongScribe MusicXML files (*.musicxml, *.xml)` (`strings.properties:419`), so the Save As
window names `*.xml` beside the one extension `musicxml`. The three filter strings
(`strings.properties:418-420`) each repeat by hand the extensions that `SongFormat` owns
(`SongFormat.java:35-36`), so a change of an extension leaves a label wrong with no error.

**The other structure, and its con.** The literal stays. A change of `SAVE_FORMAT` then gives a Save
As window that names one format beside the extension of another.

### C5. `PlatformFileDialog` holds the open requests while its window is up

**Decision:** `showOpenDialog(MainFrame)` and `showSaveDialog(MainFrame, String)`, each showing its
window inside `mainFrame.holdOpenRequests(...)`. `MainFrame` gets
`public <T extends @Nullable Object> T holdOpenRequests(Supplier<T>)`, which passes to
`openRequests.holdWhile`. The two `openRequests.holdWhile` wrappers in `MainFrame` go. The guide rule
and the Javadoc of `OpenRequests.holdWhile` say that a native file dialog is shown only through
`PlatformFileDialog`.

**Structure.** `showOpenDialog` and `showSaveDialog` take the owner as `MainFrame`, and each shows its
window inside `mainFrame.holdOpenRequests(...)`, a new method of `MainFrame` that passes its
`Supplier` to `openRequests.holdWhile`. The two calls in `MainFrame` no longer wrap themselves. The
rule of `guides/subsystems/song-files.md` then says that a native file dialog is shown only through
`PlatformFileDialog`. `OpenRequests` does not change. The Open window keeps the one parameter that
step 2 gave it, the owner.

**Evidence.** `OpenRequests.holdWhile` states "Show each native file dialog through this method".
Both methods of `PlatformFileDialog` are public and static, and the rule holds only because each
caller wraps the call (`MainFrame.showOpenDialog`, `MainFrame.chooseFileAndWrite`).

**The other structures, and their cons.**

- The wrapping stays in `MainFrame`. A third call of `PlatformFileDialog` without `holdWhile`
  compiles, and a file that the system then asks for replaces the song that the window is about.
- The methods take an `OpenRequests` beside the owner. `OpenRequests` becomes public for this one
  parameter, and `showOpenDialog` then takes more than the owner, against the **Decision:** of
  `findings-2.md`, C1.

### C6. `FileDialogStateStore.get` declares what FlatLaf passes and takes

**Structure.** `public @Nullable String get(String key, @Nullable String def)`. The body stays.

**Evidence.** A defect of the declaration. `SystemFileChooser.getCurrentDirectory` calls
`store.get(key, null)` and tests the result for null. `FileDialogStateStore.java:35` declares both as
non-null in a `@NullMarked` package.

### C7. `PrefsKey.FILE_DIALOG_STATE` stays a map of text to text

**Structure.** No change of the form.

**Reason.** `SystemFileChooser.StateStore` is a map of text to text in which null removes an entry.
A map holds "nothing stored" as a missing entry.

**The other structure, and its cons.** One text preference for the folder. `PrefsKey` would need a
value that means "no folder" (`""` as a sentinel, or a new kind for an absent value), and the store
would ignore `key`, so a second key, which `SystemFileChooser.setStateStoreID` or a later FlatLaf can
bring, overwrites the folder.

### C8. One kind of preference value decodes every map

**Decision:** `record MapKind<V>(ValueKind<V> values) implements ValueKind<Map<String, V>>` over a new
kind for one text and a new kind for one `DialogGeometry` (the body of `decodeGeometry` and
`encodeGeometry`, with `X`, `Y`, `WIDTH`, `HEIGHT`, `NUMBER`). The kind for one text decodes a JSON
string primitive only, and answers null for a number or a boolean, as `TextMapKind.decode` does.

**Structure.** `PrefsKey` gets `record MapKind<V>(ValueKind<V> values) implements
ValueKind<Map<String, V>>`: a value that is not an object is no map, an entry that `values` cannot
decode is left out, and the result is immutable. `TextMapKind` and `DialogGeometriesKind` are
replaced by `MapKind` over a kind for one text and a kind for one `DialogGeometry`. What is stored
and what is read do not change.

**Evidence.** A duplication. `PrefsKey.TextMapKind` (`PrefsKey.java:301`) and
`PrefsKey.DialogGeometriesKind` repeat the object check, the loop that leaves out a bad entry,
`Map.copyOf` and the encoding of each entry.

**The other structure, and its con.** Two kinds. A change of how a damaged map is read must be made
in both, and one that is made in one only gives the two preferences different behavior.

### C9. What stays: the two `!= APPROVE_OPTION` returns and the two `@Nullable` results

`showOpenDialog` and `showSaveDialog` return null when the user cancels
(`PlatformFileDialog.java:60-62` and `:82-84`). The result is honestly partial, and
`MainFrame.showOpenDialog` and `MainFrame.chooseFileAndWrite` each branch on it.

### C10. What stays: the two null branches of `FileDialogStateStore`

`value != null ? value : def` in `get` answers a key with no entry, which is so before the first
approval. `value == null` in `put` removes the entry: `SystemFileChooser.showDialogImpl` passes null
when it has no current directory, and the interface states that null removes. The `@Nullable` on
`value` stays.

### C11. What stays: the checks on the stored map

The check for a JSON object and the omission of an entry that is not of the kind, in the kind of C8,
read `prefs.json`, which the user or a damaged write can change.

### C12. What stays: `newChooser` reads the current directory

`PlatformFileDialog.java:89-98` is the one place that builds a `SystemFileChooser`, and it is private.
The read keeps FlatLaf from reading `Prefs` off the event thread, and the comment states why.
