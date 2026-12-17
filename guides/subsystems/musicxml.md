# MusicXML I/O

Read `MusicXmlWriter` first.

## Membership

- `songscribe.io.musicxml`

## Rules

- Spend no effort on foreign input: add no mapping, fallback, normalization, model field or test
  for a construct the writer never emits, and raise no "what if another application wrote X?"
  design question, because the provenance gate rejects any document `MusicXmlWriter` did not
  write before mapping runs.
- A reader converts each value that it reads into its domain type, and reports through the song
  what it changed.
- Convert every `relative-x` and `relative-y` that a builder writes or a mapper reads through
  `MusicXmlUnits`, never in the builder or the mapper.
- Never read back a value an earlier builder wrote to decide what to emit next; do that read in a
  later pass over the finished graph.
- Cover every construct the writer emits with a schema-validation test, because the generated
  classes admit documents the schema rejects and the reader accepts exactly what the writer
  emits, so a round-trip test cannot catch them.
