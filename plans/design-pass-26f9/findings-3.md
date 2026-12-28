# Findings — Step 3, Unrepresentable States and Placement — Pass 26f9, Menus

Paths are under `src/main/java/songscribe/` unless they start with `src/`. JDK references
are to the sources of JDK 25, the toolchain of the build.

**Yield.** Guards retired: 4 (C1, C2, C3, C4); no `@Nullable`. Types introduced to carry an
invariant that is not carried now: 1 (D1).

**Not established by a reference query.** `ide_find_references` was not offered to this
agent. The building agent confirms with it, or with `jet_brains_safe_delete`, the callers
of each member that it changes or deletes.

## Decisions

### D1. The list of recent files is not converted where it is read

**Decision:** Structure A. `public record RecentDocuments(List<Path> paths)` in `prefs`, whose compact constructor makes
the conversion below. `MAX_SIZE` moves to the record, which enforces the limit. `withNewest(Path)` and `without(Path)`
are on the record; `withNewest` only puts the document first and constructs, so the duplicate rule and the limit are
stated once, in the constructor. `RecentDocumentsManager.add` and `remove` call them and `set` the result;
`forgetMissingFiles` and `clear` set a `RecentDocuments`. `PrefsKey.RECENT_FILES` is a `PrefsKey<RecentDocuments>`, and
its kind decodes to the record. A duplicate or a path with no file name is left out, by the rule of `PrefsKey` that a
stored text that is no path is left out.

A defect. `PathListKind.decode` (`prefs/PrefsKey.java`) takes each stored text as
`Path.of` gives it, and `RecentDocumentsManager.getRecents` hands that list on
(`prefs/RecentDocumentsManager.java`). Only `add` normalizes and removes duplicates. The
menu is built at start-up (`ui/menu/OpenRecentMenu.java:55`), so an edited preferences
file does this:

- one existing file twice: `disambiguate` never ends, because the two folder texts are
  equal at every name count (`ui/menu/OpenRecentMenu.java:129-143`);
- `/`: it exists, so `forgetMissingFiles` keeps it, and `getFileName()` is null
  (`:100`);
- a relative path with one name, twice by name: `IllegalArgumentException` (`:137-139`).

The conversion, in both structures: each path is made absolute and normalized, a path with
no file name is left out, a later duplicate is left out, and the list ends at
`RecentDocumentsManager.MAX_SIZE`.

- **Structure A — a value type `RecentDocuments` in `prefs`**, a record whose constructor
  makes that conversion. It is the value of `PrefsKey.RECENT_FILES`, of
  `RecentDocumentsManager.recents()` and of `getRecents()`. `add` and `remove` build a new
  one.
  - Pro: no list that breaks the rule exists, and the reader of the labels has no
    precondition. The rule of `add` is stated once, not in `add` and in the decoder.
  - Con: none found. `MainFrame.main` reads `recents.getFirst()` through the record.
- **Structure B — the decoder converts**: the value kind of `RECENT_FILES` returns a
  converted `List<Path>`.
  - Pro: no type changes outside `prefs`.
  - Con: `buildLabels` takes `List<? extends Path>`, so the compiler accepts a list with a
    path twice, and the call does not end. The rule is written for `add` and for the
    decoder.

I lean to A.

### D2. Which type owns the labels of the recent files

**Decision:** Structure A. `public List<String> labels()` on `RecentDocuments`, in the order of `paths()`, with the three
helpers private in the record. The full contract of `buildLabels` moves with it, without its `@param` precondition. The
test becomes `RecentDocumentsTest` in `src/test/java/songscribe/prefs/`.

`buildLabels` and its three helpers (`ui/menu/OpenRecentMenu.java:96-168`) are a function
of the list alone. `buildLabels` is package-private and static for its test.

- **Structure A — on `RecentDocuments`** of D1, as `public List<String> labels()`.
  - Pro: an operation on one type's value is on that type. No visibility exists for the
    test.
  - Con: `prefs` then fixes text that the user sees, `" — "` and `~`.
- **Structure B — a type of its own in `ui/menu`**: package-private
  `record RecentDocumentLabels(List<String> texts)` with `static of(RecentDocuments)`,
  which takes the three helpers. `OpenRecentMenu` calls it.
  - Pro: the text of the menu stays in the menu package; the operation has a name and the
    test reaches it without a member of the menu class being widened.
  - Con: a record that holds only a list, to give one function a home.
