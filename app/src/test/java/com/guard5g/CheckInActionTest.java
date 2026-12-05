package com.guard5g;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CheckInActionTest {
    @Test public void actionWithoutAnActivePromptDismissesTheOrphan() {
        assertEquals(GuardService.CheckInAction.DISMISS_ORPHAN,
                GuardService.resolveCheckInAction(null, "old-incident", false));
    }

    @Test public void oldIncidentCannotDismissTheCurrentPrompt() {
        assertEquals(GuardService.CheckInAction.IGNORE_STALE,
                GuardService.resolveCheckInAction("new-incident", "old-incident", true));
    }

    @Test public void matchingActionCanApplyOnlyWhileItsIncidentIsOpen() {
        assertEquals(GuardService.CheckInAction.APPLY,
                GuardService.resolveCheckInAction("incident", "incident", true));
        assertEquals(GuardService.CheckInAction.DISMISS_ORPHAN,
                GuardService.resolveCheckInAction("incident", "incident", false));
    }
}
