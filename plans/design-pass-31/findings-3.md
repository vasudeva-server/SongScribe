# Design pass 31, *Lint* — step 3, unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.

**Guards retired: 4** (D1: the script comparison at `ui/renderer/LineInvariants.java:257`; C3: the walk over trailing empty lines, and the two `@Nullable` of `lastElementOf` and `Pass.lastElement`). D2 adds one `@Nullable` storage field.

**Types introduced to carry an invariant the code checks at runtime: 0.** C1 changes the components of two existing types and adds no type; the invariant it carries is an `@invariant` line today, not a runtime check.

## Decisions

### D1. `LintMark.MissingLyric.script` and the guard that reads it

**Decision:** structure B, and `LineInvariants.drawnLyricPlaceholder` is inlined, because it then only
forwards. The mismatch is unreachable: a mark meets a layout only at the paint
(`ui/renderer/LineInvariants.java:238`), at the pointer hit test
(`ui/component/score/LineSelectionHandler.java:161-171`, `:211`) and at
`LineComponent.revealLintMark` (`ui/component/score/LineComponent.java:875`), and no handler of the
script change reaches any of the three.

`MissingLyric(StaffElement element, Script script)` (`lint/LintMark.java:48`) carries the script that the report was linted for, and `MissingLyricCheck.java:57` states as an `@invariant` that it equals the script the check got. The mark's one reader is `LineInvariants.drawnLyricPlaceholder` (`ui/renderer/LineInvariants.java:256-258`): `mark.script() == layoutResult.script() ? layoutResult.getLyricPlaceholder(mark.element()) : null`. `ide_find_references` on `LintMark.MissingLyric` answers no other read of `script()` in production; the tests only construct the record (`src/test/java/songscribe/lint/MissingLyricCheckTest.java:125`, `:143`, `:144`, `:152`, `:153`, `:164`, `:174`, `:181`, `:188`, `:224`, `:235`).

**Who can make the comparison fail.** A report is built for `SongDocument.activeScript` (`ui/component/SongDocument.java:57`, `:119`). A layout is built for `ScoreView.getActiveScript()` (`ui/component/ScoreView.java:1140`, `new LyricMeasurement(getLyricRenderMetrics(), getActiveScript())`, copied to `LayoutResult.script`, `layout/LayoutResult.java:699`). They differ only between `document.setActiveScript` and the invalidation of every line. The only writer of the document's script is `ScoreView.setActiveScript` (`ScoreView.java:703-709`; `SongDocument.setActiveScript` is package-private), and the invalidation is the handler of the notification that it posts (`ScoreView.java:954-957` into `LineComponent.invalidateLayout`, `ui/component/score/LineComponent.java:224-227`). Delivery is synchronous (`message/MessageCenter.java:40`). So only a handler of `ActiveScriptDidChangeNotification` that runs before `ScoreView`'s could read a mark together with a stale layout. The handlers of that notification (`jet_brains_type_hierarchy` on `LintInputsDidChangeNotification`, sub) are `ScoreView.activeScriptDidChange`, `ReportPanel.activeScriptDidChange` (`ui/component/ReportPanel.java:196-199`, which rebuilds rows and posts a mark selection only for a selected lint row, `:218-221`, and a `model.clear()` selects none) and `LintCalloutController.lintInputsDidChange` (`ui/component/score/LintCalloutController.java:105-108`, which hides). None of them reads a placeholder. The paint (`LineRenderer.java:143` is the one `setLintReport` call), the pointer hit test (`LineSelectionHandler.java:166-167`) and the callout (`LineSelectionHandler.markBoundsSs`, `:239-246`) all run after `ensureLayout`. No caller can produce the mismatch, so the comparison is dead.

**Structure A — keep the script on the mark and the comparison (what step 2 C5 settled).**
- Pro: a line laid out under another script than the report's draws no "?" instead of a "?" in the wrong row.
- Con: it guards a case no caller produces; the field has no other reader, so the mark carries one extra value only for that guard, and `MissingLyric` is then the one mark kind with data that the other two do not have.

