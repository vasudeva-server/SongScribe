# Findings — pass 28e, step 2: class design

Paths are relative to `src/main/java/songscribe/` unless they start with another root.

## Decisions

### D1. How a `Song` reaches the bus

**Decision:** neither A nor B as written: B, with the listener required when the song opens, so no song that is open for editing exists without it.

- `dom/EditRecorder` is renamed `EditListener`, the one listener of a song's edits, with one method for each outcome of `EditSession.deliver`: `refused()`, `replayed(Song, MutationBatch)`, `edited(DeliveredEdit, ChangeReport, @Nullable OpName)`.
- `EditSession(Song, EditListener)` holds it in a final field, and `deliver` calls it where it posts and records now. `dom` names no `MessageCenter`.
- The blank song is `Song(LineWidth, EditListener)`.
- `SongLoad.run` keeps its signature and no longer opens the song. `LoadedSong` exposes `report()`, `lineWidth()` and `Song openForEditing(EditListener)`, and no `song()`. `Song.openForEditing(EditListener)` stays package-private with its present precondition.
- `Song.recorder`, `Song.recordEditsWith` and `Song.record` are deleted.
- The invariant "the song is open for editing…" (`dom/SongLoad.java:78-79`) moves to `LoadedSong.openForEditing`.
- `UndoHistory(ChangeReport loadReport, MessageCenter)` implements `EditListener`. It posts `EditWasRefusedNotification`, `EditWasReplayedNotification` and `SongWasEditedNotification`, then records, in the present order (`dom/EditSession.java:214-216`), and makes its own three posts.
- `SongDocument(LoadedSong, @Nullable File, MessageCenter)` builds the history from `loaded.report()`, then `song = loaded.openForEditing(undoHistory)`. `SongDocument.blank(MessageCenter)` builds the history, then `new Song(width, undoHistory)`.
- `ScoreView.openFile` checks `loaded.lineWidth()` before it builds the document.
- `io`, `SongLoad` and `SongFileLoader` take no bus.
- This supersedes the line of the record that the instance reaches `EditSession` through `Song`.

`dom/EditSession` posts three notifications (`dom/EditSession.java:189`, `:207`, `:212`) and then
calls `song.record` (`:216`), which reaches the `EditRecorder` that `UndoHistory` installed
(`undo/UndoHistory.java:104`, `dom/Song.java:614-626`). `Song` builds its `EditSession` in two
places: the public constructor (`dom/Song.java:105`) and `openForEditing` (`:135`), which
`SongLoad.run` calls (`dom/SongLoad.java:108`). `ide_find_references` on `SongLoad#run` gives two
production callers, `io/musicxml/SongMapper.java:41` and `io/LegacySongLoader.java:64`;
`SongFileLoader#load` has one, `ui/component/ScoreView.java:272`. The production songs are built at
`ui/component/SongDocument.java:78` and through that load, and each goes into a `SongDocument`
(`ScoreView.java:283`) before any edit.

- **A. The song takes the bus when it is built.** `Song(LineWidth, MessageCenter)`;
  `SongLoad.run(storedLayout, offsetLimits, messageCenter, build)` hands it to `openForEditing`;
  `SongMapper.map`, `MusicXmlReader.read`, `LegacySongLoader.read` and `SongFileLoader.load` each
  take it and hand it on; `SongDocument.blank(messageCenter)`; `EditSession(Song, MessageCenter)`;
  `UndoHistory(song, loadReport, messageCenter)` for its own three posts (`:122`, `:168`, `:215`).
  - Pro: no open song exists without its bus, so no edit can go unannounced.
  - Con: the readers of `io` take a `MessageCenter` that none of them uses, only to pass it to
    `SongLoad.run`: `io/musicxml/SongMapper.java:41`, `io/LegacySongLoader.java:64` and the
    methods above them up to `SongFileLoader.load`. Code that builds a song only to write it
    (`src/test/java/songscribe/io/SongFileWriterTest.java:188`) must build a bus.
