package com.guard5g.speedtest;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

import static org.junit.Assert.*;

public final class SpeedTestIntegrationTest {

    private static final LibreSpeedHttpEngine.Clock JVM_CLOCK = new LibreSpeedHttpEngine.Clock() {
        @Override public long wallMs() { return System.currentTimeMillis(); }
        @Override public long elapsedMs() { return System.nanoTime() / 1_000_000L; }
        @Override public long elapsedNs() { return System.nanoTime(); }
    };

    private interface Handler {
        void handle(String method, String path, int contentLength, InputStream in, OutputStream out) throws IOException;
    }

    private static final class MiniLoopbackServer implements AutoCloseable {
        final ServerSocket socket;
        final ExecutorService pool = Executors.newCachedThreadPool();
        final AtomicBoolean closed = new AtomicBoolean();

        MiniLoopbackServer(Handler handler) throws IOException {
            socket = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
            pool.execute(() -> {
                while (!closed.get()) {
                    try {
                        Socket client = socket.accept();
                        pool.execute(() -> serve(client, handler));
                    } catch (IOException ignored) {
                        break;
                    }
                }
            });
        }

        int port() { return socket.getLocalPort(); }

        private static void serve(Socket client, Handler handler) {
            try (client;
                 InputStream in = new BufferedInputStream(client.getInputStream());
                 OutputStream out = client.getOutputStream()) {
                String reqLine = readLine(in);
                if (reqLine == null || reqLine.isEmpty()) return;
                String[] parts = reqLine.split(" ");
                String method = parts[0];
                String path = parts.length > 1 ? parts[1] : "/";
                int contentLength = 0;
                String line;
                while ((line = readLine(in)) != null && !line.isEmpty()) {
                    int colon = line.indexOf(':');
                    if (colon > 0 && line.substring(0, colon).trim().equalsIgnoreCase("Content-Length")) {
                        contentLength = Integer.parseInt(line.substring(colon + 1).trim());
                    }
                }
                handler.handle(method, path, contentLength, in, out);
                out.flush();
            } catch (IOException ignored) { }
        }

        private static String readLine(InputStream in) throws IOException {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            int b;
            while ((b = in.read()) != -1) {
                if (b == '\n') break;
                if (b != '\r') buf.write(b);
            }
            if (b == -1 && buf.size() == 0) return null;
            return buf.toString(StandardCharsets.US_ASCII.name());
        }

        @Override public void close() throws IOException {
            closed.set(true);
            socket.close();
            pool.shutdownNow();
        }
    }

    private static void drainFixed(InputStream in, int len) throws IOException {
        byte[] buf = new byte[8192];
        int remaining = len;
        while (remaining > 0) {
            int n = in.read(buf, 0, Math.min(buf.length, remaining));
            if (n == -1) break;
            remaining -= n;
        }
    }

