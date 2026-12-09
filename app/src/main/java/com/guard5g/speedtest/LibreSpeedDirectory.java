package com.guard5g.speedtest;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;

/** Fetches and parses the official LibreSpeed public server directory on explicit user request. */
public final class LibreSpeedDirectory {
    public static final String DIRECTORY_URL = "https://librespeed.org/backend-servers/servers.php";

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
                    if (out.size() + read > 512 * 1024) throw new IOException("Server list too large.");
                    out.write(buf, 0, read);
                }
            }
            return parseJson(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } finally {
            conn.disconnect();
        }
    }

    private static final Pattern OBJ_PATTERN = Pattern.compile("\\{([^{}]*)\\}");
    private static final Pattern FIELD_PATTERN = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(?:\"((?:\\\\.|[^\"\\\\])*)\"|([0-9]+))");

    public static List<ServerInfo> parseJson(String raw) {
        List<ServerInfo> list = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return list;
        Matcher objMatcher = OBJ_PATTERN.matcher(raw);
        int idx = 0;
        while (objMatcher.find()) {
            String body = objMatcher.group(1);
            int id = idx++;
            String name = "";
            String server = "";
            String dl = "garbage.php";
            String ul = "empty.php";
            String ping = "empty.php";
            String sponsor = "";
            Matcher fm = FIELD_PATTERN.matcher(body);
            while (fm.find()) {
                String k = fm.group(1);
                String strVal = fm.group(2) != null ? fm.group(2).replace("\\/", "/") : "";
                String numVal = fm.group(3);
                switch (k) {
                    case "id" -> { if (numVal != null) id = Integer.parseInt(numVal); }
                    case "name" -> name = strVal;
                    case "server" -> server = strVal.trim();
                    case "dlURL" -> dl = strVal;
                    case "ulURL" -> ul = strVal;
                    case "pingURL" -> ping = strVal;
                    case "sponsorName" -> sponsor = strVal;
                    default -> { }
                }
            }
            if (server.startsWith("//")) server = "https:" + server;
            if (!server.toLowerCase(Locale.ROOT).startsWith("https://")) continue;
            if (!server.endsWith("/")) server = server + "/";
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
}
