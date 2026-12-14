# `/check` runs for the `design-pass-12` branch

Type each command in the message box, in this order. `/check` refuses to start
while `plans/check-findings.md` exists, so before each new run, commit the fixes
and delete that file.

## 1. Pass 12a, change report • DONE

```text
/check 0386dc87..9b94397e
```

## 2. Song, edit sessions, undo and notifications • DONE

```text
/check 14e0f289 -- 'src/*/dom/*' 'src/*/undo/*' 'src/*/message/*' 'src/test/java/songscribe/*Fixtures.java' '*UnitTest.java' '*/E2ETest.java' '*SavedPosition*' '*SoleLine*' ':!*Attribution*' ':!*SongMetadata*.java' ':!*PartialDate*' ':!*Person*' ':!*MonthNames*' ':!*LyricsSource*'
```

## 3. Credits and dates • DONE

```text
/check 14e0f289 -- '*Attribution*' '*SongMetadata*.java' '*PartialDate*' '*Person*' '*MonthNames*' '*LyricsSource*' '*SongSettings*' '*Numeric*' '*DateTest.java' '*DateReadTest.java' '*/Header*' '*SongIO.java' '*TitleKind*' '*ReportRows*'
```

## 4. Layout, lint and hit targets • DONE

```text
/check 14e0f289 -- 'src/*/layout/*' 'src/*/lint/*' 'src/*/hit/*'
```

## 5. Remaining file readers and writers, and UI • DONE

```text
/check 14e0f289 -- '*.java' ':!src/*/dom/*' ':!src/*/undo/*' ':!src/*/message/*' ':!src/*/layout/*' ':!src/*/lint/*' ':!src/*/hit/*' ':!src/test/java/songscribe/*Fixtures.java' ':!*UnitTest.java' ':!*/E2ETest.java' ':!*SavedPosition*' ':!*SoleLine*' ':!*Attribution*' ':!*SongMetadata*.java' ':!*PartialDate*' ':!*Person*' ':!*MonthNames*' ':!*LyricsSource*' ':!*SongSettings*' ':!*Numeric*' ':!*DateTest.java' ':!*DateReadTest.java' ':!*/Header*' ':!*SongIO.java' ':!*TitleKind*' ':!*ReportRows*'
```

## 6. Metronome mark alignment

```text
/check 59d2559c
```

## 7. E2e test rewrite

```text
/check 4fa21eb5
```