- **Structure C — stays in `OpenRecentMenu`**, taking `RecentDocuments`.
  - Con: the member stays package-private only for `OpenRecentMenuTest`.

If D1 is refused, B takes `List<Path>`, and A is not possible. I lean to A, and am not
certain between A and B.

### D3. How `MacNativeMenuController` finds the two native items

**Decision:** Structure C, neither A nor B: ask the JDK's delegate for its own two items. `collectManagedItems` asks
`[ApplicationDelegate sharedDelegate]` for `fAboutMenu` and `fPreferencesMenu`, and retains each
(`libawt_lwawt.dylib` has `+sharedDelegate`, `-fAboutMenu` and `-fPreferencesMenu`). `NATIVE_ITEM_TITLE_PREFIXES`, the
title loop, the `title != null` test and `titleSelector` are deleted; this replaces the constant list of D4 of step 2. A
private constant holds the class name and the two property names, with a comment that they are private names of the
JDK's `ApplicationDelegate`, found in `libawt_lwawt.dylib`. The application menu is still reached as now for
`setAutoenablesItems:`, not through `[item menu]`, which is nil while the JDK has the Settings item out of the menu
(`_updatePreferencesMenu:enabled:` inserts and removes it, so a scan of the menu can miss it). An item that the delegate
does not give (nil) is logged as now and not managed; `performFromApplicationMenu` still refuses the request. No run of
the app is needed to read the items.

It matches the start of the title against `"About"` and `"Settings"`
(`ui/platform/mac/MacNativeMenuController.java:53`, `:115`). The JDK makes the titles in
native code, and that they are these under every system language and macOS version is not
established. An item that matches nothing is only logged (`:125-127`). The library
`lib/libosxapp.dylib` and `lib/libawt_lwawt.dylib` hold the methods
`-[ApplicationDelegate _aboutMenuHandler]` and
`-[ApplicationDelegate _preferencesMenuHandler]`; that they are the actions of the two
items is inferred from the names, and no run showed it.

- **Structure A — by title**, as now.
  - Pro: needs no private name of the JDK.
  - Con: a title that does not start with the prefix (`Preferences…`, or a translated
    title) leaves the item not dimmed.
- **Structure B — by the `action` selector of the item**, with the private constant list
  of D4 of step 2 holding the two selector names.
  - Pro: does not depend on language or on the wording of macOS.
  - Con: the names are private to the JDK, and a JDK that renames them leaves the item not
    dimmed. The building agent must read the actions from the running menu first.

Ruled out: no native code, with `Desktop.setAboutHandler(null)` and
`setPreferencesHandler(null)` while a dialog is up. A null About handler makes the JDK
open the Cocoa About window (`_AppEventHandler._AboutDispatcher.performDefaultAction`),
and a null Preferences handler hides the item (`_PreferencesDispatcher.setHandler`).

I lean to A, until the actions are seen in a running menu.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. Delete the `folder == null` throw of `disambiguate`

**Decision:** as written; the parent assertion goes with `disambiguate` into `RecentDocuments` (D2).

`ui/menu/OpenRecentMenu.java:137-139`. With the conversion of D1, under either structure,
each path is absolute and has a file name, so it has a parent. NullAway then needs the
parent asserted as `guides/conventions/null-handling.md` states, without a message about
absolute paths.

### C2. Delete the `catch` of `discoverNativeItems`

A defect. `ui/platform/mac/MacNativeMenuController.java:80-87` catches every `Throwable`
and returns an empty list. A failure to load the native library happens in the static
initializer of `ObjC`, at the first call, which is inside this `try`. So the rule of
commit `54844b82c`, *Exit if rococoa fails to load in app*
(`ui/component/MainFrame.java`, `dimApplicationMenuUnderDialogs`), is never reached: the
app runs with the items not dimmed. The constructor calls
`ObjC.onMainThread(MacNativeMenuController::collectManagedItems)` directly, and
`discoverNativeItems` is deleted with `LOG.warn` of it.

Ruled out: keeping this catch and deleting the one of `MainFrame`. It hands back a
plausible empty result, and reverses the commit.

