# Design pass 14c, step 2: class design

Paths are under `src/main/java/songscribe/` unless they start with `src/test` or `guides/`.

## Decisions

### D1. Does a request with exactly one handler go through the bus?

Facts both structures rest on:

- Each of the 26 command types has one `@Handler` and no other reader. Query:
  `ide_search_text` regex `\b[A-Z]\w+Command\b`, context `code`, over `src/main/java/**` and
  `src/test/java/**` minus `message/command/**` → 131 matches, all imports, post sites, and one
  handler signature per type: 18 in `ui/component/ScoreViewController.java` (`:191`–`:383`,
  `:670`, `:1131`, `:1138`), 8 in `ui/component/MainFrame.java` (`:915`–`:1105`). No match is
  in `src/test`.
- No handler takes `Message` itself. Query: `ide_search_text` regex `\((Message|Object) \w+\)`,
  context `code`, over `src/main/java/songscribe/**` → no `@Handler` method among the matches.
- Every poster already holds the object that handles its command. The posters in `ui/action`
  and `ui/playback` extend `UIAction`, which holds `mainFrame` and has
  `getScoreViewController()` (`ui/action/UIAction.java:382-383`); `ToggleNotationAction`
  already holds a `Predicate<? super ScoreViewController>` beside its command factory
  (`ui/action/ToggleNotationAction.java:52-53`, `:173`, `:178`). `ScoreInputHandler` reaches
  `ScoreView` through `InputHandlerCallback`, whose one implementation is `ScoreView`
  (`jet_brains_find_implementations` → `ScoreView`), and `ScoreView.getController()` is
  `ui/component/ScoreView.java:664`. `Actions.resetToDefaults` is static
  (`ui/action/Actions.java:360`, `:379`); the static route to the controller is
  `MainFrame.getInstance().getScoreViewController()`, which `ui/menu/TupletMenuItems.java:75`
  already uses.
- Delivery is synchronous on the calling thread (`message/MessageCenter.java:50-54`), no command
  handler names a priority, and an exception from either route ends in `RuntimeError.exit`
  (`message/MessageCenter.java:94`; `SongScribe.java:141-149`).

**Structure A — a request is a method call.** `message/command` is deleted whole, with its
`package-info.java`. Each handler becomes an ordinary method of the class that has it, named
for what it does, without the `@Handler` and without the message parameter; each post site calls
it.

```
before   UIAction ──post(new ToggleBeamCommand())──▶ MessageCenter ──▶ ScoreViewController.handleToggleBeam(msg)
         UIAction ──getScoreViewController().canToggleBeaming()──────▶ ScoreViewController

after    UIAction ──getScoreViewController().canToggleBeaming()──────▶ ScoreViewController
         UIAction ──getScoreViewController().toggleBeam()────────────▶ ScoreViewController

ScoreViewController   toggleBeam  toggleTie  toggleGlissando  toggleFall  toggleTuplet(TupletGrade)
                      toggleBeamWithPrevious  toggleTieWithPrevious  toggleGlissandoWithPrevious
                      toggleFallOnLastInsertion  addHairpin(Hairpin.Kind)  makeFirstSecondEnding
                      flipStemDirection  autoStemDirection  insertLine(<InsertLineCommand.Type>)
                      performPasteboardOperation(<PasteboardOpCommand.Operation>)
                      deselect  selectAllElements
                      updatePreviewDecorations  rebuildPreviewElement
MainFrame             newFile  openFile(File)  showOpenDialog  revertToSaved  save  saveAs
```

- `ToggleNotationAction` and `StemDirectionAction` hold a
  `Consumer<? super ScoreViewController>` where they hold a `Supplier<? extends Message>`
  (`ui/action/ToggleNotationAction.java:53`, `ui/action/StemDirectionAction.java:41`);
  `ScoreInputHandler.registerLastInsertionBinding` takes the operation in place of its
  `Supplier<? extends Message>` (`ui/component/ScoreInputHandler.java:200-222`).
- `InsertLineCommand.Type` and `PasteboardOpCommand.Operation` survive as enums of their own,
  because the action and the controller both branch on them
  (`ui/action/InsertLineAction.java:92`, `ui/action/PasteboardAction.java:95-100`,
  `ui/component/ScoreViewController.java:242-246`, `:682-687`). Step 3 places them.
- `UpdatePreviewElementCommand.Scope` dissolves into two methods: its two values select two
  unrelated bodies (`ui/component/ScoreViewController.java:192-195`).
