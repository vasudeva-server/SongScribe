# Design pass 9, step 3 — references

The call sites of the members that phases 1 and 2 of `plans/design-pass-9/step-3-unrepresentable-states.md` delete or change, found before they change. Each line gives the file, the referencing symbol and the line, and the member referenced. Markdown files are left out.

## Lyric/extend (`Lyric#extend()`)

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/buildBackwardChain` (line 871) — `Lyric/extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricRowDescription` (line 990) — `Lyric/extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricRowDescription` (line 991) — `Lyric/extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricSpanEnd` (line 459) — `Lyric/extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricSpanEnd` (line 464) — `Lyric/extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/settleMelismaAcross/isOpenBefore` (line 62) — `Lyric/extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/terminatePrecedingContinueChain` (line 824) — `Lyric/extend`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/opensLyricSpan` (line 184) — `Lyric/extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/LyricEditor/openingExtend` (line 269) — `Lyric/extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` (line 957) — `Lyric/extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` (line 975) — `Lyric/extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` (line 978) — `Lyric/extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec/extend` (line 1059) — `Lyric/extend`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/extendAt` (line 67) — `Lyric/extend`

## Lyric/isCarrier (`Lyric.isCarrier(Extend)`)

- `src/main/java/songscribe/dom/LyricWrite.java` — `LyricWrite/isCarrier` (line 30) — `Lyric/isCarrier`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11` (line 422) — `Lyric/isCarrier`
- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric` (line 513) — `Lyric/isCarrier`

## Lyric/syllabicContinues

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/Syllable` (line 83) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/stripCompoundMarker/link` (line 60) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt/derived` (line 152) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt/prevContinues` (line 149) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/breakHyphenChain` (line 786) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/isInsideHyphenChain` (line 772) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/isWordContinuingLyric` (line 406) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/previousLyricContinues` (line 303) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/reletterSyllable/newSyllabic` (line 274) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/pairMelisma/carried` (line 250) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/dom/Song.java` — `Song/getLyricsText` (line 351) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11` (line 434) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric` (line 523) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/layout/ElementColumnBuilder.java` — `ElementColumnBuilder/buildColumnForBeam/isHyphenated` (line 123) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/layout/LyricEditFitCalculator.java` — `LyricEditFitCalculator/lyricEditFits/link` (line 53) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/build/opensHyphen` (line 248) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/opensExtender` (line 418) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner/existingContinues` (line 952) — `Lyric/syllabicContinues`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleHyphen` (line 1188) — `Lyric/syllabicContinues`

## Lyric/Syllable (the record: every construction and use)

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/withMelisma` (line 97) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/withMelisma` (line 98) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric` (line 33) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/Sought/matches` (line 399) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/adjustSuccessorAfterMelismaCarrier/syllable` (line 521) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt/prevContinues/previousSyllable` (line 148) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt/syllable` (line 140) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt` (line 158) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/breakHyphenChain/backSyllable` (line 785) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/buildBackwardChain/syllable` (line 877) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/buildBackwardChain` (line 882) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/buildBackwardChain` (line 883) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/closeMelismaAt/syllable` (line 126) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/closeMelismaAt` (line 126) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/closeMelismaAt` (line 127) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/endWordAt/syllable` (line 177) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/fixSuccessorSyllabic/successorSyllable` (line 260) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/isInsideHyphenChain/backSyllable` (line 771) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/isWordContinuingLyric/syllable` (line 405) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricRowDescription/syllable` (line 980) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/previousLyricContinues/previousSyllable` (line 302) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/reletterSyllable/syllable` (line 272) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/replaceSyllabicAndCompound/syllable` (line 288) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/replaceSyllabicAndCompound` (line 290) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/rewriteLyricExtend/closed/syllable` (line 943) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/rewriteLyricExtend/closed` (line 943) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/setMelisma/melisma` (line 694) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/setMelisma/syllable` (line 697) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/syncGraceHostMelisma/graceHasSyllable` (line 650) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/syncGraceHostMelisma` (line 656) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/syncGraceHostMelisma` (line 688) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/transferLyric/sourceSyllable` (line 617) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/transferLyric` (line 623) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` (line 230) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` (line 231) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/link[4]` (line 41) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/pairMelisma/carried/graceSyllable` (line 248) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/pairMelisma/carried` (line 249) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/scriptsWithWordEndIn` (line 132) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/Song.java` — `Song/getLyricsText/syllable` (line 338) — `Lyric/Syllable`
- `src/main/java/songscribe/dom/Song.java` — `Song/getLyricsText` (line 345) — `Lyric/Syllable`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/importLine` (line 182) — `Lyric/Syllable`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/importLine` (line 183) — `Lyric/Syllable`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11` (line 443) — `Lyric/Syllable`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11` (line 444) — `Lyric/Syllable`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/addLyrics/syllable` (line 55) — `Lyric/Syllable`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/syllableText/syllable` (line 95) — `Lyric/Syllable`
- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric` (line 534) — `Lyric/Syllable`
- `src/main/java/songscribe/layout/ElementColumn.java` — `ElementColumn/getSyllable/syllable` (line 286) — `Lyric/Syllable`
- `src/main/java/songscribe/layout/ElementColumnBuilder.java` — `ElementColumnBuilder/buildColumnForBeam/isHyphenated/hyphenSyllable` (line 122) — `Lyric/Syllable`
- `src/main/java/songscribe/layout/ElementColumnBuilder.java` — `ElementColumnBuilder/buildColumnForBeam/lyricText/syllable` (line 105) — `Lyric/Syllable`
- `src/main/java/songscribe/layout/HorizontalSpacingCalculator.java` — `HorizontalSpacingCalculator/trailingReservationSs/syllable` (line 390) — `Lyric/Syllable`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/build/syllable` (line 208) — `Lyric/Syllable`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/opensExtender/syllable` (line 417) — `Lyric/Syllable`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/LyricEditor/existingText/openingSyllable` (line 284) — `Lyric/Syllable`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/applyDismissAdjustment` (line 1398) — `Lyric/Syllable`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner/existingSyllable/syllable` (line 948) — `Lyric/Syllable`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitOpName/beforeText/existingSyllable` (line 853) — `Lyric/Syllable`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits` (line 808) — `Lyric/Syllable`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits` (line 809) — `Lyric/Syllable`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleHyphen/backSyllable` (line 1187) — `Lyric/Syllable`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleUnderscore` (line 1258) — `Lyric/Syllable`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec/syllable` (line 1061) — `Lyric/Syllable`
- `src/main/java/songscribe/ui/component/score/LineComponent.java` — `LineComponent/editableLyricElement/syllable` (line 597) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricsOf/syllable` (line 110) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/pairedGrace/grace` (line 95) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/testTheSuccessorsSyllabicChainBreaksOnlyForARunHoldingASyllableSlot` (line 172) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/testTheSuccessorsSyllabicChainBreaksOnlyForARunHoldingASyllableSlot` (line 179) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/backwardCases` (line 221) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/backwardCases` (line 222) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllabicAt/syllable` (line 60) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllable[1]` (line 42) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/orderCases` (line 271) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/orderCases` (line 272) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/withLyric` (line 476) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script1First` (line 40) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script1Replacement` (line 43) — `Lyric/Syllable`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script2` (line 41) — `Lyric/Syllable`
- `src/test/java/songscribe/io/musicxml/LyricScriptRoundTripTest.java` — `LyricScriptRoundTripTest/testALyricNumberLoadsAsItsScriptAndWritesBackWithTheSameNumber` (line 96) — `Lyric/Syllable`
- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java` — `HorizontalSpacingCalculatorTest/testAFittingLineLeavesRoomForTheConnectorAfterItsLastSyllable/song` (line 100) — `Lyric/Syllable`
- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java` — `HorizontalSpacingCalculatorTest/testAFittingLineLeavesRoomForTheConnectorAfterItsLastSyllable/song` (line 101) — `Lyric/Syllable`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/lyricOf` (line 332) — `Lyric/Syllable`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/syllableColumn` (line 438) — `Lyric/Syllable`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAHyphenOpenedOnAGraceNoteReachesPastTheHostThatCanBearNoSyllable/opening` (line 138) — `Lyric/Syllable`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAPlaceholderTakesNoSpaceAndTouchesNoConnector/closingLyric` (line 252) — `Lyric/Syllable`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAPlaceholderTakesNoSpaceAndTouchesNoConnector/openingLyric` (line 249) — `Lyric/Syllable`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAPlaceholderTakesNoSpaceAndTouchesNoConnector/openingLyric` (line 251) — `Lyric/Syllable`
- `src/test/java/songscribe/layout/VoltaAlignmentFixtureTest.java` — `VoltaAlignmentFixtureTest/labelFirstNote` (line 384) — `Lyric/Syllable`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/pairedGraceNote` (line 142) — `Lyric/Syllable`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/sung` (line 117) — `Lyric/Syllable`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveLatinBare` (line 122) — `Lyric/Syllable`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/secondScriptMissingOnOneNote` (line 255) — `Lyric/Syllable`

