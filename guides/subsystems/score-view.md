# The Score View

Read `ScoreView` first.

## Membership

- `ScoreView`
- `ScoreViewController`
- `ScoreViewRefresh`
- `ScoreInputHandler`
- `ScoreKeyBindings`
- `DeferredAlerts`
- `songscribe.ui.component.score`

## Rules

- Never handle the mouse events of a score component in an ancestor that works out where the click
  landed, because the toolkit hands a click to the deepest component under the point that has
  listeners.
- Show an alert through `DeferredAlerts` when a handler of a notification or a press of the mouse causes
  it, because a modal alert that opens inside either one runs before the code that caused it is done.
- Enable an action only when the precondition of the request it calls holds, because the request
  exits the application on a broken precondition and nothing else guards it.
- Test `ScoreView.isDraggingNotes` in a new command that is neither a key on the score nor a `UIAction`, because undo
  does not know about dragged notes until the drag ends.
