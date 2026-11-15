package com.Pink_Cats.createschematicchecker.audit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Self-contained ledger regression; no Minecraft runtime or hostile input. */
public final class ScanLedgerTest {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("csc-ledger-test-");
        Path path = root.resolve("results.tsv");
        String env = repeat('a');
        String hash = repeat('b');
        try (ScanLedger ledger = new ScanLedger(path, env)) {
            ledger.record(hash, "PASS", "details\twith newline\nand unicode \u2713");
            if (!"PASS".equals(ledger.snapshot().get(hash).status)) throw new AssertionError("missing result");
            try { ledger.record(hash, "PASS", ""); throw new AssertionError("duplicate accepted"); }
            catch (IOException expected) { }
            try { new ScanLedger(path, env).close(); throw new AssertionError("second lock accepted"); }
            catch (IOException expected) { }
        }
        try (ScanLedger ledger = new ScanLedger(path, env)) {
            if (ledger.snapshot().size() != 1) throw new AssertionError("resume lost result");
            if (!"details\twith newline\nand unicode \u2713".equals(ledger.snapshot().get(hash).details))
                throw new AssertionError("resume lost details");
        }
        try { new ScanLedger(path, repeat('c')).close(); throw new AssertionError("wrong environment accepted"); }
        catch (IOException expected) { }
        Path concurrent = root.resolve("concurrent.tsv");
        try (ScanLedger ledger = new ScanLedger(concurrent, env)) {
            java.util.concurrent.ExecutorService workers = java.util.concurrent.Executors.newFixedThreadPool(16);
            java.util.List<java.util.concurrent.Future<?>> tasks = new java.util.ArrayList<>();
            for (int i = 0; i < 64; i++) {
                final String item = String.format(java.util.Locale.ROOT, "%064x", i);
                tasks.add(workers.submit(() -> { ledger.record(item, "PASS", item); return null; }));
            }
            for (java.util.concurrent.Future<?> task : tasks) task.get();
            workers.shutdown();
        }
        try (ScanLedger ledger = new ScanLedger(concurrent, env)) {
            if (ledger.snapshot().size() != 64) throw new AssertionError("concurrent records lost");
        }
        byte[] changed = Files.readAllBytes(concurrent);
        for (int i = changed.length - 2; i >= 0; i--) {
            if (changed[i] == 'a') { changed[i] = 'b'; break; }
        }
        Files.write(concurrent, changed);
        try { new ScanLedger(concurrent, env).close(); throw new AssertionError("damaged record accepted"); }
        catch (IOException expected) { }
        Files.write(path, "partial".getBytes(StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.APPEND);
        try { new ScanLedger(path, env).close(); throw new AssertionError("partial record accepted"); }
        catch (IOException expected) { }
        System.out.println("SCAN_LEDGER_TEST_PASS");
    }

    private static String repeat(char value) {
        char[] chars = new char[64];
        java.util.Arrays.fill(chars, value);
        return new String(chars);
    }
}
