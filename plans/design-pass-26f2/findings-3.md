# Findings — pass 26f2, step 3: unrepresentable states and placement

**Yield.** Guards retired: 2 (C3, C4). C2 also retires one precondition that no code checks. Types
introduced to carry an invariant: 1 (C1).

## Decisions

### D1. Which type turns the appearance preference into a shade

**Decision:** Structure A. `Appearance` gets `Shade shade(Supplier<Shade> systemShade)` with the
exhaustive switch (`DARK -> Shade.DARK`, `LIGHT -> Shade.LIGHT`, `SYSTEM -> systemShade.get()`).
`AppearanceManager.trackPreferredShade` keeps the `preference == Appearance.SYSTEM` start and stop of
the watch, with its comment, and then returns `preference.shade(SYSTEM_SHADE::shade)`.

`AppearanceManager.trackPreferredShade` (`ui/AppearanceManager.java:84-88`) maps each `Appearance`
to a `Shade`: `DARK` and `LIGHT` to themselves, `SYSTEM` to what the system shows.

- **Structure A — `Appearance` owns the mapping.** `Appearance` gets
  `Shade shade(Supplier<Shade> systemShade)`, and `trackPreferredShade` returns
  `preference.shade(SYSTEM_SHADE::shade)`. The supplier keeps the native read to `SYSTEM` alone.
  - Pro: the operation is a function of one type's value and of nothing of the caller, so
    `design.md` places it on that type.
  - Con: what `SYSTEM` means is then in two places, because `trackPreferredShade` still compares
    the preference with `SYSTEM` (`:78`) to start or stop the watch.
- **Structure B — the switch stays in `AppearanceManager`.**
  - Pro: both things that follow from the preference, the watch and the shade, are in one method.
  - Con: a rule of `Appearance` is private to the manager. A second reader of the shade that a
    preference gives would write the switch again; `ide_find_references` shows no such reader
    today.

I lean to A by the placement rule. I am not certain, because the one caller also has to treat
`SYSTEM` apart for the watch.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

### C1. A selector gets its own type, `ObjC.Selector`

**Decision:** `Selector` is a `static final class Selector` nested in `ObjC`, not a record, with a
private constructor and a private `MemorySegment` field. `ObjC.selector(String)` is its only
producer, and the `msgSend*` methods read the field. A record's canonical constructor would let any
class of `ui.platform.mac` wrap any segment. The rest is as written below: each `msgSend*` takes
`Selector` as its second parameter, `objcClass` and the receivers stay `MemorySegment`, and the
locals keep `var`.

**Structure.** A package-private `record Selector(MemorySegment address)` nested in `ObjC`.
`ObjC.selector` returns it, and each `msgSend*` method takes it as its `selector` parameter, in
place of `MemorySegment`. `objcClass` and the receivers stay `MemorySegment`. The local variables
that hold selectors keep `var`.

**Evidence.** `ObjC.java:174-251`: the receiver and the selector are adjacent `MemorySegment`
parameters of each `msgSend*` method, so a transposed call compiles and fails in the native call.
`ide_find_references` on `ObjC#selector` answers calls in `ObjC`, `MacCursor`, `MacSystemShade`,
`MacWindowControls` and `MacNativeMenuController` (row 26f9, whose calls need no edit), and each
result is passed in the selector position only.

**What rules out the other structures.**

- *No type.* The transposition above stays.
- *A second type for object references.* The receiver and the object argument of
  `msgSend(receiver, selector, arg)` are both objects, so that type cannot stop their
  transposition, and the selector between them already separates their positions.

### C2. `msgSendRect` answers `null` for a nil receiver

**Structure.** `ObjC.msgSendRect` returns `@Nullable NsRect`, `null` when `receiver.address()` is
0, and sends nothing then. The precondition *must not be nil* (`ObjC.java:231-234`) goes.
`MacWindowControls.measureZoomControlRightEdge` (`:112-116`) replaces its `control.address() != 0`
check with a `null` check on the rectangle.

