package com.guard5g.speedtest;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.net.ssl.HttpsURLConnection;

/** Fetches and parses the official LibreSpeed public server directory on explicit user request. */
public final class LibreSpeedDirectory {
    public static final String DIRECTORY_URL = "https://librespeed.org/backend-servers/servers.php";
    public static final int MAX_DIRECTORY_BYTES = 512 * 1024;

    public record ServerInfo(
            int id,
            String name,
            String baseUrl,
            String dlPath,
            String ulPath,
            String pingPath,
            String sponsorName
    ) { }

    private LibreSpeedDirectory() { }

    public static List<ServerInfo> fetchPublicServers() throws Exception {
        HttpsURLConnection conn = (HttpsURLConnection) new URL(DIRECTORY_URL).openConnection();
        conn.setRequestMethod("GET");
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(7000);
        conn.setUseCaches(false);
        try {
            int code = conn.getResponseCode();
            if (code != 200) throw new IOException("LibreSpeed directory unavailable (HTTP " + code + ").");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int read;
            try (InputStream in = conn.getInputStream()) {
                while ((read = in.read(buf)) != -1) {
                    if (out.size() + read > MAX_DIRECTORY_BYTES) throw new IOException("Server list too large.");
                    out.write(buf, 0, read);
                }
            }
            return parseJson(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } finally {
            conn.disconnect();
        }
    }

    public static List<ServerInfo> parseJson(String raw) {
        List<ServerInfo> list = new ArrayList<>();
        if (raw == null || raw.isBlank()) return list;
        Object parsed;
        try {
            parsed = new JsonParser(raw).parseValue();
        } catch (IllegalArgumentException invalid) {
            return list;
        }
        if (!(parsed instanceof List<?> array)) return list;
        int idx = 0;
        for (Object item : array) {
            if (!(item instanceof Map<?, ?> obj)) continue;
            int fallbackId = idx++;
            int id = asInt(obj.get("id"), fallbackId);
            String name = asString(obj.get("name"), "").trim();
            String server = asString(obj.get("server"), "").trim();
            String dl = asString(obj.get("dlURL"), "garbage.php").trim();
            String ul = asString(obj.get("ulURL"), "empty.php").trim();
            String ping = asString(obj.get("pingURL"), "empty.php").trim();
            String sponsor = asString(obj.get("sponsorName"), "").trim();

            if (server.startsWith("//")) server = "https:" + server;
            try {
                server = LibreSpeedHttpEngine.normalizeAndValidateServerUrl(server);
            } catch (IllegalArgumentException invalidServer) {
                continue;
            }
            if (!isSafeEndpointPath(dl) || !isSafeEndpointPath(ul) || !isSafeEndpointPath(ping)) {
                continue;
            }
            list.add(new ServerInfo(id, name.isEmpty() ? server : name, server, dl, ul, ping, sponsor));
        }
        list.sort((a, b) -> {
            boolean aIn = a.name().toLowerCase(Locale.ROOT).contains("india");
            boolean bIn = b.name().toLowerCase(Locale.ROOT).contains("india");
            if (aIn != bIn) return aIn ? -1 : 1;
            return a.name().compareToIgnoreCase(b.name());
        });
        return list;
    }

    private static boolean isSafeEndpointPath(String path) {
        if (path == null || path.isEmpty()) return false;
        String lower = path.toLowerCase(Locale.ROOT);
        return !lower.startsWith("http://") && !lower.startsWith("https://") && !lower.contains("..");
    }

    private static String asString(Object val, String fallback) {
        return val instanceof String s ? s : fallback;
    }

    private static int asInt(Object val, int fallback) {
        if (val instanceof Number n) return n.intValue();
        if (val instanceof String s) {
            try { return Integer.parseInt(s); } catch (NumberFormatException ignored) { }
        }
        return fallback;
    }

    /** Minimal dependency-free RFC-8259 JSON parser for server directory arrays. */
    private static final class JsonParser {
        private final String s;
        private int pos;

        JsonParser(String s) { this.s = s; }

        Object parseValue() {
            skipWs();
            if (pos >= s.length()) throw new IllegalArgumentException("Unexpected end of JSON");
            char c = s.charAt(pos);
            if (c == '[') return parseArray();
            if (c == '{') return parseObject();
            if (c == '"') return parseString();
            if (c == 't' || c == 'f') return parseBoolean();
            if (c == 'n') return parseNull();
            if (c == '-' || (c >= '0' && c <= '9')) return parseNumber();
            throw new IllegalArgumentException("Unexpected token: " + c);
        }

        private List<Object> parseArray() {
            pos++; // '['
            List<Object> arr = new ArrayList<>();
            skipWs();
            if (pos < s.length() && s.charAt(pos) == ']') { pos++; return arr; }
            while (pos < s.length()) {
                arr.add(parseValue());
                skipWs();
                if (pos < s.length() && s.charAt(pos) == ',') { pos++; continue; }
                if (pos < s.length() && s.charAt(pos) == ']') { pos++; return arr; }
                throw new IllegalArgumentException("Malformed JSON array");
            }
            throw new IllegalArgumentException("Unterminated JSON array");
        }

        private Map<String, Object> parseObject() {
            pos++; // '{'
            Map<String, Object> map = new LinkedHashMap<>();
            skipWs();
            if (pos < s.length() && s.charAt(pos) == '}') { pos++; return map; }
            while (pos < s.length()) {
                skipWs();
                if (pos >= s.length() || s.charAt(pos) != '"') throw new IllegalArgumentException("Expected key");
                String key = parseString();
                skipWs();
                if (pos >= s.length() || s.charAt(pos) != ':') throw new IllegalArgumentException("Expected ':'");
                pos++;
                map.put(key, parseValue());
                skipWs();
                if (pos < s.length() && s.charAt(pos) == ',') { pos++; continue; }
                if (pos < s.length() && s.charAt(pos) == '}') { pos++; return map; }
                throw new IllegalArgumentException("Malformed JSON object");
            }
            throw new IllegalArgumentException("Unterminated JSON object");
        }

        private String parseString() {
            pos++; // '"'
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (pos >= s.length()) throw new IllegalArgumentException("Bad escape");
                    char esc = s.charAt(pos++);
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > s.length()) throw new IllegalArgumentException("Bad unicode escape");
                            sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                            pos += 4;
                        }
                        default -> throw new IllegalArgumentException("Unsupported escape: " + esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated string");
        }

        private Boolean parseBoolean() {
            if (s.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
            if (s.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
            throw new IllegalArgumentException("Bad boolean");
        }

        private Object parseNull() {
            if (s.startsWith("null", pos)) { pos += 4; return null; }
            throw new IllegalArgumentException("Bad null");
        }

        private Number parseNumber() {
            int start = pos;
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if ("-+.0123456789eE".indexOf(c) >= 0) pos++;
                else break;
            }
            String num = s.substring(start, pos);
            if (num.indexOf('.') >= 0 || num.indexOf('e') >= 0 || num.indexOf('E') >= 0) {
                return Double.parseDouble(num);
            }
            return Long.parseLong(num);
        }

        private void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++;
        }
    }
}
