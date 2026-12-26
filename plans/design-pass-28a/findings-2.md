# Design Pass 28a — Step 2: Class design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`, `guides/`, `plans/` or
`specs/`.

## Decisions

### D1. The channel that reports a preference change, and whether `Prefs` is an object

**Decision:** Structure A. In addition: the observers of one key run in the order in which they registered, which is a promise of `PrefsStore`; at the registration in `PlaybackController.initialize`, a comment states why it must stay ahead of any dialog's observation of `INSTRUMENT` (or the sample of the Preferences dialog is played before the sequence is replaced); `PrefsTest.testTheApplicationIsToldOfAChangeBeforeTheViewsOfItsKey` is deleted; `ScoreViewController` and `PlaybackController.PrefsListener` are process listeners, so each owns a process-lifetime `Bindings`, as `AppearanceManager.PROCESS_BINDINGS` does; the three handlers of the notification are deleted with it.

`Prefs.save` reports one change through two channels: it posts `PrefsDidChangeNotification` on the message
bus, and then notifies the `ViewProperty` of the key (`prefs/Prefs.java:378-381`). Three classes subscribe to
the notification: `PlaybackController.PrefsListener` (`ui/playback/PlaybackController.java:129`),
`UIAction.prefsDidChange` (`ui/action/UIAction.java:549`) and `ScoreViewController.prefsDidChange`
(`ui/component/ScoreViewController.java:271`). One class follows a preference through the property
instead: `AppearanceManager.init` (`ui/AppearanceManager.java:60`). The entry **→ Pass 28e** in
`plans/design-pass-register/carry-forward.md` removes the static bus, so a class that still posts must be an
object that holds the `MessageCenter`.

**Structure A — the property is the only channel, and `Prefs` stays static.**

- `PrefsDidChangeNotification` is deleted. Each of the three subscribers observes the property of each key
  that it reacts to, through a `Bindings` that it owns, as `AppearanceManager` does:
  `PrefsListener` observes `PLAYBACK_VOLUME` and the four keys of `CHOSEN_SETTINGS_KEYS`
  (`ui/playback/PlaybackController.java:229`), `UIAction` observes `PLAY_WITH_REPEATS` when it has
  `Flag.DISABLE_WHEN_PLAYBACK_BLOCKED` and ends the observation in `endSubscription`, and
  `ScoreViewController` observes `PAGE_SIZE`.
- A new type `prefs/PrefsStore` is built from a `PrefsLocation`. It holds the defaults, the stored values, the
  file, the load with its `PrefsUpgrade`, and the one `ViewProperty` of each key. It posts nothing.
- `Prefs` holds the one `PrefsStore` of the process, built from `PrefsLocation.resolve()`, and its static
  methods pass each call to it, in the form that `guides/conventions/singletons.md` gives. A test builds its
  own `PrefsStore` over a folder of its own.
- `prefs.md` loses the rule about the notification (`guides/conventions/prefs.md:16`), and `CLAUDE.md:66`
  loses the name.

Pros: one channel for one event. No handler filters by key. `Prefs` leaves the list of static senders of
pass 28e with no constructor to change.

Cons:

1. The review of pass 29 made `save` post the notification before it notifies the views (commit `76910ee48`,
   "Tell the application about a preference change before the views"). One key has a reader on each side:
   for `INSTRUMENT`, `PrefsListener` replaces the sequence that plays
   (`ui/playback/PlaybackController.java:138`, `applyPrefsDuringPlayback`), and the Preferences dialog plays
   a sample (`ui/dialog/PreferencesDialog.java:545`, `previewChangedInstrument`). In A both are observers of
   one `ViewProperty`, which runs them in the order of registration (`binding/Observers.java`,
   `notifyObservers`). `PlaybackController.initialize` registers at start-up
   (`ui/playback/PlaybackController.java:118`), before a dialog exists, so the order of today holds, but by
   the order of construction and by no type. `PrefsTest.testTheApplicationIsToldOfAChangeBeforeTheViewsOfItsKey`
   (`src/test/java/songscribe/prefs/PrefsTest.java:198`) has no subject and is deleted.

**Structure B — the notification stays, and `Prefs` is an object.**

- `SongScribe.main` builds `new Prefs(PrefsLocation, MessageCenter)` and hands it to `MainFrame`, which hands
  it on. There is no `PrefsStore`: a test builds a `Prefs` over a folder of its own.
- Every static reader takes the instance, or the value, from what builds it.

Pros: the order of the two channels stays inside `save`. `UIAction` does not change.

Cons:

