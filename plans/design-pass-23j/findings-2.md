# Design Pass 23j — Step 2 Findings: Class Design

This document covers step 2 alone. Confirmation 3 renames a type, so step 3 runs on its own, on the
tree that this step leaves.

## Decisions

### D1. Which store holds the folder that the file windows remember

**Decision:** Structure A. `PrefsKey` gets one constant for the state of the file windows, and step 3
decides its form. The store class reads and writes it with `Prefs.get` and `Prefs.put`, and holds no
`java.util.prefs.Preferences`. The old node is not imported, read, written or deleted.

`SystemFileChooser` reads the folder in which a file window opens from its `StateStore`, and writes
it there when the user approves a window (`SystemFileChooser.getCurrentDirectory` and
`SystemFileChooser.showDialogImpl`, FlatLaf). `PropertiesStateStore` keeps it in a
`java.util.prefs.Preferences` node (`PropertiesStateStore.java:33-34`). Everything else that the app
remembers between runs is in `prefs.json`, through `Prefs`: `PrefsKey.RECENT_FILES` and
`PrefsKey.DIALOG_GEOMETRY` are the same kind of state, and `DialogGeometryStore` in this package is a
store over `Prefs`. So the state that the app remembers has two stores. The owner is the question
here; the form of what it holds is for step 3.

**Structure A — `Prefs` owns it.** `PrefsKey` gets one constant for the state of the file windows.
The store class reads and writes it with `Prefs.get` and `Prefs.put`, and holds no
`java.util.prefs.Preferences`. The node `/songscribe/ui/dialog/fileDialog` is neither read nor
written.

- Pro: the app has one store of remembered state, at the place that `PrefsLocation` resolves.
- Pro: a run under `songscribe.prefsDir` touches nothing of the user's. `build.gradle.kts:253-259`
  sets that property for every test run and states that no run touches the user's own files and no
  run sees what an earlier run stored.
- Con: the folder that the node holds today is not carried over. The first Open or Save As window
  after this change opens in the system's default folder and not in the folder used last. It happens
  once, and only to a person who ran a development build: the type entered the tree at `58f335617`
  (2026-02-18), the only tag is `v1.0`, `build.gradle.kts:27` is at `2.0.0`, and `gh release list`
  answers nothing, so no released build has the node. An import of the node into `prefs.json` would
  remove this con, but it reads the per-user node in a test run, which `PrefsLocation` promises does
  not happen, and a branch that skips it under `songscribe.prefsDir` is production code for tests.

**Structure B — the `java.util.prefs` node stays.** The store class keeps its node, and names it
with a literal path in place of `Preferences.userNodeForPackage(PropertiesStateStore.class)`,
because that call derives the path from the package of the class, so a move of the class to another
package abandons the stored folder with no error.

- Pro: no user loses the remembered folder.
- Con: the node is per-user and outside `PrefsLocation`, so `songscribe.prefsDir` does not redirect
  it. A test run or a debug run that approves a file window writes its folder into the node of the
  developer's own account, and the developer's next run of the app, and the next test run, open
  their file windows there. No test approves a file window today: `ide_search_text` for
  `SystemFileChooser|PlatformFileDialog|PropertiesStateStore|chooseFileAndWrite|java.util.prefs`
  under `src/test/**` answers no match.
- Con: `guides/conventions/prefs.md` keeps every global preference in `PrefsKey`, and the reader of
  `PrefsKey`, which states that its constants "are all the preferences there are"
  (`PrefsKey.java`, class Javadoc), does not find this one.

**A third structure, and its con.** No `StateStore`: `PlatformFileDialog` calls
`chooser.setCurrentDirectory` before a window and `Prefs.put` after an approval. Each method that
shows a window must then repeat the read and the write that `SystemFileChooser.getCurrentDirectory`
and `showDialogImpl` do for every chooser, and a method that leaves them out forgets the folder with
no error.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `PlatformFileDialog` owns the title and the filters of the Open window

**Decision:** `showOpenDialog` takes the owner window only, and `PlatformFileDialog` owns the title
and the filters. Step 3 makes the move.

**Structure.** `showOpenDialog` takes the owner window and nothing else. The type itself decides
the title (`Strings.DIALOG_OPEN_TITLE`) and the filters, as `showSaveDialog` already does for the
Save As window (`PlatformFileDialog.java:68-76`). The invariant *an Open window has at least one
filter, and the first is selected* then has an owner, and no caller can break it. Step 3 decides
the form and makes the move; the record holds that.

**Evidence.**

- `showOpenDialog(Window, String, FileNameExtensionFilter...)` states the precondition "at least
  one" and does not check it: `chooser.setFileFilter(filters[0])` (`PlatformFileDialog.java:54`)
  throws `ArrayIndexOutOfBoundsException` for a call with no filter.
- `ide_find_references` on `songscribe.ui.dialog.PlatformFileDialog` answers two call sites, both in
  `MainFrame`: `MainFrame.java:1028` and `MainFrame.java:1126`. The one caller of `showOpenDialog`
  passes `Strings.get(Strings.DIALOG_OPEN_TITLE)` and `openFilters()`, so neither parameter varies.
- `MainFrame.openFilters` (`MainFrame.java:1002-1025`) builds
  `SystemFileChooser.FileNameExtensionFilter` values from `SongFormat`, so the main window holds a
  type of the FlatLaf file chooser and the rule of which label a format has.
- No other code shows a file window: `ide_search_text` for
  `SystemFileChooser|JFileChooser|java\.awt\.FileDialog` over `*.java` answers matches in
  `PlatformFileDialog`, `PropertiesStateStore` and `MainFrame` only.

