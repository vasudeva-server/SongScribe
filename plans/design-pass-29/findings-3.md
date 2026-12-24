# Design pass 29, step 3 — unrepresentable states and placement of *Bindings*

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `plans/`.
"Query" is `ide_find_references` on the named symbol, over the whole project.

**Guards retired, `@Nullable` included: 16** — C1 (2), C2 (1), C4 (2), C5 (3), C6 (4), C8 (3), C10 (1).

**Types introduced to carry an invariant that the code checks at runtime: 1** — the field writer of C2.
C3 and D1 introduce types for invariants that no code checks today, so they are not in this count.

## Decisions

### D1. The two sides of `bindBidirectional(a, b)` can be transposed

**Decision:** Structure A, for both overloads. `StoredProperty<T>` is a sealed interface that extends
`Property<T>`, and it means a view of storage that outlives the binding. It permits only the converted
property, which `ViewProperty.converted` returns. Both `bindBidirectional` overloads take a `StoredProperty`
first. The `Transform` overload is not safe as it is, because C6 makes both sides of
`PreferencesDialog.java:539-545` a `Property<Integer>`. The two cons of A name no production call.

`binding/Bindings.java:177` takes two `Property<T>`, and the order decides which side overwrites the
other at registration. The five production calls put the preference first
(`ui/dialog/PreferencesDialog.java:205,213,222,356,361`). A transposed call compiles and writes the
initial state of the control into the stored preference. The `Transform` overload (`Bindings.java:207`)
is not affected in practice, because its two sides have different types.
`.claude/rules/java.md` asks for a record for two adjacent parameters of one type, but a record with two
components of type `Property<T>` is transposed in the same way, so it is ruled out.

**Structure A — the stored side has its own type.** A `StoredProperty<T> extends Property<T>` is what
`ViewProperty.converted` (`binding/ViewProperty.java:67`) returns, whose only caller is `Prefs`, and the
two-argument overload is `bindBidirectional(StoredProperty<T> stored, Property<T> view)`.

- Pro: each of the five calls stops compiling when it is transposed.
- Con: an identity binding between two controls, or between a `ValueProperty` and a control, can no
  longer use this overload. It must pass an identity `Transform` to the other one, which is
  transposable. No production caller does this today.
- Con: two stored values remain transposable. No production caller binds two.

**Structure B — the call names the winner.** `bindings.from(a).bindBidirectional(b)`, with the
`Transform` form beside it.

- Pro: the call reads as its direction, and every pair of properties can still be bound.
- Con: `from(control).bindBidirectional(preference)` at `PreferencesDialog.java:205` still compiles and
  still overwrites the preference.

**Structure C — keep the signature.**

- Pro: one method, and `a` is documented as the winner (`Bindings.java:159`).
- Con: the transposition above, with nothing at the call site to show the direction.

I lean to A, because it is the only one that the compiler checks.

## Confirmations

**Decision:** confirmed as written, except C2, C5, C7, C13 and C14, which carry their own line.

### C1. `Binding`: `written` goes, and `lastWritten` is not `@Nullable`

`binding/Binding.java:45-46,64-69,87`. Both constructor paths leave `written` true, so it only forces the
first `apply`. The correct structure: the constructor assigns `lastWritten = value.get()` on both paths,
and `InitialWrite.WRITE` then writes it to the target under the guard, by the same write method that
`apply` uses. `apply` compares with `Objects.equals` alone, and `lastWritten` is a plain `T`.

The other checks stay: `guard.isRaised()` (`:78`) drops the echo of a two-way write, and the
unchanged-value stop (`:87`) is a promise of `Bindings.bind`.

### C2. `BoundText`: the writer of a field is an object, so the no-association branch of `write` goes

**Decision:** one object, not a writer and a pair. `BoundText` itself becomes the instance. It holds the field,
the property and the `applying` flag, it is the client property of the field, and it has `write`. The static
`setText` of C9 is the only lookup.

`ui/binding/BoundText.java:66-81`. Both callers of `write` (`ui/binding/Controls.java:259,285`) run
after `associate` (`:265`), so `association == null` (`:69`) is unreachable. The correct structure: a
nested writer object holds the field and the `applying` flag and has `write(String)`. The factory makes
the writer, then the property over `writer::write`, then stores the pair on the field. `write` looks
nothing up.

The other checks stay: `associationOf` is honestly partial (`@Nullable`, `:103`), because a field with no
property is normal and `JTextField`'s constructor calls `setText` before any association. So
`association == null` and `association.applying` in `routed` (`:95`) stay, the second against recursion.

### C3. The text factory accepts only a control that routes `setText`

