# FlatLaf Properties

Rules for adding or removing a custom UI property in `FlatLaf.properties`.

## Rules

- Prefix every custom key with `SongScribe.`, and write a dark override as `[dark]SongScribe.foo`. Give a custom key no other selector, such as `[mac]`, because the build cannot check it on every computer.
- Give every custom key a value without a selector, because the build fails on a key that any look and feel of `AppLookAndFeel` does not resolve.
- Read a property as `FlatLafKey.FOO.get()`, and pass the key itself to code that must follow a theme change.
- Write a value that FlatLaf reads as a `Color`, `Insets`, `Integer` or `Float`, because the constant takes its type from FlatLaf. FlatLaf reads a key that ends in `padding` as insets, so start a number there with `{integer}`.
- Use a new key in the same change that adds it, because the build fails on a key that no production source reads.
- Remove a key from `FlatLaf.properties` when its last usage goes.
- Name keys so that no two produce the same constant name, because the build fails on a collision.
- Install only a look and feel of `AppLookAndFeel`, because the build checks the properties against no other one.
- Run `./scripts/compile.sh` after editing the file to regenerate `FlatLafKey`.
