// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

/** Worker-thread-only bounded retry policy, using a monotonic clock in milliseconds. */
public final class RetryBackoff {
    private int failures;
    private long next;
    public boolean ready(long now) { return now >= next; }
    public void failure(long now) {
        failures = Math.min(failures + 1, 7);
        next = now + Math.min(30000L, 500L << (failures - 1));
    }
    public void success() { failures = 0; next = 0; }
}