## Lyric/Syllable/syllabic

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/Syllable` (line 83) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/Syllable` (line 85) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/withMelisma` (line 98) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt/derived` (line 152) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt/prevContinues` (line 149) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt` (line 154) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/breakHyphenChain` (line 786) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/buildBackwardChain` (line 883) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/endWordAt` (line 185) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/endWordAt` (line 187) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/isInsideHyphenChain` (line 772) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/isWordContinuingLyric` (line 406) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricRowDescription` (line 981) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/previousLyricContinues` (line 303) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/reletterSyllable/newSyllabic` (line 274) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/reletterSyllable` (line 277) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/reletterSyllable` (line 279) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/pairMelisma/carried` (line 250) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/dom/Song.java` — `Song/getLyricsText` (line 351) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/addLyrics` (line 68) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/layout/ElementColumnBuilder.java` — `ElementColumnBuilder/buildColumnForBeam/isHyphenated` (line 123) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/build/opensHyphen` (line 248) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/opensExtender` (line 418) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner/existingContinues` (line 952) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleHyphen` (line 1188) — `Lyric/Syllable/syllabic`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec/syllableEnd` (line 1078) — `Lyric/Syllable/syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricsOf` (line 111) — `Lyric/Syllable/syllabic`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllabicAt` (line 60) — `Lyric/Syllable/syllabic`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/orderCases` (line 272) — `Lyric/Syllable/syllabic`

