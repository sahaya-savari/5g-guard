package com.guard5g.speedtest;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class LibreSpeedDirectoryTest {
    @Test public void parsesPublicServerDirectoryAndPrioritizesIndiaHttpsServers() throws Exception {
        String json = "["
                + "{\"id\":1,\"name\":\"Frankfurt, Germany\",\"server\":\"//fra.example.org\",\"dlURL\":\"garbage.php\",\"ulURL\":\"empty.php\",\"pingURL\":\"empty.php\",\"sponsorName\":\"HostA\"},"
                + "{\"id\":2,\"name\":\"Insecure Server\",\"server\":\"http://insecure.example.org/\"},"
                + "{\"id\":3,\"name\":\"Mumbai, India\",\"server\":\"https://in.example.org/\",\"dlURL\":\"backend/garbage.php\",\"ulURL\":\"backend/empty.php\",\"pingURL\":\"backend/empty.php\",\"sponsorName\":\"HostB\"}"
                + "]";
        var servers = LibreSpeedDirectory.parseJson(json);
        assertEquals(2, servers.size());
        assertEquals("Mumbai, India", servers.get(0).name());
        assertEquals("https://in.example.org/", servers.get(0).baseUrl());
        assertEquals("https://fra.example.org/", servers.get(1).baseUrl());
    }
}
