package com.Pink_Cats.createschematicchecker.audit;

import java.lang.reflect.Field;
import java.nio.file.Paths;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Exercises shutdown coordination without a Minecraft process or schematic input. */
public final class CscBatchServiceLifecycleTest {
    public static void main(String[] args) throws Exception {
        CountDownLatch active = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Thread controller = new Thread(() -> {
            active.countDown();
            try { release.await(); } catch (InterruptedException error) { Thread.currentThread().interrupt(); }
        });
        BatchScanner scanner = new BatchScanner();
        CscBatchService.serverStarted();
        set("controller", controller);
        set("scanner", scanner);
        controller.start();
        if (!active.await(5, TimeUnit.SECONDS)) throw new AssertionError("controller did not start");
        Thread stopping = new Thread(CscBatchService::serverStopping);
        stopping.start();
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!(Boolean) get("cancelRequested") && System.nanoTime() < deadline) Thread.yield();
            if (!(Boolean) get("cancelRequested") || !(Boolean) getScannerStop(scanner))
                throw new AssertionError("shutdown did not stop dispatch");
            if (!stopping.isAlive()) throw new AssertionError("shutdown failed to await in-flight work");
            if (!"Server is not running".equals(CscBatchService.start(Paths.get("."))))
                throw new AssertionError("shutdown accepted new work");
        } finally {
            release.countDown();
            stopping.join(5000);
            controller.join(5000);
        }
        if (stopping.isAlive() || controller.isAlive()) throw new AssertionError("shutdown did not complete");
        set("cancelRequested", false);
        CscBatchService.serverStarted();
        java.nio.file.Path ledgerPath = java.nio.file.Files.createTempFile("csc-ack-epoch-", ".tsv");
        String env = new String(new char[64]).replace('\0', 'a');
        String hash = new String(new char[64]).replace('\0', 'b');
        try (ScanLedger ledger = new ScanLedger(ledgerPath, env)) {
            ledger.record(hash, "REVIEW", "benign test input");
            long stale = ScanEpoch.snapshot();
            ScanEpoch.beginMutation();
            ScanEpoch.endMutation();
            try {
                CscBatchService.acknowledgeUnderEpoch(ledger, hash, stale);
                throw new AssertionError("stale acknowledgement accepted");
            } catch (java.io.IOException expected) {
                if (!expected.getMessage().contains("configuration changed")) throw expected;
            }
            if (ledger.snapshot().get(hash).reviewed) throw new AssertionError("stale ACK was written");
            CscBatchService.acknowledgeUnderEpoch(ledger, hash, ScanEpoch.snapshot());
        }
        try (ScanLedger ledger = new ScanLedger(ledgerPath, env)) {
            if (!ledger.snapshot().get(hash).reviewed) throw new AssertionError("stable ACK did not persist");
        }
        System.out.println("CSC_BATCH_SERVICE_LIFECYCLE_TEST_PASS");
    }

    private static Object get(String name) throws Exception {
        Field field = CscBatchService.class.getDeclaredField(name);
        field.setAccessible(true);
        synchronized (get("LOCK", null)) { return field.get(null); }
    }

    private static Object get(String name, Object ignored) throws Exception {
        Field field = CscBatchService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static void set(String name, Object value) throws Exception {
        Field field = CscBatchService.class.getDeclaredField(name);
        field.setAccessible(true);
        synchronized (get("LOCK", null)) { field.set(null, value); }
    }

    private static Object getScannerStop(BatchScanner scanner) throws Exception {
        Field gate = BatchScanner.class.getDeclaredField("gate");
        Field stop = BatchScanner.class.getDeclaredField("stop");
        gate.setAccessible(true);
        stop.setAccessible(true);
        synchronized (gate.get(scanner)) { return stop.get(scanner); }
    }
}