    @Test
    public void loopbackServerCompletesLatencyDownloadAndUpload() throws Exception {
        AtomicInteger dlRequests = new AtomicInteger();
        AtomicInteger ulRequests = new AtomicInteger();
        byte[] chunk = new byte[64 * 1024];

        try (MiniLoopbackServer server = new MiniLoopbackServer((method, path, len, in, out) -> {
            if (path.startsWith("/garbage.php")) {
                dlRequests.incrementAndGet();
                long total = chunk.length * 4L;
                out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + total + "\r\nConnection: close\r\n\r\n")
                        .getBytes(StandardCharsets.US_ASCII));
                for (int i = 0; i < 4; i++) out.write(chunk);
            } else {
                if ("POST".equalsIgnoreCase(method)) {
                    ulRequests.incrementAndGet();
                    drainFixed(in, len);
                }
                out.write("HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                        .getBytes(StandardCharsets.US_ASCII));
            }
        })) {
            int port = server.port();
            LibreSpeedHttpEngine engine = new LibreSpeedHttpEngine(JVM_CLOCK, (url, method) -> {
                String local = url.replace("https://speed.test/", "http://127.0.0.1:" + port + "/");
                return (HttpURLConnection) new URL(local).openConnection();
            });
            List<SpeedTestProvider.Phase> phases = new ArrayList<>();
            var result = engine.run(null, "https://speed.test/", "Loopback Test",
                    "empty.php", "garbage.php?ckSize=1", "empty.php",
                    "Wi-Fi", "TestCarrier", SpeedTestProvider.DataMode.DATA_SAVER, p -> phases.add(p.phase()));

            assertEquals("Loopback Test", result.serverName());
            assertTrue(result.downloadMbps() > 0.0);
            assertTrue(result.uploadMbps() > 0.0);
            assertTrue(result.latencyMs() >= 0.0);
            assertTrue(result.jitterMs() >= 0.0);
            assertTrue(result.bytesTransferred() <= SpeedTestProvider.DataMode.DATA_SAVER.maxTotalBytes);
            assertTrue(dlRequests.get() >= 1);
            assertTrue(ulRequests.get() >= 1);
            assertTrue(phases.contains(SpeedTestProvider.Phase.LATENCY));
            assertTrue(phases.contains(SpeedTestProvider.Phase.DOWNLOAD));
            assertTrue(phases.contains(SpeedTestProvider.Phase.UPLOAD));
            assertTrue(phases.contains(SpeedTestProvider.Phase.COMPLETED));
        }
    }

    @Test
    public void loopbackUploadHttp500FailsCleanly() throws Exception {
        byte[] dl = new byte[128 * 1024];
        try (MiniLoopbackServer server = new MiniLoopbackServer((method, path, len, in, out) -> {
            if (path.startsWith("/garbage.php")) {
                out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + dl.length + "\r\nConnection: close\r\n\r\n")
                        .getBytes(StandardCharsets.US_ASCII));
                out.write(dl);
            } else if ("POST".equalsIgnoreCase(method)) {
                drainFixed(in, len);
                out.write("HTTP/1.1 500 Internal Server Error\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                        .getBytes(StandardCharsets.US_ASCII));
            } else {
                out.write("HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                        .getBytes(StandardCharsets.US_ASCII));
            }
        })) {
            int port = server.port();
            LibreSpeedHttpEngine engine = new LibreSpeedHttpEngine(JVM_CLOCK, (url, method) -> {
                String local = url.replace("https://speed.test/", "http://127.0.0.1:" + port + "/");
                return (HttpURLConnection) new URL(local).openConnection();
            });
            IOException err = assertThrows(IOException.class, () ->
                    engine.executeWithWatchdog(null, null, null, "https://speed.test/", "Loopback Error",
                            "empty.php", "garbage.php?ckSize=1", "empty.php",
                            "Wi-Fi", "TestCarrier", SpeedTestProvider.DataMode.DATA_SAVER, p -> {}, 15_000L));
            assertTrue(err.getMessage().contains("500"));
        }
    }

    @Test
    public void watchdogInterruptsSlowServerOnDeadline() throws Exception {
        try (MiniLoopbackServer server = new MiniLoopbackServer((method, path, len, in, out) -> {
            try { Thread.sleep(1500L); } catch (InterruptedException ignored) { }
            out.write("HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    .getBytes(StandardCharsets.US_ASCII));
        })) {
            int port = server.port();
            LibreSpeedHttpEngine engine = new LibreSpeedHttpEngine(JVM_CLOCK, (url, method) -> {
                String local = url.replace("https://speed.test/", "http://127.0.0.1:" + port + "/");
                return (HttpURLConnection) new URL(local).openConnection();
            });
            IOException err = assertThrows(IOException.class, () ->
                    engine.executeWithWatchdog(null, null, null, "https://speed.test/", "Slow Server",
                            "empty.php", "garbage.php?ckSize=1", "empty.php",
                            "Wi-Fi", "TestCarrier", SpeedTestProvider.DataMode.DATA_SAVER, p -> {}, 150L));
            assertTrue(err.getMessage().contains("maximum execution time"));
        }
    }
}
