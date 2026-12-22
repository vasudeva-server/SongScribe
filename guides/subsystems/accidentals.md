# Accidentals

Read `AccidentalChain` first.

## Membership

- `AccidentalChain`
- `AccidentalState`
- `AccidentalScanView`
- `ChainEdit`
- `ProvisionalStamps`
- `AccidentalGeometry`
- `AccidentalAction`
- `AccidentalMenu`
- `AccidentalToolbar`
- `AccidentalMapping`
- `LegacyAccidentals`

## Rules

- Decide which accidental a note writes only through the chain walk, and never ask the notator
  which accidental to write or to confirm one.
- Draw an accidental from the note's stored state alone, and never read the notes to its left at
  render time.
- Measure an edit that is checked for fit before it mutates anything (preview insertion, preview
  replacement, paste, a key edit, a selection action that widens a column) together with the
  accidentals its projected chain walk decides, the lyrics it leaves and the other lines it changes,
  through `EditFitGate`, because an accidental and the mark of a missing lyric are layout width.
- Let every other edit leave a line wider than its fit, to render overflowing and flagged, rather
  than refuse it.
- Give an accidental no hit region of its own, and change it only through the accidental actions
  on the note that carries it.
