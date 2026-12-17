# Key Changes

Read `KeyChangeElement` first.

## Membership

- `Key`
- `KeyChangeElement`
- `KeyChangeSite`
- `KeyEdit`
- `KeyChangeStranding`
- `KeyInheritance`
- `KeySignatureExtent`
- `KeySignatureAppearance`
- `KeySignatureRenderer`
- `LineKeyChange`
- `LineKeys`
- `CautionaryKeySignature`
- `KeyEditFitCalculator`
- `RedundantKeyRule`
- `StrandedKeyChangeException`
- `KeyChangeAction`
- `KeyChangeDialogController`
- `KeyChangeDialog`
- `KeyCellRenderer`
- `KeyDisplay`
- `LegacyKeyType`

## Rules

- Ask one question, the key in effect at a position, and never read a line's own key and its
  mid-line key changes as two storages.
- Derive which lines a key move reaches (inherited keys re-derived, lines a view re-solves,
  key changes stranded, lines measured before a commit) from the one enumeration of key-moving
  changes, because a second enumeration disagrees silently.
- Remove a stranded key change in every edit that moves a key, and reject a file that holds
  one, because neither covers the other.
- Put that removal inside the operation that makes the edit, never in the controller that calls it.
- Ask the placement predicate whether a position accepts a key change, and keep every position
  rule out of command availability, because an unavailable position must show as an insertion
  marker that disappears.
- Convert the legacy format's key pair only in its reader.