**The other structure, and its cons.** Both methods take the title and the filters, and `MainFrame`
supplies them.

- The precondition on the filters (`PlatformFileDialog.java:37` and `:54`) stays unchecked, and a
  caller with no filter gets `ArrayIndexOutOfBoundsException`.
- A caller can give the Save As window a filter whose extension is not
  `SongFormat.savedExtension()`. The window then shows one extension, and `withSavedExtension`
  (`PlatformFileDialog.java:82`) appends another.
- `MainFrame` keeps a FlatLaf type and the label rule (`MainFrame.java:1002-1025`).

### C2. `PlatformFileDialog` installs the state store, and the store is not public

**Decision:** `PlatformFileDialog` sets the store in its static initializer. The store class is
package-private and `final`, a top-level class of `songscribe.ui.dialog`. `MainFrame.java:217` and
the imports at `MainFrame.java:64` and `:96` go.

**Structure.** `PlatformFileDialog` sets the store in its static initializer:
`SystemFileChooser.setStateStore(...)`. The store class is package-private and `final`, a top-level
class of `songscribe.ui.dialog`, as `DialogGeometryStore` is. `MainFrame.java:217` and the imports
at `MainFrame.java:64` and `MainFrame.java:96` go, where C1 leaves no other use of them.

**Evidence.**

- `ide_find_references` on `songscribe.ui.dialog.PropertiesStateStore` answers one use outside the
  class: `MainFrame.java:217`, in the constructor of `MainFrame`. The class is `public` and not
  `final` (`PropertiesStateStore.java:28`) only for that line.
- `SystemFileChooser` is built in two places, both in `PlatformFileDialog`
  (`PlatformFileDialog.java:45` and `:68`), by the search of C1. The type that builds every chooser
  is the one for which the store matters.
- `SystemFileChooser.setStateStore` is static, and a chooser with no store set uses
  `inMemoryStateStore` (`SystemFileChooser.showDialogImpl` and `getCurrentDirectory`, FlatLaf). So a
  file window that is shown before the line in `MainFrame` has run remembers its folder for the run
  only, with no error. The JVM runs a static initializer before the first call of a static method
  of the class, so no chooser of `PlatformFileDialog` can be built before the store is set.

**The other structures, and their cons.**

- The line stays in `MainFrame`. The store must stay `public` for a caller in `ui.component`, and
  `MainFrame` must know the process-global `SystemFileChooser.setStateStore`, so the invariant *every
  chooser has the store* is kept by a class that builds no chooser. A second caller of
  `PlatformFileDialog` that runs before a `MainFrame` exists gets the in-memory store with no error.
- The store becomes a private nested class of `PlatformFileDialog`. No real downside. The top-level
  class is taken because `DialogGeometryStore`, the other store of this package, has that form.

### C3. `PropertiesStateStore` gets a name that says what it holds

**Decision:** the class is renamed `FileDialogStateStore`.

**Structure.** The class is renamed `FileDialogStateStore`: the app's term for these windows
(`PlatformFileDialog`; `guides/subsystems/song-files.md:18`) and FlatLaf's `StateStore`.

**Evidence.** The class holds a `java.util.prefs.Preferences` (`PropertiesStateStore.java:30-35`),
and nothing in it is a `java.util.Properties` or a properties file. `PrefsUpgrade` uses the word
*props* for the flat properties file of older versions (`PrefsUpgrade.importOldProps`), which this
class never reads.

**The other structures, and their cons.**

- The name stays. A reader then takes the class for a store in the old properties file, which
  `PrefsUpgrade` deletes once it is read.
- `PrefsStateStore`. In `songscribe.ui.dialog` it reads as the store of the state of `Prefs`, which
  suggests a member of `songscribe.prefs`, and it does not say that the state is that of the file
  windows. `DialogGeometryStore`, over `Prefs` too, is named by what it holds.

### C4. The name `PlatformFileDialog` stays

**Decision:** no rename, and the type stays in `songscribe.ui.dialog` for this step.

**Structure.** No rename, and the type stays in `songscribe.ui.dialog` for this step. Step 3 owns
placement.

**Reason.** The type is the native file windows of the app, its name and Javadoc
(`PlatformFileDialog.java:31`) say that, and the search of C1 shows that it is the only place that
builds a file window. A rename, to `SongFileDialog` for example, fixes no defect.

### C5. `PlatformFileDialog` stays a class of static methods, with no interface

**Structure.** The private constructor and the two static methods stay. No instance and no
interface are introduced.

**Reason.** Nothing varies. `SystemFileChooser` chooses the window of the platform itself
(`SystemFileChooser.getProvider`, FlatLaf), the type holds no state, and `MainFrame` is the one
caller.

**The other structure, and its con.** An interface that `MainFrame` receives, so that a test can
answer for the user. It would have one production implementation, so it would be production
surface that exists solely for tests.

### C6. No dead member

**Evidence.** `ide_find_references` on `songscribe.ui.dialog.PlatformFileDialog` answers a caller
for each of its two methods (`MainFrame.java:1028`, `MainFrame.java:1126`). `ide_find_references`
on `songscribe.ui.dialog.PropertiesStateStore` answers the one caller of its constructor
(`MainFrame.java:217`). `get` and `put` implement `SystemFileChooser.StateStore`, and FlatLaf calls
them from `SystemFileChooser.getCurrentDirectory` and `SystemFileChooser.showDialogImpl`.