- **B. `dom` stops posting; the document's recorder announces.** `EditRecorder` becomes the one
  listener of a song's edits, with one method for each outcome that `EditSession.deliver` has:
  refused, replayed (`MutationBatch`), and edited (`DeliveredEdit`, `ChangeReport`,
  `@Nullable OpName`). `UndoHistory(song, loadReport, messageCenter)` implements it: it posts
  `EditWasRefusedNotification`, `EditWasReplayedNotification` and `SongWasEditedNotification`, in
  the order that `deliver` has now, and records after the last. `Song`, `EditSession`, `SongLoad`
  and `io` take no bus. `SongDocument(song, loadReport, file, messageCenter)` and
  `SongDocument.blank(messageCenter)`.
  - Pro: `dom` and `io` do not name `MessageCenter`; the order "post, then record"
    (`dom/EditSession.java:214-216`) is inside one class.
  - Con: a song with no recorder (`dom/Song.java:101`, `@Nullable EditRecorder recorder`) now
    announces nothing, where today it posts and only skips the undo record. The type still lets
    such a song be edited: the gap between `SongLoad.run` and `new SongDocument`
    (`ScoreView.java:272-283`) holds no edit today, and nothing prevents one.

Leaning A, because B widens what the "constructible before usable" field `recorder` gates.

### D2. How `VisibleDialogs` announces

**Decision:** B. `VisibleDialogs` holds a `ValueProperty<Dialogs>`, exposes it as `ObservableValue<Dialogs>`, and names no `MessageCenter`. `Membership.open` and `close` set the value; `ValueProperty.set` is silent on an equal value (`binding/ValueProperty.java:43-49`), so only the first open and the last close notify. `MainFrame` observes it in its constructor with its never-disposed bindings and posts `DialogVisibilityDidChangeNotification` with the new value; the value is set before the observer runs, so `any()` answers the new state in a handler. The `@effects` of `open` and `close` state the change of the value; the post is `MainFrame`'s.

`ui/VisibleDialogs` is a process singleton (`ui/VisibleDialogs.java:36`) that the static
`OptionDialogs.showOptionPane` (`ui/OptionDialogs.java:185`) and `BaseDialog`
(`ui/dialog/BaseDialog.java:91`) use. It posts at `:78` and `:100`. `RuntimeError.exit` shows an
alert through it (`error/RuntimeError.java:95`), at any time in the process, also before
`SongScribe.main` has built anything. The handlers are `MacNativeMenuController` (`:65`),
`PreviewFollower` (`:96`) and `UIAction`, through the sealed
`CommandAvailabilityDidChangeNotification`; `MainFrame.java:370` and `UIAction.java:550` read
`VisibleDialogs.any()`.

- **A. Install the bus once.** `VisibleDialogs.install(MessageCenter)`, called first in
  `SongScribe.main`; the singleton holds it in a field that is null until then.
  - Con: a fatal alert before the call, or in a process that never calls it, meets the null
    field inside the fatal-error path (`error/RuntimeError.java:95` → `OptionDialogs.java:185`).
    Each test class has its own `MessageCenter`, so a test of `VisibleDialogs`
    (`src/test/java/songscribe/ui/VisibleDialogsTest.java:44`) must replace the installed one,
    which is the process-wide swap that this pass deletes with `MessageCenter.setBus`.
- **B. The count is an observable value, and an object with the bus posts.** `VisibleDialogs`
  holds a `ValueProperty<Dialogs>` and exposes it as `ObservableValue<Dialogs>`, as
  `MidiController.instruments()` does (`ui/playback/MidiController.java:61`, `:165`);
  `Membership.open` and `close` set it and post nothing. `MainFrame`, which takes the
  `MessageCenter`, observes it with its `Bindings` and posts
  `DialogVisibilityDidChangeNotification` with the new value. `VisibleDialogs` names no
  `MessageCenter`. The enum `Dialogs` stays nested in the notification.
  - Pro: an alert before the window exists changes the count and tells nobody, and nobody
    exists to be told: every handler is built in or after `MainFrame` (`MainFrame.java:178`,
    `SongScribe.java:247`, `ui/action/Actions.java:132`).
  - Con: the `@effects` of `Membership.open` and `close` (`ui/VisibleDialogs.java:65-68`,
    `:86-89`) are kept by two classes, so a test of the notification builds the poster as well.

Leaning B.

### D3. How a text input announces that editing starts and ends

