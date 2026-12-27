# Design Pass 26f4 — Step 2: Class design of `UIUtils`

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`. Each caller list
comes from one query: `ide_find_references` on `songscribe.util.UIUtils`, scope `project_files`,
which answered 214 usages, exact.

This document covers step 2 only. Items 4 to 6 create, dissolve or move a type, so step 3 runs on
the tree that this step leaves.

```
util/UIUtils (static bag, 715 lines)
 ├─ tooltip text ............ ToolTipSection, toolTipHtml, setToolTipText ×2, ToolTipHold   → decision 2
 ├─ text as Swing HTML ...... plainTextHtml                                                 → decision 3
 ├─ usable screen area ...... UsableArea, getScreenBounds, usableBounds, configurationAt,
 │                            defaultConfiguration, clampToScreen                           → confirmation 4
 ├─ icon of an action ....... TaggedString, getTaggedString, shiftFontBaseline              → confirmation 5
 ├─ key binding ............. KeyBinding, bindKey                                           → confirmation 6
 ├─ operations that an existing type owns (action and button wiring, window and focus
 │  lookups, startup, dialog placement) ................................................... step 3 places them
 └─ operations on a JDK type, with callers in several classes .............................. decision 1
```

## Decisions

### 1. What `UIUtils` is when the concepts have left it

**Decision:** Structure A. `UIUtils` stays, and its class Javadoc states the purpose and the membership rule: a member is an operation on the value of one Swing, AWT or JDK type, with no type of this repository as parameter owner or as concept, and an operation that a repository type owns never goes here. After items 2 to 6 it keeps exactly the members listed below plus `plainTextHtml`, until step 3 places the rest. Whether these stay in package `util` is a placement question for step 3.

After items 2 to 6, and after step 3 has moved each operation that an existing type owns, these
members name no owner in this repository. Each is an operation on a JDK type, and its callers are
in classes that share no type:

- `beep()` (`util/UIUtils.java:241`): `ui/OptionDialogs.java:150`,
  `ui/component/ScoreViewController.java:207,214,223`, `ui/component/LyricEditor.java:822`,
  `ui/component/MaxLinesFilter.java:94,102`, `ui/component/DigitsFilter.java:50`. Two unit tests
  mock it statically: `src/test/java/songscribe/ui/component/NumericTextFieldTest.java:57` and
  `MaxLinesFilterTest.java:59`.
- `isLeftClick`, `isLeftDoubleClick` (`:251`, `:258`): `ui/component/score/ScoreComponent.java:50,57,78,189`,
  `ui/component/ScoreInputHandler.java:66,77`, `ui/component/score/LineComponent.java:455,478`,
  `ui/component/MainFrame.java:1097`.
- `MENU_SHORTCUT_MASK` (`:91`): the action classes of `ui/action` and `ui/playback`,
  `ui/component/ScoreInputHandler.java:104`, and `addStandardDialogKeyBindings` (`:579`).
- `pressDefaultButton` (`:143`): `ui/component/NumericSpinner.java:103`, `ui/dialog/AnnotationDialog.java:223`.
- `setFlexibleWidth` (`:347`): `ui/dialog/SongSettingsFontTab.java:119,141`,
  `SongSettingsTitleTab.java:305,333`, `SongSettingsAttributionTab.java:281,329,373`, `FontSettingRow.java:122`.
- `hexRgb` (`:356`): `ui/KeyCellRenderer.java:116,117`, `ui/component/MainFrame.java:846,847`.
- `spacingBorder` (`:335`): eight classes of `ui/component` and `ui/dialog`. Pass 26a settled that it
  cannot be a member of `FlatLafKey<T>`.
- `getUIFont` (`:644`): `font/InstalledFonts.java:106`, `ui/KeyDisplay.java:65`.

**Structure A — `UIUtils` stays, as the class of operations on Swing and AWT types that this
repository has no type for.** Its class Javadoc states that purpose and that an operation with an
owner in the repository does not go here. It keeps the members above and nothing else.

- Pro: Java has no way to add an operation to `MouseEvent`, `Color`, `Toolkit` or `JComponent`, so a
  static method in some class is the only form these operations can take. One class holds them, and
  `isLeftClick` stays the one rule that the record's *Findings claimed* names.
- Con: the class still names no concept. `hexRgb` and `beep` share nothing but their home, which is
  the shape that *Placement* in `~/.claude/guides/design.md` forbids for a domain type
  (`KeyUtils`, `MusicHelper`). The next helper with an owner can land here again, as
  `getTaggedString` (`:689`) and `configureButtonFromAction` (`:270`) did.

**Structure B — `UIUtils` is deleted, and each member above goes into a class named for its JDK
subject**: `MouseButtons` (`isLeftClick`, `isLeftDoubleClick`), `MenuShortcut` (`MASK`), `Sound`
(`beep`), and so on, all in `songscribe.ui`.

- Pro: no class is a bag, and each name says what is inside.
- Con: `beep`, `pressDefaultButton`, `setFlexibleWidth`, `hexRgb`, `spacingBorder` and `getUIFont`
  each become a class with one static method, whose name repeats the method name. The call site
  `Sound.beep()` tells a reader nothing that `UIUtils.beep()` does not, and the two static mocks at
  `NumericTextFieldTest.java:57` and `MaxLinesFilterTest.java:59` change their class and nothing
  else.

**Structure C — a member with callers in one package moves to a type of that package, and the rest
stay as in A.** `setFlexibleWidth` has callers only in `ui/dialog`, and would become a static
member of `ui/dialog/BaseDialog`.

- Pro: the residue is smaller.
- Con: `FontSettingRow.java:122` and the three tab classes call it on a `JPanel` section, not on a
  dialog, so `BaseDialog.setFlexibleWidth` states an owner that owns no invariant of the operation.

I lean to A. The con of A is about what a later change can do, and the class Javadoc with the
dissolved concepts of items 2 to 6 answers it. The cons of B and C hold in the code that they
produce.

### 2. The type of a tooltip

**Decision:** Structure A, with the section named `ToolTip.Section`. A top-level record `songscribe.ui.ToolTip(List<Section> sections)` has the nested record `ToolTip.Section(String heading, @Nullable KeyStroke accelerator, String description)`. The instance method `html()` owns the `<html>` wrapper and `TOOLTIP_SECTION_SEPARATOR`, and `Section.html()` is private to `ToolTip`. A static factory builds a tooltip of one section. The static `ToolTip.keepOpenWhileHovered(JComponent)` goes there with the private nested `ToolTipHold`, still one shared instance. `UIUtils.toolTipHtml` and `UIUtils.setToolTipText(JComponent, ToolTipSection)` are deleted: their callers (`LineComponent.java:819`, the three popup buttons and `src/test/java/songscribe/e2e/MessagesPanelDriver.java:261`) build a `ToolTip` and read `html()`. `setToolTipText(JComponent, Action)` builds its text through `ToolTip`, and step 3 places it.

A tooltip of the app is a list of sections, each a heading, an optional accelerator and a
description. `ToolTipSection` (`util/UIUtils.java:208`) is the section. The tooltip has no type:
`toolTipHtml(List<ToolTipSection>)` (`:193`) builds its text, and two `setToolTipText` overloads
(`:120`, `:189`) wrap that. Callers: `ui/component/score/LineComponent.java:819` (a list of lint
sections), `ui/component/StaffAnnotationPopupButton.java:33`, `TupletPopupButton.java:55`,
`BarlinePopupButton.java:39` (one section each), `ui/dialog/PreferencesDialog.java:672` (from an
`Action`), `util/UIUtils.java:272,289` (from a `UIAction`), and
`src/test/java/songscribe/e2e/MessagesPanelDriver.java:261`.

**Structure A — one top-level record, `songscribe.ui.ToolTip(List<ToolTipSection> sections)`, with
`ToolTipSection` nested in it.** It has `html()`, a factory for one section, and
`ToolTip.keepOpenWhileHovered(JComponent)` with the private `ToolTipHold` (`:162`). How it reaches a
component is for step 3.

- Pro: the tooltip is a value, so the `<html>` wrapper and `TOOLTIP_SECTION_SEPARATOR` (`:102`)
  belong to an instance, and a caller cannot join sections another way.
- Con: every caller builds the value and reads `html()` in the same expression. Swing stores a
  tooltip as a `String`, and `LineComponent.lintToolTipText` (`:819`) must return one, so no caller
  ever holds a `ToolTip`.

**Structure B — one top-level record, `songscribe.ui.ToolTipSection`, with the static
`ToolTipSection.html(List<ToolTipSection>)`** and `keepOpenWhileHovered` with `ToolTipHold`.

- Pro: the only value a caller holds, the section, is the only type.
- Con: the tooltip stays a function over a list. `ToolTipHold`, which is about the tooltips of a
  component and no section, sits in a type named for a section.

I lean to A, because `ToolTipHold` and the wrapper then have an owner that their own names state.

### 3. The home of `plainTextHtml`

**Decision:** Structure A. `plainTextHtml` stays a public static member of `UIUtils`, as an operation on `String`, and `ToolTip.Section.html()` calls it. `hexRgb` is no HTML operation: `KeyCellRenderer.applyScoreColors` (`ui/KeyCellRenderer.java:115-127`) writes it into a FlatLaf style string.

`plainTextHtml` (`util/UIUtils.java:227`) is the one place that escapes text for Swing's HTML, as
the record's *Findings claimed* states. Callers: `ToolTipSection.html()` (`:211,216,219`) and the
title bar, `ui/component/MainFrame.java:850`.

**Structure A — it stays in `UIUtils`**, with the members of decision 1.

- Pro: neither caller owns it, and it is an operation on a JDK type, `String`, like the others there.
- Con: none besides the con of structure A of decision 1. It does not apply when decision 1 takes
  structure B.

**Structure B — a public static member of the tooltip type of decision 2.**

- Pro: three of its four call sites are there.
- Con: `MainFrame.updateTitle` (`:850`) then reads a tooltip type to write a title that is no
  tooltip.

**Structure C — a type of its own, `songscribe.ui.SwingHtml`, with `plainText(String)`.**

- Pro: the name states the concept, and `hexRgb`, whose `MainFrame` caller (`:846,847`) writes the
  same HTML title, could join it.
- Con: whether `KeyCellRenderer.applyScoreColors` (`ui/KeyCellRenderer.java:116,117`) writes HTML
  with `hexRgb` is not shown by the reference query, and pass 25z owns the title bar and that
  finding. With `plainText` alone, this is a class of one static method.

I lean to A when decision 1 takes A, and to C otherwise.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 4. `UsableArea` becomes the top-level type of a screen's usable area

`UsableArea` (`util/UIUtils.java:484`) moves to `songscribe.ui.UsableArea`, a record over the
`Rectangle`. It takes `clamp(Rectangle)` as it is, and the three ways to get one, which are now the
private statics `usableBounds` (`:534`), `configurationAt` (`:495`), `defaultConfiguration` (`:507`)
and the package-private `getScreenBounds` (`:528`): of the screen of a window or the default screen,
of the screen that holds a point, and of a `GraphicsConfiguration`. `clampToScreen` (`:477`) becomes
the second factory followed by `clamp`, at its one caller pair `ui/dialog/DialogGeometry.java:53,56`.

Evidence: `ui/component/score/LintToolTipPlacement.java:120-130` computes the same rectangle from
`getScreenInsets`, line for line with `usableBounds` (`:534-544`). `ide_search_text` for
`getScreenInsets` in `src/main/**` answered those two places and no other. `LintToolTipPlacement`
takes the third factory.

Ruled out: the type stays private in `UIUtils`. `LintToolTipPlacement` then cannot reach it, which
is why the computation exists twice.

`positionDialog` (`:457`) and `fitPopupToScreen` (`:364`) read the type. Step 3 places them.

### 5. `TaggedString` dissolves into `ActionPresentation.Icon`

**Decision:** `ActionPresentation.Icon` becomes a sealed interface with two records, built in this step: a font icon (the text in `MusescoreIconFont`, without the `@`, and the font size) and an SVG icon (the file name and the scaled size). `UIAction.setIcon` switches on the two, and for the font icon it puts the text under `FONT_ICON_KEY` and `MusescoreIconFont.font()` at that size under `FONT_KEY`. `withIcon(String, int)` is replaced by one factory or `with…` method for each kind, and each call site names its kind. The `@` prefix leaves every literal and `AccidentalAction.iconText`. `TaggedString`, `getTaggedString` and `shiftFontBaseline` are deleted, with the null-font return in `setIcon`.

`UIUtils.TaggedString` (`util/UIUtils.java:669`), `getTaggedString` (`:689`) and
`shiftFontBaseline` (`:672`) are deleted. `ActionPresentation.Icon`
(`ui/action/ActionPresentation.java:47`) owns the one concept, the icon of an action, with its two
kinds: a character of the icon font, and an SVG file. `UIAction.setIcon`
(`ui/action/UIAction.java:395-417`) reads the kind from `Icon`, and neither tests `endsWith(".svg")`
nor parses a tag.

Evidence:

- `getTaggedString` has one caller, `ui/action/UIAction.java:403`, which passes
  `ActionPresentation.Icon.source()`. `Icon`'s own Javadoc calls `source` *a tagged character of an
  icon font, or the file name of an SVG icon*.
- Every source in production is `@` and one character, or a name that ends in `.svg`.
  `ide_search_text`, regex `Icon\(\s*"[^"]*"|withIcon\(|iconSource|"[@#][^"]*/-?\d+"` in
  `src/main/**`, answered 44 matches. Each source among them is an `@` literal of one character, a `.svg`
  literal, or `AccidentalAction.iconText` (`ui/action/AccidentalAction.java:150`), whose five
  results are all `@` and one character. None has a `#` or a `/`.