**Evidence.** The Javadoc states that a nil receiver yields a rectangle "with nothing to mark it
wrong", and `standardWindowButton:` produces nil for a window without that button.
`ide_find_references` on `ObjC#msgSendRect` has one caller, `MacWindowControls.java:115`.

**What rules out the precondition.** A caller that omits the check gets an arbitrary rectangle and
no failure.

### C3. `zoomControlRightEdge` answers `null` before a measurement, and the fallback goes

**Structure.** `MacWindowControls.zoomControlRightEdge` returns `@Nullable Double`, `null` while no
window can be measured. `UNMEASURED_ZOOM_CONTROL_RIGHT_EDGE` (`:50-51`) and the ternary (`:77`)
are deleted. `MainFrame.positionTitleAfterWindowControls` (`:730-750`) leaves the border as it is
when the answer is `null`; the full-screen branch still sets the gap alone. The call in
`initContent` (`MainFrame.java:559`) is deleted.

**Evidence.** The value 69 is a plausible answer that nothing marks as a guess.
`ide_find_references` on `MainFrame#positionTitleAfterWindowControls` answers three calls:
`showWindow` (`:348`), `initContent` (`:559`) and the property listener (`:567`). The comment at
`showWindow` states that the app owns no window before it, so the call at `:559` can only get the
fallback, and `showWindow` replaces the border before the user sees it.

**What rules out keeping the fallback.** It is the arbitrary default that `design.md` forbids. If a
measurement failed after the window shows, the title would sit at a guessed indent with no sign.

### C4. Dead guard: the catch in `SystemShadeDetector.shade`

**Structure.** `shade()` is `SystemInfo.isMacOS ? MacSystemShade.read() : Shade.LIGHT`. The `catch`
(`ui/SystemShadeDetector.java:65-72`), `LOG` (`:38`), its imports, and the Javadoc sentence about a
system that cannot be read (`:57-58`) are deleted. `lastShade` stays: the poll compares with it.

**Evidence.** The only `RuntimeException` that `MacSystemShade.read` can raise is the wrapper of
`ObjC.asRuntime` (`ObjC.java:319-321`) around `MethodHandle.invoke`. Each handle is linked in the
static initializer with a fixed descriptor, and each argument of this read is a constant selector,
a constant class name or a value that the read itself got. An Objective-C exception does not come
back as a Java exception; it ends the process. No producer of the caught value exists. Pass 26a
could not arrange a failed read through the public API (record, *Findings claimed*).

**What rules out keeping it.** It is a fallback that no producer reaches, and it answers a last
known shade with only a log line.

### C5. Defect: a default that is not a string ends the app

**Structure.** `MacSystemShade.read` (`:45`) sends `stringForKey:` in place of `objectForKey:`.

**Evidence.** `MacSystemShade.java:45-46` passes whatever object the user's default holds to
`ObjC.nsStringToJava`, which sends it `UTF8String` (`ObjC.java:259`). A value written outside the
app, for example `defaults write -g AppleInterfaceStyle -int 1`, is a number, which does not
respond to that selector: the native exception ends the process. `stringForKey:` answers only a
string or nil.

**What rules out a class test.** `isKindOfClass:` in Java does with two more messages what
`stringForKey:` does in one.

### C6. `AppLookAndFeel` installs itself

**Structure.** `AppLookAndFeel` gets `public void install()`, which calls
`UIManager.setLookAndFeel(create())` and throws `IllegalStateException`, naming the constant, on
`UnsupportedLookAndFeelException`. `AppearanceManager.install(Shade)` (`:103-113`) becomes
`AppLookAndFeel.forPlatform(shade)`, `install()` and the log line. `test/.../UnitTest.java:109-112`
calls `AppLookAndFeel.LIGHT.install()`. `create()` stays public for
`codegen/.../FlatLafKeys.java:95`.

**Evidence.** `ide_find_references` on `AppLookAndFeel#create` answers `AppearanceManager.java:107`,
`UnitTest.java:109` and `FlatLafKeys.java:95`. The first two write the same install and the same
catch of the checked exception.

