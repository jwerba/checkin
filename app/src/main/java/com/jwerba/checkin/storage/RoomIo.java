package com.jwerba.checkin.storage;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Small shared background executor for one-off Room reads/writes made
 * directly from UI code (specs/005-configurable-day-types/ screens calling
 * {@link DayTypeDao}) — Room forbids querying on the main thread. Blocks the
 * caller until the task finishes, same tradeoff {@link DataManager} already
 * makes for {@link DayDao} access, chosen for the same reason: it keeps
 * call sites reading like a normal synchronous call instead of threading
 * every screen through callbacks, which is an acceptable tradeoff at this
 * app's data scale (see plan.md "Performance Goals": N/A).
 */
public final class RoomIo {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private RoomIo() {
    }

    public static <T> T run(Callable<T> task) {
        try {
            return EXECUTOR.submit(task).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new RuntimeException(cause);
        }
    }

    public static void runVoid(Runnable task) {
        run(() -> {
            task.run();
            return null;
        });
    }
}
