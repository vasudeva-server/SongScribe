# Preferences

Rules for code that reads, writes or adds a user preference through `Prefs`.

## Rules

- Reach preferences only through `Prefs`, never through the file.
- Keep global preferences in `PrefsKey` and `user-defaults.json`, and per-song document settings in `SystemPrefsKey` and `system-defaults.json`.
- Give every constant except the sentinel `PrefsKey.ALL` an entry in its own enum's defaults file, and never put a key in both files, because nothing in the build checks this and a scalar read of a key with no default throws at runtime.
- Cast a number read from a map preference through `Number`, because Gson deserializes numbers inside nested objects as `Double`.

  ```java
  int width = ((Number) geometry.get("width")).intValue();
  ```

- Bind a control to the `Property` that `Prefs` hands out, and do not subscribe to the notification for it. See [bindings](bindings.md).
- Store an enum-valued preference through `PrefsValue` and read it with the choice getter; do not convert at the bind site and do not give the enum its own `fromKey`.
### Adding a preference

1. Decide whether it is global or a per-song document setting; that decides the enum and the defaults file.
2. Add a camelCase entry with a sensible default to the defaults file.
3. Add the `UPPER_SNAKE_CASE` constant to the matching enum, with a constructor argument that exactly matches the JSON key, in alphabetical position.

### Removing a preference

1. Delete the `PrefsKey` constant and its `user-defaults.json` entry.
2. Add the JSON key to `PrefsUpgrade.OBSOLETE_KEYS`, because the old key stays in existing users' `prefs.json`.

Deleting a `SystemPrefsKey` constant and its `system-defaults.json` entry is the whole removal, because system keys are never written to `prefs.json`.
