package com.Pink_Cats.createschematicchecker.audit;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Exercises coordination only; inputs are ordinary text, not exploit samples. */
public final class BatchScannerTest {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("csc-batch-test-");
        List<Path> files = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            Path path = root.resolve("item-" + i);
            Files.write(path, ("safe-" + i).getBytes(StandardCharsets.UTF_8));
            files.add(path);
        }
        Path duplicate = root.resolve("duplicate");
        Files.copy(files.get(0), duplicate);
        files.add(duplicate);
        String env = new String(new char[64]).replace('\0', 'a');
        Path ledgerPath = root.resolve("ledger");
        CountDownLatch concurrent = new CountDownLatch(16);
        AtomicInteger calls = new AtomicInteger();
        try (ScanLedger ledger = new ScanLedger(ledgerPath, env)) {
            BatchScanner.Summary result = new BatchScanner().run(files, ledger, (source, bytes) -> {
                calls.incrementAndGet();
                concurrent.countDown();
                if (!concurrent.await(10, TimeUnit.SECONDS)) throw new AssertionError("not concurrent");
                return new BatchScanner.Outcome("PASS", source.toString());
            }, 16, 1024);
            if (result.scanned != 16 || result.duplicates != 1 || calls.get() != 16)
                throw new AssertionError("deduplication failed");
        }
        try (ScanLedger ledger = new ScanLedger(ledgerPath, env)) {
            BatchScanner.Summary result = new BatchScanner().run(files, ledger, (source, bytes) -> {
                throw new AssertionError("previously checked content rescanned");
            }, 16, 1024);
            if (result.scanned != 0 || result.duplicates != 17) throw new AssertionError("resume failed");
        }
        long oldEpoch = ScanEpoch.snapshot();
        ScanEpoch.beginMutation();
        ScanEpoch.endMutation();
        try (ScanLedger ledger = new ScanLedger(ledgerPath, env)) {
            try {
                new BatchScanner().run(files, ledger, (source, bytes) -> {
                    throw new AssertionError("stale duplicate reached checker");
                }, 16, 1024, () -> { ScanEpoch.beginCheck(oldEpoch); ScanEpoch.endCheck(); });
                throw new AssertionError("stale environment reused duplicates");
            } catch (java.io.IOException expected) {
                if (!expected.getMessage().contains("configuration changed")) throw expected;
            }
        }
        try (ScanLedger ledger = new ScanLedger(root.resolve("changed-environment-ledger"),
                new String(new char[64]).replace('\0', 'b'))) {
            long currentEpoch = ScanEpoch.snapshot();
            BatchScanner.Summary result = new BatchScanner().run(files, ledger,
                    (source, bytes) -> new BatchScanner.Outcome("PASS", "fresh environment"), 16, 1024,
                    () -> { ScanEpoch.beginCheck(currentEpoch); ScanEpoch.endCheck(); });
            if (result.scanned != 16 || result.duplicates != 1)
                throw new AssertionError("changed environment did not rescan");
        }
        try (ScanLedger ledger = new ScanLedger(root.resolve("completion-epoch-ledger"), env)) {
            long epochAtStart = ScanEpoch.snapshot();
            try {
                new BatchScanner().run(java.util.Collections.singletonList(files.get(0)), ledger, (source, bytes) -> {
                    ScanEpoch.beginMutation();
                    ScanEpoch.endMutation();
                    return new BatchScanner.Outcome("PASS", "safe fixture");
                }, 1, 1024, () -> { ScanEpoch.beginCheck(epochAtStart); ScanEpoch.endCheck(); });
                throw new AssertionError("stale completion accepted");
            } catch (java.io.IOException expected) {
                if (!expected.getMessage().contains("configuration changed")) throw expected;
            }
        }
        Path reviewPath = root.resolve("review-ledger");
        try (ScanLedger ledger = new ScanLedger(reviewPath, env)) {
            BatchScanner.Summary result = new BatchScanner().run(files, ledger,
                    (source, bytes) -> new BatchScanner.Outcome("REVIEW", source.toString()), 1, 1024);
            if (!result.stoppedForReview || result.scanned != 1 || ledger.snapshot().size() != 1)
                throw new AssertionError("review did not stop dispatch");
        }
        // Keep the other workers in flight until the first review is durable.
        // The seventeenth input is distinct, so it detects any later dispatch.
        Path extra = root.resolve("extra");
        Files.write(extra, "safe-extra".getBytes(StandardCharsets.UTF_8));
        List<Path> concurrentFiles = new ArrayList<>(files.subList(0, 16));
        concurrentFiles.add(extra);
        try (ScanLedger ledger = new ScanLedger(root.resolve("parallel-review-ledger"), env)) {
            CountDownLatch entered = new CountDownLatch(16);
            CountDownLatch release = new CountDownLatch(1);
            AtomicInteger started = new AtomicInteger();
            java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                java.util.concurrent.Future<BatchScanner.Summary> future = executor.submit(() -> new BatchScanner().run(
                        concurrentFiles, ledger, (source, bytes) -> {
                            int index = started.getAndIncrement();
                            entered.countDown();
                            if (!entered.await(10, TimeUnit.SECONDS)) throw new AssertionError("workers did not start");
                            if (index == 0) return new BatchScanner.Outcome("REVIEW", "safe test review");
                            if (!release.await(10, TimeUnit.SECONDS)) throw new AssertionError("workers not released");
                            return new BatchScanner.Outcome("PASS", "safe test pass");
                        }, 16, 1024));
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (ledger.snapshot().isEmpty() && System.nanoTime() < deadline) Thread.yield();
                if (ledger.snapshot().isEmpty()) throw new AssertionError("review was not recorded");
                release.countDown();
                BatchScanner.Summary result = future.get(10, TimeUnit.SECONDS);
                if (!result.stoppedForReview || started.get() != 16 || ledger.snapshot().size() != 16)
                    throw new AssertionError("parallel review dispatched additional work");
            } finally {
                release.countDown();
                executor.shutdownNow();
            }
        }
        Path filteredPath = root.resolve("filtered-ledger");
        Path collectPath = root.resolve("collect-ledger");
        try (ScanLedger ledger = new ScanLedger(collectPath, env)) {
            BatchScanner.Summary result = new BatchScanner().run(files, ledger,
                    (source, bytes) -> new BatchScanner.Outcome("REVIEW", source.toString()),
                    4, 1024, () -> { }, true);
            if (result.scanned != 16 || result.duplicates != 1 || result.stoppedForReview
                    || ledger.snapshot().size() != 16)
                throw new AssertionError("collect-all did not preserve all results");
            for (ScanLedger.Result item : ledger.snapshot().values()) {
                if (!"REVIEW".equals(item.status) || item.reviewed)
                    throw new AssertionError("collect-all silently acknowledged an anomaly");
            }
        }
        try (ScanLedger ledger = new ScanLedger(collectPath, env)) {
            BatchScanner.Summary result = new BatchScanner().run(files, ledger,
                    (source, bytes) -> { throw new AssertionError("duplicate rescanned"); },
                    4, 1024, () -> { }, true);
            if (result.scanned != 0 || result.duplicates != 17)
                throw new AssertionError("collect-all restart did not deduplicate");
        }
        try (ScanLedger ledger = new ScanLedger(filteredPath, env)) {
            BatchScanner.Summary result = new BatchScanner().run(files, ledger,
                    (source, bytes) -> new BatchScanner.Outcome("FILTERED", source.toString()), 1, 1024);
            if (!result.stoppedForReview || result.scanned != 1) throw new AssertionError("filter did not stop");
            ledger.acknowledge(ledger.snapshot().keySet().iterator().next());
        }
        try (ScanLedger ledger = new ScanLedger(filteredPath, env)) {
            BatchScanner.Summary result = new BatchScanner().run(files, ledger,
                    (source, bytes) -> new BatchScanner.Outcome("PASS", source.toString()), 4, 1024);
            if (result.stoppedForReview || result.scanned != 15) throw new AssertionError("filter acknowledgement lost");
        }
        try (ScanLedger ledger = new ScanLedger(reviewPath, env)) {
            BatchScanner.Summary result = new BatchScanner().run(files, ledger, (source, bytes) -> {
                throw new AssertionError("unreviewed ledger resumed");
            }, 16, 1024);
            if (!result.stoppedForReview) throw new AssertionError("review lost on restart");
            ledger.acknowledge(ledger.snapshot().keySet().iterator().next());
        }
        try (ScanLedger ledger = new ScanLedger(reviewPath, env)) {
            BatchScanner.Summary result = new BatchScanner().run(files, ledger,
                    (source, bytes) -> new BatchScanner.Outcome("PASS", source.toString()), 4, 1024);
            if (result.stoppedForReview || result.scanned != 15 || result.duplicates != 2)
                throw new AssertionError("acknowledged review did not resume");
        }
        try (ScanLedger ledger = new ScanLedger(root.resolve("stop-ledger"), env)) {
            BatchScanner scanner = new BatchScanner();
            CountDownLatch entered = new CountDownLatch(1);
            CountDownLatch finish = new CountDownLatch(1);
            java.util.concurrent.ExecutorService testExecutor = java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                java.util.concurrent.Future<BatchScanner.Summary> future = testExecutor.submit(() -> scanner.run(files, ledger, (source, bytes) -> {
                    entered.countDown();
                    if (!finish.await(10, TimeUnit.SECONDS)) throw new AssertionError("stop test timed out");
                    return new BatchScanner.Outcome("PASS", source.toString());
                }, 1, 1024));
                if (!entered.await(10, TimeUnit.SECONDS)) throw new AssertionError("worker did not start");
                scanner.stop();
                finish.countDown();
                BatchScanner.Summary result = future.get(10, TimeUnit.SECONDS);
                if (!result.stoppedByRequest || result.scanned != 1 || ledger.snapshot().size() != 1)
                    throw new AssertionError("stop failed to flush the in-flight check");
            } finally {
                finish.countDown();
                testExecutor.shutdownNow();
            }
        }
        Path input = Files.createDirectory(root.resolve("candidate-input"));
        Path original = input.resolve("ordinary.nbt");
        Files.write(original, "ordinary input".getBytes(StandardCharsets.UTF_8));
        Path link = input.resolve("unsafe.nbt");
        boolean linkAvailable = true;
        try { Files.createSymbolicLink(link, original); }
        catch (UnsupportedOperationException | java.nio.file.FileSystemException unavailable) {
            linkAvailable = false;
            System.out.println("SYMLINK_REJECTION_TEST_SKIPPED: " + unavailable.getClass().getSimpleName());
        }
        if (linkAvailable) {
            java.util.List<Path> candidates;
            try (java.util.stream.Stream<Path> walk = Files.walk(input)) {
                candidates = walk.filter(path -> BatchScanner.isCandidate(input, path))
                        .collect(java.util.stream.Collectors.toList());
            }
            if (!candidates.contains(original) || !candidates.contains(link))
                throw new AssertionError("candidate was silently excluded");
            byte[] before = Files.readAllBytes(original);
            try (ScanLedger ledger = new ScanLedger(root.resolve("link-ledger"), env)) {
                try {
                    new BatchScanner().run(candidates, ledger,
                            (source, bytes) -> new BatchScanner.Outcome("PASS", "safe"), 1, 1024);
                    throw new AssertionError("symbolic candidate was accepted");
                } catch (java.io.IOException expected) { }
            }
            if (!Files.isSymbolicLink(link) || !java.util.Arrays.equals(before, Files.readAllBytes(original)))
                throw new AssertionError("input or link target changed");
            System.out.println("SYMLINK_REJECTION_TEST_PASS");
        }
        System.out.println("BATCH_SCANNER_TEST_PASS");
    }
}
