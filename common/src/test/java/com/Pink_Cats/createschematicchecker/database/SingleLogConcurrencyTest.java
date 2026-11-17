package com.Pink_Cats.createschematicchecker.database;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class SingleLogConcurrencyTest {
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("csc-single-log-");
        SingleLog log = SingleLog.getInstance(dir.resolve("test.log").toString());
        ExecutorService pool = Executors.newFixedThreadPool(16);
        List<Future<?>> tasks = new ArrayList<>();
        String padding = new String(new char[1024]).replace('\0', 'x');
        for (int worker = 0; worker < 16; worker++) {
            final int id = worker;
            tasks.add(pool.submit(() -> {
                for (int i = 0; i < 320; i++) log.log(id + ":" + i + ":" + padding);
            }));
        }
        for (Future<?> task : tasks) task.get();
        pool.shutdown();
        log.close();
        long lines = 0;
        try (java.util.stream.Stream<Path> files = Files.list(dir)) {
            for (Path path : (Iterable<Path>) files::iterator) {
                try (java.util.stream.Stream<String> contents = Files.lines(path, StandardCharsets.UTF_8)) {
                    lines += contents.count();
                }
            }
        }
        if (lines != 16L * 320) throw new AssertionError("Expected 5120 lines, got " + lines);
        System.out.println("SINGLE_LOG_CONCURRENCY_PASS");
    }
}