**What rules out the other structure.** Left where it is, the statement and its conversion of the
exception stay written twice.

### C7. Stays: the installed shade is read in `followPreference`

**Decision:** the read moves. `AppLookAndFeel` gets `public static Shade installedShade()`, beside
the `install()` of C6, holding `FlatLaf.isLafDark() ? Shade.DARK : Shade.LIGHT`, and
`AppearanceManager.followPreference` (`:66`) becomes
`var installedShade = AppLookAndFeel.installedShade();`. The type that writes the process's look and
feel owns its read back as a `Shade`.

**Structure.** `FlatLaf.isLafDark() ? Shade.DARK : Shade.LIGHT` (`AppearanceManager.java:66`) stays.

**Evidence.** `ide_search_text` for `isLafDark` answers one production use, this one. The others are
tests that assert the boolean.

**What rules out a move.** It reads the process's look and feel and is a function of no type's
value, and the local `installedShade` already names it.

### C8. Deliberately not abstracted: the life of an autorelease pool

**Structure.** `javaToNsString` (`ObjC.java:270-278`) keeps its Javadoc obligation; no pool type is
added.

**Evidence.** `ide_find_references` on `ObjC#javaToNsString` answers one caller,
`MacSystemShade.java:44`, inside `withAutoreleasePool`.

**What rules out a pool object as a parameter.** It would require a pool at the call, and the
returned `MemorySegment` could still leave the body, so the invariant would stay a convention.

### C9. Stays: `nsStringToJava` answers `@Nullable`, with both nil checks

**Structure.** `ObjC.java:253-268` is unchanged.

**Evidence.** Its callers are `MacSystemShade.java:46`, where the key is absent in light mode, and
`MacNativeMenuController` (an item's title). The absence is honest. `UTF8String` is a second
source of a null pointer, so its check is separate.

### C10. Stays: the two `@Nullable` of the measurement

**Structure.** `measuredZoomControlRightEdge` (`MacWindowControls.java:54`), its `null` test
(`:72`) and the `@Nullable` result of `measureZoomControlRightEdge` (`:86`) stay.

**Evidence.** The field is the cache of a measurement that cannot be made before a window exists,
and a failed measurement is tried again.

### C11. Stays: the style-mask filter

**Structure.** The `continue` at `MacWindowControls.java:105-108` stays.

**Evidence.** It selects among the app's windows, which include untitled ones (the splash); the
constant's Javadoc (`:44-47`) states why a utility window is not measured.

### C12. Stays: the watch state of `SystemShadeDetector`

**Structure.** `@Nullable Thread pollThread`, `pollThread != null` in `startWatching`,
`thread != null` in `stopWatching` and the interrupt handling of `pollLoop` stay.

**Evidence.** `null` means *not watching*. `AppearanceManager.java:78-82` calls one of the two on
each change of the preference or the system shade, so each is called in either state.

### C13. Stays: the platform checks of `SystemShadeDetector`

**Structure.** `!SystemInfo.isMacOS` in `shade()` and `startWatching()` stays.

**Evidence.** `AppearanceManager` calls both on every platform, and `ObjC` must not load off macOS
(`ObjC.java:42-44`).

### C14. Stays: the failure handling of the bridge

**Structure.** `orElseThrow` in `downcall`, the `catch (Throwable)` of each native call, the
rethrow and `popQuietly` of `withAutoreleasePool`, and its bound `T extends @Nullable Object` stay.

**Evidence.** `MethodHandle.invoke` declares `Throwable`, so each catch is required to compile. The
bound lets `MacWindowControls` return `null` from the body and `MacSystemShade` return a value.

### C15. Stays: the checks of a theme change

**Structure.** `shade != installedShade` (`AppearanceManager.java:68`) and the `finally` of
`applyShade` (`:95-100`) stay.

**Evidence.** A write of the preference, or a change of the system's shade while the preference is
fixed, can give the installed shade again, and the check avoids an animation then.
