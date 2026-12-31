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
  what it changed. Convert a stated value through `DocumentValidation.convert`, passing the
  constructor of the type, so that the type refuses the value and the reader reports a damaged
  document. Never repeat the range of the type in the reader.
- Refuse a file that lacks a value that every SongScribe since `SoftwareProvenance.MIN_VERSION` writes, through
  `ProxyMusicAccess.require` or `DocumentValidation.corrupt`, naming the element. Never read such an
  absent value as a default: the default would be saved back as if the file had stated it. A value
  that an older SongScribe did not write, such as the source of the music or a font field, takes its
  default when it is absent. The title of the song is the exception: when it is absent, give the song
  a title and report it, because the song is worth opening without one.
- Clean each text that a song stores with `TextRule`, in the type that holds it, whether the user
  typed it or a reader read it, because a song file with a character that XML cannot hold does not
  open again.
- Route each constant of `CreatorType`, `MiscellaneousField` and `CreditType` through a `switch` with
  no `default`. The build makes `MissingCasesInEnumSwitch` an error (`build.gradle.kts`), so a constant
  that the writer gains does not compile until the reader routes it. A case that drops the value says
  so with an empty arm.
- Read a line start of the lyrics only from the statement on the note or rest, and only in a file that
  declares the feature `end-line`, never from `<end-line/>`, because the file states each line start
  twice and `<end-line/>` is for other programs.
- Convert every `relative-x` and `relative-y` that a builder writes or a mapper reads through
  `MusicXmlUnits`, never in the builder or the mapper.
- Convert between a closed SongScribe enum and its MusicXML value in a mapping class that states
  only the writing direction, as `toMusicXml`, and reads through a `MusicXmlLookup` built from it,
  as `fromMusicXml`. Never write the reading direction by hand: it would let the reader drift from
  what the writer writes.
- Put an element name or an attribute name in `MusicXmlTags` and a conversion between staff spaces
  and tenths in `MusicXmlUnits`, and put any other value that one builder or one mapper alone uses
  in that class.
- Never call `ProxyMusicAccess`, a builder or a mapper from a mapping class, `MusicXmlTags`,
  `MusicXmlUnits`, `SoftwareProvenance` or `SupportedFeature`; a mapper takes the value out of the
  graph and passes it in.
- Never read back a value an earlier builder wrote to decide what to emit next; do that read in a
  later pass over the finished graph.
- Cover every construct the writer emits with a schema-validation test, because the generated
  classes admit documents the schema rejects and the reader accepts exactly what the writer
  emits, so a round-trip test cannot catch them. Validate against the W3C reference schema in
  `reference/musicxml-4.0-schema/`, not the simplified copy inside the proxymusic jar that the
  parser compiles; the two differ on purpose, and no test compares them.
- Refuse in `dom` each span that is anchored on notes and whose end can be an element that writes
  no `<note>` (a bar, a breath mark or a key change), as `TupletValidator` refuses such a tuplet,
  because `NoteSpanBuilder` anchors the span through `WrittenNotes.noteOf`, which stops the save
  for an element that wrote none.
- Set no attribute in a namespace other than `xml` on a ProxyMusic object, because the write chain drops
  every namespace declaration and stops the save for any other namespaced attribute.
- Build every XML parser of a user-opened file, of either format, from `HardenedXmlFactories`
  (`songscribe.io`), never from a JAXP factory directly.
