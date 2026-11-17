package com.Pink_Cats.createschematicchecker.audit;

import com.pinkcats.torque.layer.TorqueLayer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Map;
import java.util.stream.Stream;

/** One server-owned background batch or acknowledgement at a time. */
public final class CscBatchService {
    private static final Object LOCK = new Object();
    private static final long MAX_INPUT_BYTES = 128L * 1024 * 1024;
    private static boolean running;
    private static Thread controller;
    private static BatchScanner scanner;
    private static boolean cancelRequested;
    private static String status = "idle";

    private CscBatchService() { }

    public static void serverStarted() {
        synchronized (LOCK) { running = true; }
    }

    public static void serverStopping() {
        Thread job;
        synchronized (LOCK) {
            running = false;
            cancelRequested = true;
            if (scanner != null) scanner.stop();
            job = controller;
        }
        // Existing checks are read-only. Give them a bounded opportunity to flush their results.
        if (job != null && job != Thread.currentThread()) {
            try { job.join(10000); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    public static String status() {
        synchronized (LOCK) { return status; }
    }

    public static String stop() {
        synchronized (LOCK) {
            if (controller == null || !controller.isAlive()) return "No scan operation is active";
            cancelRequested = true;
            if (scanner != null) scanner.stop();
            return "Stop requested; in-flight checks will finish";
        }
    }

    public static String start(Path directory) {
        if (directory == null) return "Missing directory";
        return schedule(() -> runBatch(directory, false), "preparing scan");
    }

    public static String startAll(Path directory) {
        if (directory == null) return "Missing directory";
        return schedule(() -> runBatch(directory, true), "preparing full scan");
    }

    public static String acknowledge(String hash) {
        if (hash == null || !hash.matches("[0-9a-f]{64}")) return "Expected a lowercase SHA-256 hash";
        return schedule(() -> acknowledgeResult(hash), "preparing acknowledgement");
    }

    public static String detail(String hash) {
        if (hash == null || !hash.matches("[0-9a-f]{64}")) return "Expected a lowercase SHA-256 hash";
        return schedule(() -> showResult(hash), "preparing result lookup");
    }

    private static String schedule(Runnable work, String initialStatus) {
        synchronized (LOCK) {
            if (!running) return "Server is not running";
            if (controller != null && controller.isAlive()) return "A scan operation is already active";
            cancelRequested = false;
            status = initialStatus;
            controller = new Thread(() -> {
                try { work.run(); }
                catch (Throwable error) { setStatus("failed: " + error.getClass().getSimpleName() + ": " + error.getMessage()); }
                finally { synchronized (LOCK) { scanner = null; } }
            }, "csc-batch-scan-controller");
            controller.setDaemon(true);
            controller.start();
            return "Started; use /csc scan status";
        }
    }

    private static void runBatch(Path requested, boolean collectAll) {
        try {
            if (Files.isSymbolicLink(requested)) throw new IOException("Input directory must not be a symbolic link");
            Path root = requested.toRealPath(LinkOption.NOFOLLOW_LINKS);
            if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Input is not a directory");
            RuntimeScanEnvironment env = RuntimeScanEnvironment.capture();
            Path ledgerPath = ledgerPath(env.digest);
            BatchScanner current = new BatchScanner();
            synchronized (LOCK) {
                if (!running || cancelRequested) { status = "stopped before scan"; return; }
                scanner = current;
                status = "scanning; ledger=" + ledgerPath;
            }
            try (ScanLedger ledger = new ScanLedger(ledgerPath, env.digest);
                 Stream<Path> walk = Files.walk(root)) {
                // Include every named candidate, including links and unreadable or
                // non-regular entries. readSnapshot rejects them explicitly;
                // filtering on isRegularFile would silently report success.
                Iterator<Path> iterator = walk.filter(path -> BatchScanner.isCandidate(root, path))
                        .iterator();
                BatchScanner.Summary result = current.run(() -> iterator, ledger, new CoreScanCheck(env.epoch), 16, MAX_INPUT_BYTES,
                        () -> { ScanEpoch.beginCheck(env.epoch); ScanEpoch.endCheck(); }, collectAll);
                ScanEpoch.beginCheck(env.epoch);
                try {
                    setStatus("finished: scanned=" + result.scanned + ", duplicates=" + result.duplicates
                            + ", stoppedForReview=" + result.stoppedForReview + ", stoppedByRequest=" + result.stoppedByRequest + pending(ledger.snapshot())
                            + "; ledger=" + ledgerPath);
                } finally { ScanEpoch.endCheck(); }
            }
        } catch (Exception error) {
            Throwable cause = error;
            for (int depth = 0; depth < 8 && cause.getCause() != null && cause.getCause() != cause; depth++) cause = cause.getCause();
            setStatus("failed: " + error.getClass().getSimpleName() + ": " + error.getMessage()
                    + "; rootCause=" + cause.getClass().getName());
        }
    }

    private static void acknowledgeResult(String hash) {
        try {
            RuntimeScanEnvironment env = RuntimeScanEnvironment.capture();
            Path path = ledgerPath(env.digest);
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("No ledger for current environment");
            try (ScanLedger ledger = new ScanLedger(path, env.digest)) {
                acknowledgeUnderEpoch(ledger, hash, env.epoch);
            }
        } catch (Exception error) { setStatus("failed: " + error.getClass().getSimpleName() + ": " + error.getMessage()); }
    }

    static void acknowledgeUnderEpoch(ScanLedger ledger, String hash, long epoch) throws IOException {
        ScanEpoch.beginCheck(epoch);
        try {
            synchronized (LOCK) {
                if (!running || cancelRequested) { status = "acknowledgement cancelled"; return; }
                ledger.acknowledge(hash);
                status = "acknowledged " + hash + pending(ledger.snapshot());
            }
        } finally { ScanEpoch.endCheck(); }
    }

    private static void showResult(String hash) {
        try {
            RuntimeScanEnvironment env = RuntimeScanEnvironment.capture();
            Path path = ledgerPath(env.digest);
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("No ledger for current environment");
            try (ScanLedger ledger = new ScanLedger(path, env.digest)) {
                ScanLedger.Result result = ledger.snapshot().get(hash);
                if (result == null) throw new IOException("Hash not found");
                StringBuilder summary = new StringBuilder("result=").append(result.status)
                        .append(" reviewed=").append(result.reviewed);
                for (String line : result.details.split("\n")) {
                    int separator = line.indexOf('=');
                    if (separator < 0) continue;
                    String key = line.substring(0, separator);
                    String value = line.substring(separator + 1);
                    if (key.endsWith("64")) {
                        try { value = new String(java.util.Base64.getDecoder().decode(value), java.nio.charset.StandardCharsets.UTF_8); }
                        catch (IllegalArgumentException invalid) { value = "[invalid encoding]"; }
                        key = key.substring(0, key.length() - 2);
                    }
                    value = value.replaceAll("[\\p{Cntrl}\\u00a7]", " ");
                    if (value.length() > 500) value = value.substring(0, 500) + "...";
                    if (summary.length() + key.length() + value.length() > 3000) { summary.append("; details truncated"); break; }
                    summary.append("; ").append(key).append('=').append(value);
                }
                setStatus(summary.toString());
            }
        } catch (Exception error) { setStatus("failed: " + error.getClass().getSimpleName() + ": " + error.getMessage()); }
    }

    private static Path ledgerPath(String identity) throws IOException {
        Path game = TorqueLayer.platform().environment().gameDirectory();
        if (game == null) throw new IOException("Game directory unavailable");
        Path directory = game.toAbsolutePath().normalize().resolve("config").resolve("CSC").resolve("batch-scans");
        Files.createDirectories(directory);
        Path realDirectory = directory.toRealPath();
        Path path = realDirectory.resolve(identity + ".tsv");
        if (Files.isSymbolicLink(path)) throw new IOException("Ledger path is a symbolic link");
        return path;
    }

    private static String pending(Map<String, ScanLedger.Result> entries) {
        StringBuilder out = new StringBuilder();
        int count = 0;
        for (Map.Entry<String, ScanLedger.Result> entry : entries.entrySet()) {
            ScanLedger.Result result = entry.getValue();
            if (!"PASS".equals(result.status) && !result.reviewed) {
                count++;
                if (count <= 10) out.append("; review=").append(entry.getKey()).append(':').append(result.status);
            }
        }
        out.append("; pendingReview=").append(count);
        return out.toString();
    }

    private static void setStatus(String value) { synchronized (LOCK) { status = value; } }
}