1. Four readers are static and have no constructor to take the instance through:
   `AppearanceManager.PREFERENCE` (`ui/AppearanceManager.java:49`), `MidiController.chosenProgram` and
   `applyVolumeFromPrefs` (`ui/playback/MidiController.java:199`, `:403`), `PlaybackController.chosenSettings`
   (`ui/playback/PlaybackController.java:239`) and `PageModel.getSize` (`layout/PageModel.java:85`). Whether
   the first three are objects is the decision of rows 26f3, 26f10 and 26f11, which no pass has taken. Until
   then `Prefs` needs a static holder of the instance, which is the static sender that pass 28e removes.
2. Two channels stay for one event. A reader can subscribe to the notification for a key that a property
   carries, and only `guides/conventions/prefs.md:16` speaks against it.

Ruled out: a static `Prefs` that posts on a static bus, by the entry **→ Pass 28e**.

### D2. The holder of the recent documents, and how a change of them is reported

**Decision:** Structure A: no `paths`, no `INSTANCE`, no constructor and no static initializer, and `RecentDocumentsDidChangeNotification` is deleted. The removal of missing files is the static method `forgetMissingFiles()`, called once in `MainFrame.main` before `SongScribe.buildMainWindow()`. Only this class names `PrefsKey.RECENT_FILES`: it holds one private property of the list as paths, converted from the stored strings, through which `getRecents`, `add`, `remove`, `clear` and `forgetMissingFiles` read and write; a static method exposes it as an `ObservableValue<List<Path>>`, and `MenuController` observes that through a process `Bindings`.

`RecentDocumentsManager` keeps the list in its field `paths` (`prefs/RecentDocumentsManager.java:38`) and
in the preference `RECENT_FILES`, and `persist` (`:97`) copies the first to the second in each of four
methods. `add`, `remove` and `clear` post `RecentDocumentsDidChangeNotification` (`:80`, `:88`, `:94`), and
`MenuController.recentDocumentsDidChange` (`ui/menu/MenuController.java:173`) is its one subscriber. The
callers are `MainFrame` (`ui/component/MainFrame.java:275`, `:960`, `:962`, `:1028`), `ClearRecentsAction`
(`ui/action/ClearRecentsAction.java:44`), `MenuController` (`:150`) and the e2e helper `AppDriver` (`:866`).

**Structure A — the preference is the only holder, and its property is the only report.**

- The class has no `paths`, no `INSTANCE`, no constructor and no static initializer. It alone names
  `PrefsKey.RECENT_FILES`, and holds one private property of the list as paths, converted from the stored
  strings. `getRecents`, `add`, `remove`, `clear` and `forgetMissingFiles` read and write through it, so the
  stored form and the conversion have one owner.
- The removal of files that are missing is the static method `forgetMissingFiles()`, called once in
  `MainFrame.main` before `SongScribe.buildMainWindow()` (`ui/component/MainFrame.java:273`), so missing
  files are removed once at launch, as today. In a static initializer the write would notify observers
  inside whichever call first touches the class: today `MenuController.rebuildOpenRecentMenu` (`:150`),
  after its `openRecentMenu.removeAll()`.
- A static method exposes the property as an `ObservableValue<List<Path>>`, `MenuController` observes it
  through a process `Bindings`, and `RecentDocumentsDidChangeNotification` is deleted.

Pros: one holder. The class leaves the list of static senders of pass 28e.

Cons: No real downside.

**Structure B — the list and the notification stay, and the class is an object.**

- `SongScribe.main` builds it with the `MessageCenter`, and its readers take the instance.

Cons:

1. `ClearRecentsAction` is built by the static `Actions` (`ui/action/Actions.java:306`), which has no
   instance to hand on until row 24j decides whether `Actions` is an object.
2. Two holders of one list stay, and a new method that changes `paths` without `persist` leaves them
   different.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. `PrefsKey` owns the type of the value of its preference

The reader names the type today: `Prefs.getInt`, `getBoolean`, `getString`, `getStringList`, `getMap`, and the
class argument of `getChoice` and `choiceProperty`. Every key is read under one type at all of its call
sites (query: `ide_find_references` on `songscribe.prefs.Prefs`, 139 references; no key appears under two
getters, and each choice key appears with one class). Step 3 decides the form.

Ruled out:

- *The reader names the type.* `Prefs.getInt(PrefsKey.FIRST_RUN)` and
  `Prefs.getChoice(PrefsKey.APPEARANCE, PageModel.Size.class)` compile; the first throws
  `ClassCastException`, and the second answers the default or throws `IllegalStateException`
  (`prefs/Prefs.java:185-188`). The load cannot leave out a value of the wrong kind from a file that was edited
  by hand, which the record's *Findings claimed* requires.
- *A table in `Prefs` from key to type.* A new constant can lack its row, which is the fault that
  `guides/conventions/prefs.md:9` states for the defaults files.

### C2. `SystemPrefsKey` dissolves into `FontKey`

