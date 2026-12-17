# Design pass 31, *Lint* — step 2, class design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.

## Decisions

### D1. Whether what a finding blocks is a set of flags, or only "blocks playback"

**Decision:** structure B. `LintRule.Flag` and `hasFlag` go. `Output.confirm` asks
`LintReport.isEmpty()`, and `LintReport` answers whether a finding of a playback-blocking rule exists.
What an output does with a finding is stated at `Output`.

Every rule carries `Flag.BLOCKS_OUTPUT` (`lint/LintRule.java:40`, `:43`, `:46`); only
`BALANCED_REPEATS` also carries `BLOCKS_PLAYBACK` (`:40`). So `report.hasFlag(BLOCKS_OUTPUT)`
(`ui/Output.java:77`) answers the same as "the report has a finding" for every report that can
exist. The plan that introduced the flags stated it as a rule: "every rule carries `BLOCKS_SAVE`"
(`git show acabd34b`, the deleted plan text; the flag was renamed to `BLOCKS_OUTPUT` in
`621c569a`). No rule in history lacked the output flag: `git log -S"BLOCKS_OUTPUT" -- src/main/java`
gives `621c569a` and `95ef97cb`, and each version of `LintRule` in them gives every
constant the output flag.

**Structure A — keep `LintRule.Flag` and a set of flags for each rule.**
`LintReport.hasFlag(Flag)` stays, and both gates (`ui/Output.java:77`,
`ui/action/UIAction.java:667`) ask it.

- Pro: the two gates ask one question in one form, and `LintRule` declares in one place what each
  rule blocks.
- Con: `BLOCKS_OUTPUT` varies over nothing. The constructor `LintRule(LintCheck, EnumSet<Flag>)`
  accepts an empty set, so a rule whose findings the Messages panel shows as errors and that
  blocks neither output nor playback is writable, against the type's own statement that "every
  breach is an error" (`lint/LintRule.java`, class Javadoc).

**Structure B — every finding blocks output; a rule states only whether it blocks the start of
playback with repeats.** `Flag` and `hasFlag` go. `Output.confirm` asks the report whether it has
a finding, which is what `LintReport.isEmpty()` (`lint/LintReport.java:108`) answers and nothing
calls today (see C3). `UIAction.hasPlaybackBlockingFinding` asks `LintReport` whether a finding of
a playback-blocking rule exists. Step 3 decides the form of the one remaining rule property.

- Pro: a rule that blocks nothing cannot be written, and the output gate holds for every rule
  with no declaration to forget.
- Con: none found in the code. The only case B makes harder is a rule that must not block
  output, and no such rule exists or existed.

The app acts the same under both.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. A lint reason has no type; `Violation` and `LintFinding` are one concept

**Structure.** A new enum `lint/LintReason`, one constant for each thing a check can find wrong.
Each constant holds the `LintRule` it belongs to, its `LintHeading`, and its `Strings` key, and
answers `rule()`, `heading()` and `description()`:

| Constant | Rule | Heading | String key |
|---|---|---|---|
| `REPEAT_NOT_OPENED` | `BALANCED_REPEATS` | `REPEATS_UNBALANCED` | `LINT_REASON_REPEAT_NOT_OPENED` |
| `REPEAT_NESTED` | `BALANCED_REPEATS` | `REPEATS_UNBALANCED` | `LINT_REASON_REPEAT_NESTED` |
| `REPEAT_NOT_CLOSED` | `BALANCED_REPEATS` | `REPEATS_UNBALANCED` | `LINT_REASON_REPEAT_NOT_CLOSED` |
| `LYRIC_MISSING` | `MISSING_LYRIC` | `LYRIC_MISSING` | `LINT_REASON_LYRIC_MISSING` |
| `FINE_NOT_ON_BAR` | `UNBALANCED_FINE` | `FINE_UNBALANCED` | `LINT_REASON_FINE_NOT_ON_BAR` |
| `FINE_ON_LAST_BAR` | `UNBALANCED_FINE` | `FINE_UNBALANCED` | `LINT_REASON_FINE_ON_LAST_BAR` |
| `FINE_NOT_REFERENCED` | `UNBALANCED_FINE` | `FINE_UNBALANCED` | `LINT_REASON_FINE_NOT_REFERENCED` |
| `FINE_REFERENCE_WITHOUT_FINE` | `UNBALANCED_FINE` | `FINE_MISSING` | `LINT_REASON_FINE_REFERENCE_WITHOUT_FINE` |

