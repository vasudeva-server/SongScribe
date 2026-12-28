# Findings — Step 2, Class Design — Pass 26f9, Menus

Paths are under `src/main/java/songscribe/` unless they start with `src/`.

**How the reference claims were made.** `ide_find_references` was not offered to this agent.
Each claim that nothing else reads a member rests on one text search, over `src/main/java`
and `src/test/java`, for every type and member name of the target:
`rg -n "MenuController|NotationMenu|TupletMenuItems|AccidentalMenu|ArticulationMenu|BarlineMenu|DotMenu|DurationMenu|RepeatsMenu|openRecentMenu|initFileMenu|initEditMenu|initWindowMenu|initMenus|getAppMenuActions|AppMenuAction|getNativeMenuTitle"`.
An item cites what that search answered. The building agent repeats each claim with
`ide_find_references` or `jet_brains_safe_delete` before it deletes or narrows a member.

Several items below create, dissolve or rename a type, so this document holds step 2
only, and step 3 runs on the tree that this step leaves.

## Decisions

### D1. What is left of `MenuController` once the Open Recent menu is a type (C2)

**Decision:** Structure A, with the constructor `MainMenuBar(MainFrame mainFrame, Actions actions)`: `public final class MainMenuBar extends JMenuBar` in `ui/menu`. `ui/component/MainFrame.java:246` becomes `setJMenuBar(new MainMenuBar(this, actions))`, and the `Desktop.setDefaultMenuBar` comment moves to that call. `MenuController`, its `init` and its `LOG` are deleted. The second parameter keeps `MainFrame` handing `Actions` on through constructors, with no reader that takes it from the frame.

With C2 built, `MenuController` holds no state: `mainFrame` and `actions` are read only
while the constructor runs (`ui/menu/MenuController.java:73-78`), and `init` makes an
instance that nothing holds (`:69-71`). What is left is the assembly of the bar
(`:80-90`) and the call `mainFrame.setJMenuBar` (`:90`). The name says *controller*, and
after C2 it controls nothing.

- **Structure A — `MainMenuBar extends JMenuBar`**, `public final`, in `ui/menu`, with the
  constructor `MainMenuBar(MainFrame mainFrame)`. It adds the four menus in their order.
  `MainFrame` writes `setJMenuBar(new MainMenuBar(this))` where it now calls
  `MenuController.init(this)` (`ui/component/MainFrame.java:246`). `MenuController`, its
  `init` and its `LOG` are deleted. The comment about `Desktop.setDefaultMenuBar`
  (`MenuController.java:88-89`) moves to the `setJMenuBar` call.
  - Pro: the bar is a value that its one reader installs, as `NotationMenu` is a value
    that the bar adds (`MenuController.java:85`). No class of `ui/menu` changes the frame.
  - Con: none found. `MainFrame` belongs to row 25z, which reads the tree this pass leaves.
- **Structure B — `MenuController` stays, as a class of static methods**: `init(MainFrame)`
  builds the bar and sets it on the frame. The fields and the constructor are deleted.
  - Pro: `MainFrame.java:246` does not change.
  - Con: the class has no instance and is named a controller; `init` changes the frame
    that calls it (`MenuController.java:90`), so `MainFrame` does not show that it has a
    menu bar. Neither breaks a call site.

I lean to A, because the package already builds a menu as a Swing subclass that its reader
adds, and B keeps a second form for the same thing. I am not certain, because neither
structure has a con that breaks a case.

### D2. The form of a top-level menu

**Decision:** Structure A, by this rule: a top-level menu is a `final`, package-private class that `extends JMenu`, and it owns its submenus as private static factories. A submenu is a class only when it holds state, and `OpenRecentMenu` is the only one. The classes are `FileMenu(MainFrame mainFrame, Actions actions)`, `EditMenu(Actions)`, `NotationMenu(Actions)` and `WindowMenu(Actions)`. `FileMenu` builds `new OpenRecentMenu(mainFrame, actions.clearRecentsAction)`, and Quit outside macOS. `EditMenu` builds the Line submenu inline or by a private factory. `WindowMenu` holds `checkItem`. `MainMenuBar` is four `add` calls.