The built-in font of a role is held by four things: the sixteen constants of `prefs/SystemPrefsKey`,
`src/main/resources/conf/system-defaults.json`, the two key fields of each `font/FontKey` constant
(`font/FontKey.java:26-52`), and `Prefs`, which merges the file into its defaults, keeps `systemDefaultKeys`,
logs an overlap, and removes the keys again when it writes (`prefs/Prefs.java:107-118`, `:404`). The only
reader is `DocumentFonts.defaultFont` (`font/DocumentFonts.java:96-100`; query: `ide_find_references` on
`songscribe.prefs.SystemPrefsKey`, with `FontKey.java` excluded: three references, all in `Prefs`). These
are not preferences: *A new song starts with the built-in fonts. The user has no preference for them*
(`plans/design-pass-register/settled-promises.md:202`).

- Each `FontKey` constant states its built-in name and size, and `DocumentFonts.defaultFont` reads them from
  the key.
- Deleted: `SystemPrefsKey`, `system-defaults.json`, `Prefs.getDefaultString`,
  `Prefs.getDefaultInt(SystemPrefsKey)`, `Prefs.getDefault(SystemPrefsKey)`, `SYSTEM_DEFAULTS_RESOURCE`,
  `systemDefaultKeys` with the overlap check and the removal in `writeToFile`, and the third parameter of
  `PrefsUpgrade`.
- The sixteen JSON names join `PrefsUpgrade.OBSOLETE_KEYS`, because a `prefs.json` written before commit
  `9e38eaf57` holds them and `PrefsUpgrade.apply` removes them today (`prefs/PrefsUpgrade.java:92`).
- `guides/conventions/prefs.md` loses each sentence about `SystemPrefsKey` and `system-defaults.json`
  (`:8`, `:9`, `:29`), `CLAUDE.md:66` loses the file name, and `specs/184-pagination.md:236` and `:247`
  name a `FontKey` constant with its built-in font.

Ruled out: *the file and the enum stay.* A `SystemPrefsKey` with no entry in the file throws
`IllegalArgumentException` from `Prefs.lookupDefault` at the first new song, and nothing in the build checks
it (`guides/conventions/prefs.md:9`).

### C3. `FileExtensions` dissolves into `SongFormat`

`io/SongFormat` is the type of a file format and its extensions (`io/SongFormat.java:36-49`), and
`FileExtensions` holds the three strings that it is built from. Besides `SongFormat`, two places read
`FileExtensions`: `MainFrame.chooseFileAndWrite` (`ui/component/MainFrame.java:1017`) and the e2e test
`SaveFileTest` (`src/test/java/songscribe/e2e/SaveFileTest.java:344`) (query: `ide_find_references` on
`songscribe.FileExtensions`, 8 references).

- The three strings are the constructor arguments of the `SongFormat` constants, and `FileExtensions` is
  deleted.
- `SongFormat` answers the format that a save writes and the extension that a saved file gets, and
  `MainFrame.chooseFileAndWrite` and `SaveFileTest` read them from it.

Ruled out: *`FileExtensions` stays.* `MainFrame.java:1017` names the extension of a saved file apart from
`SongFormat.isSaveFormat`, so a change of the save format in `SongFormat` leaves the Save dialog with the
old extension.

### C4. `DocumentFonts` answers a drawing font through `getFont(FontKey)` only

`getTitleFont`, `getSubtitleFont`, `getLyricsFont`, `getAnnotationFont`, `getFootnoteFont` and
`getBanglaFont` (`font/DocumentFonts.java:61-86`) each return `getFont` of one constant. The call sites use
both spellings: `SongSettingsController.java:78-79` calls `getFont(FontKey.LYRICS)`, and
`layout/OpeningNoteOffsetLimits.java:49` calls `getLyricsFont()` (query: `ide_search_text`, regex
`\.(getTitleFont|getSubtitleFont|getLyricsFont|getAnnotationFont|getFootnoteFont|getBanglaFont|attributionFonts|getFont\(FontKey)\b`
over `src/**`: 21 matches).

- The six methods are deleted, and each caller calls `getFont` with the constant.
- `attributionFonts()` stays, because it builds an `AttributionFonts` from two roles.

Ruled out: *the six methods stay.* A role added to `FontKey` has `getFont` and no method of its own, as
`specs/184-pagination.md:236` and `:247` plan for two roles, so the two spellings stop being equal in reach.

### C5. Dead: `PrefsKey.ALL` and `Prefs.resetAll`

**Decision:** As written, and the last bullet is unconditional: the `ALL` branches, the comment and the Javadoc it names go with D1, which deletes the three handlers and the notification.