**Structure B — `MissingLyric(StaffElement element)`; `drawnLyricPlaceholder` answers `layoutResult.getLyricPlaceholder(mark.element())`.** `Script` leaves `LintMark`, so `lint/LintMark.java` no longer imports it; the `@invariant` at `MissingLyricCheck.java:57-58` has nothing to state; `LyricTextRenderer`'s and `LintMark`'s Javadoc lose the clause about the script. `drawnLyricPlaceholder` stays `@Nullable`: `LayoutResult.getLyricPlaceholder` is a lookup that misses for an element with a syllable (`layout/LayoutResult.java:311-318`), which is honestly partial. The three kinds stay three sealed records (C5 of step 2): `MissingLyric` is still the one kind whose "?" is not a hit region, and `drawnLyricPlaceholder(LintMark.MissingLyric, …)` and `MissingLyricHit.mark` stay typed to it.
- Pro: one guard fewer, and a mark is its element and its kind.
- Con: none. A line laid out under a script that the report was not linted for would draw a "?" on a marked element, and no caller does that.

**If B is refused,** C1's reason builds the mark from `(element, script)`, and `LintFinding` carries both.

**Ruled out: move the script to `LintReport` (`report.script()`), keep one comparison per line.** It keeps the dead comparison and adds a script to `LintReport.EMPTY`, which has no script, so `EMPTY` would hold an arbitrary one.

### D2. The script that `Linter` takes: constructor and `getReport`

**Decision:** structure C. The field is storage behind a total `getReport(Script)`, the form of
`LineComponent.layoutResult`, and its stated con is size.

`Linter(Song, Script)` (`lint/Linter.java:51-54`) lints once in the constructor with the script it gets, and `getReport(Script)` (`:62-68`) takes the script again and re-lints when it differs from the one stored in `Linted.activeScript` (`:33`, `:39-41`). The only construction is `SongDocument.java:73` with its own field `activeScript`, and the only production read is `SongDocument.java:119` with the same field. The script of the constructor therefore never differs in production from the first call of `getReport`, and the two are one value stated twice. Step 2 C8 settled that `Linter` does not hold the script, because `SongDocument` owns it.

**Structure A — keep both.**
- Pro: no coupling of `Linter` to the document; `Linter` is a pure cache keyed by `(revision, script)`.
- Con: `new Linter(song, x)` followed by `getReport(y)` lints the song twice and discards the first report. No caller does that today.

**Structure B — `Linter(Song song, Supplier<Script> shownScript)` and `getReport()` with no parameter.** `SongDocument` passes `this::getActiveScript`. The cache key is read from the supplier on each call.
- Pro: the script is stated once, where it is owned, and `getReport()` cannot be asked for a script other than the one the score shows.
- Con: `Linter` then holds a reference back to the document's state, which is the coupling that C8 chose the per-call argument to avoid; a handler that calls `getReport()` mid-dispatch reads whatever the document holds at that moment, where the argument form made the caller say it.

**Structure C — `Linter(Song)`; `linted` is a `@Nullable` field filled by the first `getReport(Script)`.**
- Pro: the script is stated once, as an argument, and `Linter` stays free of the document.
- Con: a nullable field that exists only to avoid one constructor argument, with a null branch in `isCurrent` and in `getReport`; `design.md` answers a nullable cache as "storage, with a total contract", which is true here, but the field is added only for this.

The app acts the same under all three.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. A reason builds its mark; `LintFinding` is `(reason, element)`

**Type change.** `LintReason` gets a fourth constant argument, the constructor of its kind of mark: `REPEAT_NOT_OPENED(LintRule.BALANCED_REPEATS, LintHeading.REPEATS_UNBALANCED, Strings.LINT_REASON_REPEAT_NOT_OPENED, LintMark.Flagged::new)`, and the same for the other seven: `LintMark.Flagged::new` for the three repeat reasons (`lint/LintReason.java:30-35`), `LintMark.MissingLyric::new` for `LYRIC_MISSING` (`:36-37`), `LintMark.FlaggedAnnotation::new` for the four Fine reasons (`:38-45`). It answers `LintMark markOn(StaffElement element)`. `LintFinding` becomes `record LintFinding(LintReason reason, StaffElement element)` with `mark()` answering `reason.markOn(element)`; `rule()`, `heading()` and `description()` stay (`lint/LintFinding.java:26-41`). The three checks build `new LintFinding(reason, element)` at `lint/BalancedRepeatsCheck.java:68`, `lint/MissingLyricCheck.java:70-71` and `lint/UnbalancedFineCheck.java:156`. `LintReport` reads `finding.mark()` at `lint/LintReport.java:57` and `:80` and `:94`, and `ReportRows.java:94` and `LineComponent.java:906-907` read the finding's accessors; none changes.