The bar adds four top-level menus in two forms (`MenuController.java:83-86`): File, Edit
and Window are package-private methods of `MenuController` (`:106`, `:277`, `:250`), and
Notation is the class `NotationMenu extends JMenu` (`ui/menu/NotationMenu.java:34`).

- **Structure A — each top-level menu is a class**: `FileMenu(MainFrame)`,
  `EditMenu(Actions)`, `WindowMenu(Actions)`, each `final`, package-private, and
  `extends JMenu`, beside `NotationMenu`, which becomes `final` and package-private too if
  D1 takes A. `FileMenu` builds the `OpenRecentMenu` of C2 and the Quit command outside
  macOS (`MenuController.java:129-134`). `WindowMenu` holds `checkItem` (`:263-275`). The
  bar of D1 is four `add` calls.
  - Pro: one form for one concept. The frame is passed only to the one menu that needs it
    (`:131`, `:154`).
  - Con: none found.
- **Structure B — as it is**: three private factory methods in the bar class of D1, and
  `NotationMenu` as a class.
  - Pro: none but that nothing moves.
  - Con: two forms at one call site (`MenuController.java:83-86`). It breaks no case.
- **Structure C — `NotationMenu` dissolves** into a fourth factory method of the bar class.
  - Pro: one form.
  - Con: the bar class then holds the items of every menu and the submenu factories of
    C1 in one type, where only the order of the four menus is its own fact. It breaks no
    case.

I lean to A, for one form. I am not certain, because no con breaks a case.

### D3. Which type starts `MacNativeMenuController`

**Decision:** Structure A: a private method of `MainFrame`, called in the statement after `setJMenuBar`, holds the `SystemInfo.isMacOS` test and the `try`/`catch` of `ui/menu/MenuController.java:92-102` unchanged. Its `LOG` call uses the logger of `MainFrame`. The order stays handlers, bar, discovery.

`MenuController.initMenus` starts it after it sets the bar, and catches what the start
throws (`MenuController.java:92-102`). The items that it dims are not in the bar: they are
the items of the application menu that the JDK makes, which the class takes from
`NSApplication.mainMenu` at index 0 (`ui/platform/mac/MacNativeMenuController.java:89-91`).
The handlers that those items run are set by `MainFrame.installDesktopHandlers`
(`MainFrame.java:245`), and `MainFrame.performFromApplicationMenu` holds the other half of
the rule: its Javadoc says that a request can come before the item is dimmed.

- **Structure A — `MainFrame` starts it**, in the statement after `setJMenuBar`
  (`MainFrame.java:246`), with the `SystemInfo.isMacOS` test and the `try` block of
  `MenuController.java:92-102` as they are. The order of start-up does not change:
  handlers, bar, then the discovery of the native items.
  - Pro: the type that sets the handlers of the application menu starts what dims its
    items. `ui/menu` no longer reads `ui/platform/mac`, `RuntimeError` or
    `GraphicsEnvironment`.
  - Con: none found.
- **Structure B — the bar class of D1 starts it**, as now.
  - Con: under D1 A, the constructor of a `JMenuBar` subclass would register a process
    listener and could end the process (`MenuController.java:99`). Under D1 B, it breaks
    no case.

I lean to A. Whether the discovery needs the bar to be set first is not established from
the code, so A keeps the order.

### D4. Which type says which native items are dimmed

**Decision:** Structure B: `MacNativeMenuController` holds a private constant list of the two title prefixes, and takes no argument. `UIAction.AppMenuAction`, `Actions.appMenuActions`, `Actions.getAppMenuActions`, both `NATIVE_MENU_TITLE` constants and both `getNativeMenuTitle` overrides are deleted, and `AboutOpenAction` and `PreferencesOpenAction` no longer implement the interface.

