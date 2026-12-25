# `OptionDialogs`

Rules for a user-facing alert or confirm.

## Rules

- Show every `JOptionPane`-based dialog through `OptionDialogs`, never through `JOptionPane` directly, because `OptionDialogs` holds the app's rules for every such dialog.
