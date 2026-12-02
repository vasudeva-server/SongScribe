# Design pass 9 — Lyrics: test-only surface

Paths are under `src/main/java/songscribe/` for production and `src/test/java/songscribe/` for tests. Line numbers are from the tree at `39b5deb2`.

## What it found

The target is the fourteen types in `findings-5.md`, and `StaffElement`'s lyric store (`getLyricForScript`, `getLyrics`, `putLyric`, `removeLyricForScript`), which step 6 changed. Each non-private member was checked with `jet_brains_find_referencing_symbols`.

**No member falls into any of the four kinds.**

- **Genuinely test-only.** Every non-private member has a production caller. The members that tests call (`LyricChain.write`, `deleteLyric`, `backwardStretch`, `forwardStretch`, `coveringLyricSpan`, `ForwardStretch.reached`; `LyricPosition.at`, `nextSyllableSlot`, `previousSyllableSlot`; `SyllabicSequence.advance`; `SyllableText.of`, `value`; `StaffElement.getLyrics`, `putLyric`; `LyricRun.syncGraceHostMelisma`) each have one in `dom`, `io`, `layout`, `lint` or `ui`. The two members that step 6 added to production, `GraceGlissandoLoadPass.run` and `RecordedChange.glissandoRemoved`, are called from the load.
- **A replaceable process-global.** None. The only static state is `LyricChain.LOG`, a logger.
- **Misnamed internal API.** None reached from a test only.
- **Lifecycle.** No type has an `initialize()`.

No test in scope uses reflection (`setAccessible`, `getDeclaredField`, `getDeclaredMethod`, `MethodHandles`). `e2e/LyricEditorAcrossLineBreakTest` reaches the editor through `ScoreView.getActiveLyricEditor` and `LineComponent.getLayoutResult`, and production calls both (`LineComponent.clicked`, `LineRenderer.buildInvariants`, and others).

### Outside this step's axis

Four public members have callers only in their own type or in `dom`. No test calls any of them, so none is test-only surface. Step 5's item 14 made the members it listed private or package-private; these four were not on its list.

## What needs deciding

Each item is a design flaw, not a defect. Whether to fix it now or carry it forward is yours.

1. `SyllableEnd.opensLyricSpan` **and** `SyllableEnd.syllabicAfter` **are public** (`dom/SyllableEnd.java:59`, `:70`). The one caller of `opensLyricSpan` is `Lyric.Syllable.opensLyricSpan` (`dom/Lyric.java:54`). The one caller of `syllabicAfter` is `SyllabicSequence.advance`. Correct structure: both package-private. `continuesWord`, `isCompound` and `startsMelisma` stay public, because `io`, `layout` and `ui` call them.
2. `Lyric.Carrier.withEnd` **is public** (`dom/Lyric.java:79`). Its callers are `Lyric.Carrier.withMelismaClosed` and `LyricChain.buildBackwardChain`. Correct structure: package-private. `Lyric.Syllable.withEnd` stays public, because `LegacyLyricsImporter.LyricWriter.closeMelisma` (`io/`) calls it.
3. `StoredLyric.COMPOUND_WORD_MARKER` **is public** (`io/StoredLyric.java:47`). Its readers are `COMPOUND_WORD_MARKERS` and `storedText`, both in `StoredLyric`. Correct structure: private, like `LEGACY_COMPOUND_WORD_MARKER`.

---
roughdraft: "1.0"
comments:
  rd-c1:
    body: all fixes approved
    by: user
    at: "2026-12-02T04:50:08.935Z"
    scope: document