**Decision:** A. `BaseTextField(MessageCenter, Columns)`, `BaseTextArea(MessageCenter, Rows, Columns)`, `TextEditingFocusListener(MessageCenter)`, and the same for `NonBlankTextField`, `NumericTextField` and `LyricEditor`. Each dialog and dialog part that builds an input takes the `MessageCenter` in its constructor and hands it on, and a field initializer that builds an input moves into the constructor. The action that opens a dialog hands it the instance that the action was given. The hooks and the overrides in `LyricEditor` stay.

`BaseTextField` posts `TextEditingDidChangeNotification` on focus gained and lost
(`ui/component/BaseTextField.java:66`, `:74`), `BaseTextArea` through `TextEditingFocusListener`
(`ui/component/BaseTextArea.java:47`, `TextEditingFocusListener.java:38`, `:43`). `LyricEditor`
overrides both hooks (`ui/component/LyricEditor.java:431`, `:437`): a focus loss under an open
menu ends nothing, and `ENDED` is posted by `endEditing` (`:1076`). The inputs are built in field
initializers and constructors of dialog parts that take no `MainFrame`:
`ui/dialog/SongSettingsAttributionTab.java:83-85`, `SongSettingsTitleTab.java:83`, `:108`,
`SongSettingsDateInputRow.java:103`, `OtherValueDialog.java:49`,
`fontchooser/panes/FamilyPane.java:79`, `fontchooser/panes/PreviewPane.java:36`.

- **A. Each input takes the bus.** `BaseTextField(MessageCenter, Columns)`,
  `BaseTextArea(MessageCenter, Rows, Columns)`, `TextEditingFocusListener(MessageCenter)`, and
  the same for `NonBlankTextField`, `NumericTextField` and `LyricEditor`; each dialog part above
  takes the `MessageCenter` from its dialog and hands it on.
  - Pro: the hooks of `BaseTextField` and the overrides of `LyricEditor` stay as they are.
  - Con: `FontChooser(Bindings)`, `FamilyPane(Bindings)`, `PreviewPane()` and
    `SongSettingsDateInputRow(Bindings, …)` take a `MessageCenter` that they use only to build
    a field.
- **B. One watcher of the keyboard focus posts.** A new `TextEditingWatch`, built by `MainFrame`
  with the `MessageCenter`, listens to the `focusOwner` property of the
  `KeyboardFocusManager` and posts `ENDED` when the old owner is a `BaseTextField` or
  `BaseTextArea`, then `STARTED` when the new one is. The two inputs post nothing, the hooks
  `editingFocusGained` and `editingFocusLost` and `TextEditingFocusListener` are deleted, and
  `LyricEditor` takes the bus from `ScoreView` for its own `ENDED`.
  - Pro: no dialog part names the bus.
  - Con: `LyricEditor` extends `BaseTextField` and must not end on a focus loss under an open
    menu (`LyricEditor.java:437-443`), so the watcher must exclude it by type, and its `STARTED`
    still comes from the watcher while its `ENDED` comes from itself.

Leaning A.

### D4. How an object that holds the `MainFrame` or the `ScoreView` reaches the bus

**Decision:** A. Neither `MainFrame` nor `ScoreView` has an accessor for the bus. `UIAction(MainFrame, MessageCenter, ActionPresentation, AvailabilityRules)` keeps it in a field, for its subscription and for the dialogs of D3. `ScoreView` → `StaffPanel` → `LineComponent` → `LinePointer` by constructor.

`MainFrame` and `ScoreView` each take the `MessageCenter` in the constructor and keep it, because
each posts or subscribes itself (`MainFrame.java:172`, `ScoreView.java:226`, `:453`). Many
objects that post or subscribe already hold one of the two: every `UIAction`
(`ui/action/UIAction.java:309`, and each subclass that `jet_brains_type_hierarchy` lists), `AboutDialog`
(`ui/dialog/AboutDialog.java:106`), `PlaybackController` (`:84`), `PreviewElementManager` (`:121`),
`LintCalloutController` (`:56`), `ScoreViewRefresh` (`:84`), `InsertionPointMode` (`:127`),
`PreviewFollower` (`:64`), `ReportPanel` (`:131`), `StatusBar` (`:63`), and `LinePointer` through
its `LineComponent` (`ui/component/score/LinePointer.java:75`).