## Lyric/Syllable/compound

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/Syllable (constructor check), Lyric/Syllable/withMelisma` — `Lyric/Syllable/compound`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt` — `Lyric/Syllable/compound`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/endWordAt` — `Lyric/Syllable/compound`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/isWordContinuingLyric` — `Lyric/Syllable/compound`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricRowDescription` — `Lyric/Syllable/compound`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/reletterSyllable` — `Lyric/Syllable/compound`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun (class Javadoc {@link Lyric.Syllable#compound()})` — `Lyric/Syllable/compound`
- `src/main/java/songscribe/dom/Song.java` — `Song/getLyricsText` — `Lyric/Syllable/compound`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/syllableText` — `Lyric/Syllable/compound`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` — `Lyric/Syllable/compound`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec` — `Lyric/Syllable/compound`

## Lyric/Syllable/melisma

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/extend, Lyric/Syllable/withMelisma` — `Lyric/Syllable/melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt` — `Lyric/Syllable/melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/closeMelismaAt` — `Lyric/Syllable/melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/replaceSyllabicAndCompound` — `Lyric/Syllable/melisma`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/pairMelisma` — `Lyric/Syllable/melisma`
- `src/main/java/songscribe/dom/Song.java` — `Song/getLyricsText` — `Lyric/Syllable/melisma`

## Lyric/Syllable/withMelisma

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/closeMelismaAt` — `Lyric/Syllable/withMelisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/rewriteLyricExtend` — `Lyric/Syllable/withMelisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/setMelisma` — `Lyric/Syllable/withMelisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/transferLyric` — `Lyric/Syllable/withMelisma`

## Lyric/Syllable/Melisma

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/Melisma/of` (line 107) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/melisma` (line 74) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/withMelisma/melisma` (line 97) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/buildBackwardChain` (line 883) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/closeMelismaAt` (line 126) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/closeMelismaAt` (line 127) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/rewriteLyricExtend/closed` (line 943) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/setMelisma/melisma` (line 694) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/syncGraceHostMelisma` (line 656) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/syncGraceHostMelisma` (line 688) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/transferLyric` (line 623) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` (line 231) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/pairMelisma/carried` (line 249) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/dom/Song.java` — `Song/getLyricsText` (line 345) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/importLine` (line 183) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11` (line 444) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric` (line 534) — `Lyric/Syllable/Melisma`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits` (line 809) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/pairedGrace/grace` (line 95) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/testTheSuccessorsSyllabicChainBreaksOnlyForARunHoldingASyllableSlot` (line 172) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/backwardCases` (line 222) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllable[1]` (line 42) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/withLyric` (line 476) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script1First` (line 40) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script1Replacement` (line 43) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script2` (line 41) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java` — `HorizontalSpacingCalculatorTest/testAFittingLineLeavesRoomForTheConnectorAfterItsLastSyllable/song` (line 101) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/lyricOf` (line 332) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/syllableColumn` (line 438) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAHyphenOpenedOnAGraceNoteReachesPastTheHostThatCanBearNoSyllable/opening` (line 138) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAPlaceholderTakesNoSpaceAndTouchesNoConnector/closingLyric` (line 252) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAPlaceholderTakesNoSpaceAndTouchesNoConnector/openingLyric` (line 251) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/layout/VoltaAlignmentFixtureTest.java` — `VoltaAlignmentFixtureTest/labelFirstNote` (line 384) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/pairedGraceNote` (line 142) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/sung` (line 117) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveLatinBare` (line 122) — `Lyric/Syllable/Melisma`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/secondScriptMissingOnOneNote` (line 255) — `Lyric/Syllable/Melisma`

## Lyric/Syllable/Melisma/of

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` (line 231) — `Lyric/Syllable/Melisma/of`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/importLine` (line 183) — `Lyric/Syllable/Melisma/of`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11` (line 444) — `Lyric/Syllable/Melisma/of`
- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric` (line 534) — `Lyric/Syllable/Melisma/of`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits` (line 809) — `Lyric/Syllable/Melisma/of`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllable[1]` (line 42) — `Lyric/Syllable/Melisma/of`
- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java` — `HorizontalSpacingCalculatorTest/testAFittingLineLeavesRoomForTheConnectorAfterItsLastSyllable/song` (line 101) — `Lyric/Syllable/Melisma/of`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/syllableColumn` (line 438) — `Lyric/Syllable/Melisma/of`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAPlaceholderTakesNoSpaceAndTouchesNoConnector/openingLyric` (line 251) — `Lyric/Syllable/Melisma/of`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/sung` (line 117) — `Lyric/Syllable/Melisma/of`

## Lyric/Carrier/End/of

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` (line 227) — `Lyric/Carrier/End/of`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/endElement11` (line 427) — `Lyric/Carrier/End/of`
- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric` (line 515) — `Lyric/Carrier/End/of`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits` (line 806) — `Lyric/Carrier/End/of`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/carrier` (line 47) — `Lyric/Carrier/End/of`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/carrier` (line 129) — `Lyric/Carrier/End/of`

## Lyric/Syllabic

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/syllabic` (line 73) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/syllabicContinues/syllabic` (line 51) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/syllabicContinues` (line 52) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/deriveSyllabic` (line 710) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/deriveSyllabic` (line 712) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/deriveSyllabic` (line 715) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/replaceSyllabicAndCompound/syllabic` (line 289) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/wordFinalSyllabic/syllabic` (line 953) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/wordFinalSyllabic` (line 953) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/wordFinalSyllabic` (line 955) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/wordFinalSyllabic` (line 956) — `Lyric/Syllabic`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/link[3]` (line 40) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/deriveSyllabic` (line 57) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/deriveSyllabic` (line 59) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/deriveSyllabic` (line 63) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/deriveSyllabic` (line 67) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/deriveSyllabic` (line 70) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/getSyllabic` (line 562) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/getSyllabic` (line 564) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/getSyllabic` (line 565) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/getSyllabic` (line 566) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/getSyllabic` (line 567) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/getSyllabic` (line 570) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/SYLLABIC_FORWARD_MAP` (line 45) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/SYLLABIC_FORWARD_MAP` (line 46) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/SYLLABIC_FORWARD_MAP` (line 47) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/SYLLABIC_FORWARD_MAP` (line 48) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/SYLLABIC_FORWARD_MAP` (line 49) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/SYLLABIC_REVERSE_MAP` (line 54) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/SYLLABIC_REVERSE_MAP` (line 55) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/SYLLABIC_REVERSE_MAP` (line 56) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/SYLLABIC_REVERSE_MAP` (line 57) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/SYLLABIC_REVERSE_MAP` (line 58) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forSyllabic/syllabic` (line 67) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forSyllabicToken/link` (line 77) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forSyllabicToken` (line 80) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forSyllabicToken` (line 82) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forSyllabicToken` (line 86) — `Lyric/Syllabic`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/link[0]` (line 29) — `Lyric/Syllabic`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/deriveProbeSyllabic` (line 839) — `Lyric/Syllabic`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/deriveProbeSyllabic` (line 841) — `Lyric/Syllabic`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/deriveProbeSyllabic` (line 844) — `Lyric/Syllabic`
- `src/main/java/songscribe/ui/renderer/LineInvariants.java` — `LineInvariants/getLyricColor/link[1]` (line 311) — `Lyric/Syllabic`
- `src/main/java/songscribe/ui/renderer/LineInvariants.java` — `LineInvariants/getLyricColor/link[2]` (line 311) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 248) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 249) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 250) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 254) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 255) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 256) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 260) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 267) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 122) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 126) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 130) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 131) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 135) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 136) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 140) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 141) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 145) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 146) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 150) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 151) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 155) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 156) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 160) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 165) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 170) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 175) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 180) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 185) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 189) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 191) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 196) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 198) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 202) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 204) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 208) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 209) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/pairedGrace/syllabic` (line 93) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/InsertedRunCase/expectedSyllabic` (line 152) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/insertedRunCases` (line 160) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/insertedRunCases` (line 162) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LineTest.java` — `LineTest/testTheSuccessorsSyllabicChainBreaksOnlyForARunHoldingASyllableSlot` (line 172) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/WriteCase/expectedSuccessor` (line 148) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/backwardCases` (line 219) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/backwardCases` (line 221) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/backwardCases` (line 225) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/coveringOpenerCases` (line 111) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/coveringOpenerCases` (line 116) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/coveringOpenerCases` (line 121) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAMelismaFromALinesLastNoteClosesOnTheNextLine/song` (line 188) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/writeCases` (line 160) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/writeCases` (line 161) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/writeCases` (line 163) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/writeCases` (line 164) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/writeCases` (line 166) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/writeCases` (line 167) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllabicAt` (line 57) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllable[0]/syllabic` (line 35) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllable[1]/syllabic` (line 40) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/LineBreakInsertion/closingSyllabic` (line 284) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/LineBreakInsertion/openingSyllabic` (line 284) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/Probe/syllabic` (line 131) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/closingSyllable` (line 225) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 158) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 161) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 163) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 166) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 168) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 172) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/lineBreakInsertions` (line 300) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/lineBreakInsertions` (line 302) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/lineWithHyphenatedWord` (line 212) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/lineWithMelisma` (line 236) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/openingSyllable/syllabic` (line 219) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnElementThatCanTakeNoSyllableLeavesAWordWhole` (line 73) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnElementThatCanTakeNoSyllableLeavesAWordWhole` (line 76) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnInsertionAtALineBreakBreaksAWordCrossingItAsWithinALineAndUndoRestoresTheWord/song` (line 310) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnInsertionAtALineBreakBreaksAWordCrossingItAsWithinALineAndUndoRestoresTheWord` (line 325) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnInsertionAtALineBreakBreaksAWordCrossingItAsWithinALineAndUndoRestoresTheWord` (line 326) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnInterruptingElementBreaksTheWord` (line 103) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnInterruptingElementBreaksTheWord` (line 106) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/orderCases` (line 264) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/orderCases` (line 265) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/orderCases` (line 275) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/SongLoadTest.java` — `SongLoadTest/withLyric/syllabic` (line 475) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script1First` (line 40) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script1Replacement` (line 43) — `Lyric/Syllabic`
- `src/test/java/songscribe/dom/StaffElementLyricsTest.java` — `StaffElementLyricsTest/testAtMostOneLyricPerScriptSurvivesPutAndRemoveSequence/script2` (line 41) — `Lyric/Syllabic`
- `src/test/java/songscribe/io/musicxml/MusicXmlLyricChainTest.java` — `MusicXmlLyricChainTest/crossingChains` (line 67) — `Lyric/Syllabic`
- `src/test/java/songscribe/io/musicxml/MusicXmlLyricChainTest.java` — `MusicXmlLyricChainTest/crossingChains` (line 69) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java` — `HorizontalSpacingCalculatorTest/OpenConnectorCase/syllabic` (line 72) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java` — `HorizontalSpacingCalculatorTest/openConnectorCases` (line 86) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java` — `HorizontalSpacingCalculatorTest/openConnectorCases` (line 88) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/OpeningSyllable/syllabic` (line 315) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/lyricOf` (line 332) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/openingSyllables` (line 373) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/openingSyllables` (line 374) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/syllableColumn/syllabic` (line 434) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAHyphenLeftOpenAtTheEndOfALineReachesTheNextSyllableSlot/opening` (line 106) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAHyphenOpenedOnAGraceNoteReachesPastTheHostThatCanBearNoSyllable/opening` (line 138) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAHyphenWithNoSyllableSlotLeftOnTheLineReachesTheExitLimit/result` (line 121) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAMelismaLeftOpenAtTheEndOfALineReachesTheExitLimit` (line 207) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAMelismaRunsThroughAColumnThatBearsNoSyllable/next` (line 94) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAMelismaRunsThroughAColumnThatBearsNoSyllable/start` (line 92) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAPlaceholderTakesNoSpaceAndTouchesNoConnector/closingLyric` (line 252) — `Lyric/Syllabic`
- `src/test/java/songscribe/layout/VoltaAlignmentFixtureTest.java` — `VoltaAlignmentFixtureTest/labelFirstNote` (line 384) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/pairedGraceNote` (line 142) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/sung/syllabic` (line 115) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bareSlotAfterChainAcrossLineBreak/firstLine` (line 222) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bareSlotAfterChainAcrossLineBreak/secondLine` (line 224) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bareSlotAfterSyllable/song` (line 190) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveBengaliBare/complete` (line 112) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveBengaliBare/onlyLatin` (line 113) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveLatinBare/complete` (line 121) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveLatinBare/onlyBengali` (line 124) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveLatinBare` (line 122) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/chainAcrossLineBreak/firstLine` (line 214) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/chainAcrossLineBreak/secondLine` (line 215) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/hyphenRunStopsAtRepeat/song` (line 152) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/hyphenRun` (line 207) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/hyphenRun` (line 209) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/lyricsOnlyInOtherScript/first` (line 141) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/lyricsOnlyInOtherScript/second` (line 142) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/melismaStopsAtRepeat/song` (line 163) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/melisma` (line 198) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/restAndBarline` (line 246) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/restAndBarline` (line 249) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/secondScriptMissingOnOneNote/complete` (line 254) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/secondScriptMissingOnOneNote/onlyFirstScript` (line 257) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/secondScriptMissingOnOneNote` (line 255) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/tiedNote/anchor` (line 235) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/unclosedMelisma` (line 181) — `Lyric/Syllabic`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/unpairedGraceNote/song` (line 173) — `Lyric/Syllabic`

## Lyric/Extend

- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Carrier/End/of/extend` (line 133) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Carrier/End/of` (line 134) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Carrier/extend` (line 116) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Carrier/extend` (line 118) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Carrier/extend` (line 119) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/Melisma/of/extend` (line 107) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/Melisma/of` (line 108) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/extend` (line 90) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/extend` (line 92) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/Syllable/extend` (line 93) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/extend` (line 49) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/isCarrier/extend` (line 55) — `Lyric/Extend`
- `src/main/java/songscribe/dom/Lyric.java` — `Lyric/isCarrier` (line 56) — `Lyric/Extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricRowDescription` (line 990) — `Lyric/Extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricSpanEnd` (line 459) — `Lyric/Extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricSpanEnd` (line 464) — `Lyric/Extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/sustainsMelisma/extend` (line 949) — `Lyric/Extend`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/sustainsMelisma` (line 950) — `Lyric/Extend`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/link[5]` (line 41) — `Lyric/Extend`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/opensLyricSpan` (line 184) — `Lyric/Extend`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/syncGraceHostMelisma/link` (line 219) — `Lyric/Extend`
- `src/main/java/songscribe/dom/LyricWrite.java` — `LyricWrite/extend` (line 28) — `Lyric/Extend`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/importLine/extend` (line 133) — `Lyric/Extend`
- `src/main/java/songscribe/io/LegacyLyricsImporter.java` — `LegacyLyricsImporter/importLine` (line 137) — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/lyricExtend` (line 250) — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/StaffElementReader/startElement11` (line 342) — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/parseExtendType/link` (line 198) — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/parseExtendType` (line 200) — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/parseExtendType` (line 202) — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/parseExtendType` (line 206) — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/parseExtendType` (line 207) — `Lyric/Extend`
- `src/main/java/songscribe/io/StaffElementIO.java` — `StaffElementIO/parseExtendType` (line 208) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/addLyrics` (line 74) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/addLyrics` (line 80) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/buildExtend/extend` (line 88) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric/extend` (line 505) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric` (line 508) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forExtend/extend` (line 89) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forExtendType/link` (line 99) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forExtendType` (line 102) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forExtendType` (line 104) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forExtendType` (line 108) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forExtendType` (line 109) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/forExtendType` (line 110) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/link[1]` (line 30) — `Lyric/Extend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping/link[2]` (line 33) — `Lyric/Extend`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/build` (line 169) — `Lyric/Extend`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/build` (line 183) — `Lyric/Extend`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/build` (line 209) — `Lyric/Extend`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/opensExtender` (line 418) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/CommitSpec/extend` (line 338) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/LyricEditor` (line 270) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/LyricEditor` (line 271) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/advanceTo/extend` (line 1013) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/advance[0]/extend` (line 999) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/breakChainCommitAndAdvance` (line 1030) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/breakChainCommitAndAdvance` (line 1039) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner/extend` (line 919) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` (line 975) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commit[0]` (line 768) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commit[1]/extend` (line 771) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits/extend` (line 784) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleCompound` (line 1228) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleHyphen` (line 1168) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/plainWordFinal` (line 1090) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/startMelismaOnNextElement` (line 1276) — `Lyric/Extend`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/startMelismaOnNextElement` (line 1290) — `Lyric/Extend`
- `src/main/java/songscribe/ui/renderer/LineInvariants.java` — `LineInvariants/getLyricColor/link[0]` (line 310) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 260) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 261) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 262) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 263) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 267) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lineDeletionCases` (line 268) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 156) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 160) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 161) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 165) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 166) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 168) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 170) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 171) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 173) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 175) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 176) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 180) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 181) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 185) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 189) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 190) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 193) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 196) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 197) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 200) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 202) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 203) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 206) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 209) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LineDeletionTest.java` — `LineDeletionTest/lyricCases` (line 211) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/backwardCases` (line 225) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/coveringOpenerCases` (line 111) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/coveringOpenerCases` (line 112) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/coveringOpenerCases` (line 116) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/coveringOpenerCases` (line 117) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/coveringOpenerCases` (line 121) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAMelismaExtendedBackFromALinesFirstNoteRunsFromTheLyricOnTheLineBefore` (line 244) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAMelismaFromALinesLastNoteClosesOnTheNextLine/song` (line 188) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAMelismaFromALinesLastNoteClosesOnTheNextLine` (line 195) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAWrittenSyllableSetsTheNextSyllableOnTheNextLineToContinueOrBeginAWord` (line 179) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/carrier/extend` (line 46) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/carrier/param/link[0]` (line 45) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/carrier/param/link[1]` (line 45) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/extendAt` (line 64) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllable[0]` (line 36) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllable[1]/extend` (line 40) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricNotes.java` — `LyricNotes/syllable[1]/param/link` (line 39) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/Probe/extend` (line 131) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/closingCarrier` (line 230) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 158) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 161) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 163) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 166) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 168) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/distantNeighborCases` (line 172) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/lineWithHyphenatedWord` (line 212) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/lineWithMelisma` (line 236) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/openingSyllable/extend` (line 219) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnElementThatCanTakeNoSyllableLeavesAMelismaRunning` (line 88) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnElementThatCanTakeNoSyllableLeavesAMelismaRunning` (line 91) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnInsertionAtALineBreakBreaksAWordCrossingItAsWithinALineAndUndoRestoresTheWord/song` (line 310) — `Lyric/Extend`
- `src/test/java/songscribe/dom/LyricRunTest.java` — `LyricRunTest/testAnInterruptingElementBreaksTheMelisma` (line 118) — `Lyric/Extend`
- `src/test/java/songscribe/e2e/LyricEditorAcrossLineBreakTest.java` — `LyricEditorAcrossLineBreakTest/extendOn` (line 181) — `Lyric/Extend`
- `src/test/java/songscribe/e2e/LyricEditorAcrossLineBreakTest.java` — `LyricEditorAcrossLineBreakTest/testTheEditorsKeysCrossALineBreak` (line 83) — `Lyric/Extend`
- `src/test/java/songscribe/e2e/LyricEditorAcrossLineBreakTest.java` — `LyricEditorAcrossLineBreakTest/testTheEditorsKeysCrossALineBreak` (line 93) — `Lyric/Extend`
- `src/test/java/songscribe/io/musicxml/MusicXmlLyricChainTest.java` — `MusicXmlLyricChainTest/crossingChains` (line 69) — `Lyric/Extend`
- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java` — `HorizontalSpacingCalculatorTest/OpenConnectorCase/extend` (line 73) — `Lyric/Extend`
- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java` — `HorizontalSpacingCalculatorTest/openConnectorCases` (line 86) — `Lyric/Extend`
- `src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java` — `HorizontalSpacingCalculatorTest/openConnectorCases` (line 88) — `Lyric/Extend`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/OpeningSyllable/extend` (line 315) — `Lyric/Extend`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/openingSyllables` (line 373) — `Lyric/Extend`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/openingSyllables` (line 374) — `Lyric/Extend`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/syllableColumn/extend` (line 435) — `Lyric/Extend`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAHyphenLeftOpenAtTheEndOfALineReachesTheNextSyllableSlot/opening` (line 106) — `Lyric/Extend`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAHyphenWithNoSyllableSlotLeftOnTheLineReachesTheExitLimit/result` (line 121) — `Lyric/Extend`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAMelismaLeftOpenAtTheEndOfALineReachesTheExitLimit` (line 207) — `Lyric/Extend`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAMelismaRunsThroughAColumnThatBearsNoSyllable/next` (line 94) — `Lyric/Extend`
- `src/test/java/songscribe/layout/LyricLayoutBuilderTest.java` — `LyricLayoutBuilderTest/testAMelismaRunsThroughAColumnThatBearsNoSyllable/start` (line 92) — `Lyric/Extend`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/carrier/extend` (line 127) — `Lyric/Extend`
- `src/test/java/songscribe/lint/LintSongs.java` — `LintSongs/sung/extend` (line 115) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bareSlotAfterChainAcrossLineBreak/firstLine` (line 222) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bareSlotAfterChainAcrossLineBreak/secondLine` (line 224) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bareSlotAfterSyllable/song` (line 190) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveBengaliBare/complete` (line 112) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveBengaliBare/onlyLatin` (line 113) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveLatinBare/complete` (line 121) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/bengaliActiveLatinBare/onlyBengali` (line 124) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/chainAcrossLineBreak/firstLine` (line 214) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/chainAcrossLineBreak/secondLine` (line 215) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/hyphenRunStopsAtRepeat/song` (line 152) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/hyphenRun` (line 207) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/hyphenRun` (line 209) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/lyricsOnlyInOtherScript/first` (line 141) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/lyricsOnlyInOtherScript/second` (line 142) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/melismaStopsAtRepeat/song` (line 163) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/melisma` (line 198) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/melisma` (line 200) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/restAndBarline` (line 246) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/restAndBarline` (line 249) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/secondScriptMissingOnOneNote/complete` (line 254) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/secondScriptMissingOnOneNote/onlyFirstScript` (line 257) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/tiedNote/anchor` (line 235) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/unclosedMelisma` (line 181) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/unclosedMelisma` (line 183) — `Lyric/Extend`
- `src/test/java/songscribe/lint/MissingLyricCheckTest.java` — `MissingLyricCheckTest/unpairedGraceNote/song` (line 173) — `Lyric/Extend`

