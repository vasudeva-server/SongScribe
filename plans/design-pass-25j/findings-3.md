# Design pass 25j — step 3, unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

Guards retired: 1, with 1 `@Nullable` (both C1). Types introduced to carry an invariant: 0.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `BarlinePopupButton` takes the panel that its popup clears

**Decision:** as below, with `private static Toolbar createBarlineToolbar(Actions actions, JComponent popupAnchor)`: the method stays static, like its sibling creators, and the constructor of `MainToolbarPanel` passes `this`.

`BarlinePopupButton(Actions actions, JComponent anchor)` holds `anchor` in a final field.
`MainToolbarPanel.createBarlineToolbar` passes the `MainToolbarPanel`, so that method is no longer static or takes
the panel as a parameter. `popupY` is `convertPoint(anchor, 0, anchor.getHeight(), this).y + POPUP_GAP_VIEW_PX`.
`popupAnchor()`, its `@Nullable`, the branch for null and the import of `MainToolbarPanel` are deleted. The
sentence "The popup clears the entire toolbar panel, so it never overlaps the toolbars beside it" goes with the
constructor parameter.

Evidence: `ui/component/BarlinePopupButton.java:118-135`. The one construction is
`ui/component/toolbar/MainToolbarPanel.java:153`, inside the panel, and `popupAnchor` has no reader outside the class
(text search for `popupAnchor` in `src/**/*.java`: lines 122 and 127 only).

Ruled out: a `requireAncestor` form that exits on null keeps a runtime search for a value that the builder of the
button already holds.

### C2. The resting selected state is a constructor argument of `BasePopupButton`

**Decision:** as below, and: `setEnabledFromActions` folds into one private `refreshFromActions()`, which the constructor calls last; the class Javadoc of `BasePopupButton` (`:36`) describes the constructor argument in place of `{@link #isSelectedAtRest()}`; the precondition "a pure recomputation from the actions" (`:85-86`) moves to the `@param` of the supplier.

`BasePopupButton` takes a `BooleanSupplier` for the selected state while the popup is closed, holds it in a final
field, and its constructor ends with the full derivation (enabled and selected). `isSelectedAtRest()` is deleted.
`BarlinePopupButton` passes a lambda over its local list of hosted actions
(`anyMatch(SelectableUIAction::isSelected)`), builds its popup toolbar from that local, and loses the field
`barlines`, the second copy of the list that the base holds. `StaffAnnotationPopupButton` and `TupletPopupButton`
pass `() -> false`. The call `refreshFromActions()` at the end of the `BarlinePopupButton` constructor is deleted.
The two private derivations of the base (`setEnabledFromActions`, `refreshFromActions`) can then be private, and the
comment that explains their split goes.

Evidence: `ui/component/BasePopupButton.java:84-107` (the base cannot call the overridable query, so each subclass
that overrides it must remember the call), `ui/component/BarlinePopupButton.java:54-61`, `:80`, `:108-111`. The
subclasses are the three named (`ide_find_references` on `BasePopupButton`, `src/**`).

Ruled out: keep the override and make the base generic (`BasePopupButton<A extends UIAction>` with `actions()`) to
remove the copy. A subclass that omits the call shows a wrong state until the first change of an action.

### C3. `UIAction.showFaceOn` leaves the enabled state alone

