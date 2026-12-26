# Preferences

Rules for code that reads, writes or adds a user preference through `Prefs`.

## Rules

- Reach preferences only through `Prefs`, never through the file.
- Keep every global preference in `PrefsKey`. A constant holds the JSON name, the type of the value and the default.
- Bind a control to the `Property` that `Prefs` hands out, and observe that property to react to a change of the preference. See [bindings](bindings.md).
- Give an enum that a preference holds `PrefsValue`; do not convert at the bind site and do not give the enum its own `fromKey`.

### Adding a preference

Add the `UPPER_SNAKE_CASE` constant to `PrefsKey`, with a camelCase JSON name and a sensible default, in alphabetical position.

### Removing a preference

1. Delete the `PrefsKey` constant.
2. Add the JSON name to `PrefsUpgrade.OBSOLETE_KEYS`, because the old key stays in existing users' `prefs.json`.
