package com.Pink_Cats.createschematicchecker.audit;

import java.io.Closeable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.CharacterCodingException;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Durable, exclusive ledger for one exact scanner/environment identity. */
public final class ScanLedger implements Closeable {
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");
    private static final String MAGIC = "CSC-SCAN-2\t";
    private final RandomAccessFile file;
    private final FileChannel channel;
    private final FileLock lock;
    private final Map<String, Result> results = new HashMap<>();
    private boolean failed;

    public static final class Result {
        public final String status;
        public final String details;
        public final boolean reviewed;
        private Result(String status, String details, boolean reviewed) {
            this.status = status;
            this.details = details;
            this.reviewed = reviewed;
        }
    }

    public ScanLedger(java.nio.file.Path path, String environment) throws IOException {
        if (environment == null || !HASH.matcher(environment).matches()) {
            throw new IllegalArgumentException("Invalid environment digest");
        }
        file = new RandomAccessFile(path.toFile(), "rw");
        channel = file.getChannel();
        FileLock acquired = null;
        try {
            try {
                acquired = channel.tryLock();
            } catch (java.nio.channels.OverlappingFileLockException e) {
                throw new IOException("Scan ledger is already in use", e);
            }
            if (acquired == null) throw new IOException("Scan ledger is already in use");
            lock = acquired;
            if (file.length() == 0) {
                appendLine(MAGIC + environment);
            } else {
                if (file.length() > Integer.MAX_VALUE) throw new IOException("Scan ledger too large");
                byte[] bytes = new byte[(int) file.length()];
                file.seek(0);
                file.readFully(bytes);
                String text = decodeUtf8(bytes);
                if (!text.endsWith("\n")) throw new IOException("Incomplete scan ledger record");
                String[] lines = text.split("\n", -1);
                if (!lines[0].equals(MAGIC + environment)) throw new IOException("Scan environment differs");
                for (int i = 1; i < lines.length - 1; i++) {
                    String[] fields = lines[i].split("\t", -1);
                    if (fields.length != 4 || !HASH.matcher(fields[0]).matches()
                            || !(validStatus(fields[1]) || "ACK".equals(fields[1]))) {
                        throw new IOException("Invalid scan ledger record " + i);
                    }
                    String payload = fields[0] + "\t" + fields[1] + "\t" + fields[2];
                    if (!digest(payload).equals(fields[3])) throw new IOException("Damaged scan ledger record " + i);
                    if ("ACK".equals(fields[1])) {
                        Result prior = results.get(fields[0]);
                        if (prior == null || !("REVIEW".equals(prior.status) || "FILTERED".equals(prior.status))
                                || prior.reviewed || !fields[2].isEmpty())
                            throw new IOException("Invalid review acknowledgement " + i);
                        results.put(fields[0], new Result(prior.status, prior.details, true));
                        continue;
                    }
                    if (results.containsKey(fields[0])) throw new IOException("Duplicate scan ledger record " + i);
                    try {
                        byte[] decoded = Base64.getDecoder().decode(fields[2]);
                        if (!Base64.getEncoder().encodeToString(decoded).equals(fields[2]))
                            throw new IOException("Noncanonical scan ledger record " + i);
                        results.put(fields[0], new Result(fields[1], decodeUtf8(decoded), false));
                    } catch (IllegalArgumentException e) {
                        throw new IOException("Invalid scan ledger record " + i, e);
                    }
                }
            }
        } catch (Throwable error) {
            if (acquired != null) acquired.release();
            channel.close();
            file.close();
            throw error;
        }
    }

    public synchronized void record(String hash, String status, String details) throws IOException {
        if (hash == null || !HASH.matcher(hash).matches() || !validStatus(status) || details == null) {
            throw new IllegalArgumentException("Invalid scan result");
        }
        if (failed) throw new IOException("Scan ledger requires recovery after a write failure");
        if (results.containsKey(hash)) throw new IOException("Duplicate scan result");
        String encoded = Base64.getEncoder().encodeToString(details.getBytes(StandardCharsets.UTF_8));
        try {
            String payload = hash + "\t" + status + "\t" + encoded;
            appendLine(payload + "\t" + digest(payload));
        } catch (IOException e) {
            failed = true;
            throw e;
        }
        results.put(hash, new Result(status, details, false));
    }

    /** Explicitly acknowledge one already-recorded review under this exact environment identity. */
    public synchronized void acknowledge(String hash) throws IOException {
        if (failed) throw new IOException("Scan ledger requires recovery after a write failure");
        Result prior = results.get(hash);
        if (prior == null || !("REVIEW".equals(prior.status) || "FILTERED".equals(prior.status)) || prior.reviewed)
            throw new IOException("No unreviewed result for hash");
        String payload = hash + "\tACK\t";
        try { appendLine(payload + "\t" + digest(payload)); }
        catch (IOException e) { failed = true; throw e; }
        results.put(hash, new Result(prior.status, prior.details, true));
    }

    public synchronized Map<String, Result> snapshot() {
        return Collections.unmodifiableMap(new HashMap<>(results));
    }

    private static String decodeUtf8(byte[] bytes) throws IOException {
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            throw new IOException("Invalid UTF-8 in scan ledger", e);
        }
    }

    private static String digest(String text) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte value : bytes) hex.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static boolean validStatus(String status) {
        return "PASS".equals(status) || "FILTERED".equals(status) || "REVIEW".equals(status);
    }

    private void appendLine(String line) throws IOException {
        byte[] bytes = (line + "\n").getBytes(StandardCharsets.UTF_8);
        channel.position(channel.size());
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        while (buffer.hasRemaining()) channel.write(buffer);
        channel.force(true);
    }

    @Override
    public synchronized void close() throws IOException {
        try { lock.release(); } finally { try { channel.close(); } finally { file.close(); } }
    }
}