## LyricWrite (the record: every construction and use)

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write/linkplain` (line 205) — `LyricWrite`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write/write` (line 210) — `LyricWrite`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `//Users/aparajita/Developer/projects/SongScribe-worktrees/design-pass-9/src/main/java/songscribe/ui/component/LyricEditor.java` (line 71) — `LyricWrite`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner/write` (line 950) — `LyricWrite`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/deriveProbeSyllabic/write` (line 839) — `LyricWrite`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits/write` (line 791) — `LyricWrite`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAWrittenSyllableSetsTheNextSyllableOnTheNextLineToContinueOrBeginAWord` (line 179) — `LyricWrite`

## LyricWrite/isCarrier

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` — `LyricWrite/isCarrier`
- `src/main/java/songscribe/dom/LyricWrite.java` — `LyricWrite/erases, LyricWrite/continuesIntoNext` — `LyricWrite/isCarrier`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits` — `LyricWrite/isCarrier`

## LyricWrite/erases

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` — `LyricWrite/erases`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits` — `LyricWrite/erases`

## LyricWrite/continuesIntoNext

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write (and its Javadoc {@linkplain})` — `LyricWrite/continuesIntoNext`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` — `LyricWrite/continuesIntoNext`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/deriveProbeSyllabic` — `LyricWrite/continuesIntoNext`

## LyricWrite/compound

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` — `LyricWrite/compound`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` — `LyricWrite/compound`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits` — `LyricWrite/compound`

