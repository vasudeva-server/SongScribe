---
paths: src/**/*.java
---

# Contracts

**A Javadoc states only what a caller MUST know to use the method, constant or field
correctly.** A caller is any code that calls, implements or overrides the member. Each
type has a Javadoc that states its purpose. By default, a member has none.

The test for each sentence: if a caller does not read it, can that caller make a
mistake? If not, delete it.

## What a caller can need

1. **A precondition** that the caller must meet.
2. **What a null return or a null argument means.** `@Nullable` says only that the
   value can be absent.
3. **Why a constraint exists**, and what breaks elsewhere if it changes. This one is
   for the person who would change the member.
4. **A class-level fact** that a user of the class must obey or can rely on: threading,
   lifecycle, or an invariant.
5. **A promise that the caller or the user relies on and the code does not show.** For
   a limit, state what happens at the limit. An example of a promise to the user is
   which refusal a dialog shows first. An engraving rule that a corpus test checks,
   such as the side of a tie, is not a clause.

## `@param` and `@return`

A Javadoc on a method has a `@param` or a `@return` only when the names and types do not
make the purpose of the parameter or the result obvious. Each states what the caller must know: meaning, unit, valid values, special values such
as `null` or -1.

## Never write

- A summary of what the method does. The name says that.
- How it does it: steps, order, callees or mechanism.
- Who calls, holds or reads the member. A type 3 reason can name them.
- What a type holds, or the members of its subsystem.

Your habit is to write these, and existing Javadocs can contain them. Do not copy
their style.

## A constant

State what the value means in the domain, not what code does with it.

```java
/** Print shows an alert. A save asks for confirmation. */              // wrong
/** The song cannot be printed or exported until this is fixed. */      // right
```

## Full contracts

Write one only when callers rely on a promise that the design cannot enforce and that
is one of the kinds in *The testing floor* of `~/.claude/guides/design.md`.

- State the domain, limits, invariants, errors and effects that callers rely on,
  through the public API. A test must be writable from it without the body.
- Use `@invariant` for a property of every result, and `@effects` for a change of
  state outside the return value. One clause for each tag.
- `@throws`, `@invariant` and `@effects` appear only in a full contract.

## Preconditions

The caller owns a precondition. Code below the point of entry does not recover from a
broken one: no early return and no default. A check that throws, as
[Null Handling](../../guides/conventions/null-handling.md) requires, stays.

## Constants and the contract

A constant is part of the contract only if a Javadoc names it, with `{@value}` or
`{@link}`. Its visibility then follows that member.

## Writing order

Write a clause from the domain, never from the body. A change to an existing clause
needs the user's agreement only when it changes how the app acts, or a judgment about
music. Decide every other change yourself.

For a clause of type 5 or a full contract that encodes a judgment about music —
tuplets, beaming, ties, melisma placement, key changes — propose the promise
and get it confirmed before you write it. A confident, plausible, wrong promise
is worse than none, because everything downstream derives from it.

A design pass (`/design-pass`) is the exception to both rules: its adversarial review
is the agreement. The pass lists each such promise about music in its record.
