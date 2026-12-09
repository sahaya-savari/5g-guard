package com.guard5g.usage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public final class AppUsageRepositoryTest {
    @Test public void filtersSortsAndExportsCsvSafely() {
        var appA = new AppUsageRepository.AppEntry(10001, "Alpha", "com.alpha", false, false, 1,
                1000, 500, 2000, 1000, 3000, 1500);
        var appB = new AppUsageRepository.AppEntry(10002, "=EvilApp", "com.evil", false, true, 2,
                5000, 1000, 0, 0, 1000, 5000);
        var sys = new AppUsageRepository.AppEntry(1000, "Android System", "android", true, true, 1,
                10000, 1000, 0, 0, 0, 11000);

        var all = List.of(appA, appB, sys);
        var mobileTop = AppUsageRepository.filterAndSort(all, AppUsageRepository.TransportFilter.MOBILE,
                AppUsageRepository.SortOrder.HIGHEST, false, "");
        assertEquals(2, mobileTop.size());
        assertEquals("=EvilApp", mobileTop.get(0).label());

        var wifiOnly = AppUsageRepository.filterAndSort(all, AppUsageRepository.TransportFilter.WIFI,
                AppUsageRepository.SortOrder.HIGHEST, false, "");
        assertEquals(1, wifiOnly.size());
        assertEquals("Alpha", wifiOnly.get(0).label());

        var search = AppUsageRepository.filterAndSort(all, AppUsageRepository.TransportFilter.COMBINED,
                AppUsageRepository.SortOrder.ALPHABETICAL, true, "system");
        assertEquals(1, search.size());

        String csv = AppUsageRepository.exportCsv(mobileTop, AppUsageRepository.TransportFilter.MOBILE, "Today", true);
        assertTrue(csv.contains("\"'=EvilApp\""));
        assertTrue(csv.contains("Shared UID (2 packages)"));
    }
}
