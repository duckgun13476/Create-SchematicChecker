package com.Pink_Cats.createschematicchecker.audit;

import java.io.IOException;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/** Serializes rule changes against checks and invalidates a running batch after a change. */
public final class ScanEpoch {
    private static final ReentrantReadWriteLock LOCK = new ReentrantReadWriteLock(true);
    private static long generation;

    private ScanEpoch() { }

    public static long snapshot() {
        LOCK.readLock().lock();
        try { return generation; } finally { LOCK.readLock().unlock(); }
    }

    public static void beginCheck(long expected) throws IOException {
        LOCK.readLock().lock();
        if (generation != expected) {
            LOCK.readLock().unlock();
            throw new IOException("Scanner configuration changed during batch");
        }
    }

    public static void endCheck() { LOCK.readLock().unlock(); }

    public static void beginMutation() { LOCK.writeLock().lock(); }

    /** Invalidate even when mutation failed: partial updates must not share an identity. */
    public static void endMutation() {
        try { generation++; } finally { LOCK.writeLock().unlock(); }
    }
}
