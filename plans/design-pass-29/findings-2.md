# Design pass 29, step 2 — class design of *Bindings*

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.
"Query" is `ide_find_references` on the named symbol, over `src/**`, unless stated otherwise.

## Decisions

### D1. Where the converted property lives, and whether the value hierarchy can be closed

**Decision:** Structure A, with the conversion owned by `ViewProperty`. A `ViewProperty<A>` yields a
`Property<B>` for a `Transform<A, B>`, and the result shares the observers of its source. There is no public
converted type, and nothing is added to `ObservableValue`, `Property` or `Bindings`. `Prefs` calls it on the
`ViewProperty<Object>` that it holds, and `Prefs.ConvertedView` is deleted. The con of A is not real: only
`Prefs` and `Controls` hold a reference of type `ViewProperty`, and a dialog receives a `Property`, so
`PreferencesDialog` cannot write the second spelling. Every implementer of `ObservableValue` and `Property` is
then in `binding`, and step 3 can seal both.

`prefs/Prefs.java:249-269` declares `ConvertedView<T>`, the only implementer of `Property` (and of
`ObservableValue`) outside `binding`. Query: `jet_brains_type_hierarchy` on `ObservableValue`, `sub`,
unlimited depth, answers `Computed`, `ObservableView`, `Property` → `ValueProperty`, `ViewProperty`,
`Prefs/ConvertedView`. It is a `Property<Object>` seen through a `decode` and an `encode` function
(`Prefs.java:157,167,187`), which is the concept that `binding/Transform.java:31-34` already types as
`forward` and `backward`. So one concept, a two-way conversion between a stored type and a shown type,
has two shapes.

`binding/ObservableValue.java:33-35` obliges every implementation of `get` to call
`DependencyTracker.track(this)`. `DependencyTracker` is package-private
(`binding/DependencyTracker.java:34`), so `ConvertedView.get` (`Prefs.java:256-258`) cannot meet the
obligation. It is correct today only because it delegates to a tracked `ViewProperty`.
`binding/package-info.java:31-33` still tells a reader to "implement `ObservableValue`,
`WritableValue` or `Property`" over other storage, which an outside type cannot do correctly.

**Structure A — the converted property is a type of `binding`.**

```
ObservableValue<T>            (every implementer in binding)
 ├─ Computed<T>
 ├─ ObservableView<T>
 │    └─ ViewProperty<T> ───────┐
 └─ Property<T> ◄───────────────┤   (also WritableValue<T>)
      ├─ ValueProperty<T>       │
      ├─ ViewProperty<T> ◄──────┘
      └─ converted property: a Property<A> seen through a Transform<A, B> as a Property<B>

WritableValue<T>              (stays open: Widgets and the dialogs write lambdas)
```

`Prefs.intProperty`, `booleanProperty` and `choiceProperty` build their result from the stored
`ViewProperty<Object>` and a `Transform<Object, T>`, and `Prefs.ConvertedView` is deleted (row 28a's
file). `binding/package-info.java:31-33` says instead that a view over other storage is an
`ObservableView` or a `ViewProperty`.

- Pro: every implementer of `ObservableValue` is then in `binding`, so the tracking obligation of
  `ObservableValue.java:33` has an owner that step 3 can make unbreakable. Today it is a sentence that
  one implementer cannot obey.
- Pro: `Transform` is the one shape of a two-way conversion.
- Con: a two-way conversion between a preference and a control can then be written two ways, as
  `bindBidirectional(a, b, transform)` (`ui/dialog/PreferencesDialog.java:366-372,374-378,385-389,539-545`)
  or as `bindBidirectional(<a converted by transform>, b)`. `guides/conventions/bindings.md` rule 5 says
  that `ObservableValue` has no `map`; a converted `Property` is a `map` in both directions, so the rule
  gains an exception, or the converted property stays unreachable from outside `binding` except through
  a factory that only storage adapters are told to use.

**Structure B — the hierarchy stays open, and `ConvertedView` stays in `Prefs`.**

`binding/package-info.java:31-33` is corrected to say that an outside type either constructs an
`ObservableView` or a `ViewProperty`, or delegates every read to one.

- Pro: `binding` keeps one route for a conversion, the `Transform` overload of `bindBidirectional`,
  and rule 5 of the guide stands unchanged.