`Prefs.resetAll` (`prefs/Prefs.java:304`) is the only producer of `PrefsKey.ALL` (query: `ide_search_text`,
regex `PrefsKey\.(…|ALL)\b` over `src/**`: `Prefs.java:306` and `:385`, and the three handlers), and its
only caller is `PrefsTest.testResetAllNotifiesEveryView` (query: `ide_find_references` on
`songscribe.prefs.Prefs`: `src/test/java/songscribe/prefs/PrefsTest.java:136`).

- Deleted: `Prefs.resetAll`, `PrefsKey.ALL`, the branch for it in `Prefs.notifyProperties`, the test, the
  last paragraph of the class Javadoc of `Prefs`, the sentence on `ALL` in the Javadoc of `PrefsKey`, and the
  exception for it in `guides/conventions/prefs.md:9`.
- Also the `ALL` branches of the three handlers, the comment in
  `ScoreViewController.prefsDidChange` that names `resetAll()`, and the Javadoc of
  `PrefsDidChangeNotification.getKey`.

### C6. Dead: five preferences that nothing reads

`EXPORT_DPI`, `IMAGE_EXPORT_FILTER`, `SHOW_TIPS` and `TIP_INDEX` are referenced only by
`PrefsUpgrade.MIGRATION_MAP`, and `LAST_SEEN_WHATS_NEW_VERSION` only by `PrefsUpgrade.importOldProps`
(`prefs/PrefsUpgrade.java:63-68`, `:148`; query: `ide_search_text`, regex
`PrefsKey\.(EXPORT_DPI|IMAGE_EXPORT_FILTER|LAST_SEEN_WHATS_NEW_VERSION|SHOW_TIPS|TIP_INDEX|ALL)\b` over
`src/**`: no other match). The upgrade writes them and no code reads them.

- Deleted: the five constants, their entries in `user-defaults.json`, their four entries in
  `MIGRATION_MAP`, and `highestWhatsNewVersion` with `WHATS_NEW_PREFIX` and its use in `importOldProps`.
- The five JSON names join `PrefsUpgrade.OBSOLETE_KEYS`, as *Removing a preference* in
  `guides/conventions/prefs.md` states.

### C7. Dead: `Prefs.put(PrefsKey, String)`, and `Prefs.getString` as a public member

`put(PrefsKey, String)` has no production caller (query: `ide_find_references` on
`songscribe.prefs.Prefs#put(PrefsKey, String)`, scope `project_production_files`: 0). `getString` has one,
`Prefs.getChoice` (same query on `#getString(PrefsKey)`: `prefs/Prefs.java:173`).

- `put(PrefsKey, String)` is deleted. A test that needs a stored value that names no constant writes it into
  the file of the store that it builds.
- `getString` is private.

### C8. Dead: `LengthUnit.labelKey`

`LengthUnit.labelKey()` has no caller (query: `ide_find_references` on
`songscribe.util.LengthUnit#labelKey()`: 0), and `Strings.LABEL_UNIT_INCHES` and `Strings.LABEL_UNIT_CM`
are read only by the two constants (query: `ide_search_text`, regex `LABEL_UNIT_(INCHES|CM)` over `src/**`:
`util/LengthUnit.java:37`, `:38`). The radio buttons of the Preferences dialog have their own labels
(`ui/dialog/PreferencesDialog.java:203-206`).

- Deleted: `labelKey()`, the field `labelKey`, the second constructor parameter, and the two `Strings`
  constants with their entries, as `guides/conventions/strings.md` states.

### C9. Stays: `LengthUnit` in `util`, with `toInches` and `fromInches`

Its Javadoc keeps the conversions for page setup and forbids their removal (`util/LengthUnit.java:32-33`).

Ruled out: *a move to the package of its reader*, because no reader exists that would name the package.

### C10. Stays: `SliderStep` as a subtype of `PrefsValue`, in `prefs`

Its three implementers are preference enums (`midi/PlaybackTempo.java:29`,
`midi/PlaybackNoteDuration.java:37`, `ui/playback/PlaybackVolume.java:36`), and its one reader is
`PreferencesDialog` (`ui/dialog/PreferencesDialog.java:319-367`).

Ruled out: *a `SliderStep` apart from `PrefsValue`, beside `TickSlider` in `ui`*, because the two enums of
`midi` would then implement a type of `ui`.

### C11. Stays: the other types

- **`PrefsValue`, `StartupAction`, `PrefsLocation`, `PrefsUpgrade` and `JsonValues`** are each one concept
  with one type. `PrefsUpgrade` takes the maps of the store and no singleton, so it serves the store of
  either structure of D1.
- **`DocumentFonts` keeps the stated font and the drawing font of each role**, as the record's *Findings
  claimed* describes them, and `FontKey`, `ReferenceInk` and `SourceSans3Font` are each one concept with one
  type.
- **Not abstracted:** no interface over the store, because one implementation exists, and no notification
  type that carries the new value, because an observer reads the value from the property.
