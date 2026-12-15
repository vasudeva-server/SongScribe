# Vocabulary

## Rules

- Never call a code boundary (a conversion point, a variation point, a test injection point, or the
  contact between two subsystems) a "seam", because the word covers so many senses that it names
  none of them.
- Name what the boundary does instead: what it converts between, what varies, what is injected, or
  what the two sides are.
- Call the whole of `songscribe.ui.dialog` "the dialog framework", and call how data crosses
  between a dialog and the rest of the application "the dialog interface". See
  [dialogs](dialogs.md).
- Name what establishes or edits a key a "key", and name only what is drawn from it a "key
  signature". See [key changes](../concepts/key-changes.md).
