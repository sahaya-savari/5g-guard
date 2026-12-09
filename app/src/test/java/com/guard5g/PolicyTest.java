package com.guard5g;

import org.junit.Test;
import static org.junit.Assert.*;

public class PolicyTest {
    @Test public void schedulesFourHourSnoozeButNotManualModeOrExpiredSnooze() {
        assertEquals(14400000, Policy.snoozeDelay(14401000, 1000));
        assertEquals(0, Policy.snoozeDelay(Long.MAX_VALUE, 1000));
        assertEquals(0, Policy.snoozeDelay(999, 1000));
    }

    @Test public void fallbackRemindersRequireAnEligibleUnacknowledged4gIncident() {
        assertTrue(Policy.fallbackReminderDue(true, false, true, "4G", 300, 300));
        assertFalse(Policy.fallbackReminderDue(false, false, true, "4G", 300, 300));
        assertFalse(Policy.fallbackReminderDue(true, true, true, "4G", 300, 300));
        assertFalse(Policy.fallbackReminderDue(true, false, false, "4G", 300, 300));
        assertFalse(Policy.fallbackReminderDue(true, false, true, "5G", 300, 300));
        assertFalse(Policy.fallbackReminderDue(true, false, true, "4G", 299, 300));
    }

    @Test public void quietFallbackIsDeferredUntilTheIncidentIsStillEligibleOn4g() {
        assertFalse(Policy.deferredFallbackDue(true, true, true, true, "4G"));
        assertTrue(Policy.deferredFallbackDue(true, false, true, true, "4G"));
        assertFalse(Policy.deferredFallbackDue(false, false, true, true, "4G"));
        assertFalse(Policy.deferredFallbackDue(true, false, false, true, "4G"));
        assertFalse(Policy.deferredFallbackDue(true, false, true, false, "4G"));
        assertFalse(Policy.deferredFallbackDue(true, false, true, true, "5G"));
    }

    @Test public void respectsCustomDropAndRecoveryDelays() {
        Policy policy = armedPolicy();
        assertNull(policy.update("4G", true, 11000, 15000, 3000));
        assertNull(policy.update("4G", true, 25999, 15000, 3000));
        assertEquals("Switched to 4G", policy.update("4G", true, 26000, 15000, 3000));
        policy.changedRadio();
        assertNull(policy.update("5G", true, 27000, 15000, 3000));
        assertEquals("Recovered to reported 5G", policy.update("5G", true, 30000, 15000, 3000));
    }
    @Test public void startingOn4gDoesNotOpenAnIncident() {
        Policy policy = new Policy();
        assertNull(policy.update("4G", true, 0));
        assertNull(policy.update("4G", true, 6000));
        assertEquals(0, policy.deadline());
        assertFalse(policy.hasOpenIncident());
    }

    @Test public void briefRecoveryKeepsCheckInActionableUntilStable5g() {
        Policy policy = armedPolicy();
        policy.update("4G", true, 11000);
        assertNull(policy.update("4G", true, 15999));
        assertEquals("Switched to 4G", policy.update("4G", true, 16000));
        policy.changedRadio();
        policy.update("5G", true, 17000);
        assertTrue(policy.hasOpenIncident());
        policy.changedRadio();
        assertEquals(0, policy.deadline());
        assertNull(policy.update("4G", true, 19000));
        assertTrue(policy.hasOpenIncident());
        policy.changedRadio();
        policy.update("5G", true, 20000);
        assertNull(policy.update("5G", true, 29999));
        assertEquals("Recovered to reported 5G", policy.update("5G", true, 30000));
        assertFalse(policy.hasOpenIncident());
    }

    @Test public void secondDropDuringCooldownStillRecordsIncident() {
        Policy policy = armedPolicy();
        policy.update("4G", true, 11000);
        assertEquals("Switched to 4G", policy.update("4G", true, 16000));
        policy.changedRadio();
        policy.update("5G", true, 17000);
        policy.update("5G", true, 27000);
        policy.changedRadio();
        policy.update("4G", true, 28000);
        assertEquals("4G fallback · cooldown", policy.update("4G", true, 33000));
        assertTrue(policy.hasOpenIncident());
    }

