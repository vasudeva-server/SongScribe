# Clipboard

Read `FragmentPaste` first.

## Membership

- `songscribe.ui.clipboard`
- `Fragment`
- `FragmentPaste`
- `PasteSpanReconciliation`
- `ClipboardDidChangeNotification`
- `PastePlacement`
- `ScoreFocusedEditAction`
- `RangeEditAction`

## Rules

- Make every clipboard gesture one modification bracket, because a paste over a selection
  deletes and inserts and the user undoes it as one action.
- Ask the user every question before the bracket opens, because declining must change nothing and
  leave no undo step.
- Keep a rule that holds for every placement in `InsertionPointMode`, never in a client,
  because `PastePlacement` is one of several clients.
