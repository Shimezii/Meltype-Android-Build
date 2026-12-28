// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.concurrent.*;

/** At most one waiting prediction; lifecycle barriers remain FIFO. */
public final class LatestWorkQueue {
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>());
    private Runnable pending;

    public synchronized void discard() {
        if (pending != null) {
            worker.remove(pending);
            pending = null;
        }
    }
    public synchronized void submitLatest(Runnable action) {
        discard();
        if (worker.isShutdown()) return;
        Runnable task = new Runnable() {
            @Override public void run() {
                synchronized (LatestWorkQueue.this) {
                    // A worker may have dequeued the task while a newer one was submitted.
                    if (pending != this) return;
                    pending = null;
                }
                action.run();
            }
        };
        pending = task;
        worker.execute(task);
    }
    public synchronized void barrier(Runnable action) {
        discard();
        if (!worker.isShutdown()) worker.execute(action);
    }
    public synchronized void shutdown() {
        discard();
        worker.shutdown();
    }
    public boolean isShutdown() { return worker.isShutdown(); }
    public boolean awaitTermination(long time, TimeUnit unit) throws InterruptedException {
        return worker.awaitTermination(time, unit);
    }
}