**Evidence.** `LintFinding(LintReason, LintMark)` accepts all 24 pairs of 8 reasons and 3 kinds, and exactly 8 are right. The call sites that can pair wrongly are the three checks, at 8 reason uses (`BalancedRepeatsCheck.java:59-61`, `MissingLyricCheck.java:71`, `UnbalancedFineCheck.java:108`, `:137`, `:139`, `:149`), all right today; the pairing is stated only as `@invariant` lines (`BalancedRepeatsCheck.java:52-53`, `MissingLyricCheck.java:57-58`) and prose (`UnbalancedFineCheck.java:53-54`). With the change a check cannot name a mark, so the pairing is not a clause to write, and a new reason must name its kind to compile.

**Ruled out.**
- *Typed reasons* (three enums under a sealed `LintReason`, a finding constructor for each): an enum cannot be generic, so this needs three enums and overloads, and it does not tie `LintRule.BALANCED_REPEATS(new BalancedRepeatsCheck())` (`lint/LintRule.java:37`) to its own reasons, so it prevents no mistake that the reason-built mark does not.
- *Factories on `LintFinding`* (`LintFinding.flagged(reason, element)`): the reason is still any of the 8, so the wrong pair is still writable.
- *A guard in the `LintFinding` constructor* that compares the mark's class with the reason's: a runtime check where a total construction exists.
- *Dissolving `LintMark` into an enum kind plus an element*: `drawnLyricPlaceholder(LintMark.MissingLyric, …)` and `LineSelectionHandler.MissingLyricHit.mark` are typed to one kind, and an enum kind makes a call with a `Flagged` mark compile.

`mark()` builds a record on each call. The callers are `LintReport`'s constructor (once for each finding), `findingsAt` (for each finding, on a hover or a tooltip), and `ReportRows` (once); equality of marks is by value (`LintReport.java:60`, `:94`), so nothing depends on identity.

### C2. A check may return a reason of another rule, and the order promise no longer depends on it

A check returns `List<LintFinding>` (`lint/LintCheck.java:39`), and `LintReason.rule()` is the rule of the reason (`lint/LintReason.java:57-59`), so a check can return a finding of another rule: `BALANCED_REPEATS(new MissingLyricCheck())` and `return LintReason.FINE_...` from `BalancedRepeatsCheck` both compile. No caller does: the 8 uses listed in C1 name only the reasons of their own rule. The promise "findings on one element in the declaration order of their rules" (`lint/LintReport.java:86-88`) is met by running the rules in order and a stable sort (`:74-80`), so it holds only while each check returns reasons of its own rule.

**Structure.** The comparator at `LintReport.java:79-80` gets a second key, the finding's own rule: `Comparator.comparing(finding -> finding.element().location(), ElementLocation.SONG_ORDER).thenComparing(LintFinding::rule)`. `LintRule` is an enum, so its natural order is the declaration order. Findings of one rule on one element keep the order of the check, because the sort is stable. The promise is then a function of the findings' own data, whichever check returned them. The only other consumer of `finding.rule()` is `LintReport.blocksPlaybackWithRepeats` (`:105-107`), which reads the reason's rule by design, so a foreign reason blocks playback exactly when its own rule does.

**Ruled out.** A runtime guard in `LintReport.of` (`finding.rule() == rule`): no caller reaches it. A typed check (`LintCheck<R>`): the rule constant and its check stay two statements, so it prevents nothing more (see C1).

### C3. `lastElementOf(Song)` moves from `UnbalancedFineCheck` to `Song`

**Decision:** refused. `visitFine` asks `element.isSongTerminal()`, and `lastElementOf`,
`Pass.lastElement` and both `@Nullable` go. Each song that the app lints ends in its terminal, which is
a bar: `Song` holds that at its constructor (`dom/Song.java:110`), at an appended line (`:388`), at a
deleted line (`:468`) and at a load (`dom/TerminalLoadPass.java:60`). Only a fixture song has a blank
last line or a note as its last element, so those test cases go.

**Move.** `UnbalancedFineCheck.lastElementOf(Song)` (`lint/UnbalancedFineCheck.java:160-172`: the last element of the last line that has elements, or `null` when no line has one) becomes `Song.lastElement()`, `@Nullable`, and the check passes `song.lastElement()` to `Pass`. Its contract is domain-defined and a function of one `Song`'s value, statable without naming the check, so it goes on the type that owns the lines. `jet_brains_find_symbol` on `dom/Song.java` for `*ast*` answers nothing, so `Song` has no equivalent.