- So three results of `getTaggedString` have no producer, and go with it: the `#` tag for the note
  font (`:695`), the baseline shift after `/` (`:700-706`, with `shiftFontBaseline`), and the
  `null` font of an untagged string (`:712`), after which `UIAction.setIcon` (`:407-409`) returns
  with a text and no font.

Ruled out: `TaggedString` and `getTaggedString` move into `ui/action` as they are. The three
results with no producer stay, and `Icon.source` stays a string that two places parse.

### 6. `KeyBinding` becomes a top-level type

**Decision:** a top-level record `songscribe.ui.KeyBinding(int condition, KeyStroke keyStroke, String actionKey, Runnable handler)` with an instance method that binds it to a `JComponent`. `UIUtils.bindKey` is deleted. `condition` stays an `int` until step 3.

`UIUtils.KeyBinding` (`util/UIUtils.java:553`) moves to `songscribe.ui.ComponentKeyBinding`, and `bindKey`
(`:555`), an operation on its value, goes with it. Callers: `ui/component/LyricEditor.java:694` and
`addStandardDialogKeyBindings` (`:576,578`). Step 3 decides the form of `condition` and places
`addStandardDialogKeyBindings`.

Ruled out: it stays nested in `UIUtils`. A key binding is a concept of the repository with its own
record, so by structure A of decision 1 it does not belong there, and by structure B the class that
holds it is deleted.

### 7. Nothing varies in `UIUtils`, so `Icon` is the one hierarchy

**Decision:** the sealed `ActionPresentation.Icon` of item 5 is the one hierarchy that the step introduces.

Every member of the target is a static operation or a record. Apart from the two icon kinds, no two
of them are alternatives that a caller selects between. The step introduces no other interface or
supertype, and no instance of `UIUtils`. `ToolTipHold` (`:162`) stays one shared instance: its Javadoc states why one instance
must serve every component.

### 8. No member is dead apart from those of confirmation 5

Each other member has a production reference in the query that heads this document. Four public
members have only callers inside `UIUtils`: `getApplicationFrame` (`:426`, from `:416`),
`getParentFrame` (`:438`, from `:450,585`), `getFocusedFrame` (`:443`, from `:655`) and
`getParentWindow` (`:513`, from `:368,439,458`). They are reached, so they are not dead. Step 3
places them with their callers.
