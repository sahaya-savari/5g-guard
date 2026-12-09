package com.guard5g.monitoring;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class MonitoringHealthTest {
    @Test public void evaluatesAllHealthStatesInPriorityOrder() {
        var noHardware = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                false, false, false, false, false, false, false, false, false, false, false));
        assertEquals(MonitoringHealth.State.UNSUPPORTED_HARDWARE, noHardware.state());

        var noPerm = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, true, true, false, true, true, false, false, true, true, false));
        assertEquals(MonitoringHealth.State.PHONE_PERMISSION_REQUIRED, noPerm.state());

        var interrupted = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, false, true, true, true, true, false, false, false, false, false));
        assertEquals(MonitoringHealth.State.INTERRUPTED, interrupted.state());

        var stopped = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, false, false, true, true, true, false, false, false, false, false));
        assertEquals(MonitoringHealth.State.STOPPED, stopped.state());

        var noNotif = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, true, true, true, false, true, false, false, true, true, false));
        assertEquals(MonitoringHealth.State.NOTIFICATIONS_DISABLED, noNotif.state());

        var noChannel = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, true, true, true, true, false, false, false, true, true, false));
        assertEquals(MonitoringHealth.State.CHANNEL_DISABLED, noChannel.state());

        var battery = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, true, true, true, true, true, false, true, true, true, false));
        assertEquals(MonitoringHealth.State.BATTERY_RESTRICTED, battery.state());

        var paused = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, true, true, true, true, true, true, false, true, true, false));
        assertEquals(MonitoringHealth.State.PAUSED, paused.state());

        var waiting = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, true, true, true, true, true, false, false, false, true, false));
        assertEquals(MonitoringHealth.State.WAITING_FOR_MOBILE_DATA, waiting.state());

        var unavailable = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, true, true, true, true, true, false, false, true, false, false));
        assertEquals(MonitoringHealth.State.READINGS_UNAVAILABLE, unavailable.state());

        var stale = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, true, true, true, true, true, false, false, true, true, true));
        assertEquals(MonitoringHealth.State.READINGS_STALE, stale.state());

        var healthy = MonitoringHealth.evaluate(new MonitoringHealth.Input(
                true, true, true, true, true, true, false, false, true, true, false));
        assertEquals(MonitoringHealth.State.HEALTHY, healthy.state());
    }
}
