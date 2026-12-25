# `OptionDialogs`

Rules for a user-facing alert or confirm.

## Rules

- Show every `JOptionPane`-based dialog through `OptionDialogs`, never through `JOptionPane` directly, because going direct loses suppression in headless and test contexts, the log line, the error beep, `Strings` resolution, the standard key bindings and positioning.