- `MainFrame.handleOpenFile(OpenFileCommand)` dissolves into the existing public
  `handleOpenFile(File)` (`ui/component/MainFrame.java:955-957`, `:990`), and `handleSave` into
  `save()` (`:1028-1030`).
- `guides/conventions/messages.md` loses the `*Command` naming line (`:5`) and the
  `handle…` handler-naming line (`:11-12`).
- Pro: "a request has exactly one receiver" is carried by the call, where the bus runs zero,
  one or several handlers for a post without complaint. The self-posts
  (`ui/component/ScoreViewController.java:373`, `ui/component/MainFrame.java:432`, `:439`)
  become calls inside one class. The 19 handlers that ignore their parameter lose it.
- Con: with message tracing on, `MessageCenter.post` writes one debug line for each message
  (`message/MessageCenter.java:60-62`); the user's requests no longer appear in that trace, and
  `ToggleTupletCommand.toString` (`message/command/ToggleTupletCommand.java`), which exists
  for that line, goes with it.

**Structure B — a request stays a message.** The 26 types stay, under a new abstract
`Command extends Message`; the three self-posts become direct calls (confirmation C2 holds
either way).

- Pro: every request stays in the message trace.
- Con: nothing makes a command's handler exist or be the only one: a post of a command whose
  handler was removed or renamed compiles and does nothing. `Command` would be a supertype
  that no handler takes (second query above), so it carries a name and no behavior. The poster
  keeps two routes to the same object — the query by reference, the request by bus
  (`ui/action/ToggleNotationAction.java:173`, `:178`).

Lean: A, because B's con is a wrong program that compiles, and A's is one debug line per user
action.

**Decision:** Structure A. A request is a method call, and `message/command` is deleted whole.
A's con is not a real downside: the trace is one `LOG.debug` behind
`LogUtils.isTracingMessages`, whose only reader is `message/MessageCenter.java:60`
(`util/LogUtils.java:67`).

### D2. When does the bus become an object, and how do the static senders get it?

`MessageCenter.setBus` (`message/MessageCenter.java:45`) is production surface that only
`src/test/java/songscribe/message/MessageCenterTestHelper.java` calls (`ClassBus()` and
`installQuietBus()`), and production never varies the bus, so by *Scope a global before you
swap it* in `design.md` the finding is against the global, not for a scope.

**The target structure, in either case:**

```
SongScribe.main ── new MessageCenter() ──▶ MainFrame(messageCenter) ──▶ ScoreView ──▶ ScoreViewController,
                                                                         SelectionCoordinator, UndoHistory, …
                                           UIAction ◀── mainFrame.messageCenter()

MessageCenter            public MessageCenter()                      exit-on-error policy, private
                         MessageCenter(IPublicationErrorHandler)     package-private, for the test helper
                         post(Message)
                         holds its MBassador and its process listeners (record Installed dissolves)
MessageSubscription      MessageSubscription(MessageCenter, Object listener)
                         messageCenter.addProcessListener(Object)    moves off MessageSubscription's statics
deleted                  MessageCenter.setBus, Installed, the static field; NoOpMessageBus;
                         MessageCenterTestHelper's per-class swap and quiet bus
```

Each test class builds its own `MessageCenter` with the recording error handler and hands it to
what it constructs; a post leaked by a finished class reaches that class's own bus, which is
what `NoOpMessageBus` exists to arrange.

The senders and listeners, from `ide_find_references` on `MessageCenter#post(Message)` (75
references: 1 Javadoc, 31 command posts, 43 notification posts),
`MessageSubscription#MessageSubscription(Object)` (5 production, 8 test) and
`MessageSubscription#addProcessListener(Object)` (15 production, 1 test):

- With a constructor to hand the instance through: `ui/clipboard/ClipboardManager`,
  `undo/UndoHistory`, `ui/edit/InsertionPointMode`, `ui/edit/GraceModeManager`, every
  `UIAction`, and the components `MainFrame` builds.