## LyricWrite/text (component)

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` — `LyricWrite/text`
- `src/main/java/songscribe/dom/LyricWrite.java` — `LyricWrite/erases (and the @param text Javadoc)` — `LyricWrite/text`

## LyricWrite/extend (component)

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` — `LyricWrite/extend`
- `src/main/java/songscribe/dom/LyricWrite.java` — `LyricWrite/isCarrier` — `LyricWrite/extend`

## LyricWrite/syllableEnd (component)

- `src/main/java/songscribe/dom/LyricWrite.java` — `LyricWrite/continuesIntoNext, LyricWrite/compound` — `LyricWrite/syllableEnd`

## SyllableEnd

- `src/main/java/songscribe/dom/LyricWrite.java` — `LyricWrite/syllableEnd` (line 28) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `//Users/aparajita/Developer/projects/SongScribe-worktrees/design-pass-9/src/main/java/songscribe/ui/component/LyricEditor.java` (line 75) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/CommitSpec/syllableEnd` (line 338) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/advanceTo/syllableEnd` (line 1013) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/advance[0]/syllableEnd` (line 999) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/attachListeners/keyTyped` (line 581) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/breakChainCommitAndAdvance/syllableEnd` (line 1029) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner/syllableEnd` (line 919) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commit[0]` (line 768) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commit[1]/syllableEnd` (line 771) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/ensureLyricFits/syllableEnd` (line 784) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleCompound` (line 1223) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleCompound` (line 1228) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleHyphen` (line 1155) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleHyphen` (line 1168) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec/syllableEnd` (line 1080) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec/syllableEnd` (line 1081) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec/syllableEnd` (line 1082) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/neutralCommitSpec` (line 1066) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/plainWordFinal` (line 1090) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/startMelismaOnNextElement` (line 1276) — `SyllableEnd`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/startMelismaOnNextElement` (line 1290) — `SyllableEnd`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/WriteCase/syllableEnd` (line 147) — `SyllableEnd`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/writeCases` (line 161) — `SyllableEnd`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/writeCases` (line 164) — `SyllableEnd`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/writeCases` (line 167) — `SyllableEnd`