`Controls.java:91-96` states in Javadoc that an `ON_COMMIT` property over a plain `JTextComponent` goes
stale on `setText`. Every control that production binds is a `MyJTextField` or a `MyJTextArea`
(`SongSettingsTitleTab.java:84,86,100`, `SongSettingsAttributionTab.java:117-121`,
`SongSettingsDateInputRow.java:104`, `AnnotationDialog.java:95`, `OtherValueDialog.java:51`). The correct
structure: an interface `RoutesTextWrites` in `ui/binding`, implemented by `MyJTextField` and
`MyJTextArea`, and `Controls.text` takes `<F extends JTextComponent & RoutesTextWrites>`. The
precondition leaves the Javadoc. `typedText` keeps `JTextComponent`. The dependency still runs from
`ui/component` to `ui/binding`.

No real downside.

### C4. A `setText(null)` is converted where it enters

`BoundText.java:92,95` answers `false` for `null`, so `MyJTextField.setText(null)` on an `ON_COMMIT`
field empties the document and notifies nothing. The correct structure: the method of C9 converts `null`
to `""` before it routes, and the routing takes a non-null `String`. The `text == null` guard and the
`@Nullable` go. The overrides keep `@Nullable`, which `JTextComponent` requires. An unbound field ends
with the same empty document. If C9 is refused, each override converts.

### C5. `radioGroup` takes a total function, so a missing button cannot be written

**Decision:** confirmed, but the factory builds no map from constant to button. The write calls `buttonFor`
directly, because `Map.get` is nullable and would keep the third guard.

`Controls.java:200-218` checks at runtime that the map is not empty and names every constant, and
`select` (`:344-349`) checks the lookup again, which the factory has made unreachable. The correct
structure: `radioGroup(Class<E> type, Function<E, AbstractButton> buttonFor)`, where each caller writes
an exhaustive `switch` with no `default`. The factory builds its own map from the constants. The three
guards go. Callers: `PreferencesDialog.java:207,215,224,236`, `AnnotationDialog.java:111,119`.

No real downside.

`chosenConstant` (`:333-342`) stays: a new `ButtonGroup` has no selection, and Swing returns `null` for
it. To select an initial constant in the factory would make each caller invent one that its binding then
overwrites. Every production caller writes the property before it reads it
(`AnnotationDialog.java:177-178`, and the preference binding in `PreferencesDialog`).

### C6. `selectedIndex` is a `Property<Integer>`, as the other views of a selection are — this corrects a defect

`Controls.java:81-88,170-189` turns Swing's -1 into `null`. The only caller has no use for `null`:
`PreferencesDialog.java:576-579` throws on it. It can arrive. The list binds Ctrl+Space to
`toggleAndAnchor` (`BasicLookAndFeel`), which removes the selection with an event that is not adjusting.
`JList` runs the listener added last first, and the listener of this view is added after
`keepSelectionNonEmpty` (`PreferencesDialog.java:472,541`). So the view notifies with no selection before
the dialog restores it, and `indexToProgram` throws on the EDT. This is read from the source and was not
run.