- Without one: `prefs/RecentDocumentsManager.add`/`remove`/`clear` (static, `:69`, `:83`,
  `:91`), `ui/edit/EditModeManager.setPreviewElement` (static, `:147`),
  `ui/playback/PlaybackController.playbackDidStart`/`endPlayback` (static, `:155`, `:402`),
  `ui/ZoomController.applyZoom` (static, `:143`), `ui/dialog/BaseDialog`'s visible-dialog
  counter (static, `:216`), `prefs/Prefs.save` (an instance method of a singleton behind a
  static facade, `:440-444`), `ui/action/Actions` (static tables and `ResetHandler`, `:180`,
  `:400-411`), and `MainFrame` itself, which `InstanceHolder` builds with no argument
  (`ui/component/MainFrame.java:452`). `dom/Song` builds its own `EditSession`
  (`dom/Song.java:104`, `:134`), so the instance reaches `EditSession.deliver` only through
  `Song`.

**Structure X — convert whole in 14c.** Every class in the second list becomes an object that
takes the `MessageCenter` in its constructor, or takes it as a parameter of the posting method;
`Song` takes it where it opens for editing; `MainFrame` is built by `SongScribe.main`.

- Pro: `setBus` and the test-only swap go now.
- Con: whether `Prefs`, `RecentDocumentsManager`, `EditModeManager`, `PlaybackController`,
  `ZoomController`, `Actions` and `MainFrame` are static holders or objects, and who owns each
  object, is the step-2 question of the rows that hold them (24, 25, 26, and the rows of
  `prefs` and `ui/edit`), and none of those is read. 14c would settle seven classes' ownership
  from their post sites alone. This is "a structure that the later pass must settle first"
  (`SKILL.md`, *The correct structure is proposed whole*).

**Structure Y — convert `message` now, and give each static holder a static reference set at
startup.** Ruled out, not offered: that is `setBus` on eight classes in place of one, and tests
still swap a process-global.

**Structure Z — carry the conversion forward to the last row that owns a static sender.** 14c
changes nothing in `MessageCenter`, `MessageSubscription`, `MessageCenterTestHelper` or
`NoOpMessageBus`. The register gets the target structure above as a carry-forward, tagged to
row 26, with one line tagged to each row that owns a class of the second list: "decide whether
this class is an object, and if so hand it its collaborators through the constructor; the
`MessageCenter` goes in by the same route". The row that removes the last static sender
converts `message`.

- Pro: each static holder is decided by the pass that reads it, and the bus is handed in by the
  route that pass builds.
- Con: `MessageCenter.setBus`, the record `Installed` and `NoOpMessageBus` stay until row 26
  closes, so a production member that exists only for tests survives 14c.

D1 bears on this only in the count: under Structure A of D1 the 31 command posts are not
senders, and `ui/action` is left with 4 notification posts (`ModeAction.java:97`,
`RestModeAction.java:72`, `ElementTypeAction.java:339`, `:341`).

Lean: Z, because X's con is a design decided unread and Z's is a known member that stays
longer.

**Decision:** Structure Z, with three corrections.

- X's con holds for `Prefs` and `RecentDocumentsManager` (row 28), `PlaybackController`
  (row 26), `BaseDialog`'s counter (row 23), `Actions` (row 24) and `MainFrame`'s
  `InstanceHolder` (row 25). It does not hold for `ZoomController.applyZoom`, which takes a
  `ScoreView` (`ui/ZoomController.java:143`), or for `EditModeManager`, whose constructor takes a
  `ScoreView` (`ui/edit/EditModeManager.java:101-110`).
- Z's con is `MessageCenter.setBus` (`message/MessageCenter.java:45`) alone. `NoOpMessageBus` is
  test code, and `Installed` is private and not test-only.
- The target structure goes to the register tagged **→ Pass 28**, the last row in table order
  that owns a static sender, with one line each for rows 23, 24, 25, 26 and 28: decide whether
  the class is an object, and if so hand it its collaborators, the `MessageCenter` among them,
  through its constructor. The reason it waits is the ownership of those classes, not D1, which
  is settled.

## Confirmations

**Decision:** Confirmed as written, except C5, which carries its own line.

### C1. No `Command` and no `Notification` supertype

`Message` stays the single abstract root (`message/Message.java:7`). Under D1 A no command
type exists, and every `Message` is a notification, so a `Notification` supertype would be a
second type for the concept `Message` already is. Under D1 B, `Command` is ruled out by the
con stated there: `guides/conventions/messages.md:29` gives a supertype to messages that share
a reaction, and no handler reacts to commands as a group.

### C2. A class does not post a request to itself — defect

