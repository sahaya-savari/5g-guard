package com.guard5g.ui;

import static org.junit.Assert.*;

import com.guard5g.R;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public final class HelpAndSearchTest {

    @Test
    public void helpTopicRegistryHasUniqueIdsAndMatchesKeywords() {
        var topics = HelpTopicRegistry.all();
        assertTrue(topics.size() >= 15);
        Set<String> ids = new HashSet<>();
        for (var t : topics) {
            assertTrue("Duplicate topic id: " + t.id(), ids.add(t.id()));
            assertNotEquals(0, t.titleRes());
            assertNotEquals(0, t.bodyRes());
        }
        var whyList = HelpTopicRegistry.filter(topics, HelpTopicRegistry.Category.FEATURE_WHY, "", id -> "");
        assertTrue(whyList.size() >= 8);

        var backupHits = HelpTopicRegistry.filter(topics, null, "allowBackup", id -> "");
        assertFalse(backupHits.isEmpty());
        assertEquals("why_backup", backupHits.get(0).id());
    }

    @Test
    public void settingsSearchRegistryFindsExpectedDestinations() {
        assertTrue(SettingsSearchRegistry.search("", id -> "").isEmpty());
        assertTrue(SettingsSearchRegistry.search(null, id -> "").isEmpty());

        var planHits = SettingsSearchRegistry.search("unlimited 5g", id -> "");
        assertFalse(planHits.isEmpty());
        assertEquals(HelpTopicRegistry.Action.MOBILE_PLAN, planHits.get(0).action());

        var backupHits = SettingsSearchRegistry.search("settings-only", id -> "");
        assertFalse(backupHits.isEmpty());
        assertEquals(HelpTopicRegistry.Action.BACKUP_PRIVACY, backupHits.get(0).action());

        var localizedHits = SettingsSearchRegistry.search("உதவி", id -> id == R.string.cat_help_explanations ? "உதவி மற்றும் விளக்கங்கள்" : "");
        assertFalse(localizedHits.isEmpty());
        assertEquals(HelpTopicRegistry.Action.HELP_CENTER, localizedHits.get(0).action());
    }
}