**Decision:** `button.setEnabled(isEnabled())` moves from `UIAction.showFaceOn` into `UIAction.configureButton` (`ui/action/UIAction.java`, a file outside the record's *Target*), and the Javadoc of `showFaceOn` reads "a tooltip, an enabled state and a selected state of its own". `BasePopupButton` gets no `showFace`. `TupletPopupButton` calls `actions.tupletAction(TupletGrade.TRIPLET).showFaceOn(this)` after `super`, and its comment and its `refreshFromActions()` call are deleted. `ModeCycleButton` gets one private method that sets its enabled state from `selectModeAction`; the constructor calls it once, and the listener on that action calls it. The other effects of D2 of step 2 are unchanged.

Evidence: `showFaceOn` has two callers outside `UIAction`, and each owns its enabled state: `ui/component/TupletPopupButton.java:43` follows all six actions, and `ui/component/ModeCycleButton.java:66` follows `selectModeAction` (`:53-55`), and gets its first enabled state only as a copy from the current mode action (`ui/action/ModeAction.java:63`). `ToolbarButton` and `ToolbarToggleButton` call only `configureButton` (`:43`; `:38`), so they are unchanged.

Ruled out: a `showFace` method on `BasePopupButton` that calls `showFaceOn` and derives the state again. It repairs an overwrite, and a popup button that calls `showFaceOn` directly is still wrong.

### C4. `BasePopupButton` is abstract

Every popup button is one of its three subclasses, and the base alone has an empty menu.

Evidence: `ide_find_references` on `BasePopupButton`, `src/**`: the three `extends` clauses and no construction.

### C5. The subpackage `ui.component.toolbar` dissolves into `ui.component`

**Decision:** dissolve, as below, and: `src/test/java/songscribe/e2e/LeafDrawingTest.java:46` also changes its import of `MainToolbarPanel`, and `ZoomStatusBarPanel` loses its import of `Toolbar`; `Toolbar.initButton` and `Toolbar.showAsToolbarButton` become package-private with `BUTTON_DIMENSION`, while `Toolbar` and its constructor stay public for `MenuButtonTest`. The con of the second ruled-out structure is: after C1 the cycle stays through `BarlinePopupButton`'s use of `Toolbar`, and ending it would move `BarlinePopupButton` away from its base into a subpackage of three classes that is no system.

`Toolbar` and `MainToolbarPanel` move to `ui.component`, and `toolbar/package-info.java` is deleted. The imports of
the two types change in `ReportPanel`, `MainFrame` and `src/test/java/songscribe/e2e/MenuButtonTest.java`, and go
from the button classes. `Toolbar.initButton` and `showAsToolbarButton` stay on `Toolbar`: each makes a button look
like a button of a toolbar. `Toolbar.BUTTON_DIMENSION` becomes package-private.

Evidence: after step 2 the subpackage holds these two classes. `ToolbarButton`, `ToolbarToggleButton`,
`BasePopupButton`, `ModeCycleButton` and `BarlinePopupButton` import `Toolbar` from it, and `MainToolbarPanel`
builds those classes: each package imports the other. `BUTTON_DIMENSION` is read only by those button classes
(`ide_find_references` on `Toolbar`).

Ruled out:

- move the button classes into the subpackage: `AttachedPopup` and the constructor `ToolbarButton(UIAction, Dimension)`
  must become public for `ZoomStatusBarPanel`, `ChevronMenuButton` and the moved buttons;
- move the three static members to a new type in `ui.component`: `MainToolbarPanel` in the subpackage and the buttons
  in the parent still depend on each other.

### C6. The name of a dotted element is `DottableElement.label()`

**Decision:** as below, and the keys `status.bar.duration.dotted` and `status.bar.duration.double.dotted` (`strings.properties:681-682`) are renamed to `label.element.*` keys, with their values unchanged, by `guides/conventions/strings.md`, because `dom` would otherwise read status bar strings.

`public String label()` on `DottableElement` returns the dot word of `dots()`, when there is one, and then
`getType().label()`, in lower case as `ElementType.label()` does. `StatusBar.getDotPrefix` is deleted, and
`getDurationText` only capitalizes `element.label()`. The Javadoc of `ElementType.label` points to it.
`src/test/java/songscribe/e2e/PreviewTest.java:546-549`, which builds the same name, calls it.

Evidence: `ui/component/StatusBar.java:129-141` uses a `DottableElement` alone. `dom/ElementType.java` `label()`
already gets its words from `Strings`.

Ruled out: the method stays in the status bar, so the rule that joins the dot word to the type name is in a view,
and the test repeats it.

### C7. `StaffAnnotationPopupButton` names its icon size

The literal `20` at `ui/component/StaffAnnotationPopupButton.java:44` becomes a constant `ICON_SIZE_VIEW_PX`, as
`BarlinePopupButton` has.

### C8. What stays

- **The casts to `UIAction`** in `ToolbarButton` and `ToolbarToggleButton` (`:43`, `:49`; `:38`, `:44`). The
  constructors take a `UIAction`, and no code calls `setAction` (text search for `.setAction(` in `src/**/*.java`: no
  match). Java cannot narrow the parameter of `setAction`, and an override that rejects other actions is a guard that
  no caller reaches. The two equal pairs of overrides already delegate to `UIAction`, and the two Swing superclasses
  leave no shared place for them.
- **`@Nullable` on `StatusBar.setContent`**: the notification carries null when there is no preview element.
- **The null branch of `ZoomStatusBarPanel.updateState`**: a zoom percentage between two stops has no menu item.
- **`new ZoomPercent(zoomSlider.getValue())`**: the conversion at the UI boundary, on a slider whose range is that of
  `ZoomPercent`.
- **`popupWillOpen`**, empty in the base: the decision of step 2 (C8 there).