`LintFinding` becomes `record LintFinding(LintReason reason, LintMark mark)`, with `rule()`,
`heading()` and `description()` answered from the reason. `Violation` is deleted, and so is the
private enum `UnbalancedFineCheck.Problem`, which is this concept for one check.
`LintCheck.check` and `LintRule.check` return `List<LintFinding>`, and `LintReport.of` no longer
pairs a rule with a violation. No consumer outside `lint` changes: each reads
`finding.heading().text()`, `finding.description()` and `finding.mark()`
(`report/ReportRows.java:94`, `:101`; `ui/component/score/LineComponent.java:907`).

**Evidence.**

- `Violation(LintHeading heading, String description, LintMark mark)` (`lint/Violation.java:28`)
  takes any heading with any string. The three checks build it from eight fixed pairs:
  `lint/BalancedRepeatsCheck.java:70-71`, `lint/MissingLyricCheck.java:64` and `:72`,
  `lint/UnbalancedFineCheck.java:93-106` and `:173-174`.
- `LintFinding(LintRule rule, Violation violation)` (`lint/LintFinding.java:27`) forwards
  `heading`, `description` and `mark`. `ide_find_references` on the component
  `LintFinding#violation` answers three uses, all the forwarders in `LintFinding.java:30`, `:34`,
  `:38`. `ide_find_references` on `Violation` answers no production use outside `lint`.
- `LintReport.of` pairs whatever rule is running with whatever its check returns
  (`lint/LintReport.java:85`), so a finding whose heading belongs to another rule is writable.
- The tests already model the missing type: `record Reason(LintHeading heading, String
  descriptionKey)` (`src/test/java/songscribe/lint/LintSongs.java:146`).
- `LintReason` names `LintRule` constants, and `LintRule` constructs the checks, whose
  constructors and static initializers name no `LintReason` (the checks hold no field but
  `UnbalancedFineCheck.FINE_TEXT` and `REFERENCE_PATTERN`), so the enums have no initialization
  cycle.

**Ruled out: keep `Violation(LintReason, LintMark)` as the check's result and
`LintFinding(LintRule, Violation)` around it.** A reason then still pairs with a rule it does not
belong to at `lint/LintReport.java:85`, and the two records stay one concept with three
forwarders between them.

**Owner named for step 3.** Each reason gives one kind of mark: the repeat reasons
`LintMark.Flagged`, `LYRIC_MISSING` `LintMark.MissingLyric`, the Fine reasons
`LintMark.FlaggedAnnotation`. Today that is an `@invariant` line in each check's Javadoc.
`LintFinding` is the type that holds both the reason and the mark, so it owns this.

### C2. `LintHeading` stays a type of its own

Three reasons share `FINE_UNBALANCED` and three share `REPEATS_UNBALANCED`
(`lint/UnbalancedFineCheck.java:94-96`, `lint/BalancedRepeatsCheck.java:70`), so the heading is a
concept apart from the reason, and the enum is what gives those reasons one string. It has the
shape of its neighbor `dom/ChangeHeading`, with `dom/ChangeReason` beside it.

`LintHeading` and `ChangeHeading` get no common supertype: no consumer takes either heading. Both
become a `String` before they meet, in `ReportRow.LintRow(String heading, …)`
(`report/ReportRow.java:50`, built at `report/ReportRows.java:101`).

### C3. `LintReport.isEmpty()` is dead

**Decision:** it stays, as D1 and C6 use it.

`ide_find_references` on `songscribe.lint.LintReport#isEmpty()`, scope `project_files`, answers
zero uses. Under D1 structure A it is deleted. Under structure B it is the question
`Output.confirm` asks, and it stays.