`UIAction.AppMenuAction` (`ui/action/UIAction.java:197-202`) marks an action and gives
the English start of the title of its native item. `AboutOpenAction` and
`PreferencesOpenAction` implement it, each with a private `NATIVE_MENU_TITLE`
(`ui/action/AboutOpenAction.java:33`, `ui/action/PreferencesOpenAction.java:34`).
`Actions` filters its registered actions by that interface into `appMenuActions`
(`ui/action/Actions.java:129`, `:267-270`, `:289-291`), and `MacNativeMenuController`
reads only the titles (`MacNativeMenuController.java:56-59`). The search finds no other
reader of `AppMenuAction`, `getAppMenuActions` or `getNativeMenuTitle`. Apart from this,
`MainFrame.installDesktopHandlers` names the same two actions by hand, because the JDK
has one setter for each handler.

- **Structure A — as it is.**
  - Pro: the title sits on the action that the item runs.
  - Con: two cross-platform classes of `ui/action` hold a title of a menu that only the
    JDK on macOS makes, and nothing reads it on another system. `MacNativeMenuController`
    takes the whole of `Actions` to read two strings. The set of items is stated twice,
    by the interface and by `installDesktopHandlers`, and nothing joins them.
- **Structure B — `MacNativeMenuController` holds the titles**, as a private constant list
  of the two prefixes, and takes no argument. `AppMenuAction`, `Actions.appMenuActions`,
  `Actions.getAppMenuActions` and both `NATIVE_MENU_TITLE` constants are deleted. The
  class Javadoc already names the two handlers (`MacNativeMenuController.java:41-42`).
  - Pro: a fact about the menu of the platform is in the package of the platform.
    `ui/platform/mac` no longer reads `ui/action`.
  - Con: the set of items is still stated twice, by the list and by
    `installDesktopHandlers`. A third handler that is added there is not dimmed until the
    list names it. Under A the same holds until the action implements the interface.
    `performFromApplicationMenu` refuses the request in both cases.

I lean to B, because the con of B is also a con of A, and A has two more.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. The six submenu classes dissolve into factories of `NotationMenu`

**Decision:** confirmed: one private static method `addRadioItems(JMenu menu, List<? extends Action> actions)`, and private static factories for each submenu in `NotationMenu`. The reason to dissolve the six classes is that they repeat one loop, hold no state, and have one owner; "a constructor and nothing else" is not the reason.

`DurationMenu`, `DotMenu`, `AccidentalMenu` and `RepeatsMenu` are the same loop with a
different title and list: a `JMenu` that adds a `JRadioButtonMenuItem` for each action
(`ui/menu/DurationMenu.java:31-37`, `DotMenu.java:31-36`, `AccidentalMenu.java:31-36`,
`RepeatsMenu.java:32-38`). `BarlineMenu` is that loop, a separator and one more radio item
(`BarlineMenu.java:34-43`), and `createDynamicsMenu` holds the loop a sixth time
(`NotationMenu.java:119-121`). `ArticulationMenu` is two check items
(`ArticulationMenu.java:30-34`). Each of the six classes is a constructor and nothing
else, and the search finds each name only in its own file and in `NotationMenu.java:41-53`.

The structure: delete the six classes. `NotationMenu` gets one private static method that
adds a radio item for each action of a list to a menu, and private static factories for
the barline and the articulation submenus, beside `createTupletMenu`,
`createStemDirectionMenu` and `createDynamicsMenu` (`NotationMenu.java:80`, `:105`,
`:112`). The duration, dot, accidental and repeats submenus are a new `JMenu` with its
title, filled by that method. The barline and dynamics factories call it too. The reason
in the Javadoc of `BarlineMenu` (`BarlineMenu.java:28-31`), why the final double barline
comes last, becomes a comment at that item.

Ruled out: one base class for a menu of radio items, with the classes kept as subclasses
or as its instances. `NotationMenu` already builds three submenus by factory in the same
constructor (`:54-55`, `:66`), so a class for each of the others leaves two forms for a
submenu, and a subclass would hold only a title.

### C2. The Open Recent menu is a type: `OpenRecentMenu extends JMenu`