- Con: the tracking obligation stays a convention. A second outside implementer that reads its own
  storage in `get`, instead of delegating as `Prefs.java:257` does, is invisible to every `computed`
  that reads it, and nothing reports it (`ObservableValue.java:34-35` states this failure).
- Con: `decode`/`encode` at `Prefs.java:251-252` stay a second shape of `Transform`.

**Ruled out — one typed `ViewProperty` per call**, straight over the store, with no converted layer.
`Prefs.java:272-281` keeps exactly one view per key so that `notifyProperties` (`Prefs.java:446-460`)
reaches every observer; a view per call of `Prefs.intProperty` would be registered with the store on
each opening of `PreferencesDialog` and never released. One typed view per key needs the key to carry
its type, which `Prefs.java:246-247` says it does not, and that is row 28a's decision.

I lean to A, because its con is a second spelling of a correct binding, while B's con is a silent
stale value. The advisor decides.

## Confirmations

**Decision:** confirmed as written, except C4, C7 and C8, which carry their own line. After C6, C3 counts
four kinds of binding.

### C1. The interfaces of a value: nothing changes

`ObservableValue` (read and observe), `WritableValue` (write only) and `Property` (both) are three
concepts with three types. What varies is the capability, and the split is what makes
`Bindings.bind(WritableValue, ObservableValue)` (`binding/Bindings.java:117`) refuse a sink as a
source at compile time. `WritableValue` stays an open functional interface: its implementers are the
five lambdas of `ui/binding/Widgets.java:52-75` and five in `ui/dialog` (query:
`jet_brains_type_hierarchy` on `WritableValue`, `sub`).

### C2. `ValueProperty` and `ViewProperty` stay two types

They look like one concept, a readable, writable, observable value, but they differ in what a
notification means, and the guide depends on the difference. `ValueProperty.set`
(`binding/ValueProperty.java:66-73`) notifies only on a change; `ViewProperty.set`
(`binding/ViewProperty.java:52-58`) notifies on every write or leaves it to the storage. Rule 6 of
`guides/conventions/bindings.md` (the change-only effect) needs the first. Folding `ValueProperty` into
a `ViewProperty` over a local field would make `SongSettingsTitleTab.java:179`
(`onNotify(subtitleEmpty, this::repackToContent)`) repack on every keystroke.

### C3. What varies in a binding is a `Supplier`, and stays one

The five kinds of binding (`Bindings.java:118,153,193,253,254`) differ only in the value they compute,
so `Binding` takes a `Supplier<T>` (`binding/Binding.java:41`) and has no subclass. A two-way binding
is two `Binding`s that share one `WriteGuard` (`Bindings.java:252-254`), and has no type of its own:
nothing outside `bindBidirectional` holds or names the pair. `WriteGuard` stays a type because the two
halves must share one instance. Deliberately not abstracted: no `map`, `combine` or boolean
combinators on `ObservableValue` (guide, rule 5), subject to D1.

### C4. `Controls` and `Widgets` stay static factories, one per control kind

**Decision:** confirmed. `Widgets.enabled`, `visible` and `labelText` stay as the named sinks of the package,
although each is only a method reference. `Widgets.preview` goes for the direction of its dependency (C7), not
because it is thin.

What varies is the Swing route that each control reports on. Every factory returns a `ViewProperty`
or a lambda, and no adapter has state of its own beyond that, so there is no class per control.
`Timing` (two constants) and `ViewProperty.WriteNotification` (two constants) are modes that are
already enums.

### C5. Dead: `Controls.value(JSlider)` — delete

`ui/binding/Controls.java:171-180`. Query on `songscribe.ui.binding.Controls#value`: 0 usages, in
production and in tests. `git log -S'Controls.value(' -- src/main` finds no commit, so it never had a
caller.

### C6. Dead in production: the merge overload `Bindings.bind(Property, ObservableValue, BiFunction)` — delete

`binding/Bindings.java:188-194`. Query on
`songscribe.binding.Bindings#bind(Property, ObservableValue, BiFunction)`: one call,
`src/test/java/songscribe/binding/BindingsTest.java:211`, and one `{@link}` at `Bindings.java:59`. No
production caller. The test `testFixedPointMergeSettlesRatherThanAccumulating` goes with it.

