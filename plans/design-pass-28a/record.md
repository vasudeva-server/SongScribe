# Design Pass — Preferences, file types and document fonts

Run by `/design-pass 28a` — register row `28a + 28c + 28d`, *Preferences, file types and document fonts*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/prefs/` (`Prefs`, `PrefsKey`,
`PrefsLocation`, `PrefsStore`, `PrefsUpgrade`, `PrefsValue`, `RecentDocumentsManager`, `SliderStep`,
`StartupAction`, `package-info`), `src/main/java/songscribe/util/LengthUnit.java`,
`src/main/java/songscribe/util/FileUtils.java`, `src/main/java/songscribe/font/DocumentFonts.java`,
`src/main/java/songscribe/font/FontKey.java`, `src/main/java/songscribe/font/ReferenceInk.java`,
`src/main/java/songscribe/font/SourceSans3Font.java`.
Tests: `src/test/java/songscribe/prefs/PrefsStoreTest.java`,
`src/test/java/songscribe/font/ReferenceInkTest.java`,
`src/test/java/songscribe/prefs/PrefsUpgradeTest.java`,
`src/test/java/songscribe/prefs/RecentDocumentsManagerTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 alone: its items create and dissolve types. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | No promise about music. |
| 5 Tests and test-only surface | ✅ | n/a | — | `Prefs.reset`, `default-overrides.json` and `SourceSans3Font.install` are deleted; the test seed is `src/test/prefs/prefs.json`. `songscribe.prefsDir` stays. `PlaybackTest` and `PreferencesDialogTest` changed how they restore preferences and have not been run. |
| 6 Coverage and mutation | ✅ | n/a | — | No mutation run. |
| 7 Review | 🔄 | n/a | — | Result: 26 findings and 1 later one fixed, none left open. The user decided that an unreadable preferences file is replaced at the next write, with no copy. The playback settings are one computed value; the positions of dialogs live in the preferences only; a save follows a chain of links. The advisor declined the claim that the `props` import lost a spelling, and moved the reason for `FROM_SOURCE` to `PrefsStore.newView`. |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- `Prefs.reset` has no production caller. It goes when the tests that call it build their own store,
  together with the word `reset` in the class Javadoc of `Prefs` and of `PrefsStore`. `PrefsStore` needs a test of an empty file, of text that is not JSON, and of JSON that is
  not an object: each starts with no stored values.
- The compiler does not enforce one rule: every property of one key comes from one `ViewProperty`
  (`PrefsStore.property`), so that a write through one notifies the others. Keep one view for each key.
- `prefs/PrefsStoreTest`, then `prefs/PrefsTest`, was changed by pass 29. It is untriaged, with the cases
  of a damaged list, of a list of text and of text where a number belongs.
- `DocumentFonts` (`font/DocumentFonts.java`) was changed by the `/check` of pass 16d1. For each `FontKey`
  it holds the `DocumentFont` that the document states (a name and a `FontSize`) and the installed `Font`
  that draws it, resolved once when it is built: `get` answers the stated font, which a save writes, and
  `getFont` the drawing font, a substitute where the name is not installed. Equality is of the stated fonts.
  `stating(Map<FontKey, DocumentFont>)` builds it from what a file states and takes `FontKey.builtInFont`
  for a role the map lacks. `HeaderBuilder` writes the name and the size from `get`, and bold and italic
  from `getFont`. `withFont(FontKey, DocumentFont)` has six callers, two in each song settings tab.
  `DocumentFont` and `FontSize` are reviewed; the row reviews the rest of `DocumentFonts` against that split.

## Findings raised

- **→ Step 4.** The contract of `PrefsStore` promises that the observers of one key run in the order in
  which they registered.
- **→ Step 5.** `Prefs.reset` has two e2e callers, which run against the store of the process and cannot
  build their own: `src/test/java/songscribe/e2e/PlaybackTest.java:96` and
  `src/test/java/songscribe/e2e/PreferencesDialogTest.java:138`.
- **→ Step 5.** `SourceSans3Font.install()` has only test callers (`src/test/java/songscribe/UnitTest.java:102`,
  `src/test/java/songscribe/font/InstalledFontsTest.java:70`); production calls `installRegular` and
  `installRemaining` (`util/UIUtils.java:618`, `:631`).
- **→ Step 5.** The system property `songscribe.prefsDir` and the file `default-overrides.json` of
  `PrefsLocation` are set only by the test task (`build.gradle.kts:250-255`); `PrefsLocation.resolve` gives
  `defaultOverrides` as `null` on every other path.
- **→ Step 6.** The user decided that a value that the new version already saved wins over the value in the
  old `props` file. The old file supplies only the settings that the store does not hold.

## Domain promises decided