## LyricChain/endWordAt

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/breakHyphenChain (line 793)` — `LyricChain/endWordAt`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/endDanglingWord (line 578)` — `LyricChain/endWordAt`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/settleWordAcross (line 91)` — `LyricChain/endWordAt`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write (Javadoc {@link #endWordAt}, line 196)` — `LyricChain/endWordAt`

## LyricChain/write

- `src/main/java/songscribe/dom/LyricWrite.java` — `LyricWrite/link` (line 23) — `LyricChain/write`
- `src/main/java/songscribe/dom/StaffElement.java` — `StaffElement/putLyric/link[3]` (line 302) — `LyricChain/write`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` (line 982) — `LyricChain/write`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/link[2]` (line 46) — `LyricChain/write`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAWrittenSyllableSetsTheNextSyllableOnTheNextLineToContinueOrBeginAWord` (line 179) — `LyricChain/write`

## LyricChain/removeLyric

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/syncGraceHostMelisma` (line 687) — `LyricChain/removeLyric`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/transferLyric` (line 624) — `LyricChain/removeLyric`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/write` (line 217) — `LyricChain/removeLyric`

## LyricChain/previousLyricBearing

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/adjustNeighborsForLyricDeletion/back` (line 538) — `LyricChain/previousLyricBearing`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/backfillSyllabicAt/previous` (line 146) — `LyricChain/previousLyricBearing`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/breakHyphenChain/back` (line 777) — `LyricChain/previousLyricBearing`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/isInsideHyphenChain/back` (line 768) — `LyricChain/previousLyricBearing`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/settleMelismaAcross/before` (line 58) — `LyricChain/previousLyricBearing`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/terminatePrecedingContinueChain/back` (line 816) — `LyricChain/previousLyricBearing`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/extendChainBackward[0]/back` (line 1307) — `LyricChain/previousLyricBearing`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/handleHyphen/back` (line 1180) — `LyricChain/previousLyricBearing`