    @Test public void quietHoursSupportsOvernightDaytimeAndBoundaries() {
        // Overnight 22:00 - 07:00
        assertTrue(Policy.isQuiet(22 * 60, 22 * 60, 7 * 60));
        assertTrue(Policy.isQuiet(23 * 60 + 59, 22 * 60, 7 * 60));
        assertTrue(Policy.isQuiet(0, 22 * 60, 7 * 60));
        assertFalse(Policy.isQuiet(7 * 60, 22 * 60, 7 * 60));
        assertFalse(Policy.isQuiet(12 * 60, 22 * 60, 7 * 60));
        // Daytime 09:30 - 17:15
        assertTrue(Policy.isQuiet(9 * 60 + 30, 9 * 60 + 30, 17 * 60 + 15));
        assertTrue(Policy.isQuiet(13 * 60, 9 * 60 + 30, 17 * 60 + 15));
        assertFalse(Policy.isQuiet(17 * 60 + 15, 9 * 60 + 30, 17 * 60 + 15));
        // Equal start and end disables window
        assertFalse(Policy.isQuiet(10 * 60, 10 * 60, 10 * 60));
    }

    @Test public void quietEndDelayTargetsTheNextApplicableBoundary() {
        var zone = java.time.ZoneId.of("UTC");
        var overnight = java.time.ZonedDateTime.of(2026, 12, 8, 23, 30, 0, 0, zone);
        assertEquals(7 * 60 * 60 * 1000L + 30 * 60 * 1000L,
                Policy.quietEndDelayMillis(overnight, 22 * 60, 7 * 60));
        var daytime = java.time.ZonedDateTime.of(2026, 12, 8, 12, 0, 0, 0, zone);
        assertEquals(5 * 60 * 60 * 1000L + 15 * 60 * 1000L,
                Policy.quietEndDelayMillis(daytime, 9 * 60 + 30, 17 * 60 + 15));
        assertEquals(0, Policy.quietEndDelayMillis(daytime, 12 * 60, 12 * 60));
        assertEquals(0, Policy.quietEndDelayMillis(daytime, 13 * 60, 14 * 60));
    }

    @Test public void defaultTimingRearmsAfterAnInterruptedRecovery() {
        Policy policy = new Policy();
        assertNull(policy.update("4G", true, 0));
        assertEquals(0L, policy.deadline());
        policy.changedRadio();
        assertNull(policy.update("5G", true, 1000));
        assertNull(policy.update("5G", true, 11000));
        policy.changedRadio();
        assertNull(policy.update("4G", true, 12000));
        assertNull(policy.update("4G", true, 16999));
        assertEquals("Switched to 4G", policy.update("4G", true, 17000));
        assertNull(policy.update("4G", true, 18000));
        policy.changedRadio();
        assertNull(policy.update("5G", true, 19000));
        policy.changedRadio();
        assertNull(policy.update("4G", true, 20000));
        policy.changedRadio();
        assertNull(policy.update("5G", true, 21000));
        assertEquals("Recovered to reported 5G", policy.update("5G", true, 31000));
        policy.changedRadio();
        assertNull(policy.update("4G", true, 32000));
        assertNull(policy.update("4G", false, 36000));
        assertNull(policy.update("4G", true, 37000));
        assertEquals(0L, policy.deadline());
    }

    @Test public void outageAndRoamingHelpersRespectEnabledAndCooldownRules() {
        assertFalse(Policy.outageDue(false, true, true, 1000, 40_000, 30_000, false));
        assertFalse(Policy.outageDue(true, true, true, 1000, 25_000, 30_000, false));
        assertTrue(Policy.outageDue(true, true, true, 1000, 31_000, 30_000, false));
        assertFalse(Policy.outageDue(true, true, true, 1000, 35_000, 30_000, true));

        assertFalse(Policy.roamingAlertDue(false, true, true, 1, -1, 0, 1000));
        assertTrue(Policy.roamingAlertDue(true, true, true, 1, -1, 0, 1000));
        assertFalse(Policy.roamingAlertDue(true, true, true, 1, 1, 1000, 60_000));
        assertTrue(Policy.roamingAlertDue(true, true, true, 2, 1, 1000, 60_000));

        assertTrue(Policy.deferredOutageDue(true, false, true, true, true));
        assertFalse(Policy.deferredOutageDue(true, true, true, true, true));
        assertFalse(Policy.deferredOutageDue(true, false, true, true, false));
        assertTrue(Policy.deferredRoamingDue(true, false, true, true, true, 1));
        assertFalse(Policy.deferredRoamingDue(true, true, true, true, true, 1));
        assertFalse(Policy.deferredRoamingDue(true, false, true, true, false, 1));
        assertFalse(Policy.deferredRoamingDue(true, false, true, true, true, -1));
    }

    private Policy armedPolicy() {
        Policy policy = new Policy();
        policy.update("5G", true, 0);
        policy.update("5G", true, 10000);
        policy.changedRadio();
        return policy;
    }
}
