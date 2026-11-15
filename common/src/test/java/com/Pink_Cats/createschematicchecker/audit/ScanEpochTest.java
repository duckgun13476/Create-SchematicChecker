package com.Pink_Cats.createschematicchecker.audit;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Config mutation waits for active checks and prevents reuse of the old epoch. */
public final class ScanEpochTest {
    public static void main(String[] args) throws Exception {
        long epoch = ScanEpoch.snapshot();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch mutated = new CountDownLatch(1);
        Thread check = new Thread(() -> {
            try {
                ScanEpoch.beginCheck(epoch);
                try { entered.countDown(); release.await(); }
                finally { ScanEpoch.endCheck(); }
            } catch (Exception e) { throw new AssertionError(e); }
        });
        Thread mutation = new Thread(() -> {
            ScanEpoch.beginMutation();
            try { mutated.countDown(); } finally { ScanEpoch.endMutation(); }
        });
        check.start();
        if (!entered.await(5, TimeUnit.SECONDS)) throw new AssertionError("check did not start");
        mutation.start();
        if (mutated.await(100, TimeUnit.MILLISECONDS)) throw new AssertionError("mutation overlapped check");
        release.countDown();
        check.join(5000);
        mutation.join(5000);
        if (check.isAlive() || mutation.isAlive() || mutated.getCount() != 0) throw new AssertionError("threads did not finish");
        try { ScanEpoch.beginCheck(epoch); throw new AssertionError("old epoch accepted"); }
        catch (IOException expected) { }
        long updated = ScanEpoch.snapshot();
        ScanEpoch.beginCheck(updated);
        ScanEpoch.endCheck();
        // CSC_RELOAD invokes CSC_INIT while already holding the mutation lock.
        ScanEpoch.beginMutation();
        try {
            ScanEpoch.beginMutation();
            try { /* nested configuration initialization */ }
            finally { ScanEpoch.endMutation(); }
        } finally { ScanEpoch.endMutation(); }
        try { ScanEpoch.beginCheck(updated); throw new AssertionError("nested mutation retained old epoch"); }
        catch (IOException expected) { }
        java.util.concurrent.atomic.AtomicReference<Throwable> nestedError = new java.util.concurrent.atomic.AtomicReference<>();
        Thread afterNested = new Thread(() -> {
            long current = ScanEpoch.snapshot();
            try { ScanEpoch.beginCheck(current); ScanEpoch.endCheck(); }
            catch (Throwable e) { nestedError.set(e); }
        });
        afterNested.setDaemon(true);
        afterNested.start();
        afterNested.join(5000);
        if (afterNested.isAlive()) throw new AssertionError("nested mutation left lock held");
        if (nestedError.get() != null) throw new AssertionError("nested mutation check failed", nestedError.get());
        System.out.println("SCAN_EPOCH_TEST_PASS");
    }
}
