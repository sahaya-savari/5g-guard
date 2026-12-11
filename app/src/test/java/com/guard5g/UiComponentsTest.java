package com.guard5g;

import com.guard5g.ui.UiComponents;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class UiComponentsTest {
    @Test public void selectsResponsiveToolGridColumns() {
        assertEquals(1, UiComponents.toolColumns(319f, 1.0f));
        assertEquals(2, UiComponents.toolColumns(320f, 1.0f));
        assertEquals(2, UiComponents.toolColumns(380f, 1.3f));
        assertEquals(1, UiComponents.toolColumns(380f, 1.31f));
        assertEquals(2, UiComponents.toolColumns(599f, 1.0f));
        assertEquals(3, UiComponents.toolColumns(600f, 1.0f));
        assertEquals(1, UiComponents.toolColumns(620f, 2.0f));
    }

    @Test public void switchesToScrollableTabsToPreventWordWrapping() {
        String[] activityTabs = {"Overview", "Usage", "Incidents", "Speed"};
        assertTrue(UiComponents.shouldUseScrollableTabs(328f, 1.0f, activityTabs, 14f));
        assertTrue(UiComponents.shouldUseScrollableTabs(360f, 1.5f, activityTabs, 14f));
        assertTrue(UiComponents.shouldUseScrollableTabs(280f, 1.0f, new String[]{"Today", "7 days"}, 14f));
        assertFalse(UiComponents.shouldUseScrollableTabs(600f, 1.0f, new String[]{"Today", "7 days", "Cycle"}, 14f));
        assertTrue(UiComponents.shouldUseScrollableTabs(360f, 1.0f,
                new String[]{"கண்ணோட்டம்", "பயன்பாடு", "நிகழ்வுகள்", "வேகம்"}, 14f));
    }

    @Test public void selectsNavigationRailAtExpandedBreakpoints() {
        assertFalse(UiComponents.useNavigationRail(360));
        assertFalse(UiComponents.useNavigationRail(599));
        assertTrue(UiComponents.useNavigationRail(600));
        assertTrue(UiComponents.useNavigationRail(840));
    }
}
