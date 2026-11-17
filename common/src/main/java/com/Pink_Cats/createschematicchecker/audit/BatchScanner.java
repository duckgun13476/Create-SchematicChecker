package com.Pink_Cats.createschematicchecker.audit;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Bounded scanner coordinator. The caller supplies the real checker and controls its lifecycle. */
public final class BatchScanner {
    public interface Check {
        Outcome scan(Path source, byte[] bytes) throws Exception;
    }

    public interface EnvironmentCheck {
        void verify() throws Exception;
    }

    public static final class Outcome {
        public final String status;
        public final String details;
        public Outcome(String status, String details) {
            if (!("PASS".equals(status) || "FILTERED".equals(status) || "REVIEW".equals(status)) || details == null)
                throw new IllegalArgumentException("Invalid scanner outcome");
            this.status = status;
            this.details = details;
        }
    }

    public static final class Summary {
        public int scanned;
        public int duplicates;
        public boolean stoppedForReview;
        public boolean stoppedByRequest;
    }

    private final Object gate = new Object();
    private boolean stop;

    /** Stop future dispatch; already submitted checks are allowed to finish and be recorded. */
    public void stop() {
        synchronized (gate) { stop = true; }
    }

    public Summary run(Iterable<Path> paths, ScanLedger ledger, Check checker, int threads, long maxBytes)
            throws Exception {
        return run(paths, ledger, checker, threads, maxBytes, () -> { });
    }

    public Summary run(Iterable<Path> paths, ScanLedger ledger, Check checker, int threads, long maxBytes,
                       EnvironmentCheck environmentCheck) throws Exception {
        return run(paths, ledger, checker, threads, maxBytes, environmentCheck, false);
    }

    public Summary run(Iterable<Path> paths, ScanLedger ledger, Check checker, int threads, long maxBytes,
                       EnvironmentCheck environmentCheck, boolean collectAll) throws Exception {
        if (threads < 1 || threads > 16 || maxBytes < 1 || maxBytes > Integer.MAX_VALUE)
            throw new IllegalArgumentException("Invalid scan bounds");
        Summary summary = new Summary();
        Set<String> known = new HashSet<>(ledger.snapshot().keySet());
        for (ScanLedger.Result result : ledger.snapshot().values()) {
            if (!collectAll && needsReview(result.status) && !result.reviewed) {
                summary.stoppedForReview = true;
                return summary;
            }
        }
        ExecutorService pool = Executors.newFixedThreadPool(threads, task -> {
            Thread worker = new Thread(task, "csc-batch-scan-worker");
            worker.setDaemon(true);
            return worker;
        });
        CompletionService<Outcome> completed = new ExecutorCompletionService<>(pool);
        Iterator<Path> iterator = paths.iterator();
        int pending = 0;
        Exception failure = null;
        try {
            while (true) {
                while (pending < threads && iterator.hasNext()) {
                    synchronized (gate) { if (stop) break; }
                    Path source = iterator.next();
                    byte[] bytes = readSnapshot(source, maxBytes);
                    String hash = sha256(bytes);
                    if (!known.add(hash)) {
                        environmentCheck.verify();
                        summary.duplicates++;
                        continue;
                    }
                    synchronized (gate) {
                        if (stop) break;
                        completed.submit(() -> {
                            try {
                                Outcome result = checker.scan(source, bytes);
                                if (result == null) throw new IOException("Scanner returned no result");
                                if (!collectAll && needsReview(result.status)) stop();
                                ledger.record(hash, result.status, result.details);
                                return result;
                            } catch (Exception | Error e) {
                                stop();
                                throw e;
                            }
                        });
                        pending++;
                    }
                }
                if (pending == 0) break;
                Future<Outcome> future = completed.take();
                pending--;
                try {
                    Outcome result = future.get();
                    summary.scanned++;
                    if (!collectAll && needsReview(result.status)) summary.stoppedForReview = true;
                } catch (java.util.concurrent.ExecutionException e) {
                    stop();
                    if (failure == null) failure = new IOException("Scan worker failed", e.getCause());
                }
            }
            if (failure != null) throw failure;
            environmentCheck.verify();
            synchronized (gate) { summary.stoppedByRequest = stop && !summary.stoppedForReview; }
            return summary;
        } finally {
            stop();
            pool.shutdown();
            // The ledger belongs to the caller and must stay open while submitted checks finish.
            boolean interrupted = false;
            while (!pool.isTerminated()) {
                try { pool.awaitTermination(1, java.util.concurrent.TimeUnit.DAYS); }
                catch (InterruptedException e) { interrupted = true; }
            }
            if (interrupted) Thread.currentThread().interrupt();
        }
    }

    private static byte[] readSnapshot(Path path, long maxBytes) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Not a regular file: " + path);
        try (InputStream input = Files.newInputStream(path, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            long total = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > maxBytes) throw new IOException("Input exceeds configured limit: " + path);
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private static boolean needsReview(String status) {
        return "REVIEW".equals(status) || "FILTERED".equals(status);
    }

    static boolean isCandidate(Path root, Path path) {
        return !path.equals(root) && path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".nbt");
    }

    private static String sha256(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder result = new StringBuilder(64);
            for (byte value : digest) result.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