### C3. Delete the headless branch of `dimApplicationMenuUnderDialogs`

`MainFrame` is a `JFrame` (type hierarchy), and the method runs in its constructor. In a
headless JVM the `JFrame` constructor throws first, so `GraphicsEnvironment.isHeadless()`
is never true there. The `catch` calls `RuntimeError.exit` alone.

### C4. Delete the `hasSubmenu` early return

**Decision:** delete the early return and `ObjC.msgSendBoolean`, which has no other caller. With no submenu, each of the
two items is still looked up on the delegate (D3), and the no-match log is per item, not per title prefix.

`ui/platform/mac/MacNativeMenuController.java:96-99`. Only the JDK makes the application
menu. Without the return, the outcome for an item with no submenu is the same: `submenu`
answers nil, a message to nil does nothing and `numberOfItems` answers 0 (Objective-C
runtime rule), and each prefix logs that it matched nothing. `ObjC.msgSendBoolean` goes
too if it has no other caller.

### C5. `WindowMenu.checkItem` has no effect: delete it

`ui/menu/WindowMenu.java:47-59` sets the *selected icon* on macOS, where the menu bar is
the screen menu bar. The JDK gives a native item only `getIcon()`
(`com/apple/laf/ScreenMenuItemCheckbox.java:82-85`), and follows only a change of the icon
property (`ScreenMenuPropertyListener.java:75-78`); nothing in either class reads the
selected icon. AppKit draws the mark of the state itself. The two items become
`new JCheckBoxMenuItem(action)`, as in the Notation menu.

Ruled out: sharing `checkItem` with the Notation menu, and a question to the user about
the two marks: there is one mark.

### C6. `TupletMenuItems.rebuild` and `addNoneItem` take a `JPopupMenu`

`ui/menu/TupletMenuItems.java:44-45`, `:65` say *a `JMenu` or a `JPopupMenu`* and take
`Container`. The screen menu listens to the popup menu of its `JMenu`
(`com/apple/laf/ScreenMenu.java:249`, `:295-309`), and `JMenu` keeps its items there. So
`NotationMenu.createTupletMenu` passes `menu.getPopupMenu()`, `TupletPopupButton` passes
`popup()` as now, and the `@param` clause goes.

Ruled out: two overloads, or `Container` as now. Both readers have a `JPopupMenu`.

### C7. The disabled placeholder item is a type

`ui/menu/OpenRecentMenu.java:66-68` and `ui/menu/TupletMenuItems.java:66-68` build a
`JMenuItem`, disable it and add it. New package-private
`final class PlaceholderMenuItem extends JMenuItem` in `ui/menu`, whose constructor takes
the text and disables the item. Both sites add one.

Ruled out: a static helper that both call. It names no owner for the rule.

### C8. What stays

**Decision:** as written, with three changes: the `title != null` test goes (D3); the warning for an item that matches
nothing stays as the warning for an item that the delegate does not give; `PathListKind` becomes the kind of
`RecentDocuments`, and keeps its `@Nullable` decode and its leaving out of text that is no path.

- **`title != null`** (`MacNativeMenuController.java:115`): `ObjC.nsStringToJava` is
  `@Nullable`, honestly partial. It goes only if D3 takes B.
- **The warning for an item that matches nothing** (`:125-127`): the JDK makes the menu.
- **`SystemInfo.isMacOS`** in `FileMenu`, `EditMenu` and `dimApplicationMenuUnderDialogs`:
  macOS supplies Quit and Settings itself, and the native code is for macOS only.
- **`recents.isEmpty()`** in `OpenRecentMenu.rebuild`: an empty list is a normal value.
- **`action.isEnabled() || action.isSelected()`** and **`!addedGrade`** in
  `TupletMenuItems.rebuild`: both are reached by a selection.
- **`PathListKind.decode` returns `@Nullable`** and leaves out text that is no path: a
  boundary that reads a file.
- **`updateEnabledState` after each new action** in `FileMenu` and `OpenRecentMenu`: an
  action is off until built, by the rule of the action registry.
- **`install` and `MainMenuBar` are called once**, by rule and not by type: each has one
  caller, `MainFrame`.
- **`TupletMenuItems` stays a class of static methods**: its two readers own different
  popup menus, and it holds no state.