## LyricChain/isInsideHyphenChain

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/derivePlaceholder (line 910)` — `LyricChain/isInsideHyphenChain`

## LyricChain/breakHyphenChain

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner (line 941)` — `LyricChain/breakHyphenChain`

## LyricChain/buildBackwardChain

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/extendChainBackward[1]` (line 1322) — `LyricChain/buildBackwardChain`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/link[4]` (line 47) — `LyricChain/buildBackwardChain`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAMelismaExtendedBackFromALinesFirstNoteRunsFromTheLyricOnTheLineBefore` (line 240) — `LyricChain/buildBackwardChain`

## LyricChain/markMelismaCarrierRun

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/startMelismaOnNextElement` (line 1292) — `LyricChain/markMelismaCarrierRun`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/link[3]` (line 46) — `LyricChain/markMelismaCarrierRun`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testAMelismaFromALinesLastNoteClosesOnTheNextLine` (line 193) — `LyricChain/markMelismaCarrierRun`

## LyricChain/lyricSpanEnd

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricSpanCovers/link` (line 472) — `LyricChain/lyricSpanEnd`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricSpanCovers/spanEnd` (line 482) — `LyricChain/lyricSpanEnd`
- `src/main/java/songscribe/lint/MissingLyricCheck.java` — `MissingLyricCheck/check` (line 77) — `LyricChain/lyricSpanEnd`
- `src/main/java/songscribe/ui/playback/PlaybackController.java` — `PlaybackController/linesReached` (line 233) — `LyricChain/lyricSpanEnd`

## LyricChain/lyricSpanCovers

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/coveringLyricSpanOpener/linkplain` (line 502) — `LyricChain/lyricSpanCovers`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/coveringLyricSpanOpener` (line 508) — `LyricChain/lyricSpanCovers`
- `src/main/java/songscribe/ui/renderer/LineInvariants.java` — `LineInvariants/isSpanOfOpenerPlaying` (line 520) — `LyricChain/lyricSpanCovers`

## LyricChain/coveringLyricSpanOpener

- `src/main/java/songscribe/ui/playback/PlaybackController.java` — `PlaybackController/linesReached/opener` (line 229) — `LyricChain/coveringLyricSpanOpener`
- `src/main/java/songscribe/ui/renderer/LineInvariants.java` — `LineInvariants/leadingContinuationColor/opener` (line 363) — `LyricChain/coveringLyricSpanOpener`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/link[1]` (line 45) — `LyricChain/coveringLyricSpanOpener`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testTheOpenerOfASpanOnAnEarlierLineCoversTheNotesItReaches` (line 130) — `LyricChain/coveringLyricSpanOpener`

