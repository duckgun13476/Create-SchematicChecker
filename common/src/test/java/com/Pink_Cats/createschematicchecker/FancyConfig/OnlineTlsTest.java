package com.Pink_Cats.createschematicchecker.FancyConfig;

import com.Pink_Cats.createschematicchecker.online.NbtFileUploader;
import com.Pink_Cats.createschematicchecker.online.SimpleHeartbeatPusher;
import com.Pink_Cats.createschematicchecker.online.VersionChecker;
import javax.net.ssl.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.Certificate;

/** Run in an isolated JVM. No requests leave the test process. */
public final class OnlineTlsTest {
    private static final SSLSocketFactory sockets = HttpsURLConnection.getDefaultSSLSocketFactory();
    private static final HostnameVerifier verifier = HttpsURLConnection.getDefaultHostnameVerifier();
    private static boolean reject;

    public static void main(String[] args) throws Exception {
        if (Files.exists(Path.of("config", "CSC")) || Files.exists(Path.of("empty.nbt"))) {
            throw new IllegalStateException("Run in a fresh test directory");
        }
        URL.setURLStreamHandlerFactory(protocol -> {
            if (!"https".equals(protocol)) return null;
            return new URLStreamHandler() {
                protected URLConnection openConnection(URL url) {
                    return new LocalConnection(url);
                }
            };
        });
        Path dir = Files.createDirectories(Path.of("config", "CSC"));
        Path config = dir.resolve("config.toml");
        Path sample = Files.write(Path.of("empty.nbt"), new byte[0]);
        for (int i = 0; i < 2; i++) {
            String endpoint = "https://local.invalid/test" + i;
            String token = "fixture-" + i;
            Files.writeString(config, "[online]\nreportEndpoint = \"" + endpoint
                    + "\"\nreportToken = \"" + token + "\"\n");
            ConfigRegister.CSC_RELOAD();
            reject = false;
            check("ok".equals(SimpleHeartbeatPusher.debugHeartbeat()));
            check("test".equals(VersionChecker.debugFetchServerVersion()));
            check("ok".equals(VersionChecker.debugFetchServerFeedback()));
            check((endpoint + token).equals(NbtFileUploader.uploadNbtFile(sample.toString())));
            reject = true;
            check(SimpleHeartbeatPusher.debugHeartbeat().isEmpty());
            expectFailure(VersionChecker::debugFetchServerVersion);
            expectFailure(VersionChecker::debugFetchServerFeedback);
            expectFailure(() -> NbtFileUploader.uploadNbtFile(sample.toString()));
            check(sockets == HttpsURLConnection.getDefaultSSLSocketFactory());
            check(verifier == HttpsURLConnection.getDefaultHostnameVerifier());
        }
    }

    private static void expectFailure(java.util.concurrent.Callable<String> action) throws Exception {
        try {
            action.call();
            throw new AssertionError("TLS failure accepted");
        } catch (SSLHandshakeException expected) {
            // An untrusted peer must never yield a successful result.
        }
    }

    private static void check(boolean valid) {
        if (!valid) throw new AssertionError();
    }

    private static final class LocalConnection extends HttpsURLConnection {
        LocalConnection(URL url) {
            super(url);
            check(getSSLSocketFactory() == sockets && getHostnameVerifier() == verifier);
        }
        public void connect() throws IOException {
            if (reject) throw new SSLHandshakeException("test peer rejected");
        }
        public OutputStream getOutputStream() throws IOException {
            connect();
            return new ByteArrayOutputStream();
        }
        public int getResponseCode() throws IOException {
            connect();
            return HTTP_OK;
        }
        public InputStream getInputStream() throws IOException {
            connect();
            String body = "ok";
            if (url.getPath().equals("/Version")) body = "{\"version\":\"test\"}";
            if (url.getHost().equals("local.invalid"))
                body = url.toString() + getRequestProperty("X-CSC-Enrollment-Secret");
            return new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8));
        }
        public void disconnect() {}
        public boolean usingProxy() { return false; }
        public String getCipherSuite() { return "test"; }
        public Certificate[] getLocalCertificates() { return null; }
        public Certificate[] getServerCertificates() { return null; }
    }
}
