# User-Facing Strings

Rules for `src/main/resources/songscribe/strings.properties`, the source of every user-facing string.

## Rules

- Never edit the generated `Strings` file; edit `strings.properties` and run `./scripts/compile.sh`.
- Write the file as UTF-8 with literal Unicode characters, never `\uNNNN`.
- Match every key to `[a-z][a-z0-9]*(\.[a-z][a-z0-9]*)*`, because an invalid key fails the build.
- Use one English word per key segment and split compound words: `thirty-second` becomes `thirty.second`.
- Use only the abbreviations `dpi`, `pdf`, `svg`, `midi`, `abc` and `px`; ask before introducing another.
- Make the first segment the group, separate groups with blank lines, and insert a new key in alphabetical position within its group.
- Reference a key through its generated constant: the key uppercased with dots to underscores.
- Read a string through its constant: `get()` for literal text, `format(...)` for a pattern. The type of the constant states the arguments.
- Search `strings.properties` for an existing key before adding one, because two keys for one text can come to differ.
- Write the literal text `Strings.<CONSTANT>` in a Java file under `src/main/java` in the change that adds the key, because the build fails on a key that no production source reads.
- Delete a key when the code that used it goes, because the build fails with the list of dead keys.
- Present every new or changed value to the user for approval before you finish, because the user's
  reading is the only check of a message's wording; no test and no manual check reads it.

### Dialog prefixes

- Name the strings of an alert `alert.*` with the title `alert.title.<topic>`.
- Name the strings of a confirm `confirm.*` with the title `confirm.title.<topic>`.
- Name every string of a `BaseDialog` or `StandardDialog` window `dialog.<name>.*`, with the title `dialog.<name>.title`.
- Name the change report's headings, reasons and locations, and the Messages panel's title and empty-list text, `report.*`.
- Name a lint rule's heading `lint.<topic>`, and each reason it gives `lint.reason.<topic>`.

### Values

- Write a newline in a value as `\n`.
- Escape a literal leading space: `dialog.song.settings.the.first = \ the first`.
- Use HTML in a value only for a styled label, never for a tooltip.
- Write a tooltip with a heading as two plain-text keys, `tooltip.<topic>` and `tooltip.<topic>.title`, which a `ToolTip.Section` combines.
- Number the placeholders of a pattern from 0 with no gap, three at most, because the build fails otherwise.
- Write a number inline in the pattern, as `{0,number,0.00}`, never pre-formatted in Java.
- Write a singular and a plural as one key with a choice, never as two keys, when the text differs only by the number.
- Put only the text that changes inside the choice: `{0} flat{0,choice,1#|1<s}`, never `{0,choice,1#{0} flat|1<{0} flats}`.
- Use a curly apostrophe in a pattern value, because a straight `'` quotes literal text and a `{0}` inside it does not expand.
- Double a straight apostrophe that is unavoidable in a pattern value, also inside embedded HTML attributes.