## LyricChain/adjustSuccessorAfterMelismaCarrier

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/buildBackwardChain` (line 892) — `LyricChain/adjustSuccessorAfterMelismaCarrier`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/markMelismaCarrierRun` (line 917) — `LyricChain/adjustSuccessorAfterMelismaCarrier`

## LyricChain/adjustNeighborsForLyricDeletion

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/syncGraceHostMelisma` (line 672) — `LyricChain/adjustNeighborsForLyricDeletion`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/applyDismissAdjustment` (line 1405) — `LyricChain/adjustNeighborsForLyricDeletion`
- `src/main/java/songscribe/ui/component/ScoreViewController.java` — `ScoreViewController/handleDelete` (line 810) — `LyricChain/adjustNeighborsForLyricDeletion`

## LyricChain/sustainsMelisma

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/settleMelismaAcross (line 62)` — `LyricChain/sustainsMelisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/terminatePrecedingContinueChain (line 824)` — `LyricChain/sustainsMelisma`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner (lines 974 and 976)` — `LyricChain/sustainsMelisma`

## LyricChain/isWordContinuingLyric

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/endDanglingWord` (line 571) — `LyricChain/isWordContinuingLyric`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/settleWordAcross` (line 90) — `LyricChain/isWordContinuingLyric`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/opensLyricSpan` (line 184) — `LyricChain/isWordContinuingLyric`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/scriptsWithWordEndIn` (line 132) — `LyricChain/isWordContinuingLyric`

## LyricChain/nextSyllableSlot

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/nextSyllableSlot` (line 1133) — `LyricChain/nextSyllableSlot`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/link[0]` (line 44) — `LyricChain/nextSyllableSlot`
- `src/test/java/songscribe/dom/LyricChainTest.java` — `LyricChainTest/testTheNextSyllableSlotCrossesALineBreakAndStopsAtARepeat` (line 104) — `LyricChain/nextSyllableSlot`

## LyricChain/hasFollowingTextBearingLyric

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/endDanglingWord (line 572)` — `LyricChain/hasFollowingTextBearingLyric`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/isInsideHyphenChain (line 773)` — `LyricChain/hasFollowingTextBearingLyric`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/settleWordAcross (line 88)` — `LyricChain/hasFollowingTextBearingLyric`

## LyricChain/lyricRowDescription

- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/logState (line 877)` — `LyricChain/lyricRowDescription`

## LyricRun/transferLyrics

- `src/main/java/songscribe/ui/edit/GraceModeManager.java` — `GraceModeManager/enterGraceNotePaired` (line 597) — `LyricRun/transferLyrics`

## LyricRun/backfillSyllabic

- `src/main/java/songscribe/dom/PlacedLoad.java` — `PlacedLoad/repair` (line 46) — `LyricRun/backfillSyllabic`

## LyricRun/pairMelisma

- `src/main/java/songscribe/layout/HorizontalSpacingCalculator.java` — `HorizontalSpacingCalculator/graceHostPairMelisma` (line 785) — `LyricRun/pairMelisma`
- `src/main/java/songscribe/layout/LyricLayoutBuilder.java` — `LyricLayoutBuilder/build/boxXSs` (line 229) — `LyricRun/pairMelisma`

## LyricRun/opensLyricSpan

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricSpanCovers` (line 478) — `LyricRun/opensLyricSpan`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/lyricSpanEnd/param/linkplain` (line 449) — `LyricRun/opensLyricSpan`
- `src/main/java/songscribe/lint/MissingLyricCheck.java` — `MissingLyricCheck/check` (line 76) — `LyricRun/opensLyricSpan`
- `src/main/java/songscribe/ui/playback/PlaybackController.java` — `PlaybackController/linesReached/opener` (line 227) — `LyricRun/opensLyricSpan`

## LyricRun/syncGraceHostMelisma

- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/breakChainAtCurrentElement` (line 811) — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/dom/LyricChain.java` — `LyricChain/transferLyric/link` (line 603) — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/pairMelisma/link` (line 241) — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/repairGraceHostMelismas/link` (line 269) — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/dom/LyricRun.java` — `LyricRun/repairGraceHostMelismas` (line 281) — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/ui/SlideOperations.java` — `SlideOperations/applySlides` (line 146) — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/ui/component/LyricEditor.java` — `LyricEditor/commitInner` (line 989) — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/ui/component/ScoreViewController.java` — `ScoreViewController/deleteSelectedTarget` (line 900) — `LyricRun/syncGraceHostMelisma`
- `src/main/java/songscribe/ui/edit/GraceModeManager.java` — `GraceModeManager/enterGraceNotePaired` (line 602) — `LyricRun/syncGraceHostMelisma`

## LyricRun/repairGraceHostMelismas

- `src/main/java/songscribe/dom/PlacedLoad.java` — `PlacedLoad/repair` (line 44) — `LyricRun/repairGraceHostMelismas`

## SyllabicMapping/forSyllabic

- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/addLyrics (line 68)` — `SyllabicMapping/forSyllabic`

## SyllabicMapping/forSyllabicToken

- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric (line 518)` — `SyllabicMapping/forSyllabicToken`

## SyllabicMapping/forExtend

- `src/main/java/songscribe/io/musicxml/LyricBuilder.java` — `LyricBuilder/buildExtend (line 90)` — `SyllabicMapping/forExtend`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping (class Javadoc {@link #forExtend}, line 34)` — `SyllabicMapping/forExtend`

## SyllabicMapping/forExtendType

- `src/main/java/songscribe/io/musicxml/NoteMapper.java` — `NoteMapper/mapLyric (line 510)` — `SyllabicMapping/forExtendType`
- `src/main/java/songscribe/io/musicxml/SyllabicMapping.java` — `SyllabicMapping (class Javadoc {@link #forExtendType}, line 34)` — `SyllabicMapping/forExtendType`

## LyricBuilder/addLyrics

- `src/main/java/songscribe/io/musicxml/MeasureBuilder.java` — `MeasureBuilder/appendElementContent (line 381)` — `LyricBuilder/addLyrics`