**Why not `StaffElement.isSongTerminal()`** (`dom/StaffElement.java`, true for the last element of the last line when it has a terminal type, `dom/TerminalMaintainer.isTerminalAt`): the promise of this check is "the last element of the last line that has elements", and `src/test/java/songscribe/lint/UnbalancedFineCheckTest.java:78-80` states "a Fine on the last bar before a blank line is flagged"; `isTerminalAt` requires `lines.getLast() == line`, so that case is not terminal. The song of a running app always ends in a terminal (`TerminalMaintainer.ensureTerminalAtEndOf`), but a `Song` that does not repair itself does not (`Song.repairsItself`, whose two uses are `Song.java:652` and `TerminalMaintainer.java:147`).

**`@Nullable` answer.** `Song.lastElement()` is honestly partial: a song with no element has none, and `Song`'s own API does not promise a terminal. Its one caller handles it (`element == lastElement` is false for `null`, `UnbalancedFineCheck.java:134`). `Pass.lastElement` stays `@Nullable` for the same reason.

### C4. `LintCheck.check` keeps `activeScript` for the two checks that ignore it

`BalancedRepeatsCheck.check` (`lint/BalancedRepeatsCheck.java:56`) and `UnbalancedFineCheck.check` (`lint/UnbalancedFineCheck.java:87`) take `Script activeScript` and read none of it; `MissingLyricCheck` (`lint/MissingLyricCheck.java:62-69`) is the one that does. Splitting the interface into a song-only check and a script-aware one, or passing a `LintInput`, retires no guard and prevents no mistake that a call site can make: the one runner, `LintRule.check` (`lint/LintRule.java:61-63`), passes the same two values to every check, and an ignored script changes no result. The split would make `LintRule` hold two kinds of check and dispatch on them, so that a rule that starts to read the script would change its constant's constructor. That is added structure, and it stays as one uniform signature (settled in step 2 C4).

### C5. `LintRule.blocksPlaybackWithRepeats()` stays a method that one constant overrides

`BALANCED_REPEATS` overrides it with `return true` and the comment "Playback cannot follow broken repeats" (`lint/LintRule.java:37-43`); the default is `false` (`:57-59`); the one reader is `LintReport.blocksPlaybackWithRepeats` (`lint/LintReport.java:105-107`), and the one reader of that is `ui/action/UIAction.java:662` (`ide_find_references`).

**Structure.** It stays. The fact belongs to the rule, because it states what a breach of that rule does to playback, and a constant-specific body places the reason on the one constant that has it.

**Ruled out.**
- *A `boolean` constructor argument* (`BALANCED_REPEATS(new BalancedRepeatsCheck(), true)`): the `true` says nothing at the declaration, and the reason comment would move to a line that does not state what is true.
- *`LintReport` compares with `LintRule.BALANCED_REPEATS`*: the report would name one rule, so a second rule that blocks playback is an edit of `LintReport` and not of the rule that has the property.
- *An enum of what a rule blocks* (the shape step 2 D1 removed): it would have one constant.

### C6. Guards and `@Nullable` that stay

- `LintReport` constructor `if (!marks.contains(mark))` (`lint/LintReport.java:60`) is reached: `UnbalancedFineCheck` gives a Fine on a non-bar element that no reference follows both `FINE_NOT_ON_BAR` (`:137`) and `FINE_NOT_REFERENCED` (`:108`), two findings with equal `FlaggedAnnotation` marks on one element, and the element then has one mark. Stays.
- `LintReport.marksOn` answers `List.of()` for an element with no mark (`:109-112`): a map lookup that misses, honestly partial and total in its contract. Stays.
- `UnbalancedFineCheck.visit` returns for `attachment == null` (`:117-119`): `StaffElement.findAttachment` is a lookup that misses. Stays.
- `LineInvariants.drawnLyricPlaceholder` `@Nullable` return: after D1-B it is the miss of `LayoutResult.getLyricPlaceholder`. Stays. The `IllegalStateException`s of `LineSelectionHandler.markBoundsSs` (`:233`, `:243`) are for the rows that own `ui/component/score`.
- `Pass.lastElement` and `Song.lastElement()`: C3.
- No guard of the target throws or returns an early default for a value that no caller produces, other than D1's.
