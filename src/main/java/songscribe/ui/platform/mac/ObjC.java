/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.platform.mac;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SegmentAllocator;
import java.lang.foreign.StructLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bridge to the Objective-C runtime.
 * <p>
 * Send a selector only to a receiver that responds to it, through the {@code msgSend*}
 * method whose parameter and return types match the selector's. Nothing checks this, and
 * a mismatch can end the process.
 * <p>
 * Send a message to an AppKit object only inside {@link #onMainThread(Supplier)}. AppKit
 * permits its windows, views, menus and cursors only on the main thread of macOS, which is
 * never the event dispatch thread.
 */
final class ObjC {

    private static final Logger LOG = LoggerFactory.getLogger(ObjC.class);

    private static final Linker LINKER = Linker.nativeLinker();

    private static final SymbolLookup RUNTIME_LIBRARY = library("/usr/lib/libobjc.A.dylib");

    // Loading Foundation registers its Obj-C classes (NSString, NSUserDefaults, …) with the
    // runtime so objc_getClass can resolve them. AppKit does the same for the UI classes
    // (NSApplication, NSWindow, NSView, …).
    private static final SymbolLookup FOUNDATION_LIBRARY =
        library("/System/Library/Frameworks/Foundation.framework/Foundation");
    private static final SymbolLookup APP_KIT_LIBRARY =
        library("/System/Library/Frameworks/AppKit.framework/AppKit");

    private static final MethodHandle OBJC_GET_CLASS;

    private static final MethodHandle SEL_REGISTER_NAME;

    private static final MethodHandle MSG_SEND;

    private static final MethodHandle MSG_SEND_ID;

    private static final MethodHandle MSG_SEND_LONG;

    private static final MethodHandle MSG_SEND_BOOL_ARG;

    private static final MethodHandle MSG_SEND_RET_LONG;

    private static final MethodHandle MSG_SEND_SELECTOR_RET_BOOL;

    private static final MethodHandle MSG_SEND_RET_RECT;

    private static final MethodHandle AUTORELEASE_POOL_PUSH;

    private static final MethodHandle AUTORELEASE_POOL_POP;

    private static final StructLayout NS_POINT_LAYOUT = MemoryLayout.structLayout(
        ValueLayout.JAVA_DOUBLE.withName("x"),
        ValueLayout.JAVA_DOUBLE.withName("y")
    );

    private static final StructLayout NS_SIZE_LAYOUT = MemoryLayout.structLayout(
        ValueLayout.JAVA_DOUBLE.withName("width"),
        ValueLayout.JAVA_DOUBLE.withName("height")
    );

    private static final StructLayout NS_RECT_LAYOUT = MemoryLayout.structLayout(
        NS_POINT_LAYOUT.withName(RectGroup.ORIGIN.nativeName),
        NS_SIZE_LAYOUT.withName(RectGroup.SIZE.nativeName)
    );

    private static final VarHandle NS_RECT_X = rectField(RectGroup.ORIGIN, "x");
    private static final VarHandle NS_RECT_Y = rectField(RectGroup.ORIGIN, "y");
    private static final VarHandle NS_RECT_WIDTH = rectField(RectGroup.SIZE, "width");
    private static final VarHandle NS_RECT_HEIGHT = rectField(RectGroup.SIZE, "height");

    static {
        OBJC_GET_CLASS = downcall("objc_getClass",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        SEL_REGISTER_NAME = downcall("sel_registerName",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        MSG_SEND = downcall("objc_msgSend",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        MSG_SEND_ID = downcall("objc_msgSend",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        MSG_SEND_LONG = downcall("objc_msgSend",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
        MSG_SEND_BOOL_ARG = downcall("objc_msgSend",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_BYTE));
        MSG_SEND_RET_LONG = downcall("objc_msgSend",
            FunctionDescriptor.of(ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        MSG_SEND_SELECTOR_RET_BOOL = downcall("objc_msgSend",
            FunctionDescriptor.of(
                ValueLayout.JAVA_BYTE, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        AUTORELEASE_POOL_PUSH = downcall("objc_autoreleasePoolPush",
            FunctionDescriptor.of(ValueLayout.ADDRESS));
        AUTORELEASE_POOL_POP = downcall("objc_autoreleasePoolPop",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));

        // objc_msgSend_stret exists on x86_64 only, and there it is the required
        // entry point for a struct this size. arm64 dropped it, and returns the
        // four doubles in registers through plain objc_msgSend.
        var structReturnEntryPoint = RUNTIME_LIBRARY.find("objc_msgSend_stret").isPresent()
            ? "objc_msgSend_stret"
            : "objc_msgSend";

        MSG_SEND_RET_RECT = downcall(structReturnEntryPoint,
            FunctionDescriptor.of(NS_RECT_LAYOUT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    }

    private ObjC() {
    }

    /**
     * Coordinates are in points, in the space of the message that produced the rectangle; a
     * view's {@code -frame} is in its superview, whose y axis points up.
     *
     * @param y bottom edge
     */
    record NsRect(double x, double y, double width, double height) {
        double maxX() {
            return x + width;
        }
    }

    /** A registered Objective-C selector, distinct in type from the object that receives it. */
    static final class Selector {

        private final MemorySegment address;

        private Selector(MemorySegment address) {
            this.address = address;
        }
    }

    /** The two structures that an {@code NSRect} holds, by their native names. */
    private enum RectGroup {
        ORIGIN("origin"),
        SIZE("size");

        private final String nativeName;

        RectGroup(String nativeName) {
            this.nativeName = nativeName;
        }
    }

    /**
     * The Objective-C object that runs Java work on the main thread. The runtime cannot unload its
     * class, so the object and all that it needs live for the process.
     */
    private static final class MainThread {

        private static final String CLASS_NAME = "SongScribeMainThreadWork";

        /** The Objective-C type encoding of a method that takes one object and returns nothing. */
        private static final String RUN_TYPE_ENCODING = "v@:@";

        // This is ThreadUtilities.javaRunLoopMode of the JDK. The main thread runs only this mode
        // while it waits in LWCToolkit.invokeAndWait. Do not remove it, because without it that
        // wait and onMainThread block each other.
        private static final String AWT_RUN_LOOP_MODE = "AWTRunLoopMode";

        private static final Selector RUN = selector("run:");

        private static final Selector PERFORM_ON_MAIN_THREAD =
            selector("performSelectorOnMainThread:withObject:waitUntilDone:modes:");

        private static final MethodHandle MSG_SEND_PERFORM = downcall("objc_msgSend",
            FunctionDescriptor.ofVoid(
                ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_BYTE, ValueLayout.ADDRESS));

        private static final ConcurrentMap<Long, FutureTask<?>> WAITING_TASKS = new ConcurrentHashMap<>();

        private static final AtomicLong NEXT_KEY = new AtomicLong();

        private static final MemorySegment RUNNER = withAutoreleasePool(MainThread::makeRunner);

        private static final MemorySegment RUN_LOOP_MODES = withAutoreleasePool(MainThread::makeRunLoopModes);

        private MainThread() {
        }

        private static MemorySegment makeRunner() {
            try (var arena = Arena.ofConfined()) {
                var allocateClassPair = downcall("objc_allocateClassPair",
                    FunctionDescriptor.of(
                        ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
                var addMethod = downcall("class_addMethod",
                    FunctionDescriptor.of(
                        ValueLayout.JAVA_BYTE,
                        ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
                var registerClassPair = downcall("objc_registerClassPair",
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));

                var runnerClass = (MemorySegment) allocateClassPair.invoke(
                    objcClass("NSObject"), arena.allocateFrom(CLASS_NAME), 0L);

                if (runnerClass.address() == 0) {
                    throw new IllegalStateException("The class name is already in use");
                }

                addMethod.invoke(
                    runnerClass, RUN.address, runImplementation(), arena.allocateFrom(RUN_TYPE_ENCODING));
                registerClassPair.invoke(runnerClass);

                return msgSend(runnerClass, selector("new"));
            } catch (Throwable t) {
                throw asRuntime("create the class " + CLASS_NAME, t);
            }
        }

        private static MemorySegment runImplementation() throws ReflectiveOperationException {
            var runTask = MethodHandles.lookup().findStatic(
                MainThread.class, "runTask", MethodType.methodType(void.class, MemorySegment.class));

            // An Objective-C method receives its object and its selector before its arguments.
            var run = MethodHandles.dropArguments(runTask, 0, MemorySegment.class, MemorySegment.class);

            return LINKER.upcallStub(
                run,
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS),
                Arena.global()
            );
        }

        private static MemorySegment makeRunLoopModes() {
            var addObject = selector("arrayByAddingObject:");
            var modes = msgSend(
                objcClass("NSArray"),
                selector("arrayWithObject:"),
                stringConstant(FOUNDATION_LIBRARY, "NSDefaultRunLoopMode")
            );
            modes = msgSend(modes, addObject, stringConstant(APP_KIT_LIBRARY, "NSModalPanelRunLoopMode"));
            modes = msgSend(modes, addObject, stringConstant(APP_KIT_LIBRARY, "NSEventTrackingRunLoopMode"));
            modes = msgSend(modes, addObject, javaToNsString(AWT_RUN_LOOP_MODE));

            return msgSend(modes, selector("retain"));
        }

        private static MemorySegment stringConstant(SymbolLookup library, String name) {
            // The symbol is the address of a variable that holds the NSString pointer.
            return symbol(library, name)
                .reinterpret(ValueLayout.ADDRESS.byteSize())
                .get(ValueLayout.ADDRESS, 0);
        }

        /** {@code key} is the {@code NSNumber} of a key of {@link #WAITING_TASKS}. */
        private static void runTask(MemorySegment key) {
            // Nothing may leave this method, because an exception that leaves an upcall ends the
            // JVM. The task itself keeps what its work throws.
            try {
                var task = WAITING_TASKS.remove(msgSendLong(key, selector("longValue")));

                if (task == null) {
                    throw new IllegalStateException("No task waits under the key");
                }

                task.run();
            } catch (Throwable t) {
                LOG.error("Could not run a task on the main thread", t);
            }
        }

        private static void runAndWait(FutureTask<?> task) {
            var key = NEXT_KEY.getAndIncrement();
            WAITING_TASKS.put(key, task);

            try {
                ObjC.<@Nullable Void>withAutoreleasePool(() -> {
                    sendRun(msgSend(objcClass("NSNumber"), selector("numberWithLong:"), key));
                    return null;
                });
            } finally {
                WAITING_TASKS.remove(key);
            }
        }

        private static void sendRun(MemorySegment key) {
            var waitUntilDone = (byte) 1;

            try {
                MSG_SEND_PERFORM.invoke(
                    RUNNER, PERFORM_ON_MAIN_THREAD.address, RUN.address, key, waitUntilDone, RUN_LOOP_MODES);
            } catch (Throwable t) {
                throw asRuntime("performSelectorOnMainThread", t);
            }
        }
    }

    private static VarHandle rectField(RectGroup group, String field) {
        return NS_RECT_LAYOUT.varHandle(
            MemoryLayout.PathElement.groupElement(group.nativeName),
            MemoryLayout.PathElement.groupElement(field)
        );
    }

    private static SymbolLookup library(String path) {
        return SymbolLookup.libraryLookup(path, Arena.global());
    }

    private static MemorySegment symbol(SymbolLookup library, String name) {
        return library.find(name)
            .orElseThrow(() -> new IllegalStateException("Native symbol not found: " + name));
    }

    private static MethodHandle downcall(String name, FunctionDescriptor descriptor) {
        return LINKER.downcallHandle(symbol(RUNTIME_LIBRARY, name), descriptor);
    }

    static MemorySegment objcClass(String name) {
        try (var arena = Arena.ofConfined()) {
            return (MemorySegment) OBJC_GET_CLASS.invoke(arena.allocateFrom(name));
        } catch (Throwable t) {
            throw asRuntime("objc_getClass(" + name + ')', t);
        }
    }

    static Selector selector(String name) {
        try (var arena = Arena.ofConfined()) {
            return new Selector((MemorySegment) SEL_REGISTER_NAME.invoke(arena.allocateFrom(name)));
        } catch (Throwable t) {
            throw asRuntime("sel_registerName(" + name + ')', t);
        }
    }

    static MemorySegment msgSend(MemorySegment receiver, Selector selector) {
        try {
            return (MemorySegment) MSG_SEND.invoke(receiver, selector.address);
        } catch (Throwable t) {
            throw asRuntime("objc_msgSend(id, SEL)", t);
        }
    }

    static MemorySegment msgSend(MemorySegment receiver, Selector selector, MemorySegment arg) {
        try {
            return (MemorySegment) MSG_SEND_ID.invoke(receiver, selector.address, arg);
        } catch (Throwable t) {
            throw asRuntime("objc_msgSend(id, SEL, id)", t);
        }
    }

    static MemorySegment msgSend(MemorySegment receiver, Selector selector, long arg) {
        try {
            return (MemorySegment) MSG_SEND_LONG.invoke(receiver, selector.address, arg);
        } catch (Throwable t) {
            throw asRuntime("objc_msgSend(id, SEL, NSInteger)", t);
        }
    }

    static void msgSendVoid(MemorySegment receiver, Selector selector, boolean flag) {
        try {
            MSG_SEND_BOOL_ARG.invoke(receiver, selector.address, (byte) (flag ? 1 : 0));
        } catch (Throwable t) {
            throw asRuntime("objc_msgSend(id, SEL, BOOL)", t);
        }
    }

    static long msgSendLong(MemorySegment receiver, Selector selector) {
        try {
            return (long) MSG_SEND_RET_LONG.invoke(receiver, selector.address);
        } catch (Throwable t) {
            throw asRuntime("objc_msgSend(id, SEL) -> NSInteger", t);
        }
    }

    /** @return {@code false} when the receiver is nil */
    static boolean respondsTo(MemorySegment receiver, Selector selector) {
        try {
            var responds = (byte) MSG_SEND_SELECTOR_RET_BOOL.invoke(
                receiver, selector("respondsToSelector:").address, selector.address);

            return responds != 0;
        } catch (Throwable t) {
            throw asRuntime("respondsToSelector:", t);
        }
    }

    /** @return {@code null} when the receiver is nil */
    static @Nullable NsRect msgSendRect(MemorySegment receiver, Selector selector) {
        if (receiver.address() == 0) {
            return null;
        }

        try (var arena = Arena.ofConfined()) {
            var rect = (MemorySegment) MSG_SEND_RET_RECT.invoke(
                (SegmentAllocator) arena, receiver, selector.address
            );

            return new NsRect(
                (double) NS_RECT_X.get(rect, 0L),
                (double) NS_RECT_Y.get(rect, 0L),
                (double) NS_RECT_WIDTH.get(rect, 0L),
                (double) NS_RECT_HEIGHT.get(rect, 0L)
            );
        } catch (Throwable t) {
            throw asRuntime("objc_msgSend(id, SEL) -> NSRect", t);
        }
    }

    /** @return {@code null} when {@code nsString} is nil or has no UTF-8 form */
    static @Nullable String nsStringToJava(MemorySegment nsString) {
        if (nsString.address() == 0) {
            return null;
        }

        var utf8 = msgSend(nsString, selector("UTF8String"));

        if (utf8.address() == 0) {
            return null;
        }

        // A downcall pointer return is zero-length; reinterpret so the bytes up to
        // the terminating NUL are readable.
        return utf8.reinterpret(Long.MAX_VALUE).getString(0);
    }

    /**
     * The result is valid only within the enclosing autorelease pool (see
     * {@link #withAutoreleasePool}).
     */
    static MemorySegment javaToNsString(String value) {
        try (var arena = Arena.ofConfined()) {
            return msgSend(objcClass("NSString"), selector("stringWithUTF8String:"), arena.allocateFrom(value));
        }
    }

    /**
     * The objects that {@code body} autoreleases are gone when this returns, so
     * {@code body} must return Java values or retained objects, never one of those objects.
     */
    static <T extends @Nullable Object> T withAutoreleasePool(Supplier<T> body) {
        MemorySegment pool;

        try {
            pool = (MemorySegment) AUTORELEASE_POOL_PUSH.invoke();
        } catch (Throwable t) {
            throw asRuntime("objc_autoreleasePoolPush", t);
        }

        T result;

        try {
            result = body.get();
        } catch (Throwable bodyThrowable) {
            popQuietly(pool, bodyThrowable);
            throw bodyThrowable;
        }

        try {
            AUTORELEASE_POOL_POP.invoke(pool);
        } catch (Throwable t) {
            throw asRuntime("objc_autoreleasePoolPop", t);
        }

        return result;
    }

    /**
     * Returns after {@code work} has run. {@code work} runs inside an autorelease pool.
     * Callable from any thread. What {@code work} throws is thrown here, on the calling thread.
     * {@code work} must return Java values or retained objects, never an object that it
     * autoreleased, and must not wait for the event dispatch thread.
     */
    static <T extends @Nullable Object> T onMainThread(Supplier<T> work) {
        var task = new FutureTask<T>(() -> withAutoreleasePool(work));
        MainThread.runAndWait(task);

        if (task.state() == Future.State.FAILED) {
            var failure = task.exceptionNow();

            if (failure instanceof Error error) {
                throw error;
            }

            // A Supplier throws no checked exception.
            throw (RuntimeException) failure;
        }

        return task.resultNow();
    }

    /** {@link #onMainThread(Supplier)} for work that has no result. */
    static void onMainThread(Runnable work) {
        ObjC.<@Nullable Void>onMainThread(() -> {
            work.run();
            return null;
        });
    }

    private static void popQuietly(MemorySegment pool, Throwable primary) {
        try {
            AUTORELEASE_POOL_POP.invoke(pool);
        } catch (Throwable popThrowable) {
            primary.addSuppressed(popThrowable);
        }
    }

    private static RuntimeException asRuntime(String what, Throwable cause) {
        return new IllegalStateException("Obj-C call failed: " + what, cause);
    }
}
