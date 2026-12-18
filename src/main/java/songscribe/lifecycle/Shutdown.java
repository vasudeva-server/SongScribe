/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.lifecycle;

import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The quit sequence of the process, and the registry of the tasks it runs.
 *
 * <p>A task may be registered from any thread. An EDT task or a JVM task runs at most once,
 * whether the quit sequence or the shutdown hook reaches it first.
 */
public final class Shutdown {

    private static final Logger LOG = LoggerFactory.getLogger(Shutdown.class);

    private static final Shutdown INSTANCE = new Shutdown();

    private final CopyOnWriteArrayList<ConfirmEntry> confirmEntries = new CopyOnWriteArrayList<>();
    private final CleanupPhase edtPhase = new CleanupPhase("EDT");
    private final CleanupPhase jvmPhase = new CleanupPhase("JVM");

    private boolean inProgress = false;

    /** A question asked before the quit goes ahead, whose answer can veto it. */
    @FunctionalInterface
    public interface ConfirmTask {
        /** @return true to let the quit go ahead, false to veto it */
        boolean confirm();
    }

    private Shutdown() {
        var jvmHook = new Thread(Shutdown::runJVMTasksFromHook, "ShutdownJVMHook");
        Runtime.getRuntime().addShutdownHook(jvmHook);
    }

    /**
     * Must be called on the EDT, because the confirm tasks and the EDT tasks touch Swing and the
     * state of a quit in progress is not synchronized.
     *
     * <p>Returns only when the quit does not go ahead: a confirm task vetoed it, or another quit
     * is still asking its confirm tasks. This call has then run no EDT task and no JVM task.
     * Otherwise the process exits.
     */
    public static void now() {
        if (shutdown()) {
            LOG.info("Application shutting down");
            System.exit(0);
        }
    }

    /** The task runs on the EDT, before any EDT task or JVM task, and may show a modal dialog. */
    public static void registerConfirmTask(String tag, ConfirmTask task) {
        LOG.info("Registered confirm task: {}", tag);
        INSTANCE.confirmEntries.add(new ConfirmEntry(tag, task));
    }

    /**
     * The task runs on the EDT, and only when the quit sequence goes ahead. An exit that does not
     * pass through {@link #now()} does not run it.
     */
    public static void registerEDTTask(String tag, Runnable task) {
        INSTANCE.edtPhase.register(tag, task);
    }

    /**
     * The task runs on the EDT when the quit sequence goes ahead, and otherwise on the shutdown
     * hook thread at any exit that runs the JVM's shutdown hooks, so it must be thread-safe and
     * must not depend on the EDT.
     */
    public static void registerJVMTask(String tag, Runnable task) {
        INSTANCE.jvmPhase.register(tag, task);
    }

    private static boolean shutdown() {
        if (INSTANCE.inProgress) {
            return false;
        }
        INSTANCE.inProgress = true;
        try {
            for (var entry : INSTANCE.confirmEntries) {
                if (!entry.task.confirm()) {
                    LOG.info("Shutdown vetoed by confirm task: {}", entry.tag);
                    return false;
                }
            }
            INSTANCE.edtPhase.runLIFO();
            INSTANCE.jvmPhase.runLIFO();
            return true;
        } finally {
            INSTANCE.inProgress = false;
        }
    }

    private static void runJVMTasksFromHook() {
        try {
            var ranCount = INSTANCE.jvmPhase.runLIFO();
            if (ranCount > 0) {
                LOG.info("Ran {} JVM tasks from the shutdown hook", ranCount);
            }
        } catch (Throwable t) {
            // Boundary catch so the JVM doesn't print a raw stack trace on its way out.
            LOG.error("Exception escaping JVM shutdown hook", t);
        }
    }

    private record ConfirmEntry(String tag, ConfirmTask task) {}

    private static final class CleanupPhase {
        private final String name;
        private final CopyOnWriteArrayList<CleanupTask> tasks = new CopyOnWriteArrayList<>();

        CleanupPhase(String name) {
            this.name = name;
        }

        void register(String tag, Runnable body) {
            LOG.info("Registered {} task: {}", name, tag);
            tasks.add(new CleanupTask(tag, body));
        }

        /** @return the number of tasks that ran; a task that already ran is skipped and not counted */
        int runLIFO() {
            var iter = tasks.listIterator(tasks.size());
            var ranCount = 0;

            while (iter.hasPrevious()) {
                var task = iter.previous();

                try {
                    if (task.run()) {
                        ranCount++;
                        LOG.info("Ran {} cleanup: {}", name, task.tag());
                    }
                } catch (Exception e) {
                    LOG.error("Exception in {} cleanup task '{}'", name, task.tag(), e);
                }
            }

            return ranCount;
        }
    }

    private static final class CleanupTask {
        private final String tag;
        private final Runnable body;
        private boolean ran;

        CleanupTask(String tag, Runnable body) {
            this.tag = tag;
            this.body = body;
        }

        /** @return whether this call ran the body; false when an earlier call already ran it */
        synchronized boolean run() {
            if (ran) {
                return false;
            }

            ran = true;
            body.run();
            return true;
        }

        public String tag() { return tag; }
    }
}
