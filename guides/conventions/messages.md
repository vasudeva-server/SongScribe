# Messages

## Naming

- Name a state change `*DidChangeNotification`, name any other event for what did, was or will
  happen (`DocumentDidLoadNotification`, `DocumentWasSavedNotification`,
  `MenuWillOpenNotification`), and put both in `songscribe.message.notification`.
- Give a message final fields and getters only, and pass its data through the constructor.
- Name a handler for a `*Notification` after the class minus `Notification`
  (`SongDidChangeNotification` becomes `songDidChange`).
- Prefix a catch-all handler with `on`.
- Append a purpose suffix to each handler when one class handles the same message at two
  priorities, so that the two are told apart by name.

## Posting

- Never construct a change notification for the document directly, because it is posted
  automatically when the outermost modification bracket closes.
- Post a message only for an event, which any number of handlers may receive, and call a method
  for a request to one known receiver, because the bus delivers a post with no handler without
  complaint, so a request whose handler was renamed still compiles and does nothing.

## Priority

- Name a priority only where the order between handlers of one message matters, because naming
  one reorders that handler against every handler that names none.
- Name a level of `HandlerPriority`, never a literal or an arithmetic on a level, because a
  literal compiles and falls outside the levels every other handler is ordered against.

## Handlers

- Give messages that share a reaction an abstract supertype, and handle the supertype once.

## Subscribing

- Subscribe in the constructor. Implement `Disposable` when the class subscribes through a
  `MessageSubscription` and an owner retires its instances.
- Keep a strong reference to a subscriber for as long as it should receive messages.
- Register a process-lifetime subscriber with `MessageSubscription.addProcessListener`, and drop
  the reference; a static field kept only to prevent collection is
  not needed.
- Dispose a subscriber to retire it, because it keeps receiving messages after its last
  reference is dropped until the collector runs.