### C7. A view over a component of this repository belongs to that component, not to `ui/binding`

**Decision:** confirmed, with a different con for the adapters where they are now. The `FROM_WRITE` of
`Controls.tick` must agree with `TickSlider.setSnappedValue`, which does not report. Two classes hold that one
invariant, in Javadoc only, and `TickSlider.tickListeners` is a second observer list.

`ui/binding` and `ui/component` depend on each other today:

- `ui/binding/Widgets.java:31,73-75` → `ui/component/score/TitlePreview` (the claim of the map,
  confirmed);
- `ui/binding/Controls.java:51,216-225` → `ui/component/TickSlider`;
- `ui/component/MyJTextField.java:65` and `MyJTextArea.java:66` → `ui/binding/BoundText`.

The structure with no cycle: `Controls` and `Widgets` hold views over Swing's own controls only, as
`CLAUDE.md` already says of the package, and a component of this repository offers its own view.

- `TickSlider` owns the `Property<Integer>` of its position. Its `addTickListener` and
  `setSnappedValue` have no caller except `Controls.tick` (queries: `Controls.java:222` and
  `Controls.java:219` are the only code usages), so they exist only to be wrapped. The three callers
  are `ui/dialog/PreferencesDialog.java:368,376,387`.
- `Widgets.preview` is deleted. It is `preview::setContent` and nothing more, and
  `TitlePreview.setContent` has no other caller (query: `Widgets.java:74` only). The two call sites,
  `ui/dialog/SongSettingsTitleTab.java:165,169`, pass `titlePreview::setContent`, as the same class
  already passes lambdas for its other sinks.

The dependency then runs one way, `ui/component` → `ui/binding` → `binding`. Leaving the two adapters
where they are has this con: `ui/binding` cannot be compiled, read or tested without row 25's
components. Step 3 decides the form of the member on `TickSlider`.

### C8. Owner of "every read is tracked": the `ObservableValue` hierarchy inside `binding`

**Decision:** the owner is a class, not the root interface: one abstract base in `binding` under
`ObservableValue`, which `Computed`, `ObservableView` and `ValueProperty` extend. It holds the `Observers`, the
`observe` method and the `track` call. `Observers` stays the owner of the list itself. To seal the interface
alone leaves all three copies.

No type carries it today. Three `get` bodies each repeat the call
(`binding/Computed.java:53`, `ObservableView.java:46`, `ValueProperty.java:42`), and the same three
types each repeat the observer list and `observe` (`Computed.java:38,63-65`, `ObservableView.java:37,52-54`,
`ValueProperty.java:33,76-78`). The owner is the hierarchy's root in `binding`. Whether it can be
closed depends on D1; step 3 decides the form.

### C9. Owner of "every observation is released with its owner": `Bindings`

`Bindings.computed` is an instance method for exactly this reason (`Bindings.java:67-72`), but
`ObservableValue.observe` is callable by anyone. Query on `songscribe.binding.ObservableValue#observe`,
production: `Bindings.java:286`, `Binding.java:62`, `Computed.java:122`, and one call outside the
package, `ui/component/MainFrame.java:632`, which drops the `Subscription`.

`MainFrame.java:629-632` reads the status once, then observes it, which is
`bind(WritableValue, ObservableValue)` written by hand. The structure: `MainFrame` holds a `Bindings`
and binds `Actions.TOGGLE_MESSAGES_ACTION::setStatus` to `reportPanel.status()` (row 25's file). Then no
production code outside `binding` calls `observe`, and step 3 decides how `Bindings` keeps it so.

### C10. `BoundText` stays one type

It is the association between a text control and its property, and the route for a stray `setText`.
It is a client property and not a field for the reason at `ui/binding/BoundText.java:33-36`. Its
`applying` flag is not a `WriteGuard`: `WriteGuard` is shared by two `Binding`s and is package-private
to `binding`, while this flag belongs to one control.

### C11. `Subscription` on `Binding` and `Computed` stays

Both implement it so that `Bindings.registered` (`Bindings.java:46`) holds one kind of thing to
cancel. `Computed` is a value and a registration at once, which is what lets `dispose` release the
observations a derivation holds on its dependencies (`Computed.java:73-81`).
