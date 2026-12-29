# Pixels Are Compared, Never Looked At

Whether a change altered what the app draws is a computation, so never ask the user to
look for a regression.

## Sort each drawing change

- **The page** goes to `./scripts/compare-rendering.sh`, which renders the page only.
- **An overlay, a dialog or an icon** goes to an e2e test that paints the component into
  an image and checks its pixels, as `guides/conventions/testing-e2e.md` states. When no
  test covers it, the fix adds one.

**The comparison runs only when a fix reaches a drawing package**: `layout`,
`engraving`, `shape`, `font` or `ui/renderer`. A fix reaches one when it changes a member
there, or a member that code there uses, by `ide_find_references`.

When the fixtures hold none of the marks that a fix changes, the fix adds a fixture that
holds them, or names a folder of songs that does, for `--songs=<folder>`.

## Run the comparison

The main session runs it, without asking. It includes the uncommitted changes of the tree:

```bash
./scripts/compare-rendering.sh <the commit that the review started from>
```

## Judge the report

- **An image differs, and no fix intended it**: it is a regression. Correct its cause.
- **A strip paints outside its clip**: it is a defect, also when the base has it. Correct
  it.
- **An image differs because a fix intended it**: it goes to the user, as a question
  about how the app must look.

For an intended change, show the two images of one song that shows it, from
`build/compare-rendering/base` and `build/compare-rendering/current`. Say where in them to
look and what changed. Wait for the answer. With no intended change, ask nothing.

Send both images with `SendUserFile` and `display` `render`. Where that tool is deferred,
load it with `ToolSearch`. Where the session does not have it, give both paths and offer
to `open` them. Run `open` only when the user says yes.