The concept has no type. Its state and its behavior are in `MenuController`: the menu
(`MenuController.java:58`), the current actions (`:63`), the `Bindings` (`:66`, `:77`),
the rebuild (`:139-164`), and the labels (`:176-248`). `openRecentMenu` is not final and
is set in `initFileMenu`, which needs `@Initializer` for it (`:105-110`). The instance of
`MenuController` exists only to hold this state.

The structure: `final class OpenRecentMenu extends JMenu`, package-private, in `ui/menu`,
with the constructor `OpenRecentMenu(MainFrame mainFrame, Action clearRecentsAction)`. It
holds the current list of `OpenRecentAction` and a `Bindings` that is never disposed, and
its private `rebuild` runs once in the constructor and on each notification of
`RecentDocumentsManager.recents()`. `buildLabels` and its three helpers move with it,
unchanged, and `MenuControllerTest` follows as `OpenRecentMenuTest`, because the test
tree must compile. `@Initializer`, the non-final field and its package visibility are
gone. The search finds `openRecentMenu` and `rebuildOpenRecentMenu` only in
`MenuController.java`.

Ruled out: a class that holds a `JMenu` and gives it through an accessor. It has no con
of its own, and the subclass is the form of `NotationMenu` in the same package.

### C3. `NotationMenu.NAME` is inlined

`public static final String NAME` (`NotationMenu.java:36`) is read once, in `super(NAME)`
(`:39`). The search finds `NotationMenu` only in its own file and at
`MenuController.java:85`, so no other code reads `NAME`. The constructor passes
`Strings.get(Strings.MENU_NOTATION)`, as each other menu does.

### C4. One form for a plain item: `add(action)`

`MenuController` adds a plain item with `menu.add(action)` (`MenuController.java:108-127`,
`:253-254`, `:280-296`), and so does `NotationMenu.java:72`. `NotationMenu` also writes
`add(new JMenuItem(action))` (`:62-67`, `:77`, `:107-108`, `:114-115`). `JMenu.add(Action)`
makes a `JMenuItem` for the action, so both give the same item. Every plain item is added
with `add(action)`, and the import of `JMenuItem` leaves `NotationMenu`.

Ruled out: `new JMenuItem(action)` everywhere. It has no con; `add(action)` is the form
of the larger number of sites.

### C5. `MacNativeMenuController` is started by a static method

**Decision:** confirmed: a private constructor and `public static void install()` with no argument (D4), called from the `MainFrame` method of D3. No field of `MainFrame` holds the instance.

`new MacNativeMenuController(actions);` is a statement whose result is dropped
(`MenuController.java:94`). The constructor becomes private, and
`public static void install(...)` makes the instance, with the arguments that D4 leaves.
`MenuController.init` has this form for the same reason (`:69-71`).

Ruled out: the dropped `new`. A reader of the call cannot tell that the object stays
alive, which the name `install` and the contract of `addProcessListener` state.

### C6. What stays

- **`MacNativeMenuController` has no holder.** `MessageSubscription.addProcessListener`
  promises that the listener stays reachable though nothing else holds it
  (`message/MessageSubscription.java:44-54`), and the class must hear every
  `DialogVisibilityDidChangeNotification` until the process ends
  (`MacNativeMenuController.java:64-75`).
- **The `Bindings` of the Open Recent menu is never disposed.** Its owner lives as long
  as the process, and `guides/conventions/lifecycle.md:3-5` ends an observation with its
  owner.
- **`TupletMenuItems` stays one type in this step.** It is one concept, the grade items of
  a tuplet menu, with two readers (`NotationMenu.java:85-90`,
  `ui/component/TupletPopupButton.java:60`). Its form is on the axis of step 3.
- **No supertype for a menu of this package.** The one reader of a menu is
  `JMenuBar.add(JMenu)` or `JMenu.add`, and nothing varies that a caller reads.
- **`MacNativeMenuController` keeps its name.** No second type of `ui/platform/mac`
  manages a menu, so the name is not ambiguous there.