The correct structure: the view notifies only for a selection, its read throws
`IllegalStateException` for none (as `item` and `radioGroup` do), and it is a `Property<Integer>`.
`selectionOf`, `NO_SELECTED_INDEX`, both `@Nullable` and the `index == null` branch of the writer
(`:174`) go, as do the `@Nullable` and the guard of `indexToProgram` (row 23's file, not counted).
`getValueIsAdjusting` (`:183`) stays.

No real downside: no caller has "nothing selected" as a value.

### C7. "The list always has a selection" moves from `PreferencesDialog` to `Controls.selectedIndex`

**Decision:** confirmed. The view restores the row on an adjusting event too, as the dialog does now, or a
Cmd-click shows the row without its selection until the button is released.

`keepSelectionNonEmpty` (`PreferencesDialog.java:663-682`) restores the last selection after a
modifier click or key. The view of C6 owns the invariant that its value is always a row, so it restores
the last selected row itself, and the dialog method is deleted. If C6 is refused, the method stays in the
dialog.

No real downside.

### C8. The normalizer of the text factory is total

`Controls.java:246-247,271,276`. An absent normalizer is `UnaryOperator.identity()`, which the
two-argument `text` passes. Then `textProperty` is the three-argument `text` itself. The `@Nullable` and
both `normalizer != null` checks go. With `WHILE_TYPING` the focus listener then writes nothing and
notifies nothing. `normalized.equals` (`:281`) stays: it stops a write that changes nothing.

### C9. The two `setText` overrides call one method of `BoundText`

`ui/component/MyJTextField.java:64-68` and `MyJTextArea.java:65-69` repeat "route, and if refused call
`super`". `routed` (`BoundText.java:92`) returns a boolean that the caller must obey. The correct
structure: `BoundText.setText(field, text, super::setText)`, which routes into the property or calls the
given document write. `routed` is then private. The invariant that `BoundText` owns is that a write
reaches the document exactly once.

No real downside.

### C10. `Observers`: the `cancelled` flag goes

`binding/Observers.java:39-46`. Every holder of a `Subscription` cancels it once and then drops it:
`Bindings.dispose` clears its list (`Bindings.java:266-271`), `Computed.cancel` clears its map and
`relink` removes the entry (`Computed.java:66-72,106-109`), and `Binding.cancel` has only `Bindings` as a
caller. The correct structure: `add` returns `() -> observers.remove(onNotify)`, and `Subscription` no
longer promises to be idempotent. `Bindings.dispose` stays idempotent, because it clears its list.

No real downside.

### C11. The view of a `NumericSpinner` belongs to `NumericSpinner`, and `Controls.number` is deleted

`Controls.java:153-163` requires in Javadoc a model whose values are `Number`s and never `null`, and
casts. Its only caller is `ui/dialog/TempoSection.java:114`, on a `NumericSpinner`, which is a component
of this repository whose values are always integers (`ui/component/NumericSpinner.java`). The correct
structure, as `TickSlider.tickValue()` has it: `NumericSpinner` offers a `Property<Integer>` of its value,
read from its `SpinnerNumberModel`. The precondition and the cast to `Number` go, and
`TempoSection.java:191` no longer calls `intValue()`. The invariant that the spinner owns is the type and
range of its value.

No real downside.

### C12. `ObservableValue` and `Property` are sealed

`binding/ObservableValue.java:30`, `Property.java:34`. The correct structure: `ObservableValue` permits
`TrackedValue` and `Property`; `Property` permits `ValueProperty`, `ViewProperty` and the converted
record of `ViewProperty`, which becomes package-private because a `permits` clause cannot name a private
member of another class. All of them are in `songscribe.binding`. `WritableValue` stays open.

No real downside.

### C13. `observe` leaves the public interface, so only `Bindings` can take an observation

**Decision:** hidden, in another form. The converted property is a final class that extends `TrackedValue`. It
shares the `Observers` of its source and reads the source through `read()`, so a dependency is recorded once.
Every implementer of `ObservableValue` is then a `TrackedValue`, `observe` is one package-private method on
`TrackedValue`, and one exhaustive `switch` with one case converts. `Subscription` is package-private.

`ObservableValue.java:46`. Query on `ObservableValue#observe`: the only production calls are in
`binding` (`Binding.java:62`, `Bindings.java:246`, `Computed.java:114`). The correct structure, on C12:
the interface does not declare `observe`; `TrackedValue.observe` and that of the converted record are
package-private; one package-private static method of `Observers` takes an `ObservableValue` and
dispatches with an exhaustive `switch` on those two types. `Subscription` becomes package-private.

No real downside. The other structures have one: to make the two interfaces into classes, with a
package-private `observe`, means `ViewProperty` cannot extend both `Property` and `ObservableView`, so it
repeats the reader and `notifyObservers`; to leave `observe` public lets the next caller drop a
`Subscription` outside any `Bindings`.

If C12 is refused, `observe` stays public.

### C14. `associate` and `write` of `BoundText` are not public

**Decision:** confirmed, on the object of C2.

`BoundText.java:62,66`. Query: the only callers are `Controls.java:259,265,285`, in the same package.
Both become package-private, `write` as the method of the writer of C2.

No real downside.

### C15. Preconditions that stay in Javadoc

- `Controls.item` (`Controls.java:126-129`): an uneditable combo with a selection. `JComboBox` cannot
  carry either fact. No production combo is editable. The guard of `selectedItem` (`:326-328`) stays,
  because Swing answers -1 for an empty model or a `null` selection.
- One property for each text control (`Controls.java:63-64`): no production caller makes a second, so a
  check in `associate` would be a guard with no producer.
- A `Bindings` is not used after `dispose` (`Bindings.java:253-256`): the only production `dispose` is
  `BaseDialog`'s, and it cancels the effect that could register later bindings
  (`PreferencesDialog.java:474`). A check would have no producer.
- A view is not built over a control that outlives its `Bindings` (`Controls.java:70-74`): no production
  caller does this.

### C16. The other guards and `@Nullable` of `binding` stay

- `Computed.evaluate`, `evaluating` (`Computed.java:77-81`): a body can reach the value that it defines,
  for example `requireValid(valid)` in `BaseDialog` compiles and makes that cycle. Without the check it
  is a stack overflow with no cause named. The `stale` check (`:52`) and the two `contains` checks of
  `relink` (`:106,113`) are the cache and the dependency set, not guards.
- `DependencyTracker` (`DependencyTracker.java`): `ThreadLocal<@Nullable Set<…>>`, `previous == null` and
  `into != null` are honestly partial — most reads are made while nothing records.
- `ValueProperty.set`, `Objects.equals` (`ValueProperty.java:64`): the change-only promise.
- The `T extends @Nullable Object` bounds: absence is a value that the graph carries.
- `Controls.java:237`, the `SELECTED` filter: a radio group notifies once for one change.
- `Widgets` and `Timing` have no guard and no `@Nullable`.

## Questions for the user

None.