### C4. One algorithm for each rule: `LintCheck` stays, with three classes

What varies between rules is the algorithm and nothing else, and `LintCheck`
(`lint/LintCheck.java`) is shaped around exactly that. The three implementations are the three arguments at `lint/LintRule.java:40`, `:43`,
`:46`, and `LintRule.check` is the only caller. Constant-specific bodies in `LintRule` would put
three algorithms, each with its own contract and private helpers
(`lint/UnbalancedFineCheck.java:93-191`), into the type that declares the rules; that is the con that
rules it out.

### C5. `LintMark` stays three kinds

`Flagged`, `FlaggedAnnotation` and `MissingLyric` differ in what the score draws and where the
pointer finds it, and the renderer dispatches on the kind with no default
(`LineInvariants.lintOn`, from `ui/renderer/LineInvariants.java:222`). `MissingLyric.script` stays on the mark: its one
reader draws the "?" only when the mark's script is the script laid out
(`ui/renderer/LineInvariants.java:257`; `ide_find_references` on `MissingLyric#script` answers
that use alone), and it makes a "?" in one script a different mark from a "?" on the same element
in another, where `LintReport.findingsAt` compares marks by `equals` (`lint/LintReport.java:105`).

### C6. `LintReport.hasMissingLyricMark()` stays tied to one kind

**Decision:** it is deleted, with the field and the bookkeeping behind it. The hit test of the "?"
returns early when the report is empty. Otherwise it makes one map lookup for each element of the
line. Each caller finds the hit region first (`ui/component/score/LineComponent.java:530`, `:832`),
which needs the layout result too, so the wider guard adds no case that throws.

Its one caller is the hit test of the "?" on every pointer move
(`ui/component/score/LineSelectionHandler.java:157`). `MissingLyric` is the only kind drawn where
the line has no hit region, so it is the only kind a caller asks for in bulk. A query that takes
a kind has no second caller. Deleting it makes the handler walk every element of the line, with
a map lookup each, on each pointer move over a song with no "?"
(`LineSelectionHandler.java:164-166`).

### C7. `Linter` and `LintInputsDidChangeNotification` stay two things

They are not two statements of one fact. `Linter` decides when a report is no longer valid, by
the song's revision and the shown script (`lint/Linter.java:39-41`, `:63`), so a reader never
gets a report of an older song. `LintInputsDidChangeNotification` is the supertype of
`SongDidChangeNotification`, `ActiveScriptDidChangeNotification` and
`DocumentDidLoadNotification` (`jet_brains_type_hierarchy`, `sub`), and tells what shows a
finding when to ask again (`ui/component/ScoreView.java:963`,
`ui/action/UIAction.java:794`, `ui/component/score/LintCalloutController.java:106`).

Ruled out: `Linter` subscribes to the notification and drops its report then, with no revision
key. A handler of the same notification that runs before the linter's, such as
`UIAction.lintInputsDidChange` reading `hasPlaybackBlockingFinding` (`UIAction.java:667`, `:794`),
would read the report of the song before the edit.

### C8. `LintReport.of` stays the place that runs the rules, and `Linter` stays the holder

`LintReport.of(Song, Script)` (`lint/LintReport.java:80`) builds a report; `Linter` holds the
current one for an open song (`ui/component/SongDocument.java:59`, `:73`, `:118`). Neither is two
concepts. `Linter` takes the script as an argument on each call instead of holding it, because
`SongDocument` owns the active script (its field `activeScript`, and `setActiveScript`), and a second
copy in `Linter` would be state to keep in step.

### C9. `LintReport.EMPTY` stays

It has a production reader: the default of `LineInvariants.Builder`
(`ui/renderer/LineInvariants.java:525`). `ide_find_references` on `LintReport#EMPTY` answers that
use and two in tests. Whether that default should exist is a question about `LineInvariants`, for
the row that owns it: `Builder.setLintReport` has one caller
(`ui/component/score/LineRenderer.java:143`).