- **A. Every one takes the `MessageCenter` as a constructor parameter**, from what builds it.
  `Actions(MainFrame, MessageCenter)` and `PlaybackActions(MainFrame, MessageCenter)` hand it to
  each action, and each action's constructor hands it to `UIAction`. `ScoreView` hands it to
  `StaffPanel`, which hands it to `LineComponent`, which hands it to `LinePointer`. Neither
  `MainFrame` nor `ScoreView` has an accessor for it.
  - Pro: only an object that was handed the bus can post or subscribe.
  - Con: `StaffPanel` and `LineComponent` take a `MessageCenter` that they use only to build
    what is below them (`ui/component/score/StaffPanel.java:65`, `LineComponent.java:100`).
- **B. `MainFrame.messageCenter()` and `ScoreView.messageCenter()`.** An object that holds one
  of the two reads the bus from it; only an object that holds neither (`EntryState`,
  `ClipboardManager`, `ActivationGate`, `LastInsertion`, `GraceEntry`, `ActionReflector`,
  `ModeCycleButton`) takes a parameter. This is how an action reaches the score view now
  (`UIAction.java:344-346`, `MainFrame.java:152`).
  - Con: `MainFrame.of(component)` (`MainFrame.java:264`) then gives the bus to any component
    of the window, so the constructor of a class no longer shows whether it posts.

Leaning A.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `MessageCenter` is an object

`message/MessageCenter` becomes a class with instances. `public MessageCenter()` builds the
`MBassador` with `exitOnPublicationError`; a package-private
`MessageCenter(IPublicationErrorHandler)` is for the test helper of C3. `post` is an instance
method. The bus and the queue of process listeners are two final fields. The record `Installed`
(`:28-33`), the static field (`:35-36`), `setBus` (`:45-47`) and the private no-argument
constructor (`:38`) go. `SongScribe.main` builds the one instance and hands it to
`Startup.run(args, messageCenter)` (`SongScribe.java:207`), which hands it to
`SongScribe.buildMainWindow` (`ui/component/Startup.java:96`) and so to `new MainFrame`
(`SongScribe.java:244`). The record's *Findings claimed* settles this.

### C2. A process listener joins through the `MessageCenter`

`public void addProcessListener(Object listener)` is an instance method of `MessageCenter`, in
place of the package-private `subscribeForProcess` (`:71-75`) and of the static
`MessageSubscription.addProcessListener` (`message/MessageSubscription.java:52-54`), which goes.
`MessageSubscription(MessageCenter, Object listener)` keeps both and calls the package-private
`subscribe` and `unsubscribe`. The 11 production callers that `ide_find_references` gives for
`MessageSubscription#addProcessListener` change to the instance call.
`guides/conventions/messages.md:39` and the class Javadoc of `MessageCenter` (`:15-16`) name the
new member. `src/test/java/songscribe/message/SubscriptionOwnershipTest.java:63-64` reads the
owner and the name of the method from class files, so both constants there change.

Ruled out: a static `MessageSubscription.addProcessListener(MessageCenter, Object)`. Its whole
body is a call on its first argument, and the queue that keeps the listener reachable is a field
of `MessageCenter`.

### C3. Each test class builds its own `MessageCenter`

`MessageCenterTestHelper` keeps its two jobs with no global: it builds one `MessageCenter` for a
test class, through the package-private constructor of C1 with a handler that records each
`PublicationError`, and it fails the test that recorded one
(`src/test/java/songscribe/message/MessageCenterTestHelper.java:73-104`). `UnitTest`
(`src/test/java/songscribe/UnitTest.java:73`) gives the class's instance to the test, which
hands it to what it builds. `ClassBus.close` no longer installs anything, `QUIET_BUS`,
`installQuietBus` and the static block (`:59`, `:64-66`, `:128-130`) go, and
`src/test/java/songscribe/message/NoOpMessageBus.java` is deleted: its one use is `QUIET_BUS`
(`ide_find_references` on `MessageCenterTestHelper` and the text of `NoOpMessageBus.java:28`).
`guides/subsystems/messages.md` keeps the helper in *Membership*.

### C4. The objects that neither `MainFrame` nor `ScoreView` reaches

**Decision:** as written, except that `UndoHistory` is `UndoHistory(loadReport, messageCenter)`, as D1 states.

