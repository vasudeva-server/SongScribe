# Bindings

Rules for code that wires a component with `Bindings`, in a dialog or in a long-lived view.

## Rules

- Do not hand-wire a Swing listener for state a binding can carry.
- Keep storage in the control, and use a `ValueProperty` only for state with no control behind it, because a value nothing observes is a plain field.
- Declare absence with a `@Nullable` type argument, never with an empty string, a placeholder object or a separate "is set" flag.
- Create a `computed` through the owner's `Bindings`, and read its inputs through `ObservableValue`s only, because a direct control read is invisible to the dependency tracker.
- Write a single-source transform as the `Function` overload of `bind`, and a value derived from several sources as `bindings.computed`; `ObservableValue` has no `map`, `combine` or boolean combinators.
- Run an effect that must fire only on a real change through `onNotify` on a `ValueProperty` bound from the `Computed`, because a `Computed` notifies whenever any dependency notifies, not when its value changes.
- State a rule shared by a binding, an input guard and a controller's `validate` as one named domain function that all three call, because a rule inside `songscribe.binding` cannot be reached from a controller and the second copy tells the user something different about one mistake. See [dialogs](dialogs.md).
- Bind a button adapter on item events and never on action events, because an action listener does not fire on a programmatic write.