- `ScoreViewController.handleFirstSecondEnding` posts `DeselectCommand`, which
  `ScoreViewController.handleDeselect` handles (`ui/component/ScoreViewController.java:371-375`,
  `:1131-1135`). Fix: it calls the method that `handleDeselect`'s body becomes, focus check
  included, so the app acts as it does now.
- `MainFrame.performStartupAction` posts `ShowOpenDialogCommand` and `OpenFileCommand`, which
  `MainFrame` handles (`ui/component/MainFrame.java:432`, `:439`, `:955`, `:960`). Fix: it
  calls `handleOpenFile(File)` and the open-dialog method on the frame.

Holds under either answer to D1.

### C3. The two toggle commands, their handlers and `SelectableMessage` dissolve into the preference-bound toggle action

One concept — a toggle action whose state is a boolean preference — is spread over five types.
`SelectableUIAction`'s constructor with a `PrefsKey` reads the preference
(`ui/action/SelectableUIAction.java`, the eight-parameter constructor:
`setSelected(Prefs.getBoolean(prefsKey))`), and the write goes action → command → `MainFrame`,
whose two handlers do nothing but `Prefs.put(<the same key>, message.isSelected())`
(`ui/component/MainFrame.java:1100-1107`). Only `LoopPlaybackAction` and
`PlayWithRepeatsAction` pass a key (`ide_search_text` regex `PrefsKey\.\w+,$` over `ui/action`
and `ui/playback` → `ui/playback/LoopPlaybackAction.java:45`, `PlayWithRepeatsAction.java:45`).

The type that reads the preference owns the write: the action keeps its key and puts its
selected state on perform. `ToggleLoopPlaybackCommand`, `TogglePlayWithRepeatsCommand`,
`MainFrame.handleToggleLoopPlayback`, `MainFrame.handleTogglePlayWithRepeats` and
`SelectableMessage` are deleted. `SelectableMessage` is used as a type nowhere:
`jet_brains_type_hierarchy` (sub) → the two commands; `ide_search_text` for
`SelectableMessage`, context `code`, over `ui/**` and `message/**` → the declaration, two
imports and two `implements`. Holds under either answer to D1; step 3 decides the form.

### C4. `UpdatePreviewElementCommand` has no subtype

Its Javadoc calls it "the superclass of any message that modifies the active preview note".
`jet_brains_type_hierarchy` (sub) → none. Under D1 A the type is deleted; under D1 B it stays a
leaf and the sentence goes.

### C5. What stays: the pasteboard dispatch is not duplicated

**Decision:** The controller's dispatch is not duplicated, but `Operation` duplicates the four
action subclasses: `PasteboardAction.java:93-98` switches on it, and its `DELETE` arm is dead
because `DeleteAction` overrides it. Each subclass calls its own controller method — `cut`,
`copy`, `paste`, `delete` — and the controller keeps the two shared guards in one private
method that each of the four calls. `PasteboardOpCommand.Operation` dissolves. Step 3 settles
the form of the shared guard, with the guard finding already raised for it.

`handleCut`, `handleCopy`, `handleDelete` and `handlePaste` are private and are the four
branches of the one switch in `handlePasteboardOp`
(`ui/component/ScoreViewController.java:682-687`); the two guards ahead of the switch
(`:674-680`) are shared by all four, which is why one entry point taking the operation stays
under either answer to D1. `CutAction`, `CopyAction`, `PasteAction` and `DeleteAction` choose
the operation by constructor argument (`ui/action/CutAction.java:39` and siblings) and do not
branch on it again.

### C6. What stays: no abstraction over "a request"

Under D1 A nothing replaces the command types with an interface, a functional `Request` type
or a registry. What varies between requests is only which method runs, and the two actions that
are parameterized by it (`ToggleNotationAction`, `StemDirectionAction`) say so with a
`Consumer<? super ScoreViewController>`.

### C7. No dead member inside the command types

Every accessor has its one reader: `AddHairpinCommand.kind` (`ScoreViewController.java:367`),
`InsertLineCommand.getType` (`:242`), `PasteboardOpCommand.getOperation` (`:682`),
`ToggleTupletCommand.getGrade` (`:361`), `UpdatePreviewElementCommand.getScope` (`:192`),
`OpenFileCommand.getFile` (`MainFrame.java:956`), `isSelected` on the two toggle commands
(`MainFrame.java:1101`, `:1106`). The dead surface is the `message` parameter of the 19
handlers of the empty commands, which C2, C3 and D1 remove or D1 B keeps.