Each takes the `MessageCenter` as a constructor parameter from what builds it, whatever D4
settles: `EntryState`, `ActionReflector` and `ClipboardManager` from `ScoreView`
(`ScoreView.java:175-177`); `LastInsertion` and `GraceEntry` from `EditModeManager`
(`ui/edit/EditModeManager.java:38`, `:53`), which takes it from `ScoreView` (`:212`), so the field
initializer of `lastInsertion` moves into the constructor; `ActivationGate` from `MainFrame`
(`MainFrame.java:166`); `ModeCycleButton` from `MainToolbarPanel`
(`ui/component/MainToolbarPanel.java:101`), which takes it from `MainFrame` (`:396`);
`MacNativeMenuController.install(MessageCenter)` from `MainFrame` (`:178`);
`UndoHistory(song, loadReport, messageCenter)` from `SongDocument`
(`ui/component/SongDocument.java:73`), which takes it from `ScoreView.openFile`
(`ScoreView.java:283`) and from `SongDocument.blank(messageCenter)` (`MainFrame.java:139`).

### C5. `MidiController` takes the bus as a parameter

`MidiController.openMidiAsync(MessageCenter, Consumer<? super StartupError>)`
(`ui/playback/MidiController.java:208`), called by `Startup.launch`
(`ui/component/Startup.java:91`) with the instance of C1, hands it to `openMidi` and
`publishLoaded` (`:131`, `:177`), which posts at `:187`. The class stays static.

Ruled out: an observer of `MidiController.instruments()` that posts. It would post for
`Unavailable` too, which `publishUnavailable` deliberately does not (`:191-194`), unless it tests
the value, and the parameter is two calls deep.

### C6. A key of `strings.properties` gets a type, and the generator owns it

The concept has no type: a key is a `String` wherever one is held or passed
(`ide_search_text`, regex `String \w*[kK]ey\b` over `src/main/java`, 80 matches, most of them keys
of `Strings`), among them `ui/LocalizedMessage.java:39`,
`ui/OptionDialogs.java:78-94`, `dom/OpName.java:40-45` and `lint/LintReason.java:55`. The owner is
the generated `songscribe.Strings`: `scripts/templates/Strings.java.template` declares the key
type with a private constructor, and `ConstantClass.STRINGS.declarationWriter`
(`codegen/src/main/java/songscribe/codegen/ConstantClass.java:71-73`) writes one instance for each
key, as `FLAT_LAF_KEY` does for `FlatLafKey` (`:44-51`,
`scripts/templates/FlatLafKey.java.template`). Step 3 decides the form: one type or one for each
number of placeholders, and what `Strings.get` takes. `CheckConstantUse` stays a search of the
text `Strings.<CONSTANT>`, which the type does not change.

Ruled out: a hand-written key type outside the generated class. Its constructor is reachable by
some call site, so literal text still compiles as a key; pass 26c refused it for that reason.

### C7. Dead member: `Utils.lineCount`

`util/Utils.java:41-47` is deleted. `ide_find_references` on
`songscribe.util.Utils#lineCount(String)` answers no usage, with `totalIsExact` true.

### C8. What stays

- **`Debounce`** (`util/Debounce.java:34`): what varies is how the deadline is kept, and the two
  private subclasses behind `rescheduling` and `polling` carry exactly that. No interface is
  added: the three users hold a `Debounce` and call `trigger` and `cancel` only
  (`ui/component/ScoreViewRefresh.java:82`, `ActivationGate.java:50`,
  `score/PreviewCursorHider.java:49`).
- **`Copyable`** (`util/Copyable.java:33`), **`Message`**, **`HandlerPriority`** and
  **`ModifierState`** (one caller, `MainFrame.java:244`): each is one concept with one type.
- **`MessageSubscription`** stays a type of its own beside `MessageCenter`: it is the
  registration that an owner disposes (`ui/action/UIAction.java:336-338`,
  `ui/dialog/AboutDialog.java:102`), and the bus outlives it.
- **`LogUtils`** stays one class: the switches of one concept, debug tracing by subsystem.
- **`songscribe.Version`** stays one generated `String` constant
  (`build.gradle.kts:90-109`); the build validates it as a semantic version before it writes it.
- **`codegen`**: `ConstantClass` stays an enum of the two generated classes, with
  `GenerateConstantClass` and `CheckConstantUse` as its two programs. `CheckConstantUse` stays
  textual: javac inlines a `String` constant, so no compiled form holds the read.
- **The static bags `Utils` and `GraphicUtils`** are not split here. Step 3 places each
  operation, and the record's *Findings raised* holds them.
